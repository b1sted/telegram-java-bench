# Java API (pengrad/java-telegram-bot-api)

> Русская версия: [java-telegram-bot-api_RU.md](java-telegram-bot-api_RU.md)

> Repository: `libs/java-telegram-bot-api`  
> Version studied: tag `10.4.0`, HEAD at the tag.  
> A single artifact `com.github.pengrad:java-telegram-bot-api`; the `sample` module is not needed for the benchmark.

## A. General information

**Bottom line.** Version 10.4.0, Apache 2.0, source/target Java 8, Gradle. A single artifact containing both the client and long polling. Dependencies: Gson 2.14.0, OkHttp 5.3.2 (+ logging-interceptor), Kotlin stdlib 2.3.21.

**Evidence.**

- Version/tag:
  - `libs/java-telegram-bot-api/pom.xml:11` — `<version>10.4.0</version>`
  - `libs/java-telegram-bot-api/gradle.properties` — `VERSION_NAME=10.4.0`
  - `git describe --tags` → `10.4.0`; `git log -1 --format=%cd` → `Sat Nov 21 13:54:56 2026 +0700`.
- License: `libs/java-telegram-bot-api/pom.xml:18` — Apache 2.0.
- JDK:
  - `libs/java-telegram-bot-api/library/build.gradle:7-8` — `sourceCompatibility = 1.8`, `targetCompatibility = 1.8`.
  - `library/build.gradle:12` — Kotlin `jvmTarget = JVM_1_8`.
- Build: Gradle (`library/build.gradle`, `settings.gradle`); there is also a generated `pom.xml`.
- Maven coordinates: `com.github.pengrad:java-telegram-bot-api:10.4.0`.
- Dependencies:
  - `library/build.gradle:17-19` — `gson:2.14.0`, `okhttp:5.3.2`, `logging-interceptor:5.3.2`.
  - `library/build.gradle:20` — `kotlin-stdlib-jdk8`.
  - `pom.xml` — Kotlin stdlib 2.3.21.
- Unneeded module: `sample` (example).

## B. API address override (critical)

**Bottom line.** Overrides exist for both methods and files: `Builder.apiUrl(...)` and `Builder.fileApiUrl(...)`. Method URL = `apiUrl + token + "/" + method`; file URL = `fileApiUrl + token + "/" + path`. TLS is not required, `http://` works. At startup the library itself calls neither `getMe` nor `deleteWebhook`; the first request is `getUpdates` after `setUpdatesListener`.

**Example.**

```java
TelegramBot bot = new TelegramBot.Builder(TOKEN)
        .apiUrl("http://localhost:8080/bot")
        .fileApiUrl("http://localhost:8080/file/bot")
        .build();
```

`apiUrl` must not end with `/`: the code appends `token + "/"`.

**Evidence.**

- `libs/java-telegram-bot-api/library/src/main/java/com/pengrad/telegrambot/TelegramBot.java:104`:
  > `static final String API_URL = "https://api.telegram.org/bot";`
- `TelegramBot.java:135-143` — `apiUrl(String)`, `fileApiUrl(String)`.
- `TelegramBot.java:165-171` — when `apiUrl != null`, `TelegramBotClient(client, gson(), baseUrl)` is created.
- `TelegramBot.java:194-196`:
  > `return apiUrl + botToken + (useTestServer ? "/test/" : "/");`
- `libs/java-telegram-bot-api/library/src/main/java/com/pengrad/telegrambot/impl/TelegramBotClient.java:98-102`:
  > `.url(baseUrl + request.getMethod()).post(createRequestBody(request))`
- Files:
  - `libs/java-telegram-bot-api/library/src/main/java/com/pengrad/telegrambot/impl/FileApi.java:12-21`:
    > `FILE_API = "https://api.telegram.org/file/bot"; ... this.apiUrl = apiUrl + token + "/";`
  - `TelegramBot.java:140-143` — `fileApiUrl` creates `new FileApi(fileApiUrl, botToken)`.

**Local Bot API server.** Yes, via `apiUrl`/`fileApiUrl`; there is no separate flag. `useTestServer` adds `/test/` after the token.

**HTTP without TLS.** Yes, OkHttp accepts `http://`.

**What is sent at startup.** The `TelegramBot` constructor calls nothing. `setUpdatesListener(listener)` calls `setUpdatesListener(listener, new GetUpdates())`, then `SleepUpdatesHandler.start(...)` → immediately `getUpdates`. `getMe`/`deleteWebhook`/`setMyCommands` are not called.

- `TelegramBot.java:77-91` — `setUpdatesListener`.
- `libs/java-telegram-bot-api/library/src/main/java/com/pengrad/telegrambot/impl/SleepUpdatesHandler.java:34-40`:
  > `public void start(...) { ... getUpdates(request); }`

**Mock requirement:** support `getUpdates`; `deleteWebhook` is not needed. If a webhook was set in real Telegram, `getUpdates` will return an error — this is a Bot API limitation, not the library's.

## C. HTTP client

**Bottom line.** OkHttp 5.3.2. A custom client can be passed via `Builder.okHttpClient(...)`. By default — 75 s connect/write/read, OkHttp dispatcher 64/5, pool 5. The client is created once; for long polling with a large `timeout` the library may build a derived client with an increased read timeout once and cache it.

**Evidence.**

- Version: `library/build.gradle:18` — `okhttp:5.3.2`.
- Custom client:
  - `TelegramBot.java:130-133` — `Builder.okHttpClient(OkHttpClient client)`.
- Default client:
  - `TelegramBot.java:178-183`:
    > `.connectTimeout(75, TimeUnit.SECONDS).writeTimeout(75, TimeUnit.SECONDS).readTimeout(75, TimeUnit.SECONDS)`
  - Dispatcher/pool are not overridden → OkHttp defaults 64/5 and a pool of 5 idle connections with 5-minute keep-alive.
- The client is created once in `Builder` (`TelegramBot.java:119`) and reused.
- `getOkHttpClient`:
  - `TelegramBotClient.java:88-96`:
    > `if (client.readTimeoutMillis() == 0 || client.readTimeoutMillis() > timeoutMillis) return client; ... clientWithTimeout = client.newBuilder().readTimeout(timeoutMillis + 1000, ...).build();`
  - This is not a "new client per request": the derived client is cached in the `clientWithTimeout` field.
- HTTP/2: OkHttp default; for `http://` effectively HTTP/1.1.

**Important for async:** long polling and sending use the same `OkHttpClient`, and therefore the same Dispatcher. With the default 64/5, a long `getUpdates` occupies one of the 5 slots per host; concurrent sendMessage calls compete for the remaining ones.

## D. JSON

**Bottom line.** Gson 2.14.0 with `FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES` and a set of adapters. Deserialization uses Gson reflection. `sendMessage` requests are **form-urlencoded** (`FormBody`), not JSON; files are multipart. Nested objects are serialized into a JSON string inside the form field. There are no extra intermediate models.

**Evidence.**

- `libs/java-telegram-bot-api/library/src/main/java/com/pengrad/telegrambot/utility/BotUtils.java:40-57`:
  > `new GsonBuilder().registerTypeAdapter(...).setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES).create();`
- `TelegramBotClient.java:105-140`:
  > `if (request.isMultipart()) { MultipartBody... } else { FormBody.Builder builder = new FormBody.Builder(); ... }`
- `TelegramBotClient.java:142-148` — `toParamValue`: primitives/enum/java.lang → `String.valueOf`; everything else → `gson.toJson(obj)`.
- `SendMessage` is a Kotlin class with parameter delegates:
  - `library/src/main/java/com/pengrad/telegrambot/request/SendMessage.kt:48` — `val text: String by requestParameter(text)`.
  - `library/src/main/java/com/pengrad/telegrambot/utility/kotlin/RequestParameterDelegate.kt:47-53` — when a parameter is set, it calls `thisRef.addParameter(...)`.
- Response: `TelegramBotClient.java:77-78` — `gson.fromJson(response.body().string(), request.getResponseType())`.

**Consequence for the mock:** the `sendMessage` body is `application/x-www-form-urlencoded`, fields `chat_id`, `text`. Not JSON.

## E. Long polling and the threading model (most important)

**Bottom line.** The library does not create its own polling thread. `setUpdatesListener` sends `getUpdates` asynchronously via OkHttp; the callback and the user's `listener.process(updates)` run on the OkHttp Dispatcher thread. The next `getUpdates` is scheduled only after `process` returns. So by default processing is synchronous and creates backpressure: while the handler sleeps, polling is stalled. There is no pool; for parallelism you must submit updates to an executor yourself. Update order is preserved if the handler is synchronous. If `process` throws, the next `getUpdates` is not scheduled — polling stops.

**Chain.**

1. `setUpdatesListener` → `SleepUpdatesHandler.start` → `getUpdates(request)`.
2. `bot.execute(request, callback)` → `TelegramBotClient.send` → `call.enqueue(...)`.
3. The OkHttp Dispatcher invokes `onResponse`.
4. `listener.process(updates)` — **on the Dispatcher thread**.
5. If the listener returned `CONFIRMED_UPDATES_ALL` → `offset = lastUpdateId + 1`; if `CONFIRMED_UPDATES_NONE` → the offset does not change; otherwise `offset = returned + 1`.
6. `getUpdates(request)` is enqueued again.

**Evidence.**

- `libs/java-telegram-bot-api/library/src/main/java/com/pengrad/telegrambot/impl/SleepUpdatesHandler.java:34-40` — start.
- `SleepUpdatesHandler.java:56-89`:
  > `int lastConfirmedUpdate = listener.process(updates); ... request = request.offset(offset); ... getUpdates(request);`
- `listener.process` runs on the OkHttp Dispatcher thread (callback `onResponse`), default name `OkHttp Dispatcher`; daemon status depends on the OkHttp version.
- `TelegramBotClient.java:41-71` — `call.enqueue(new okhttp3.Callback() { onResponse(...) { ... callback.onResponse(request, result); } ... })`.
- `libs/java-telegram-bot-api/library/src/main/java/com/pengrad/telegrambot/UpdatesListener.java:11-26`:
  > `int CONFIRMED_UPDATES_ALL = -1; int CONFIRMED_UPDATES_NONE = -2; ... int process(List<Update> updates);`
- Default parameters:
  - `library/src/main/java/com/pengrad/telegrambot/request/GetUpdates.java:11-12` — `timeout = 0`, `limit = 100`.
  - `offset`/`allowed_updates` are not set until the user calls the methods.
  - `SleepUpdatesHandler` default sleep 100 ms: `TelegramBot.java:121` — `new SleepUpdatesHandler(100)`.
- Offset:
  - `SleepUpdatesHandler.java:80-88` — the offset is computed **after** `listener.process` returns.
  - This gives at-least-once: you can return `CONFIRMED_UPDATES_NONE` and receive the same batch again; you can return a smaller id.
- Exception in the handler:
  - `listener.process(updates)` is not wrapped in try/catch (`SleepUpdatesHandler.java:80`).
  - The next `getUpdates(request)` is located after `process` (`SleepUpdatesHandler.java:88`), so on an exception it will not be scheduled. Polling stops. What exactly OkHttp does with an exception in the callback (logs/kills the thread) is an OkHttp detail; the fact that the next request is absent follows from the library code.

**Pool/parallelism.** There is no pool. To process in parallel, the user creates an executor themselves:

```java
ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();
bot.setUpdatesListener(updates -> {
    for (Update u : updates) pool.submit(() -> handle(u));
    return UpdatesListener.CONFIRMED_UPDATES_ALL;
});
```

But then the offset confirms the whole batch at once, before the tasks finish; if the JVM crashes, the updates are lost.

**Queue.** There is no internal queue between receipt and processing. Backpressure is via synchronous `process`. A queue exists only in OkHttp for async requests (`readyAsyncCalls`, unbounded).

**Order.** The list is processed in receipt order; with a synchronous handler the order is preserved. There is no partitioning by chat.

**synchronized / pinning.** No `synchronized`, `wait/notify` were found in the hot path.

## F. Routing and update processing

**Bottom line.** There is no routing: `UpdatesListener.process(List<Update>)` is a manual `if/else`/`switch`. There are no annotations, command registry, or middleware. The README contains an almost working example, but the variable `update` is not defined in it; below is a working version.

**Evidence.**

- `UpdatesListener.java:25` — the only method `int process(List<Update> updates)`.
- `library/src/main` has no handler annotations/scanners; grep for `@MessageHandler`, `CommandRegistry` is empty.

**Example from the README** (`libs/java-telegram-bot-api/README.md:33-48`):

```java
bot.setUpdatesListener(updates -> {
    // ... process updates
    // return id of last processed update or confirm them all
    return UpdatesListener.CONFIRMED_UPDATES_ALL;
}, e -> { ... });
```

It is incomplete: `update` is not declared in the sending block. Working version:

```java
TelegramBot bot = new TelegramBot.Builder(TOKEN)
        .apiUrl("http://localhost:8080/bot")
        .build();

bot.setUpdatesListener(updates -> {
    for (Update update : updates) {
        if (update.message() != null && update.message().text() != null) {
            bot.execute(new SendMessage(
                    update.message().chat().id(),
                    update.message().text()));
        }
    }
    return UpdatesListener.CONFIRMED_UPDATES_ALL;
});
```

## G. Sending messages (sendMessage) and async

**Bottom line.** Synchronous call: `SendResponse execute(SendMessage)`. It does not throw a checked exception on an API error: the response arrives with `ok=false`, and this must be checked. `IOException` is wrapped in `RuntimeException`. Async is a callback API `Cancellable execute(T, Callback<T,R>)`, running on the OkHttp Dispatcher (64/5 by default). There is no CompletableFuture/Reactive. There are no retries or 429 handling.

**Evidence.**

- Synchronous:
  - `TelegramBot.java:51-55`:
    > `public <T extends BaseRequest<T,R>, R extends BaseResponse> R execute(...) { ... return api.send(request); }`
  - `TelegramBotClient.java:74-80`:
    > `try { ... execute(); return gson.fromJson(...); } catch (IOException e) { throw new RuntimeException(e); }`
  - `SendResponse` (`library/src/main/java/com/pengrad/telegrambot/response/SendResponse.java`) — `message()` + inherited `isOk()/errorCode()/description()`.
- Async:
  - `TelegramBot.java:57-60` — `Cancellable execute(T request, Callback<T,R> callback)`.
  - `TelegramBotClient.java:41-71` — `call.enqueue(...)`; `return call::cancel`.
  - `Callback` (`library/src/main/java/com/pengrad/telegrambot/Callback.java`) — `onResponse`, `onFailure(IOException)`.
- Limits:
  - Dispatcher is not overridden → OkHttp defaults 64/5.
- 20k async: 20k `Call` objects in `readyAsyncCalls` (unbounded); 64/5 concurrently. Memory grows.
- Errors:
  - 429/5xx: the response is parsed into `BaseResponse`; `ok=false`, no retry.
  - `ExceptionHandler` is used only for `getUpdates` errors (`SleepUpdatesHandler.java:59-70`), not for sendMessage.
  - Timeouts: `IOException` → `onFailure` (async) or `RuntimeException` (sync).

## H. Other factors affecting comparison fairness

**Logging.**
- By default there is no HTTP logging.
- `Builder.debug()` enables `HttpLoggingInterceptor.Level.BODY` — it logs the bodies of all requests/responses; this must be disabled for the benchmark.
  - `TelegramBot.java:125-128`, `185-187`.
- `SleepUpdatesHandler` uses `java.util.logging` for polling errors (`SleepUpdatesHandler.java:66-70`).

**Global state/locks.**
- `BotUtils.GSON` is a static thread-safe Gson (`BotUtils.java:40`).
- There is no `synchronized`/`wait` in the hot path.

**Specification/lag.**
- README: "Full support of all Bot API 10.4 methods" (`README.md:7`).
- Form-urlencoded requests are a valid Bot API format, not a discrepancy.
- `GetUpdates.timeout` defaults to 0 (short polling); this is not a bug, but for scenario 1 `timeout` must be set explicitly.
- `fileApiUrl` allows the mock server to serve files.
- Open issues were not investigated: the tracker was not cloned, there is no local data.

**Benchmark risks.**
1. The handler runs on the OkHttp Dispatcher thread; `Thread.sleep(50)` blocks the dispatcher thread and stops polling. This is not a "pool of 2–5 thousand" but strictly sequential processing unless you add your own executor.
2. Default `getUpdates` is short polling (`timeout=0`) + sleep 100 ms; for scenario 1 you need `new GetUpdates().timeout(...).limit(...)`.
3. Async send and long polling share one Dispatcher (64/5), which may limit concurrent sendMessage calls.
4. An exception in `process` stops polling; for robustness a try/catch around the whole body is needed.
5. `debug()` with BODY is a separate huge overhead.

## Open questions / what to verify experimentally

- The name of the thread on which `listener.process` runs (expected `OkHttp Dispatcher`); take a jstack.
- What OkHttp does with a RuntimeException from `onResponse`: swallows, logs, kills the thread — verify against the mock.
- Impact of the shared Dispatcher (64/5) on a mix of long polling + 20k sendMessage.
- Whether `timeout` in `GetUpdates` is needed for scenario 1; compare short polling + sleep 100 ms versus long polling.
- `apiUrl` behavior with/without a trailing slash; pin the format in the harness.
