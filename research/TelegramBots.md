# TelegramBots (rubenlagus/TelegramBots)

> Русская версия: [TelegramBots_RU.md](TelegramBots_RU.md)

> Repository: `libs/TelegramBots`  
> Version studied: tag `v10.4.0`, HEAD at the tag.  
> For the long polling + sendMessage scenario, the `telegrambots-longpolling` and `telegrambots-client` modules are needed; `telegrambots-meta` comes transitively.

## A. General information

**Bottom line.** Version 10.4.0, MIT, Java 17, Maven, multi-module project. For the benchmark two modules suffice: long polling and the OkHttp client. The remaining modules (webhook, spring starters, extensions, abilities, jetty-adapter, bom, test-reports) are not needed for the scenario.

**Evidence.**

- Version and tag:
  - `libs/TelegramBots/pom.xml:10` — `<version>10.4.0</version>`
  - `git describe --tags` → `v10.4.0`; `git log -1 --format=%cd` → `Tue Nov 24 00:26:59 2026 +0000`; the last commit is `chore: bump version to 10.4.0`.
- License:
  - `libs/TelegramBots/pom.xml:28` — `MIT License`.
- JDK:
  - `libs/TelegramBots/pom.xml:59` — `<java.version>17</java.version>`
  - `libs/TelegramBots/pom.xml:60` — `<maven.compiler.release>17</maven.compiler.release>`
- Build system: Maven (`libs/TelegramBots/pom.xml`, `mvnw`).
- Required Maven coordinates:
  - `org.telegram:telegrambots-longpolling:10.4.0`
  - `org.telegram:telegrambots-client:10.4.0`
  - `org.telegram:telegrambots-meta:10.4.0` — transitively.
- Main dependencies:
  - `libs/TelegramBots/pom.xml:67` — Jackson 3.0.3 (`tools.jackson`).
  - `libs/TelegramBots/pom.xml:73` — OkHttp 4.12.0.
  - `libs/TelegramBots/pom.xml:68` — slf4j-api 2.0.12 (without a binding).
  - `telegrambots-client/pom.xml` — `commons-io`; `telegrambots-meta/pom.xml` — `commons-lang3`, `checker-qual`.
  - OkHttp 4.12 pulls in the Kotlin stdlib.
- Modules not needed for the benchmark scenario (the Spring Boot starter is analysed separately in section I): `telegrambots-webhook`, `telegrambots-client-jetty-adapter`, `telegrambots-springboot-longpolling-starter`, `telegrambots-springboot-webhook-starter`, `telegrambots-extensions`, `telegrambots-abilities`, `telegrambots-bom`, `telegrambots-test-reports`.

## B. API address override (critical)

**Bottom line.** For API methods an override exists and works without TLS: `TelegramUrl(schema, host, port, testServer)`. For file downloads there is no override — the URL is hard-coded to `https://api.telegram.org/file/...`. A path prefix (for example `/api`) cannot be set: only scheme/host/port. At startup the library itself calls `deleteWebhook`, then `getUpdates`; it does not call `getMe`.

**How to set the base URL.**

`registerBot` has an overload taking a `Supplier<TelegramUrl>`:

```java
TelegramUrl url = TelegramUrl.builder()
        .schema("http")
        .host("localhost")
        .port(8080)
        .build(); // testServer=false

TelegramBotsLongPollingApplication app = new TelegramBotsLongPollingApplication();
app.registerBot(token, () -> url, new DefaultGetUpdatesGenerator(), consumer);
```

Evidence:

- `libs/TelegramBots/telegrambots-meta/src/main/java/org/telegram/telegrambots/meta/TelegramUrl.java:13-18`:
  > `private String schema; private String host; private int port; ... DEFAULT_URL = new TelegramUrl("https", "api.telegram.org", 443, false);`
- `libs/TelegramBots/telegrambots-longpolling/src/main/java/org/telegram/telegrambots/longpolling/TelegramBotsLongPollingApplication.java:64-78` — `registerBot(String, Supplier<TelegramUrl>, Function<Integer, GetUpdates>, LongPollingUpdateConsumer)`.
- A test with MockWebServer confirms the scenario: `libs/TelegramBots/telegrambots-longpolling/src/test/java/org/telegram/telegrambots/longpolling/TestTelegramBotsLongPollingApplicationIntegration.java:53-58`:
  > `telegramUrl = TelegramUrl.builder().schema(mockUrl.scheme()).host(mockUrl.host()).port(mockUrl.port()).build();`

**How the method URL is built.**

`BotSession.buildUrl` assembles `scheme://host:port/bot<token>/<method>`:

- `libs/TelegramBots/telegrambots-longpolling/src/main/java/org/telegram/telegrambots/longpolling/BotSession.java:204-217`:
  > `.scheme(telegramUrl.getSchema()).host(telegramUrl.getHost()).port(telegramUrl.getPort()).addPathSegment("bot" + botToken); ... builder.addPathSegment(methodPath);`

The sending client builds the URL the same way: `libs/TelegramBots/telegrambots-client/src/main/java/org/telegram/telegrambots/client/okhttp/OkHttpTelegramClient.java:985-999`.

**File download URL.**

There is no override:

- `libs/TelegramBots/telegrambots-meta/src/main/java/org/telegram/telegrambots/meta/api/objects/File.java:61-65`:
  > `return MessageFormat.format("https://api.telegram.org/file/bot{0}/{1}", botToken, filePath);`

`downloadFileAsync` uses exactly `file.getFileUrl(botToken)` (`OkHttpTelegramClient.java:861-864`). Therefore downloading files from a mock server will not work without a fork/proxy. Scenarios 1–3 do not need files.

**Local Bot API server.** Supported: `TelegramUrl` + `testServer`; there is no separate "local" flag, but scheme/host/port are overridden. Limitation — no path prefix.

**HTTP without TLS.** Yes, `schema("http")`; `HttpUrl.Builder` accepts it.

**What is sent at startup (exact list).**

1. `deleteWebhook` — synchronously, before scheduling polling.
2. `getUpdates` — in a loop.

`getMe`, `setMyCommands`, etc. are not called.

- `libs/TelegramBots/telegrambots-longpolling/src/main/java/org/telegram/telegrambots/longpolling/BotSession.java:102-105`:
  > `private ScheduledFuture<?> createPollerTask() ... { executeDeleteWebhook(); return executor.scheduleAtFixedRate(...); }`
- `BotSession.java:167-187` — `deleteWebhook`; on a non-2xx or `result != true`, `TelegramApiErrorResponseException` is thrown, and `registerBot` fails.
- `BotSession.java:105-121` — after a successful `deleteWebhook`, `getUpdates` and `updatesConsumer.consume(updates)` follow.

**Mock requirement:** `POST /bot<token>/deleteWebhook` must return `{"ok":true,"result":true}`. Otherwise the bot will not register.

## C. HTTP client

**Bottom line.** OkHttp 4.12.0. The client can be passed in from outside. For polling the default factory gives dispatcher 100/100, pool 100, read 100 s, write 70 s, connect 75 s. But `new OkHttpTelegramClient(token)` uses `new OkHttpClient.Builder().build()` — that has standard OkHttp timeouts (10 s) and dispatcher 64/5. The client is created once per session/client, not per request.

**Evidence.**

- Version: `libs/TelegramBots/pom.xml:73` — `okhttp.version = 4.12.0`.
- Custom client for polling:
  - `TelegramBotsLongPollingApplication.java:42-43` — constructor taking `Supplier<OkHttpClient>`.
- Custom client for sending:
  - `OkHttpTelegramClient.java:98-105` — constructor `(JsonMapper, OkHttpClient, String, TelegramUrl)`.
- Default polling factory:
  - `libs/TelegramBots/telegrambots-longpolling/src/main/java/org/telegram/telegrambots/longpolling/util/TelegramOkHttpClientFactory.java:29-44`:
    > `dispatcher.setMaxRequests(100); dispatcher.setMaxRequestsPerHost(100); ... new ConnectionPool(100, 75, TimeUnit.SECONDS) ... readTimeout(100) ... writeTimeout(70) ... connectTimeout(75)`
  - `ConnectionPool(100, 75, TimeUnit.SECONDS)` — up to 100 idle connections, keep-alive 75 s. The default OkHttp client has pool 5, keep-alive 5 minutes.
- Default constructor of the sending client:
  - `OkHttpTelegramClient.java:113-118`:
    > `this(new OkHttpClient.Builder().build(), botToken, telegramUrl);`
  - These are standard OkHttp values: dispatcher 64/5, pool 5, timeouts 10 s. If you need different ones, pass the client explicitly.
- One client per bot: `TelegramBotsLongPollingApplication.registerBot` creates `okHttpClientCreator.get()` once per `BotSession` (`TelegramBotsLongPollingApplication.java:75-79`).
- There is no separate client/timeout for long polling: polling and sending may use different instances, but within polling it is the same client. Read timeout 100 s > getUpdates timeout 50 s, so there is headroom.

**HTTP/2.** OkHttp prefers HTTP/2 by default; for `http://` without TLS it will effectively be HTTP/1.1 (h2c not used). The protocol is not overridden in the code.

## D. JSON

**Bottom line.** Jackson 3.0.3 (`tools.jackson`), `JsonMapper` by default, deserialization via databind/reflection. Requests use a JSON body (`application/json`), not form-urlencoded. `SendMessage` is serialized with `@JsonInclude(NON_NULL)`, only the fields that are set. There are no extra intermediate models; the synchronous call delegates to the asynchronous one and calls `.get()`.

**Evidence.**

- Jackson 3: `libs/TelegramBots/pom.xml:67` — `jackson.version = 3.0.3`; dependencies `tools.jackson.core:jackson-databind`.
- `JsonMapper`:
  - `OkHttpTelegramClient.java:193-200` — `jsonMapper.writeValueAsString(method)`, `content-type: application/json`.
  - `PartialBotApiMethod.java:31-32` — `protected static final JsonMapper JSON_MAPPER = new JsonMapper();`
- `SendMessage`:
  - `libs/TelegramBots/telegrambots-meta/src/main/java/org/telegram/telegrambots/meta/api/methods/send/SendMessage.java:38-47` — `@JsonInclude(JsonInclude.Include.NON_NULL)`, `PATH = "sendmessage"`.
- Response deserialization:
  - `PartialBotApiMethod.java:60-70` — `JSON_MAPPER.readValue(answer, responseType)` into `ApiResponse<T>`.
- Synchronous call:
  - `libs/TelegramBots/telegrambots-client/src/main/java/org/telegram/telegrambots/client/AbstractTelegramClient.java:52-57`:
    > `return executeAsync(method).get();`
- Customization nuance: the `JsonMapper` passed to `BotSession`/`OkHttpTelegramClient` is used to serialize the request, while response deserialization goes through the **static** `PartialBotApiMethod.JSON_MAPPER` (`PartialBotApiMethod.java:31-32`, `:60-70`). That is, custom mapper settings do not affect response parsing.

**Important for the mock:** method paths in the code are sometimes lowercase: `getUpdates` → `"getupdates"` (`.../methods/updates/GetUpdates.java:33`), `SendMessage` → `"sendmessage"` (`.../SendMessage.java:47`). `deleteWebhook` is `"deleteWebhook"` (`.../DeleteWebhook.java:27`). The mock must either accept lower-case or normalize case. Whether this is compatible with the real Telegram API is not proven in the code; for the mock this must be supported explicitly.

## E. Long polling and the threading model (most important)

**Bottom line.** Polling runs on a separate single-threaded `ScheduledExecutorService` (non-daemon by default), via synchronous `OkHttp.execute()`. Default `getUpdates`: `limit=100`, `timeout=50`, `allowed_updates=[]`, `offset=last+1`. The offset advances before processing: `lastReceivedUpdate` is set to the maximum of the batch, then the batch is handed to the consumer. `DefaultLongPollingUpdateConsumer` puts each update into its own single-thread executor (non-daemon, unbounded `LinkedBlockingQueue`); the handler runs sequentially on that thread. A custom `Executor` can only be plugged in by implementing `LongPollingUpdateConsumer` entirely. Update order is globally preserved (one thread); there is no partitioning by chat.

**Chain.**

1. `BotSession.start()` → `createPollerTask()`.
2. `executeDeleteWebhook()` — synchronously.
3. `executor.scheduleAtFixedRate(task, 1, 1, MICROSECONDS)`.
4. In the task: `getUpdatesFromTelegram()` → `okHttpClient.newCall(request).execute()` (blocking call).
5. `updates.removeIf(id <= lastReceivedUpdate)`.
6. `lastReceivedUpdate.set(max(update_id))`.
7. `updatesConsumer.consume(updates)`.
8. `DefaultLongPollingUpdateConsumer.consume` → `updatesProcessorExecutor.execute(() -> consume(update))`.

**Evidence.**

- Polling thread:
  - `BotSession.java:102-105` — `scheduleAtFixedRate(..., 1, 1, TimeUnit.MICROSECONDS)`.
  - `TelegramBotsLongPollingApplication.java:42-43` — default executor `Executors::newSingleThreadScheduledExecutor` (non-daemon); the default thread name is `pool-N-thread-1` (standard `ThreadPoolExecutor` factory).
  - `BotSession.java:144` — `okHttpClient.newCall(request).execute()`.
- getUpdates parameters:
  - `libs/TelegramBots/telegrambots-longpolling/src/main/java/org/telegram/telegrambots/longpolling/util/DefaultGetUpdatesGenerator.java:14-26`:
    > `GET_UPDATES_LIMIT = 100; GET_UPDATES_TIMEOUT = 50; ... .limit(...).timeout(...).offset(lastReceivedUpdate + 1).allowedUpdates(allowedUpdates)`
  - The parameters can be changed by passing your own `Function<Integer, GetUpdates>` to `registerBot` instead of `new DefaultGetUpdatesGenerator()` (`TelegramBotsLongPollingApplication.java:68-72`).
- Offset:
  - `BotSession.java:114-121`:
    > `lastReceivedUpdate.set(updates.parallelStream().mapToInt(Update::getUpdateId).max()...); ... updatesConsumer.consume(updates);`
- Handler:
  - `libs/TelegramBots/telegrambots-longpolling/src/main/java/org/telegram/telegrambots/longpolling/util/DefaultLongPollingUpdateConsumer.java:20-26`:
    > `private final ExecutorService updatesProcessorExecutor = Executors.newSingleThreadExecutor(); ... updatesProcessorExecutor.execute(() -> consume(update));`
- Javadoc/code discrepancy:
  - `DefaultLongPollingUpdateConsumer.java:16` — javadoc: "The executor is a daemon thread".
  - `DefaultLongPollingUpdateConsumer.java:20` — actually `Executors.newSingleThreadExecutor()` with the default thread factory → **non-daemon**. The javadoc is wrong.

**Can a custom Executor / virtual threads be plugged in?** There is no ready-made setter. You need to implement `LongPollingUpdateConsumer`:

```java
LongPollingUpdateConsumer consumer = new LongPollingUpdateConsumer() {
    private final ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();

    @Override
    public void consume(List<Update> updates) {
        for (Update u : updates) pool.submit(() -> handle(u));
    }

    @Override
    public void close() { pool.shutdown(); }
};
```

Interface: `libs/TelegramBots/telegrambots-longpolling/src/main/java/org/telegram/telegrambots/longpolling/interfaces/LongPollingUpdateConsumer.java:7-12`.

**Queue and overflow.** `DefaultLongPollingUpdateConsumer` uses `newSingleThreadExecutor()` with an unbounded `LinkedBlockingQueue`. With 50k updates all tasks end up in memory; `execute` does not block. After `close()`, `RejectedExecutionException` is ignored and updates are lost (`DefaultLongPollingUpdateConsumer.java:24-28`).

**Exception in the handler.** For the default consumer: the exception occurs on the executor's worker thread; the pool replaces the dead thread and polling continues. The update has already been confirmed (offset advanced), so it is lost. For a custom consumer: if `consume` throws directly on the poller thread, `ScheduledExecutorService` cancels the periodic task and polling stops — `createPollerTask` only catches `TelegramApiErrorResponseException`/`TelegramApiException` (`BotSession.java:122-135`).

**Order.** One worker thread → global order. There is no per-chat logic.

**synchronized / pinning.** No `synchronized`, `wait/notify` were found in the hot path (grep over `telegrambots-longpolling`, `telegrambots-client`, `telegrambots-meta`). There is `updates.parallelStream()` on every batch — it uses the shared `ForkJoinPool.commonPool` and adds overhead, but does not block.

## F. Routing and update processing

**Bottom line.** There is no routing in the core modules: the user receives a `List<Update>` (or one at a time in `DefaultLongPollingUpdateConsumer`) and writes their own `if/else`/`switch`. There are no annotations, command registry, or middleware in long polling. `telegrambots-extensions`/`abilities` are separate add-ons and are not needed for the naive benchmark.

**Evidence.**

- `LongPollingUpdateConsumer.consume(List<Update>)` — the only entry point (`.../interfaces/LongPollingUpdateConsumer.java:7-9`).
- `DefaultLongPollingUpdateConsumer.consume(Update)` — abstract method for the user (`.../DefaultLongPollingUpdateConsumer.java:31`).
- `telegrambots-longpolling` has no annotations/scanners; grep for `@MessageHandler`, `CommandRegistry` in the module is empty.

**Echo bot from the README.** There is no echo bot in the root `README.md` — only links to documentation and general information. A working minimal version based on the code:

```java
TelegramUrl url = TelegramUrl.builder().schema("http").host("localhost").port(8080).build();
OkHttpClient http = new OkHttpClient();
TelegramBotsLongPollingApplication app = new TelegramBotsLongPollingApplication(
        JsonMapper::new, () -> http);
TelegramClient client = new OkHttpTelegramClient(http, TOKEN, url);

app.registerBot(TOKEN, () -> url, new DefaultGetUpdatesGenerator(),
        new DefaultLongPollingUpdateConsumer() {
            @Override
            public void consume(Update update) {
                if (update.hasMessage() && update.getMessage().hasText()) {
                    client.execute(new SendMessage(
                            update.getMessage().getChatId().toString(),
                            update.getMessage().getText()));
                }
            }
        });
```

`Message.hasText()/getText()/getChatId()` — `.../meta/api/objects/message/Message.java:1265-1275`. `SendMessage(String chatId, String text)` — `.../send/SendMessage.java` (tolerant constructor).

## G. Sending messages (sendMessage) and async

**Bottom line.** Synchronous call: `Message execute(SendMessage) throws TelegramApiException`. Inside it is `executeAsync(...).get()`, so the synchronous method also uses the OkHttp Dispatcher but blocks the calling thread. Async: `CompletableFuture<T> executeAsync(Method)`. Async runs on the OkHttp Dispatcher. Limits depend on the client passed in: default `new OkHttpClient.Builder().build()` — 64/5; polling factory — 100/100. There is no built-in rate limiter/retry; 429 is not handled automatically.

**Evidence.**

- Synchronous:
  - `AbstractTelegramClient.java:52-57` — `executeAsync(method).get()`.
  - `TelegramClient.java` (meta) — `<T> T execute(BotApiMethod<T>) throws TelegramApiException`.
- Async:
  - `OkHttpTelegramClient.java:130-147` — `CompletableFuture<T> executeAsync(Method)`.
  - `OkHttpTelegramClient.java:875-880` — `client.newCall(request).enqueue(callback)`.
- Limits:
  - `TelegramOkHttpClientFactory.java:30-31` — 100/100 for the polling client.
  - `OkHttpTelegramClient.java:113-118` — default client without overriding the dispatcher → OkHttp defaults 64/5.
- 20k async: OkHttp `Dispatcher.readyAsyncCalls` is an unbounded queue; at most `maxRequests`/`maxRequestsPerHost` are in flight. 20k tasks will wait in memory.
- Errors:
  - `OkHttpFutureCallback.java:20-38` — `IOException` → `completeExceptionally`; response body → `method.deserializeResponse`; API error (`ok=false`) → `TelegramApiRequestException` from `deserializeResponse`.
  - There are no retries/429 handling in the client.
  - In polling there is backoff only for `getUpdates` errors: `BotSession.java:122-135`, `ExponentialBackOff` (500 ms … 60 s).

## H. Other factors affecting comparison fairness

**Logging.**
- slf4j-api 2.0.12 without a binding (`pom.xml:68`); if no binding is added, logging is a no-op.
- `BotSession` writes `log.debug("Getting updates")` and `log.debug("Received {} updates")` on every iteration (`BotSession.java:107-113`). Request/response bodies are not logged.
- OkHttp logging is not enabled.

**Global state/locks.**
- There are no global locks in the hot path.
- `LongPollingSingleThreadUpdateConsumer` (deprecated) uses a **static** shared executor for all bots (`.../LongPollingSingleThreadUpdateConsumer.java:18-30`); 10.4 has `DefaultLongPollingUpdateConsumer` with a per-instance executor.
- `TelegramUrl.DEFAULT_URL` is a static immutable object, not a problem.

**Specification/lag.**
- Version 10.4.0; the code has a comment about compatibility with 10.3 (`.../objects/Update.java:254`), there is no separate Bot API version constant in the README — "not found".
- The paths `getupdates`/`sendmessage` are lowercase — a potential discrepancy with the canonical names; the mock needs to normalize. This is an assumption, not verified against the real API.
- `File.getFileUrl` is hard-coded to `api.telegram.org` — file downloads are not testable against the mock without a fork.
- Open issues were not investigated: the tracker was not cloned, there is no local data.

**Benchmark risks.**
1. `deleteWebhook` is mandatory at startup; the mock must return `result=true`.
2. The core library's default consumer (`DefaultLongPollingUpdateConsumer`) is one queue/one thread; with 50k updates the queue grows in memory instead of slowing polling. This greatly distorts the "incoming burst" compared to backpressure libraries. The Spring Boot starter does not change this and has no default consumer of its own (see section I).
3. `updates.parallelStream()` on every batch — extra load on the common pool.
4. Async limits depend on which `OkHttpClient` you passed: 64/5 or 100/100. For fairness, pin the client.
5. Non-daemon threads (polling executor and consumer executor) will prevent the JVM from exiting without `close()`.

## I. Spring Boot long-polling starter: default consumer and queues

**Bottom line.** `telegrambots-springboot-longpolling-starter` does **not** define or choose a default `LongPollingUpdateConsumer`. It only registers every `SpringLongPollingBot` bean and forwards `bot.getUpdatesConsumer()` to `TelegramBotsLongPollingApplication.registerBot(...)`. The queue/pool behaviour therefore depends entirely on the user's implementation. The starter's own tests use the deprecated `LongPollingSingleThreadUpdateConsumer`, which has a **static shared** single-thread executor; the recommended `DefaultLongPollingUpdateConsumer` has a **per-instance** `Executors.newSingleThreadExecutor()`. Both queues are unbounded — only their scope differs.

**Chain.**

1. Auto-configuration creates a plain application object and an initializer:
   - `TelegramBotStarterConfiguration.java:17-21` — `new TelegramBotsLongPollingApplication()` (no custom executor/client).
   - `TelegramBotStarterConfiguration.java:23-31` — `TelegramBotInitializer` receives all `SpringLongPollingBot` beans and the optional `TelegramUrl`.
2. Registration passes the user-supplied consumer unchanged:
   - `TelegramBotInitializer.java:39-44`, especially `:42` — `registerBot(botToken, () -> telegramUrl, new DefaultGetUpdatesGenerator(), longPollingBot.getUpdatesConsumer())`.
3. `registerBot` creates one `BotSession` per bot and calls `executorSupplier.get()`:
   - `TelegramBotsLongPollingApplication.java:68-84`, especially `:78`.
   - The default supplier is `Executors::newSingleThreadScheduledExecutor` (`TelegramBotsLongPollingApplication.java:43`), i.e. **one polling thread per bot**, not a shared polling pool.
4. The consumer returned in step 2 receives each batch (`BotSession.java:114-121`).

**Consumer implementations.**

- `SpringLongPollingBot` is only the Spring contract (`getBotToken`, `getUpdatesConsumer`), not a consumer itself — `SpringLongPollingBot.java:5-8`.
- `DefaultLongPollingUpdateConsumer` (recommended): `private final ExecutorService updatesProcessorExecutor = Executors.newSingleThreadExecutor();` — **per-instance**, unbounded `LinkedBlockingQueue`, default thread factory (non-daemon). `close()` calls `shutdown()`; rejected updates are silently discarded.
  - `DefaultLongPollingUpdateConsumer.java:19-20`, `:22-30`, `:35-38`.
  - The javadoc at `:16` claims a daemon thread, but the code does not set `setDaemon(true)`; the javadoc is wrong.
- `LongPollingSingleThreadUpdateConsumer` (deprecated): the executor is a **static field** of the interface, so all bot instances share one thread; it is explicitly made daemon, and the queue is again unbounded.
  - `LongPollingSingleThreadUpdateConsumer.java:16-29`, especially `:18-23` (`Executors.newSingleThreadExecutor(...)`, `t.setDaemon(true)`), `:32-34`.
- The starter tests use the deprecated shared-pool consumer: `TestTelegramBotStarterConfiguration.java:68` and `TestTelegramBotStarterWithCustomTelegramUrlConfiguration.java:80`. Another test returns a bare lambda, i.e. no executor at all: `TestTelegramBotStarterRegistrationHooks.java:97-99`.

**Consequence for the benchmark.** A Spring Boot application copied from the starter tests/legacy examples gets a single **static** consumer thread shared by all bots plus an unbounded queue. An application using `DefaultLongPollingUpdateConsumer` gets one unbounded queue **per bot**. The starter itself provides neither backpressure nor a bounded queue; only a fully custom `LongPollingUpdateConsumer` (or overriding the `TelegramBotsLongPollingApplication` bean with a custom `executorSupplier`) changes that.

## Open questions / what to verify experimentally

- Exact names of the polling and consumer threads (jstack): expected `pool-N-thread-1` and `pool-N-thread-1`; verify.
- Behavior when an exception is thrown in a custom `LongPollingUpdateConsumer.consume`: does `ScheduledExecutorService` really cancel the task (verify against the mock).
- Whether the mock accepts lower-case `getupdates`/`sendmessage`; whether case-insensitive routing is needed.
- Impact of `updates.parallelStream()` on 50k updates (measure allocations/CPU).
- Whether a path prefix can be added to `TelegramUrl` without a fork (currently only scheme/host/port).
- `deleteWebhook` behavior with an empty body/`result=false` — registration fails; verify the mock's response format.
