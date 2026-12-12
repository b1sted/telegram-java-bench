# Telebof (natanimn/Telebof)

> Русская версия: [Telebof_RU.md](Telebof_RU.md)

> Repository: `libs/telebof`  
> Version studied: tag `v2.3.0`, HEAD at the tag.  
> For the benchmark the `telebof` module is needed; `telebof-spring` and `examples` are optional.

## A. General information

**Short summary.** Version 2.3.0, MIT, Java 21 (module), Maven. One artifact `io.github.natanimn:telebof`. Dependencies: Gson 2.10.1, OkHttp **5.0.0-alpha.12**, auto-service (pulls in Guava), Lombok. There is a hidden dependency on Guava in the code (`com.google.common.reflect.TypeToken`), not explicitly declared in the pom.

**Evidence.**

- Version:
  - `libs/telebof/telebof/pom.xml:8` — `<version>2.3.0</version>`.
  - `git describe --tags` → `v2.3.0`; `git log -1 --format=%cd` → `Tue Nov 10 13:32:22 2026 +0300`.
- License: `telebof/pom.xml:14-15` — MIT.
- JDK:
  - `telebof/pom.xml:75` — `<maven.compiler.release>21</maven.compiler.release>`.
  - The root `pom.xml` sets source/target 20, but the module overrides it to 21; trust the module.
- Build: Maven (multi-module: `telebof`, `telebof-spring`, `examples`).
- Maven coordinates: `io.github.natanimn:telebof:2.3.0`.
- Dependencies:
  - `telebof/pom.xml:34-41` — Gson 2.10.1, OkHttp 5.0.0-alpha.12.
  - `telebof/pom.xml:51-53` — `auto-service:1.1.1` (compile scope).
  - `telebof/pom.xml:61-63` — Lombok 1.18.42 (compile scope).
  - `telebof/src/main/java/io/github/natanimn/telebof/Util.java:4` — `import com.google.common.reflect.TypeToken;`.
  - Guava is not declared in `telebof/pom.xml`; `auto-service` 1.1.1 transitively pulls in Guava (verified from its pom in the Gradle cache). This is fragile: if `auto-service` is excluded from the classpath, compilation/operation of `Util` will break.
- Extra modules: `telebof-spring`, `examples`.

## B. Overriding the API address (critical)

**Short summary.** Overriding is available: `BotClient.Builder.localBotApiUrl(String)`. But it is **not just a base URL** — it is a **format-string** passed to `String.format(URL, token, method)`. So the correct form is: `"http://localhost:8080/bot%s/%s"`. The documentation shows `"https://your-local-bot-api.com"` — in that case all methods will go to the same URL without the method name. This is a critical trap. There is no override for files — the URL is hardcoded to `api.telegram.org`. At startup `getMe` is called, then `getUpdates` (first with `offset=-1`, then the regular one); `deleteWebhook` is not called.

**Correct example.**

```java
BotClient bot = new BotClient.Builder(TOKEN)
        .localBotApiUrl("http://localhost:8080/bot%s/%s")
        .build();
```

**Wrong (as in the docs) — all methods to one URL:**

```java
.localBotApiUrl("http://localhost:8080/bot") // sendMessage/getUpdates/getMe → the same URL
```

**Evidence.**

- `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/requests/Api.java:50-68`:
  > `if (localBotAPiUrl != null && !localBotAPiUrl.isEmpty()) this.URL = localBotAPiUrl; else this.URL = "https://api.telegram.org/bot%s" + (useTestServer ? "/test/%s" : "/%s");`
- `Api.java:152-154`:
  > `return String.format(URL, botToken, baseRequest.getMethodName());`
- `Api.java:62`:
  > `this.FILE_URL = "https://api.telegram.org/file/bot%s/%s";`
- `Api.java:241-243` — `downloadFile` uses `String.format(FILE_URL, ...)`; it cannot be overridden.
- Documentation:
  - `libs/telebof/docs/advance.md:150` — `.localBotApiUrl("https://your-local-bot-api.com")`.
  - `libs/telebof/docs/advance.md:223` — the `localBotApiUrl(url)` section without mentioning the format-string.

**Format check.** Performed locally:

```java
String.format("http://localhost:8080/bot", "TOKEN", "sendMessage")
// → "http://localhost:8080/bot"
String.format("http://localhost:8080/bot%s/%s", "TOKEN", "sendMessage")
// → "http://localhost:8080/botTOKEN/sendMessage"
```

`String.format` ignores extra arguments, so the variant from the docs does not work for a real API. For the mock this can be worked around: either use the format `.../bot%s/%s`, or accept all methods on one URL (but then the mock cannot distinguish the method).

**Local Bot API server.** Nominally yes (localBotApiUrl), but with the caveat above; files — no.

**HTTP without TLS.** Yes, OkHttp accepts `http://`.

**What is sent at startup.**

1. `getMe` — synchronously, in `startPolling()`.
2. `getUpdates` with `offset=-1` — if `skipOldUpdates=true` (default).
3. `getUpdates` with the current offset — then in a loop.

`deleteWebhook` and `setMyCommands` are not called.

- `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/BotClient.java:1125-1132`:
  > `public void startPolling(){ this.bot = this.context.getMe().exec(); ... pollingExecutor.submit(...); }`
- `BotClient.java:1073-1087`:
  > `if (skipOldUpdates) { getUpdates.offset(-1).exec(); skipOldUpdates = false; } List<Update> updates = getUpdates.offset(this.offset).exec(); ...`
- Default `skipOldUpdates=true`: `BotClient.java:240`.

**Requirement for the mock:** `POST /bot<token>/getMe` and `POST /bot<token>/getUpdates`. `deleteWebhook` is not needed.

## C. HTTP client

**Short summary.** OkHttp 5.0.0-alpha.12. The client is created once in `Api`, timeouts 120 s for connect/read/write, `retryOnConnectionFailure(true)`. You cannot supply your own client: `Api` creates it inside its constructor, and `BotClient` creates `Api` inside itself. Dispatcher/pool are not overridden → OkHttp defaults 64/5, pool 5. There is no separate client/timeouts for long polling.

**Evidence.**

- `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/requests/Api.java:41` — `protected int TIMEOUT = 120;`.
- `Api.java:53-59`:
  > `new OkHttpClient.Builder().readTimeout(TIMEOUT, TimeUnit.SECONDS).connectTimeout(TIMEOUT, ...).writeTimeout(TIMEOUT, ...).proxy(proxy).retryOnConnectionFailure(true).build();`
- `Api.java:43` — `private final OkHttpClient client;`; created once in the constructor.
- `BotClient.java:190` — `Api api = new Api(botToken, useTestServer, proxy, localBotApiUrl);`.
- There is no custom client/setter: grep for `OkHttpClient` in `BotClient`/`Api` yields no public setter.

**HTTP/2.** OkHttp default; for `http://` it is effectively HTTP/1.1. Connection pool not overridden → 5 idle connections, keep-alive 5 minutes (OkHttp defaults).

**Long polling timeout.** `getUpdates` uses `timeout(20)` by default (`BotClient.java:207-212`), while the HTTP read timeout is 120 s — there is headroom. A separate client is not needed.

## D. JSON

**Short summary.** Gson 2.10.1 with no custom configuration. Deserialization is Gson reflection. Requests are a JSON body (`application/json`) for regular methods; multipart for files. Parameters are collected into a `TreeMap`, then `gson.toJson(map)`. The response is parsed into `ApiResponse<T>`; `Util.parseApiResponse` builds a `TypeToken` for every response. There are no extra intermediate models, but there are allocations for `TreeMap`, `Gson.toJson` and `TypeToken`.

**Evidence.**

- `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/requests/Api.java:71-89`:
  > `if (baseRequest.hasMultipart()) return buildMultipartBody(...); return buildJsonBody(...);`
- `Api.java:112-116`:
  > `return RequestBody.create(gson.toJson(request.getParameters()), MediaType.get("application/json; charset=utf-8"));`
- `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/requests/AbstractBaseRequest.java:19`:
  > `protected Map<String, Object> parameters = new TreeMap<>();`
- `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/Util.java:17` — `static Gson gson = new Gson();`.
- `Util.java:64-66`:
  > `Type responseType = com.google.gson.reflect.TypeToken.getParameterized(ApiResponse.class, type).getType(); return gson.fromJson(json, responseType);`
- `SendMessage`:
  - `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/requests/send/SendMessage.java:19-21` — `super(chatId, api, "sendMessage"); add("text", text);`.
  - `SendBuilder` adds only explicitly called parameters (`.../SendBuilder.java:26-90`).

**Consequence for the mock:** the `sendMessage` body is JSON, fields `chat_id`, `text`; for files it is multipart.

## E. Long polling and the threading model (most important)

**Short summary.** Polling is a separate single-threaded executor (`Executors.newSingleThreadExecutor()`, non-daemon). `startPolling()` first synchronously calls `getMe` in the calling thread, then starts the loop. `getUpdates` by default: `limit=100`, `timeout=20`, `offset=null`, `allowed_updates=null`; with `skipOldUpdates=true` the first request goes with `offset=-1`. The offset is advanced to `last_id+1` **before** processing, then the batch is handed to the `executor`. Handlers run in `Executors.newFixedThreadPool(numThreads)` (default 2) or in `newVirtualThreadPerTaskExecutor()` when `useVirtualThread(true)`. You cannot supply your own `Executor`. Ordering is not guaranteed (2 threads). The fixed pool's queue is an unbounded `LinkedBlockingQueue`. On a fatal polling error `System.exit(1)` is called.

**Chain.**

1. `startPolling()`:
   - `this.bot = context.getMe().exec()` — synchronously, in the calling thread;
   - `pollingExecutor.submit(() -> { isConnected = true; runOnNewThread(); })`.
2. `runOnNewThread()`: `while (!stopPolling) retrieveUpdates()`.
3. `retrieveUpdates()`:
   - if `skipOldUpdates` → `getUpdates.offset(-1).exec()`;
   - `getUpdates.offset(this.offset).exec()`;
   - `setOffset(last.updateId + 1)`;
   - `processUpdates(updates)`.
4. `processUpdates`:
   - for each update: `getInfoFromUpdate(update)` (iterating `updateMap`), `new Filter(...)`, `executeUpdate(...)`.
5. `executeUpdate`:
   - linear scan of `dispatcher.get(updateName)`;
   - the first handler whose `FilterExecutor.execute(filter)` returned true;
   - `executor.execute(function)` and `return` (only the first matching handler).

**Evidence.**

- Polling executor:
  - `BotClient.java:188`:
    > `this.executor = useVirtualThread ? Executors.newVirtualThreadPerTaskExecutor() : Executors.newFixedThreadPool(numThreads);`
  - `BotClient.java:197` — `this.pollingExecutor = Executors.newSingleThreadExecutor();`; the default name is `pool-N-thread-1`, non-daemon.
- Defaults:
  - `BotClient.java:203-218` — `new BotClient(token)` → `skipOldUpdates=true`, `limit=100`, `offset=null`, `timeout=20`, `allowedUpdates=null`, `numThreads=2`, `useVirtualThread=false`.
- `getMe`:
  - `BotClient.java:1125-1132`.
- `getUpdates`:
  - `BotClient.java:1073-1087`.
- Offset:
  - `BotClient.java:1085-1086` — `setOffset(last+1); processUpdates(updates);`.
  - `BotClient.java:1136-1138` — `private synchronized void setOffset(int offset)`.
- Handler:
  - `BotClient.java:1001-1028` — `executeUpdate`; `executor.execute(function); return;`.
  - `BotClient.java:1023` — `executor.execute(function);`.
- Queue:
  - `newFixedThreadPool` → `LinkedBlockingQueue` without capacity (JDK default). With 50k tasks the queue grows in memory.
- `System.exit`:
  - `BotClient.java:1090-1094`:
    > `private void shutDown(){ executor.shutdownNow(); pollingExecutor.shutdownNow(); System.exit(1); }`
  - Called on `TelegramError`/`InterruptedException` (`BotClient.java:1099-1103`).

**Can you supply your own Executor / virtual threads?** Only two options via the builder: `numThreads(int)` or `useVirtualThread(true)`. There is no public `Executor` setter. Example:

```java
BotClient bot = new BotClient.Builder(TOKEN)
        .localBotApiUrl("http://localhost:8080/bot%s/%s")
        .useVirtualThread(true)
        .build();
```

**Queue and overflow.** Fixed pool — unbounded queue; `execute` does not block, with 50k updates the queue grows until OOM. Virtual-thread executor — one virtual thread per task, also without any limit.

**Exception in a handler.**
- In `executeUpdate` `handler.invoke` is wrapped in try/catch, but the exception is repackaged into a `RuntimeException` and rethrown further inside the executor's task (`BotClient.java:1014-1020`).
- This happens in the pool's worker thread, not in the polling thread. The pool replaces the dead thread, polling continues. The update is already acknowledged (the offset was advanced), so it is lost.
- For `FloodError` in polling: `runOnNewThread` catches `FloodError`, takes `retry_after` and sleeps (`BotClient.java:1105-1109`). For sendMessage there is no such retry.

**Ordering.** Default 2 threads → ordering between updates is not guaranteed, including within a single chat. There is no partitioning.

**synchronized / pinning.** On the hot path:
- `setOffset` — `synchronized` on every batch, but only in the polling thread, a short critical section (`BotClient.java:1136`).
- `stop()` — `synchronized` (`BotClient.java:1034`), not on the hot path.
- there is no `wait/notify`.
- `Thread.sleep` exists in retry/backoff, not in a handler.

## F. Routing and update processing

**Short summary.** Two approaches: lambdas with filters (`onMessage(FilterExecutor, UpdateHandler)`) and annotations (`@MessageHandler`, `@CallbackHandler`, ...). Annotations are scanned once in `addHandler` via reflection, methods are wrapped in `MethodHandle` and cached; there is no reflection on each update. Internally — `ConcurrentHashMap<Updates, List<ConcurrentHashMap<FilterExecutor, UpdateHandler>>>`; linear scan, the first matching handler, no middleware. There are built-in filters (`Filter`/`FilterExecutor`).

**Evidence.**

- Registering lambdas:
  - `BotClient.java:372-380` — `onMessage(FilterExecutor, UpdateHandler<Message>)`.
  - `BotClient.java:375-379`:
    > `ConcurrentHashMap<FilterExecutor, UpdateHandler<Message>> map = new ConcurrentHashMap<>(); map.put(executor, handler); this.dispatcher.add(Updates.MESSAGE, map);`
- Annotations:
  - `BotClient.java:914-936` — `addHandlers` sorts by priority, `addHandler` scans `getDeclaredMethods`, `MethodHandles.privateLookupIn`, `lookup.unreflect`.
  - `BotClient.java:936` — `annotatedMethods.sort(Comparator.comparingInt(AnnotatedHandler::getOrder));`.
  - `BotClient.java:938-1000` — dispatch by annotation type.
- Dispatcher:
  - `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/Dispatcher.java:17` — `ConcurrentMap<Updates, List<ConcurrentHashMap<FilterExecutor, UpdateHandler<T>>>>`.
  - `Dispatcher.java:23-31` — `add`.
- Handler selection:
  - `BotClient.java:1001-1028` — linear scan, `if (filterExecutor.execute(filter)) { executor.execute(function); return; }`.
- `updateMap`:
  - `BotClient.java:128-156` — 27 entries; `getInfoFromUpdate` iterates the `ConcurrentHashMap` on every update (`BotClient.java:1044-1051`). This is noticeable per-update overhead.
  - Also there are two keys with `Update::getChatMember`: `Updates.MY_CHAT_MEMBER` and `Updates.CHAT_MEMBER` (`BotClient.java:133`, `:137`). The choice between them depends on the `ConcurrentHashMap` iteration order, so `chat_member` updates may be routed incorrectly. For the "message only" scenario it does not matter, but it is a routing bug.

**Echo bot from the README** (`libs/telebof/README.md:47-72`) — verbatim:

```java
final BotClient bot = new BotClient(TOKEN);

// Handle /start command
bot.onMessage(filter -> filter.commands("start"), (context, message) -> {
    context.sendMessage(message.getChat().getId(), "Welcome to my echo bot! 👋").exec();
});

// Echo any text message
bot.onMessage(filter -> filter.text(), (context, message) -> {
    context.sendMessage(message.getChat().getId(), "You said: " + message.getText()).exec();
});

bot.startPolling(); // Start the bot
```

Discrepancy: in the README example with annotations `io.github.natanimn.telebof.types.Message` is imported (`README.md:78`, `:110`), but no such class exists; the real `Message` is `io.github.natanimn.telebof.types.updates.Message`. The lambda example compiles, the annotation one does not without fixing the import.

## G. Sending messages (sendMessage) and async

**Short summary.** Synchronous call: `.exec()` returns `R` (for sendMessage — `Message`), throws `TelegramApiException` (including `FloodError`/`BadRequest`/`Forbidden`); `IOException` is wrapped in `RuntimeException`. Async: `.await()` (fire-and-forget) or `.await(AsyncCallback<R>)`; internally OkHttp `enqueue`, callback on the OkHttp Dispatcher (64/5). There is no CompletableFuture/Reactive. Retries: only sync `SocketTimeoutException` — up to 5 attempts with a 1 s pause; 429 is not retried automatically. 20k async → 20k `Call`s in the unbounded OkHttp queue, 64/5 in flight.

**Evidence.**

- Sync:
  - `AbstractBaseRequest.java:87-89`:
    > `public final R exec(){ return api.makeRequest(this); }`
  - `Api.java:222-235` — `makeRequest`: `postRequest`, if `!response.isOk()` → `throw TelegramApiException.throwIt(response)`.
- Async:
  - `AbstractBaseRequest.java:94-103` — `await()` / `await(AsyncCallback<R>)`.
  - `Api.java:194-220` — `client.newCall(request).enqueue(new Callback() { ... })`.
  - `AsyncCallback` — `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/async/AsyncCallback.java`.
- Retries:
  - `Api.java:170-186`:
    > `int retry = MAX_RETRY; while (retry > 0) { retry--; try (Response response = client.newCall(request).execute()) { ... break; } catch (SocketTimeoutException e) { if (retry == 0) throw new TimeoutException(...); sleep(1000); } ... }`
  - `Api.java:48` — `MAX_RETRY = 5`.
  - 429 is not checked; the body is parsed, `throwIt` → `FloodError`.
- 429:
  - `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/exceptions/TelegramApiException.java:57-70` — `"Too Many Requests" -> new FloodError(...)`.
  - `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/exceptions/FloodError.java:8-12` — `super(420, description, parameters, "FLOOD_ERROR")`; code 420, not 429. `retry_after` is available via `parameters`, but there is no automatic retry.
- 20k async: `enqueue` → OkHttp `readyAsyncCalls` (unbounded); at most 64/5 in flight (dispatcher not overridden).

## H. Other things that affect the fairness of the comparison

**Logging.**
- `java.util.logging`, logger `io.github.natanimn`, default handler `WARNING` (`libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/log/BotLog.java:20-24`).
- But `BotLog.info` checks `logger.isLoggable(INFO)`; the logger's default level is `INFO`, so **the `MessageFormat.format` string and `logger.log` are executed on every response**, even though the `WARNING` handler later discards the record. In `Api.postRequest` this is `BotLog.info("Response body: {0}", jsonString)` (`Api.java:177`). That is, on the hot path every response body is formatted.
- If you set `-Dtelebof.logLevel=INFO`, response bodies will actually be printed.
- `BotLog.debug` — level `CONFIG`, disabled by default (`BotLog.java:63-66`).

**Global state/locks.**
- `Util.gson` is a static Gson (`Util.java:17`).
- `BotLog` is a static logger.
- On the hot path `synchronized` is only `setOffset` (short section) and `stop()`.
- `System.exit(1)` in `shutDown()` — on a polling error it can kill the whole benchmark JVM. This is an important risk.

**Specification/drift.**
- README: "Supported 10.3 BotAPI" (`README.md:18`); the code has newer types (10.4: suggested posts, gifts, rich messages, etc.). The documentation lags; trust the code.
- `FloodError` uses code 420 instead of 429 — a deviation from the Bot API (429 Too Many Requests).
- `localBotApiUrl` in the docs is not a format-string, although the code requires `%s/%s` — a docs/code discrepancy.
- `skipOldUpdates` is described in the javadoc as "skip last 24 hours update", but in the code it is `getUpdates.offset(-1)` (`BotClient.java:1075-1077`), i.e. "forget everything except the last update" per Bot API semantics, not a 24-hour filter. The javadoc wording is inaccurate.
- `FILE_URL` is hardcoded to `api.telegram.org` — files are not tested against the mock.
- `Util.parseUpdates` uses Guava `TypeToken`, but it is not used on the main path; nevertheless Guava is needed at runtime.

**Open issues.** Not investigated: the tracker was not cloned, there is no local data.

**Risks for the benchmark.**
1. **localBotApiUrl** — without `%s/%s` all methods go to one URL; the mock cannot distinguish `getUpdates`/`sendMessage`. This is the main practical blocker.
2. `System.exit(1)` on a polling error — can bring down the whole test bench.
3. Logging the body of every response (formatting) even when output is disabled — extra allocations.
4. Default 2 threads + unbounded queue: 50k updates accumulate in memory, processing is parallel only across 2 threads.
5. `updateMap` — iterating 27 entries on every update.
6. OkHttp 5.0.0-alpha.12 — an old alpha version, may differ from pengrad's 5.3.2 in behavior/performance.
7. `FloodError` 420/no retry — does not match the expectation for 429.

## Open questions / what to verify experimentally

- Confirm on the mock: with `localBotApiUrl("http://localhost:8080/bot%s/%s")` the methods go to the correct paths; with the variant from the docs — all to one URL.
- Check whether `System.exit(1)` brings down the test bench on a `getUpdates` error (e.g., the mock responds 500/invalid JSON).
- Measure the overhead of `BotLog.info("Response body")` with `logger.level=INFO`, handler=WARNING (formatting vs output).
- Check the behavior of `useVirtualThread(true)` with 50k updates: how many virtual threads, whether there is OOM.
- Check 429: whether `FloodError` arrives with `retry_after`, and what sync/async does (no auto-retry is expected).
- Check whether `auto-service`/Guava are actually present on the runtime classpath when building only `telebof` (without `auto-service`).
- Compare OkHttp 5.0.0-alpha.12 and 5.3.2 by timeouts/dispatcher (the alpha may have different defaults).
