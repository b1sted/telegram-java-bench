# Telebof 2.3.0: race on the shared `Request.Builder`

> Русская версия: [TELEBOF_RACE_RU.md](TELEBOF_RACE_RU.md)

Verification date: 2026-12-04. Version: `io.github.natanimn:telebof:2.3.0`.
Repro module: `repro-telebof-race` (JDK `com.sun.net.httpserver.HttpServer`, separate process).

## 1. Where the builder is created and how it is shared

`Api.java` (`libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/requests/Api.java`):

| Line | What is there |
|---:|---|
| 47 | `private final Request.Builder builder;` — one mutable field for the whole `Api` |
| 61 | `this.builder = new Request.Builder();` — created once in the `Api` constructor |
| 152–154 | `getUrl(...)` — the URL is computed locally for each request |
| 166–167 | `postRequest`: `builder.url(getUrl(baseRequest)).post(requestBody).build()` |
| 197 | `postAsyncRequest`: the same `builder.url(...).post(...).build()` |
| 221–230 | `makeRequest` — the synchronous path |
| 232–239 | `makeAsyncRequest` — the asynchronous path |

`BotClient.java`:

| Line | What is there |
|---:|---|
| 188 | `executor = Executors.newFixedThreadPool(numThreads)` (or virtual per-task) — the handler pool |
| 190 | `Api api = new Api(botToken, useTestServer, proxy, localBotApiUrl);` — **one `Api` per `BotClient`** |
| 197 | `pollingExecutor = Executors.newSingleThreadExecutor();` — a separate polling thread |
| 200 | `this.context = new BotContext(api, storage);` — the context receives the same `Api` |
| 1023 | `executor.execute(function)` — handlers are launched in the pool |
| 1076, 1080 | `getUpdates.offset(...).exec()` — the polling thread uses the same `Api` |
| 1125 | `startPolling()` — starts the polling thread |

`BotContext.java`:

| Line | What is there |
|---:|---|
| 221 | `private final Api api;` |
| 296–297 | `sendMessage(...)` creates `SendMessage(..., this.api)` |

Summary:

- the builder is **not global**: it belongs to a specific `Api`, and `Api` belongs to a specific `BotClient`.
- Within a single `BotClient` the builder is shared by:
  - all handler-pool threads (`numThreads`, default **2**);
  - the single polling thread (`getUpdates`);
  - any user threads that themselves call `context.sendMessage(...)`/`await(...)`.
- OkHttp callback threads (`postAsyncRequest`) no longer use the builder: `Request` is built on the calling thread before `enqueue`.

`Request.Builder` in OkHttp is not thread-safe. The expression
`builder.url(...).post(...).build()` is not atomic, so under concurrent
calls the URL of one request can be combined with the body of another (including
`getUpdates`).

## 2. How it was reproduced

`repro-telebof-race` starts an HTTP server on the JDK `HttpServer` and performs
20,000 `sendMessage` calls from 2/4/16 threads. Each call has a unique
text `r<run>-t<thread>-i<index>` and `chat_id = 10000 + thread`; the server:

- counts how many times each expected text was received;
- `lost` = expected texts with zero receipts;
- `duplicates` = sum of `max(0, count-1)`;
- `wrong_method` = a request not to `sendMessage` whose body contains the marker
  of the current run (for example, a `sendMessage` body went to the `getUpdates` URL);
- `wrong_body` = `sendMessage` without text, with an unknown text, or with
  a `chat_id` that does not match the thread from the text;
- `client_errors` = exceptions on the client side (for example, a
  `getUpdates` response parsed as `Message`).

Commands (example):

```bash
repro-telebof-race --library=telebof --threads=2  --calls=20000 --polling=false
repro-telebof-race --library=telebof --threads=16 --calls=20000 --polling=true
repro-telebof-race --library=pengrad   --threads=16 --calls=20000 --polling=true
```

For the polling variant, either "dense" polling was used
(`--poll-hold-ms=0`, the server immediately responds with an empty array), or a
realistic long poll (`--poll-hold-ms=2000`). In polling mode for Telebof,
the same `BotClient` is used for both `getUpdates` and
`sendMessage`.

## 3. Results

Below, 3.1–3.3 are one representative run from 2026-12-04; the numbers vary
noticeably from run to run. Repeated runs and ranges are in 3.4. Raw logs are
not stored in git; `scripts/repro-telebof-race.sh` regenerates them under
`results/repro-telebof-race/`.

### 3.1 sendMessage only, no polling

| Library | Threads | lost | duplicates | wrong method | wrong body | client errors | wall, ms | RPS |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Telebof | 2 | **85** | **85** | 0 | 0 | 0 | 1,737 | 11,514 |
| Telebof | 4 | **168** | **168** | 0 | 0 | 0 | 855 | 23,392 |
| Telebof | 16 | **300** | **300** | 0 | 0 | 0 | 681 | 29,369 |
| pengrad | 2 | 0 | 0 | 0 | 0 | 0 | 1,236 | 16,181 |
| pengrad | 4 | 0 | 0 | 0 | 0 | 0 | 784 | 25,510 |
| pengrad | 16 | 0 | 0 | 0 | 0 | 0 | 668 | 29,940 |
| TelegramBots | 2 | 0 | 0 | 0 | 0 | 0 | 1,781 | 11,230 |
| TelegramBots | 4 | 0 | 0 | 0 | 0 | 0 | 1,034 | 19,342 |
| TelegramBots | 16 | 0 | 0 | 0 | 0 | 0 | 935 | 21,390 |

In the send-only variant, the request body always contains matching `text` and
`chat_id`, so `wrong_body=0`; what is observed is precisely losses and duplicates:
someone else's body is sent again, while the body of "its own" call is not sent.

### 3.2 sendMessage + dense polling (`getUpdates` without delay)

| Library | Threads | lost | duplicates | wrong method | wrong body | client errors | send requests | total requests | wall, ms |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Telebof | 2 | **105** | **76** | **34** | **32** | **27** | 20,003 | 33,553 | 1,116 |
| Telebof | 4 | **161** | **131** | **42** | **21** | **44** | 19,991 | 30,131 | 759 |
| Telebof | 16 | **344** | **309** | **40** | **21** | **41** | 19,986 | 24,693 | 599 |
| pengrad | 2 | 0 | 0 | 0 | 0 | 0 | 20,000 | 20,021 | 1,556 |
| pengrad | 4 | 0 | 0 | 0 | 0 | 0 | 20,000 | 20,013 | 765 |
| pengrad | 16 | 0 | 0 | 0 | 0 | 0 | 20,000 | 20,011 | 580 |
| TelegramBots | 2 | 0 | 0 | 0 | 0 | 0 | 20,000 | 35,119 | 1,355 |
| TelegramBots | 4 | 0 | 0 | 0 | 0 | 0 | 20,000 | 30,504 | 873 |
| TelegramBots | 16 | 0 | 0 | 0 | 0 | 0 | 20,000 | 28,283 | 804 |

Here `duplicates < lost`, because some calls never become a
`sendMessage` at all: the body goes to the `getUpdates` URL (`wrong_method`), while
`sendMessage` receives the `getUpdates` body and fails during parsing
(`wrong_body`/`client_errors`). This is no longer just loss/duplication, but
corruption of the polling traffic.

### 3.3 sendMessage + realistic long poll (`getUpdates` held for 2 s)

| Threads | lost | duplicates | wrong method | wrong body | client errors | total requests | wall, ms |
|---:|---:|---:|---:|---:|---:|---:|---:|
| 1 | 0 | 0 | 0 | 0 | 0 | 20,003 | 2,847 |
| 2 | **67** | **67** | 0 | 0 | 0 | 20,003 | 1,619 |
| 4 | **160** | **160** | 0 | 0 | 0 | 20,002 | 836 |

With a single sender and a long long poll, the race did not manifest in this run;
with 2+ senders it does. This is not a guarantee: the overlap window between
one `sendMessage` and one `getUpdates` still exists.

### 3.4 Repeated runs: ranges (3 runs)

Reference runs used `results/repro-telebof-race/20261204-1817`,
`...-1820`, and `...-1823`; the summary is `results.txt` in each directory.
Those logs are not stored in git and can be regenerated with
`scripts/repro-telebof-race.sh`. Each run is 20,000 calls. The table shows
min–max across three runs.

**sendMessage without polling:**

| Library | Threads | lost | duplicates |
|---|---:|---:|---:|
| Telebof | 2 | 47–73 | 47–73 |
| Telebof | 4 | 122–135 | 122–135 |
| Telebof | 16 | 416–550 | 416–550 |
| pengrad / TelegramBots | 2/4/16 | 0 | 0 |

**sendMessage + dense polling (`getUpdates` responds immediately):**

| Library | Threads | lost | duplicates | wrong method | wrong body | client errors |
|---|---:|---:|---:|---:|---:|---:|
| Telebof | 2 | 60–67 | 37–39 | 26–31 | 15–21 | 24–35 |
| Telebof | 4 | 168–174 | 138–143 | 31–52 | 34–42 | 34–43 |
| Telebof | 16 | 389–464 | 343–433 | 31–52 | 25–34 | 38–57 |
| pengrad / TelegramBots | 2/4/16 | 0 | 0 | 0 | 0 | 0 |

**sendMessage + realistic long poll (2 s), Telebof:**

| Threads | lost | duplicates |
|---:|---:|---:|
| 1 | 0 | 0 |
| 2 | 24–46 | 24–46 |
| 4 | 98–112 | 98–112 |

The ranges confirm the main point: pengrad and TelegramBots have zeros in all
runs; for Telebof, losses and duplicates grow with the number of threads and are
amplified by dense polling. The absolute numbers depend on timing, so in the article
it is better to give a range rather than a single point.

## 4. Conclusion

**The race is confirmed.** The cause is the single `Request.Builder` in `Api`,
which is shared by the handler threads and the polling thread. The numbers:

- send-only, 20,000 calls: 2 threads — 47–73/47–73, 4 — 122–135/122–135,
  16 — 416–550/416–550 (`lost`/`duplicates`, 3 runs, §3.4);
- with dense polling: 389–464 lost and 343–433 duplicates on 16 threads,
  plus 31–52 requests with the wrong method, 25–34 with the wrong body, and
  38–57 client errors;
- for pengrad and TelegramBots in all the same runs `lost=0, duplicates=0,
  wrong_method=0, wrong_body=0, client_errors=0`.

In the early bot acceptance on the mixed corpus, naive Telebof
(`numThreads=2`) gave `lost=43…96` on s1b (5,000 updates) and `lost=10…21`
on s2 (1,000 updates); this is a historical snapshot, not the final matrix.
In the final matrix, s1b N=5000 tt2 — `lost` 11–442 / `duplicates` 10–440,
s2 — 45–123/45–123. With `TELEBOF_NUM_THREADS=1` — `0/0` in 6/6 runs
(3×s1b + 3×s2), but with dense polling the race reproduces even with a single
sender (see below).

Differences between the cases:

- **send-only**: only the URL/body pair between two `sendMessage` calls is corrupted;
  losses and duplicates are observed, but `wrong_method`/`wrong_body` are zero;
- **send + polling**: body swaps between `sendMessage` and `getUpdates` are added
  to the losses/duplicates; wrong methods, bodies without text,
  and parse exceptions appear (`Expected BEGIN_OBJECT but was BEGIN_ARRAY`);
- the more threads, the more losses; dense polling amplifies the effect.

## 5. What can be done without a fork

1. **`numThreads=1` without polling / send-only.** In the repro, 20,000 calls from
   a single thread: `lost=0, duplicates=0`. This eliminates handler-handler
   contention.
2. **`numThreads=1` is a practical measure, but not a structural guarantee.**
   In the bot acceptance (fresh mock per run, long poll with `holdMaxSeconds=1`),
   `TELEBOF_NUM_THREADS=1` gave `lost=0, duplicates=0, errors=0` in **3/3**
   runs of s1b (5,000 updates) and **3/3** runs of s2 (1,000 updates,
   `DB_DELAY_MS=50`). This eliminates handler-handler contention.
   But contention remains between "the single handler vs the polling thread":
   - in the repro with dense polling (`getUpdates` responds immediately), a single
     sender gave `lost=21, duplicates=11, wrong_method=18,
     wrong_body=14, client_errors=13` on 20,000 calls;
   - in the repro with a 2 s long poll and a single sender — `0/0`;
   - in the bot acceptance, long poll also gave `0/0` in all 6 runs.
   That is, with a normal long poll `numThreads=1` is usually sufficient, but
   with dense/overlapping polling the race reproduces. There is no structural
   guarantee without serialization or a fork.
3. **A reliable option without a fork** — serialize *all* `Api` calls
   (both `sendMessage` and `getUpdates`) through a single lock/single-threaded executor.
   The stock `startPolling()` does not provide this: the polling thread calls
   `getUpdates.exec()` inside the library. In practice this means your own
   polling loop with `getUpdates().exec()` under the same lock as sending,
   or a webhook mode without long polling. This is no longer a "naive" configuration.
4. Complete elimination without external serialization requires forking/replacing
   `Api.builder` with a local `Request.Builder` in each call (or
   `synchronized` around `builder.url(...).post(...).build()`).

## 6. Telebof logging

`Api.java:177` writes the response body via `BotLog.info("Response body: {0}", ...)`,
`Api.java:223/225` — request/response at `debug`. By default
`BotLog` sets the handler to `WARNING`, so INFO/CONFIG are not output.
For explicitness the bot is launched with `-Dtelebof.logLevel=WARNING` (plus
`BotLog.setLogLevel(Level.WARNING)` in `bot-telebof`). Checking the run logs:
there are no lines `Response body`, `Request:`, or update texts; the log
contained only WARN/ERROR from the application/`BotClient` itself.

## 7. Update: 30 runs of `numThreads=1`

The short 3/3 lossless series from section 5.2 does not scale to 30
runs. In the `numThreads=1` series on s1b (5,000 updates, fresh mock and JVM
per run), **22/30** turned out valid, **8/30 (26.7%)** invalid:
4 runs with `duplicates`, 4 with `timeout` and `lost/errors`. That is,
the single handler thread still shares the `Request.Builder` with the
polling thread, and there is no structural guarantee without external serialization or a
fork. The JDK 25 result is summarized in `docs/BOTS_REPORT.md` §8.7.
