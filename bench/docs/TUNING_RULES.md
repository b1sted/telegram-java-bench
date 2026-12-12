# Tuning rules

> Русская версия: [TUNING_RULES_RU.md](TUNING_RULES_RU.md)

Date: 2026-12-04. The rules are the same for all libraries; only the attachment
point for the external executor and the HTTP client differs. The minimal tuning
code and its size for the article are in `docs/TUNING_SNIPPETS.md`.

## 1. What is allowed

- Changing the executor on which the library calls the user handler:
  `newFixedThreadPool(THREADS)` or `newVirtualThreadPerTaskExecutor()`.
- Passing your own `OkHttpClient`, `Dispatcher`, `ConnectionPool` if the
  library allows it (TelegramBots, pengrad).
- Enabling the library's async sending (`executeAsync`, `execute(req, Callback)`,
  `.await(...)`).
- Limiting the number of concurrent `sendMessage` calls via `CONCURRENCY`.
- Limiting the number of handlers simultaneously inside the DB imitation via
  `DB_POOL`.

## 2. What is forbidden

- Editing library sources, forking them, or replacing their HTTP/JSON layer.
- Replacing update parsing (a custom JSON parser instead of the library's).
- Disabling library features (e.g. not calling `getUpdates`, not registering
  one of the update types, dropping `callback_query`).
- Bypassing the library send path: `sendMessage` must go through the library
  API, not through a separate benchmark `HttpClient`.
- Changing the corpus, mock, token, or scenario between naive and tuned runs.

Instrumenting `update_id` for Telebof (recording-filter) is not a tuned setting:
in s1a it is disabled, in s1b/s2 its overhead is measured separately.

## 3. Parameters

| Parameter | Value |
|---|---|
| `MODE` | `naive` or `tuned` |
| `THREADS` | a positive number or `virtual`; for naive it is ignored by the library, for tuned it sets the handler executor |
| `EXECUTOR` | `platform` or `virtual`; `THREADS=virtual` is equivalent to `EXECUTOR=virtual` |
| `CONCURRENCY` | maximum concurrent `sendMessage`; `0` = no limit. For tuned TelegramBots it is also `Dispatcher.maxRequests = maxRequestsPerHost`; for tuned pengrad it is a `Semaphore` + `ConnectionPool` size |
| `DB_POOL` | `Semaphore` around `Thread.sleep(DB_DELAY_MS)`; `0` = no limit |
| `DB_DELAY_MS` | imitation of DB delay in the handler (s2: 50 ms) |
| `WARMUP` | number of leading updates (or s3 messages) excluded from the metrics window |

## 4. Libraries

### TelegramBots 10.4.0

- A custom `LongPollingUpdateConsumer`: receives the list of updates and
  immediately submits each one to the external executor without blocking the
  polling thread.
- `OkHttpTelegramClient` is created with a custom `OkHttpClient`:
  `Dispatcher.maxRequests = maxRequestsPerHost = CONCURRENCY`,
  `ConnectionPool(CONCURRENCY, 5 min)`.
- Important: `TelegramClient.execute()` internally does `executeAsync().get()`,
  so synchronous sending still goes through the Dispatcher and is subject to
  `maxRequests/maxRequestsPerHost`. A separate `Semaphore` for the sync path is
  not needed (but `CONCURRENCY` is still applied in bot-common).
- Polling uses a separate standard OkHttp client so that long polling does not
  occupy a send dispatcher slot.

### pengrad/java-telegram-bot-api 10.4.0

- `TelegramBot.Builder.okHttpClient(...)` with the same `Dispatcher` and
  `ConnectionPool`.
- `setUpdatesListener` returns `CONFIRMED_UPDATES_ALL` immediately after
  handing the batch to the external executor; polling does not wait for
  `DB_DELAY_MS`.
- Synchronous `bot.execute(...)` uses `Call.execute()` and **bypasses**
  `Dispatcher.maxRequestsPerHost` (confirmed in `../smoke/RESULTS.md`: virtual
  threads produced 120–166 TCP connections). Therefore the sync path is
  additionally limited by `Semaphore(CONCURRENCY)`; the `ConnectionPool` size is
  set equal to `CONCURRENCY`.

### Telebof 2.3.0

- There is no safe tuned mode. `numThreads > 1` reproduces a race on the shared
  `Request.Builder` (`docs/TELEBOF_RACE.md`). Virtual threads hang on JDK 21 due
  to pinning in OkHttp 5.0.0-alpha.12; on JDK 25 the hang disappears, but the
  builder race remains.
- `MODE=tuned` is implemented as `numThreads=1`; the metrics record
  `tuned_supported=false`. This is not a full tuned mode and is not part of the
  main performance matrix.
- `TELEBOF_VIRTUAL=true` (outside tuned only) enables
  `BotClient.Builder.useVirtualThread(true)` for the JDK 25 experiment; in tuned
  the flag is forcibly disabled. On JDK 25 s1a passes, but s1b/s2 lose/duplicate
  updates due to the builder race — this is not a workaround.
- The JDK 25 virtual-thread result and the 30-run `numThreads=1` result are
  summarized in `docs/BOTS_REPORT.md` §8.7.

### baseline

- `THREADS` sets `newFixedThreadPool`; `THREADS=virtual` or `EXECUTOR=virtual` —
  virtual-thread-per-task.
- `CONCURRENCY` — a `Semaphore` around `sendMessage`; `DB_POOL` — around
  `Thread.sleep(DB_DELAY_MS)`.
- The baseline is not a library and serves as the "bare JDK" ceiling; its tuned
  mode shows how much parallelism yields without library constraints.
