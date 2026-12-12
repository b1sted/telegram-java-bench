# Teleight Bots (Teleight/TeleightBots)

> Русская версия: [TeleightBots_RU.md](TeleightBots_RU.md)

> Repository: `libs/TeleightBots`  
> Version studied: tag `v1.3.0`, HEAD at the tag.  
> One artifact `org.teleight:TeleightBots`; the `demo` module is not needed for the benchmark.

## A. General information

**Short summary.** Version 1.3.0, toolchain **JDK 25**, Gradle Kotlin DSL. One artifact. Dependencies: Jackson 3.1.3, checker-qual, slf4j-api + **slf4j-simple** (binding), Lombok compileOnly. This is the library with the heaviest JDK requirements of the four.

**Evidence.**

- Version:
  - `libs/TeleightBots/build.gradle.kts:11` — `val versionId = "1.3.0"`.
  - `git describe --tags` → `v1.3.0`; `git log -1 --format=%cd` → `Fri May 8 17:06:48 2026 +0000`.
- JDK:
  - `build.gradle.kts:25-28`:
    > `java { toolchain { languageVersion.set(JavaLanguageVersion.of(25)) } }`
  - This means that both building and running require JDK 25 (class files target 25).
- Build: Gradle (`build.gradle.kts`, `settings.gradle.kts`).
- Maven coordinates: `org.teleight:TeleightBots:1.3.0`.
- Dependencies:
  - `gradle/libs.versions.toml:2` — `jackson = "3.1.3"`; `:8` — `slf4j = "2.0.17"`.
  - `build.gradle.kts:35-40` — `api(libs.bundles.jackson)`, `api(libs.bundles.checker)`, `api(libs.slf4j.api)`, `implementation(libs.slf4j.simple)`, Lombok compileOnly.
  - `libs.versions.toml:26` — Jackson bundle = `jackson-databind`.
- Extra module: `demo`.

## B. Overriding the API address (critical)

**Short summary.** For API methods overriding is available: `LongPollingBotSettings.endpointUrl(...)`. URL = `endpointUrl + token + "/" + method`; therefore the endpoint must include `/bot` (the default does exactly that). `http://` works. For file downloads the template is **wrong** relative to a standard local Bot API: an extra segment with the token ends up in the URL. At startup the library calls `getMe`, then `getUpdates`; it does not call `deleteWebhook`.

**Example.**

```java
LongPollingBotSettings settings = LongPollingBotSettings.ofBuilder()
        .endpointUrl("http://localhost:8080/bot")
        .updatesLimit(100)
        .updatesTimeout(50)
        .build();

TeleightBots.getBotManager().registerLongPolling(TOKEN, USERNAME, settings, bot -> {
    // registering listeners
});
```

**Evidence.**

- `libs/TeleightBots/src/main/java/org/teleight/teleightbots/bot/settings/BotSettings.java:7-17`:
  > `String DEFAULT_BOT_API_URL = "https://api.telegram.org"; ... default String endpointUrl() { return DEFAULT_BOT_API_URL; }`
- `libs/TeleightBots/src/main/java/org/teleight/teleightbots/bot/settings/LongPollingBotSettings.java:45-49`:
  > `.endpointUrl(DEFAULT_BOT_API_URL + "/bot").updatesLimit(50).updatesTimeout(100)`
- Method URL:
  - `libs/TeleightBots/src/main/java/org/teleight/teleightbots/updateprocessor/BotMethodExecutor.java:59-61`:
    > `final String url = settings.endpointUrl() + botToken + "/" + method.getEndpointURL();`
  - That is, `endpointUrl("http://localhost:8080/bot")` → `http://localhost:8080/bot<token>/sendMessage`.
- Files:
  - `libs/TeleightBots/src/main/java/org/teleight/teleightbots/files/FileDownloaderImpl.java:33-36`:
    > `final String endpoint = bot.getBotSettings().endpointUrl(); final String token = bot.getBotToken(); this.fileDownloadTemplate = endpoint + "/" + token + "/file/bot%s/%s";`
  - With the standard endpoint this yields `.../bot/<token>/file/bot<token>/<path>`, not `.../file/bot<token>/<path>`. For a local Bot API server this is the wrong path; without a fork, file downloads will not work.
- `http://` — yes, `HttpClient` and `URI.create` do not require TLS.

**Local Bot API server.** For methods — yes (endpointUrl). For files — nominally yes, but in practice the template is broken.

**What is sent at startup.**

1. `getMe` — via `bot.execute(new GetMe())` in `LongPollingUpdateProcessor.start()`.
2. `getUpdates` — in a loop after `getMe`.

`deleteWebhook` and `setMyCommands` are not called.

- `libs/TeleightBots/src/main/java/org/teleight/teleightbots/updateprocessor/LongPollingUpdateProcessor.java:29-40`:
  > `updateProcessorThread = new UpdateProcessorThread(); ... updateProcessorThread.start(); return bot.execute(new GetMe()).thenApply(user -> { processorLatch.countDown(); return user; });`
- `LongPollingUpdateProcessor.java:110-121` — the polling thread waits on `processorLatch.await()`, then loops `executeGetUpdates()`.
- `libs/TeleightBots/src/main/java/org/teleight/teleightbots/bot/manager/BotManagerImpl.java:40-44` — `registerLongPolling` → `startProcessor`.
- `BotManagerImpl.java:69-95` — `startProcessor` calls `getUpdateProcessor().start().whenComplete(...)`; registration is asynchronous, the callback fires after `getMe`.

**Requirement for the mock:** `POST /bot<token>/getMe` must return `{"ok":true,"result":{"id":...,"is_bot":true,"first_name":"...","username":"..."}}`. Otherwise the bot will not authenticate and will terminate.

## C. HTTP client

**Short summary.** `java.net.http.HttpClient` (JDK), one instance per `BotMethodExecutor` (that is, per bot). Connect timeout 75 s, request timeout 75 s, HTTP/2 requested. You cannot supply your own client/executor. For **every** API call a new virtual thread is created (`Thread.ofVirtual()`), inside which the blocking `client.send(...)` runs. A separate client for long polling is not needed — it is the same one.

**Evidence.**

- `libs/TeleightBots/src/main/java/org/teleight/teleightbots/updateprocessor/BotMethodExecutor.java:45-48`:
  > `private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.of(75, ChronoUnit.SECONDS)).version(HttpClient.Version.HTTP_2).build();`
- `BotMethodExecutor.java:63-75`:
  > `Thread.ofVirtual().name(bot.getBotUsername() + " Request Dispatcher").start(() -> { ... client.send(request, HttpResponse.BodyHandlers.ofString()); ... });`
- `BotMethodExecutor.java:96-99` — `HttpRequest.newBuilder(...).timeout(Duration.of(75, ChronoUnit.SECONDS))`.
- Separate file client:
  - `FileDownloaderImpl.java:24-27` — `HttpClient.newBuilder().connectTimeout(Duration.of(10, ...)).version(HTTP_2).build()`.
- There is no custom client: `BotMethodExecutor` creates it in a field, the constructor only accepts `TelegramBot`.

**HTTP/2.** `HTTP_2` is requested; for `http://` in practice it will most likely be HTTP/1.1 (h2c is not guaranteed). This is an assumption, it depends on the JDK.

**Connection pool.** Managed inside `java.net.http.HttpClient`; not configurable from outside. Keep-alive and the maximum number of idle connections are internal JDK parameters, not set in the code. With 20k concurrent `send`s the library will create 20k virtual threads and try to send 20k requests; actual concurrency is limited by the JDK's internal connection pool.

## D. JSON

**Short summary.** Jackson 3.1.3 (`tools.jackson`), `JsonMapper` with custom modules, `NON_NULL`, `FAIL_ON_NULL_FOR_PRIMITIVES` disabled. Requests are a JSON body. Deserialization uses Jackson databind/reflection, records. `SendMessage` is a record with primitives, so `0`/`false` for unset fields end up in the JSON (NON_NULL does not filter them out). There are no extra intermediate models.

**Evidence.**

- `libs/TeleightBots/src/main/java/org/teleight/teleightbots/api/ApiMethod.java:32-46`:
  > `@JsonInclude(JsonInclude.Include.NON_NULL) ... JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES).addModule(...).build();`
- `BotMethodExecutor.java:101-112`:
  > `final String jsonString = OBJECT_MAPPER.writeValueAsString(method); ... requestBuilder.header("Content-Type", "application/json");`
- `SendMessage`:
  - `libs/TeleightBots/src/main/java/org/teleight/teleightbots/api/methods/SendMessage.java:18-60` — a record with `int messageThreadId`, `boolean disableNotification`, etc.
  - `SendMessage.java:74-80` — builder + `getEndpointURL()` → `"sendMessage"`.
- Response:
  - `ApiMethod.java:116-124` — `OBJECT_MAPPER.readValue(answer, ApiResponse<R>)`.
- `TelegramBot.execute`:
  - `libs/TeleightBots/src/main/java/org/teleight/teleightbots/bot/TelegramBot.java:124-134`:
    > `responseFuture.thenCompose(responseJson -> { final R result = method.deserializeResponse(responseJson); ... return CompletableFuture.completedFuture(result); })`

**Consequence:** the `sendMessage` body is JSON, but with extra fields (`message_thread_id:0`, `disable_notification:false`, ...). For the mock this is not a problem; for allocations it is a small difference from TelegramBots/pengrad.

## E. Long polling and the threading model (most important)

**Short summary.** Polling is a separate `Thread` named `<username> Update Processor`, non-daemon. It waits for `getMe`, then in a loop performs `getUpdates` synchronously (via `BotMethodExecutor`, i.e. a blocking `client.send` in a virtual thread, and `.join()` in the polling thread). `getUpdates` by default: `limit=50`, `timeout=100`, `allowed_updates=[]`, `offset=last+1`. The offset is advanced after scheduling processing but before it completes. Handlers run on **`ForkJoinPool.commonPool()`** (via `CompletableFuture.supplyAsync`), in parallel, with no ordering guarantee; you cannot supply your own executor. When there are no listeners, `UpdateReceivedEvent` processing may run directly in the polling thread. The queue is the unbounded common pool queue.

**Chain.**

1. `registerLongPolling` → `LongPollingTelegramBot.create` → `startProcessor`.
2. `UpdateProcessor.start()`:
   - creates `UpdateProcessorThread`, `setName(username + " Update Processor")`, `start()`;
   - starts `bot.execute(new GetMe())`, and on completion `processorLatch.countDown()`.
3. The polling thread waits on the latch, then `while (!interrupted) executeGetUpdates()`.
4. `executeGetUpdates`:
   - `GetUpdates.ofBuilder().timeout(settings.updatesTimeout()).limit(settings.updatesLimit()).offset(lastReceivedUpdate + 1).allowedUpdates(settings.allowedUpdates()).build()`;
   - `bot.getBotMethodExecutor().executeMethod(getUpdates)...join()`;
   - `getUpdates.deserializeResponse(responseJson)`;
   - `handleUpdates(updates, responseJson)`.
5. `handleUpdates`:
   - filters `update.updateId() >= lastReceivedUpdate`;
   - for each one, `handleNewUpdate(bot, update, responseJson)`;
   - after the loop `lastReceivedUpdate = last.updateId()`.
6. `handleNewUpdate`:
   - `eventFuture = bot.getEventManager().call(new UpdateReceivedEvent(...))`;
   - `eventFuture.thenAccept(event -> { for (EventProcessor p : processorEvents) p.processUpdate(...); })`.

**Evidence.**

- Thread:
  - `LongPollingUpdateProcessor.java:29-40` — creation/name/start, `getMe`, latch.
  - `LongPollingUpdateProcessor.java:110-121` — `processorLatch.await()`, loop.
- Parameters:
  - `LongPollingBotSettings.java:45-49` — `updatesLimit(50)`, `updatesTimeout(100)`, `allowedUpdates(List.of())`.
  - `LongPollingUpdateProcessor.java:48-53` — `.timeout(...).limit(...).offset(lastReceivedUpdate + 1).allowedUpdates(...)`.
  - `GetUpdates.java:18-29` — record `offset`, `limit`, `timeout`, `allowedUpdates`.
  - `GetUpdates.java:42-46` — builder defaults: `limit = DEFAULT.updatesTimeout()` (100), `timeout = 100`; but in polling `.limit(settings.updatesLimit())` is called explicitly, so the actual limit = 50.
- Offset:
  - `LongPollingUpdateProcessor.java:81-106` — filtering, `handleNewUpdate`, then `lastReceivedUpdate = updates[last].updateId()`.
  - `handleNewUpdate` only schedules processing (`UpdateProcessor.java:34-44`), so the offset is advanced before the user handlers finish.
- Handler:
  - `libs/TeleightBots/src/main/java/org/teleight/teleightbots/event/EventManagerImpl.java:30-45`:
    > `Queue<EventListener<? extends Event>> eventListeners = listeners.get(event.getClass()); ... return CompletableFuture.supplyAsync(() -> { ... }, ForkJoinPool.commonPool());`
  - If there are no listeners — `return CompletableFuture.completedFuture(event)` (`EventManagerImpl.java:33-34`), and `thenAccept` will execute in the calling (polling) thread.
- `UpdateProcessor.java:25-44` — the list `processorEvents` (callback, channel post, inline, message, chat member) and `thenAccept`.

**Can you supply your own Executor / virtual threads?** No. `ForkJoinPool.commonPool()` is hardcoded in `EventManagerImpl.call`. You can only:
- globally influence the common pool via `-Djava.util.concurrent.ForkJoinPool.common.parallelism=N` (not per-bot);
- fork the library;
- not use the event layer, but handle `UpdateReceivedEvent` with your own listener and manually re-dispatch to your own executor (but the listener is still invoked on the common pool).

**Queue and overflow.** The external `ForkJoinPool.commonPool` queue is unbounded. With 50k updates, all tasks may end up in memory. With 20k sendMessage — 20k virtual threads, also without any limit.

**Exception in a handler.**
- `EventManagerImpl.call` → `supplyAsync`; if a listener throws, the future completes exceptionally, `thenAccept` does not run, and `processorEvents` for that update do not run. `handleNewUpdate` returns a future, but `handleUpdates` does not store it (`LongPollingUpdateProcessor.java:99-101`), so nobody observes the exception — it is lost.
- For commands: `CommandManagerImpl.execute` catches `Throwable` and calls `TeleightBots.getExceptionManager().handleException(t)` (`CommandManagerImpl.java:54-62`); by default `ExceptionManager` prints the stack trace (`ExceptionManager.java:20-22`).

**Ordering.** No guarantee: common pool + multiple threads. Ordering within a single chat is also not guaranteed. There is no partitioning.

**synchronized / pinning.** No `synchronized`/`wait/notify` found on the hot path. `CountDownLatch.await()` is in the polling thread, not in a handler. `CommandManagerImpl.registerCommand` is `synchronized`, but only at startup (`CommandManagerImpl.java:24`). `ConversationContext.waitForUpdate` may block, but that is a separate scenario, not ours.

## F. Routing and update processing

**Short summary.** Routing is by event class (`EventListener`), commands via `CommandManager` (HashMap), plus conversations/menus. There are no annotations. Events are stored in `ConcurrentHashMap<Class<? extends Event>, Queue<EventListener<?>>>`; lookup is by the exact event class, with no reflection on each update. The built-in `EventProcessor`s (message, callback, inline, channel post, chat member) are always enabled. There is no middleware.

**Evidence.**

- `EventManagerImpl.java:14-45` — `ConcurrentHashMap` of listeners, `listeners.get(event.getClass())`, `supplyAsync`.
- `CommandManagerImpl.java:19-51` — `HashMap<String, Command>`, `getCommand` → `commandMap.get(name.toLowerCase())`.
- `CommandManagerImpl.java:54-62` — `execute` creates a `CommandParser` on every call, parses, executes.
- `MessageEventProcessor.java:12-30` — for messages: if the text starts with `/`, `bot.getCommandManager().execute(...)`; then `bot.getEventManager().call(new UserMessageReceivedEvent(...))`.
- `UpdateProcessor.java:25-31` — fixed array `processorEvents`.

**Echo bot from the README.** There is no echo bot in `README.md` — only a quick start with the dependency and a link to the demo. The `demo` module has `MainDemo`, but it is not an echo. A working minimal version based on the code:

```java
LongPollingBotSettings settings = LongPollingBotSettings.ofBuilder()
        .endpointUrl("http://localhost:8080/bot")
        .build();

TeleightBots.getBotManager().registerLongPolling(TOKEN, USERNAME, settings, bot -> {
    bot.getEventManager().addListener(UpdateReceivedEvent.class, event -> {
        Update u = event.update();
        if (u.message() != null && u.message().text() != null) {
            bot.execute(SendMessage.ofBuilder(
                    u.message().chatId(),
                    u.message().text()).build());
        }
    });
});
```

`UpdateReceivedEvent` is a record with `bot()`, `update()`, `json()` (`.../event/bot/UpdateReceivedEvent.java:8-12`). `Message.chatId()` — `.../api/objects/Message.java:449-451`.

## G. Sending messages (sendMessage) and async

**Short summary.** There is no synchronous API: everything goes through `CompletableFuture<R> execute(ApiMethod<R>)`. Every call creates a new virtual thread and performs a blocking `HttpClient.send`; there is no limit on concurrent requests, no rate limiter and no retries. 429 → `RateLimitException` without `retry_after` and without a retry. 20k `execute` in a row = 20k virtual threads + 20k HTTP requests that all try to go out at once.

**Evidence.**

- `TelegramBot.java:124-134`:
  > `default <R extends Serializable> @NotNull CompletableFuture<R> execute(@NotNull ApiMethod<R> method) { ... }`
- `BotMethodExecutor.java:63-89`:
  > `Thread.ofVirtual()...start(() -> { ... client.send(...); ... if (statusCode == 429) { requestFuture.completeExceptionally(new RateLimitException()); return; } requestFuture.complete(responseBody); ... });`
- `RateLimitException`:
  - `.../exception/exceptions/RateLimitException.java:3-8` — empty constructor, no `retry_after`.
- `ResponseParameters` contains `retry_after` (`.../api/objects/ResponseParameters.java:10-11`), but `RateLimitException` does not use it.
- There are no retries: grep for `retry`, `retryAfter`, `retry_after` in `src/main` yields only `ResponseParameters` and the 429 check.
- `sendMessage`:
  - `SendMessage.java:74-80` — `SendMessage.ofBuilder(chatId, text).build()`, `getEndpointURL()` → `"sendMessage"`.
- API errors (not 429): the response body is parsed into `ApiResponse`; if `ok=false`, `deserializeResponse` throws `TelegramRequestException`, and the future completes exceptionally (`TelegramBot.execute`).
- `silentlyThrowMethodExecution` defaults to `true` (`LongPollingBotSettings.java:48`): on an error the future still fails, but `ExceptionManager` is not called.

**20k async.** There is no counter/semaphore. Every call is a new virtual thread. Actual concurrency is limited by `HttpClient` and the OS; the task queue is inside `HttpClient`/the scheduler. Memory grows proportionally to the number of calls.

## H. Other things that affect the fairness of the comparison

**Logging.**
- `slf4j-simple` is included as `implementation` (`build.gradle.kts:40`), i.e. the library brings its own binding. In an application this may conflict with logback/log4j.
- `BotManagerImpl` logs authentication at INFO (`BotManagerImpl.java:70-95`).
- `BotMethodExecutor` does not log request/response bodies.
- `ExceptionManager` defaults to `Throwable::printStackTrace` (`ExceptionManager.java:20-22`).

**Global state/locks.**
- `BotManagerImpl.created` is a static singleton flag (`BotManagerImpl.java:26-37`); a second `BotManager` cannot be created.
- `ApiMethod.OBJECT_MAPPER` is a static shared `JsonMapper` (thread-safe).
- `ForkJoinPool.commonPool()` is a global shared pool, shared with parallel streams and other libraries. This strongly affects measurements.
- There is no `synchronized`/`wait` on the hot path.

**Specification/drift.**
- The README claims Bot API 10.0 (`README.md:5`), but the code has newer methods/types (`SendChecklist`, `SuggestedPostParameters`, `GetManagedBotToken`, `BatchDeleteMessages`, etc.). The documentation lags behind the code; trust the code.
- `getUpdates` does not back off on error (including 429): `executeGetUpdates` catches the exception, logs it and returns immediately; the outer `while` immediately repeats the request. This can produce a hot loop and a flood of requests to the mock/Telegram.
- The file URL template contains an extra segment with the token (`FileDownloaderImpl.java:36`) — a deviation from the standard Bot API.
- 429 does not carry `retry_after` in the exception — the user cannot correctly wait out the pause without parsing the body manually.

**Open issues.** Not investigated: the tracker was not cloned, there is no local data.

**Risks for the benchmark.**
1. **JDK 25** — if the test bench is on JDK 21, the library will not run. This may exclude it from the comparison.
2. Handlers on `ForkJoinPool.commonPool` — results depend on the number of CPUs and on other users of the common pool; there is no isolation.
3. No backpressure: 50k updates and 20k sendMessage go into unbounded queues/virtual threads.
4. 429 hot loop: with a mock that responds 429, the library will hammer the server without pausing.
5. `getMe` at startup — the mock must support it, otherwise the bot will not register.

## Open questions / what to verify experimentally

- The exact name and daemon status of the polling thread (`<username> Update Processor`) and the virtual-thread names (`<username> Request Dispatcher`) — take a jstack/thread dump.
- How many concurrent HTTP requests `java.net.http.HttpClient` can actually sustain with 20k virtual threads; whether there is OOM/too many open files.
- The behavior of `ForkJoinPool.commonPool` with 50k tasks and blocking handlers: starvation, queue size.
- Reproduce 429: verify that the library does not sleep or retry, but immediately completes the future with `RateLimitException`.
- Confirm that `FileDownloaderImpl` really builds the wrong URL for a local Bot API server (compare with the expected `/file/bot<token>/<path>`).
- Verify that `getMe` is the only startup request (besides `getUpdates`) when `extensionsEnabled=false`.
