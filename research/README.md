# Library overview

> Русская версия: [README_RU.md](README_RU.md)

Source-level comparison of the four Java Telegram Bot API libraries considered
for the benchmark. The table is the short version; the per-library notes are in
the other files in this directory.

Data is based on the code in `libs/` at the specified tags. Dates are the tag
commit dates (not Maven Central publication dates).

Per-library notes: [`TelegramBots.md`](TelegramBots.md),
[`java-telegram-bot-api.md`](java-telegram-bot-api.md),
[`Telebof.md`](Telebof.md), [`TeleightBots.md`](TeleightBots.md).
The minimal integration snippets are in [`BOOTSTRAP.md`](BOOTSTRAP.md).

The library sources are not vendored in this repository. Run
[`../scripts/fetch-libs.sh`](../scripts/fetch-libs.sh) to check out the exact
tags and commits into the git-ignored `libs/` directory. The notes below use
paths such as `libs/TelegramBots/...` relative to the repository root.

| Parameter | TelegramBots | Java API (pengrad) | Teleight Bots | Telebof |
|---|---|---|---|---|
| Version / tag | 10.4.0 / `v10.4.0` | 10.4.0 / `10.4.0` | 1.3.0 / `v1.3.0` | 2.3.0 / `v2.3.0` |
| Tag date | 2026-11-24 | 2026-11-21 | 2026-05-08 | 2026-11-10 |
| Min. JDK | 17 | 8 | **25** (toolchain) | 21 |
| Build | Maven | Gradle | Gradle (Kotlin DSL) | Maven |
| Maven coordinates | `org.telegram:telegrambots-longpolling:10.4.0` + `telegrambots-client:10.4.0` | `com.github.pengrad:java-telegram-bot-api:10.4.0` | `org.teleight:TeleightBots:1.3.0` | `io.github.natanimn:telebof:2.3.0` |
| Method base URL override | Yes: `TelegramUrl(schema,host,port)`, no path prefix | Yes: `Builder.apiUrl(...)` | Yes: `LongPollingBotSettings.endpointUrl(...)` | Yes, but **format string**: `localBotApiUrl("http://host/bot%s/%s")` |
| File URL override | **No**: hardcoded `https://api.telegram.org/file/...` | Yes: `Builder.fileApiUrl(...)` | Nominally yes, but the template has an extra token segment — practically no | **No**: hardcoded `https://api.telegram.org/file/...` |
| HTTP client | OkHttp 4.12.0 | OkHttp 5.3.2 | `java.net.http.HttpClient` (JDK) | OkHttp 5.0.0-alpha.12 |
| Replacing the HTTP client | Yes: constructors/`Supplier<OkHttpClient>` | Yes: `Builder.okHttpClient(...)` | No | No |
| JSON | Jackson 3.0.3 (`tools.jackson`), JSON body | Gson 2.14.0, **form-urlencoded** body | Jackson 3.1.3 (`tools.jackson`), JSON body | Gson 2.10.1, JSON body |
| Who invokes the handler | The polling thread enqueues into a per-consumer single-thread executor (non-daemon) | OkHttp Dispatcher thread (inside the callback), synchronously | `ForkJoinPool.commonPool()` (or the polling thread if there are no listeners) | `newFixedThreadPool(numThreads)` (default 2) or a virtual-thread executor |
| Default pool size | 1 thread per consumer | 0 (no pool; the callback thread) | commonPool: `CPU-1` | 2 threads |
| Custom Executor / virtual threads | Yes: implement `LongPollingUpdateConsumer` | None built in; only manual offloading in `process` | No; commonPool is hardcoded | No; only `numThreads(n)` or `useVirtualThread(true)` |
| Async sending | `CompletableFuture<T> executeAsync(...)` on the OkHttp Dispatcher | `Cancellable execute(req, Callback)` on the OkHttp Dispatcher | `CompletableFuture<R> execute(...)`; a new virtual thread + blocking `HttpClient.send` per call | `.await()` / `.await(callback)` on the OkHttp Dispatcher |
| Default async limits | Depends on the client: 64/5 (default client) or 100/100 (factory) | 64/5 | No counter; 20k calls → 20k virtual threads | 64/5 |
| Routing | Manual `if/else` in the consumer | Manual `if/else` in `UpdatesListener.process` | Events by class + `CommandManager` (HashMap); no annotations | Lambdas + filters or annotations (`@MessageHandler`), linear scan, first match |
| Retries / 429 by default | None in the client; in polling — exponential backoff on `getUpdates` errors | No | No; 429 → `RateLimitException` without `retry_after`; `getUpdates` on error — hot loop | Sync: 5 attempts only on `SocketTimeoutException` (1 s); 429 → `FloodError` (code 420), no retry; polling sleeps for `retry_after` |
| Requests at startup | `deleteWebhook` → `getUpdates` | `getUpdates` | `getMe` → `getUpdates` | `getMe` → `getUpdates(offset=-1)` → `getUpdates` |
| Main risks for the benchmark | Mandatory `deleteWebhook`; unbounded consumer queue; `parallelStream` over the batch; non-daemon threads | Handler on the Dispatcher thread; polling stops while the handler sleeps; an exception stops polling; shared 64/5 | JDK 25; commonPool; no backpressure; 429 hot loop; incorrect file URL | `localBotApiUrl` without `%s/%s` breaks routing; `System.exit(1)`; logging of every response body; 2 threads; alpha OkHttp |

## Libraries that cannot be connected to the mock without a fork or proxy

For the **getUpdates + sendMessage** scenarios (what the benchmark needs), all four connect, but with caveats:

- **Telebof** — only if you use `localBotApiUrl("http://localhost:8080/bot%s/%s")`. The variant from the documentation (`"http://localhost:8080/bot"`) will cause all methods to go to the same URL; the mock will not be able to distinguish `getMe`/`getUpdates`/`sendMessage`. This does not require a fork, but it does require knowing about the format string.
- **Teleight Bots** — connects, but requires **JDK 25**. If the rig runs on JDK 21, the library cannot be run without changing the JDK (not a fork, but an organizational constraint).
- **TelegramBots** — connects; a `{"ok":true,"result":true}` response to `deleteWebhook` is mandatory.

For **downloading files**, the following cannot be connected without a fork/proxy:

- **TelegramBots** — `File.getFileUrl` is hardcoded to `https://api.telegram.org/file/...` (`.../meta/api/objects/File.java:61-65`).
- **Teleight Bots** — the template `endpoint + "/" + token + "/file/bot%s/%s"` produces an incorrect path for a standard local Bot API (`libs/TeleightBots/src/main/java/org/teleight/teleightbots/files/FileDownloaderImpl.java:36`).
- **Telebof** — `FILE_URL` is hardcoded to `https://api.telegram.org/file/bot%s/%s` (`.../requests/Api.java:62`).

**Java API (pengrad)** — the only one where both methods and files are overridden out of the box (`apiUrl` + `fileApiUrl`).

## Recommendation: what to include in the benchmark

1. **Include all four** in scenarios 1–3, if:
   - the rig can use JDK 25 (for Teleight);
   - for Telebof, `localBotApiUrl("http://localhost:8080/bot%s/%s")` is pinned.

2. **Split the comparison into two groups:**
   - "classic": TelegramBots, pengrad, Telebof — all on OkHttp, with explicitly pinned clients/dispatchers;
   - "virtual-thread / common-pool": Teleight — a separate run, because the model is radically different (a new virtual thread per request, commonPool for handling).

3. **Scenario 2 (Thread.sleep(50))** — the most illustrative:
   - TelegramBots: 1 consumer thread → strictly sequential;
   - pengrad: handler on the Dispatcher thread → sequential and blocks polling;
   - Telebof: 2 threads by default;
   - Teleight: commonPool (CPU-1), no ordering guarantee.
   This is not the "same bot" in terms of parallelism; for fairness you must either pin `numThreads` or explicitly describe the model.

4. **Scenario 3 (20k sendMessage)**:
   - TelegramBots/pengrad/Telebof: OkHttp Dispatcher; pin `maxRequests`/`maxRequestsPerHost` (64/5 or 100/100) and do not change them between runs;
   - Teleight: unlimited virtual threads; the results are not directly comparable, but are interesting as an "aggressive" variant.

5. **Exclude/flag:**
   - Teleight — if JDK 25 is unavailable; otherwise include with a note.
   - Telebof — do not exclude, but be sure to verify the URL format and remove the `System.exit` risk (for example, the mock must not return errors that lead to `TelegramError`).
   - For all: disable debug/body logging, otherwise the results are distorted.

6. **The mock server must support:**
   - `POST /bot<token>/getMe` (Teleight, Telebof);
   - `POST /bot<token>/deleteWebhook` → `{"ok":true,"result":true}` (TelegramBots);
   - `POST /bot<token>/getUpdates` (all);
   - `POST /bot<token>/sendMessage` (all);
   - case-insensitive paths, because TelegramBots uses lowercase `getupdates`/`sendmessage`;
   - JSON and form-urlencoded bodies (pengrad — form).
