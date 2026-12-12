# Bots report: baseline, TelegramBots, pengrad, Telebof

> Русская версия: [BOTS_REPORT_RU.md](BOTS_REPORT_RU.md)

Run date: 2026-12-04. All measurements are on localhost over HTTP/1.1 without
TLS, with the mock and the bot in separate processes; each row is a fresh JVM from
`installDist` and a fresh mock process (ports 18100+). A fresh mock for each run
eliminates the influence of unfinished long-poll requests from the previous bot
on the next scenario.

## 1. Bench and versions

| Parameter | Value |
|---|---|
| CPU | Intel Core i5-14600KF, 20 logical CPUs |
| RAM | 31 GiB |
| OS | Linux |
| JDK | OpenJDK 21.0.13.1 LTS |
| Gradle | 8.13 (wrapper) |
| TelegramBots | `org.telegram:telegrambots-*:10.4.0` |
| pengrad | `com.github.pengrad:java-telegram-bot-api:10.4.0` |
| Telebof | `io.github.natanimn:telebof:2.3.0` |
| Mock | `mock-server`, 4 event loops, `--hold-max-seconds=1` |
| Corpus | `corpus/corpus-50000.jsonl`, first N lines for the scenario |

## 2. Architecture

### `bot-common`

Shared processing code for all bots:

- `UpdateView(updateId, type, chatId, fromId, textLength, entityCount)` —
  a neutral view model. Supported: `message`, `edited_message`,
  `callback_query`; for a callback the chat is taken from `callback_query.message`,
  missing text gives `textLength=0`, missing entities — `0`.
  The constructor normalizes `null`/negative values.
- `CommonHandler` — the only handler: reads `UpdateView`, does `Thread.sleep`
  when `DB_DELAY_MS > 0`, then (except s1a) calls
  the passed `SendFunction` with the text `u<update_id>: ok`. Any exception
  is caught, increments `errors` and is logged once; it is not
  propagated outward.
- `BotConfig` — env configuration (`MOCK_URL`, `TOKEN`, `SCENARIO`,
  `DB_DELAY_MS`, `EXPECTED`, `SEND_COUNT`, `SEND_MODE`, `MODE`,
  `METRICS_OUT`, `THREADS`, `EXECUTOR`, `POLL_TIMEOUT_SEC`,
  `TELEBOF_NUM_THREADS`).
- `BotLifecycle` — counters `handled/errors`, termination when
  `handled + errors == EXPECTED` (s1a/s1b/s2) or after s3, metrics writing,
  `POST /_control/done` for s1a, `Runtime.getRuntime().halt(0)`.
- `Metrics` — wall time, process CPU time, peak heap (sampling),
  peak RSS (`/proc/self/status`, `VmHWM`), GC count/time
  (`GarbageCollectorMXBean`), peak thread count, handled/errors,
  JDK version and JVM flags.
- `Broadcast` — s3: sync loop in a single thread or submitting all sends to the
  library's async API and waiting via `CountDownLatch`.

### `bot-baseline`

`java.net.http.HttpClient` (HTTP/1.1), its own `getUpdates` loop
(`limit=100`, `timeout=POLL_TIMEOUT_SEC`), `JsonNode` parsing (Jackson,
only the needed fields), dispatching to `THREADS` platform threads or
virtual threads (`EXECUTOR=virtual`), sync/async `sendMessage`.
`EXECUTOR=virtual` was additionally verified by an s1b smoke run on 200
updates: `lost=0, duplicates=0, errors=0`.

### `bot-telegrambots`

Naive defaults: `DefaultLongPollingUpdateConsumer` (one handler thread),
`OkHttpTelegramClient` with default OkHttp, `TelegramBotsLongPollingApplication`.
`deleteWebhook` and `getUpdates` go through the mock.

### `bot-pengrad`

Naive defaults: `TelegramBot.setUpdatesListener(...)` without its own pool,
`GetUpdates().limit(100).timeout(POLL_TIMEOUT_SEC)`, synchronous
`bot.execute(SendMessage)`, async `bot.execute(req, Callback)`.

### `bot-telebof`

Naive defaults: `BotClient.startPolling()`, `numThreads=2` (library
default), `skipOldUpdates=false`, URL
`<mock>/bot%s/%s`, `limit=100`, `timeout=POLL_TIMEOUT_SEC`.
`BotLog` is switched to `WARNING` via the stock setting
`-Dtelebof.logLevel=WARNING` (plus `BotLog.setLogLevel(Level.WARNING)`),
so the response body (`Api.java:177`) and the debug request/response lines
(`Api.java:223,225`) are not logged.
Telebof does not expose `update_id` in the handler (only `Message`/
`CallbackQuery` arrives); for correlation a recording filter is used that
reads the library's `Filter.update` and records the `update_id` by the
object's identity. This is instrumentation; polling and dispatching remain stock.

## 3. Configuration of naive runs

| Bot | Handler model | Specifics |
|---|---|---|
| baseline | `THREADS` platform / virtual | s2: `THREADS=64`, s1: `THREADS=8` |
| TelegramBots | 1 thread (`DefaultLongPollingUpdateConsumer`) | OkHttp defaults |
| pengrad | 1 thread (default listener) | OkHttp defaults |
| Telebof | 2 threads (`numThreads=2`) | OkHttp defaults, `skipOldUpdates=false` |

`MODE=naive` — the defaults used in the acceptance below. `MODE=tuned`
is implemented in `bot-baseline`, `bot-telegrambots`, `bot-pengrad` and
`bot-telebof` (for Telebof — `numThreads=1`, `tuned_supported=false`);
the rules and tuning points are in `docs/TUNING_RULES.md`, and the minimal
snippets are in `docs/TUNING_SNIPPETS.md`. In the tables of this section, unless stated otherwise,
naive mode is used.

JVM flags are set in `applicationDefaultJvmArgs`: `-Xms256m -Xmx1g`,
`-Dorg.slf4j.simpleLogger.defaultLogLevel=warn`, for Telebof additionally
`-Dtelebof.logLevel=WARNING`. `JAVA_OPTS` of the standard start script
overrides/supplements them.

## 4. Acceptance scenarios

| Scenario | Updates | Sends | DB_DELAY_MS | Expectation |
|---|---:|---:|---:|---|
| s1b | 5 000 mixed | one per update | 0 | lost=0, duplicates=0, errors=0, all 3 types |
| s1a | 50 000 mixed | none | 0 | handled=50000, errors=0, `/_control/done` |
| s2 | 1 000 mixed | one per update | 50 | ceiling of the default model, lost=0 |
| s3 | 0 | 5 000 | 0 | 5 000 sendMessage, sync/async, delay 0/30 |

The mixed corpus contains `message`, `edited_message` and
`callback_query` (first 5 000 lines: 4 284 / 228 / 488). For s1b/s2
correlation was checked for each type via `/_control/dump`.

## 4.1 Reproduction

Build:

```bash
cd bench
./gradlew :bot-baseline:installDist :bot-telegrambots:installDist \
          :bot-pengrad:installDist :bot-telebof:installDist \
          :mock-server:installDist :repro-telebof-race:installDist
```

One run (the mock is a separate process; for cleanliness the mock is
restarted between runs):

```bash
mock-server/build/install/mock-server/bin/mock-server \
  --port=18100 --corpus=corpus/corpus-50000.jsonl \
  --event-loops=4 --hold-max-seconds=1 &

curl -X POST http://127.0.0.1:18100/_control/scenario \
  -H 'Content-Type: application/json' \
  -d '{"name":"s1","updates":5000,"expectedSends":5000,"holdMaxSeconds":1}'

MOCK_URL=http://127.0.0.1:18100 TOKEN=123456:TESTTOKEN \
SCENARIO=s1b EXPECTED=5000 DB_DELAY_MS=0 \
METRICS_OUT=/tmp/metrics.json \
bot-telegrambots/build/install/bot-telegrambots/bin/bot-telegrambots
```

For s1a: `SCENARIO=s1a EXPECTED=50000`, mock scenario
`{"name":"s1","updates":50000,"expectedSends":0}`. For s3:
`SCENARIO=s3 SEND_COUNT=5000 SEND_MODE=sync|async`, mock scenario
`{"name":"s3","updates":0,"expectedSends":5000,"sendMessageDelayMs":0|30}`.
Telebof mitigation: add `TELEBOF_NUM_THREADS=1`.

## 5. Results

> **SUPERSEDED (2026-12-04).** Sections 5.1–5.6 were taken on the old
> JVM configuration (`-Xms256m -Xmx1g`), without pinning and without a
> metrics window after warm-up. Do not use their absolute `wall`/`CPU`/`tput`
> in the article. Current numbers are in section 8 and in
> `results/<ts>/summary.md` of the new series, where the comparison is by
> `throughput_window`, `cpu_us_per_event` and
> `gc_ms_per_1k_events`. For Telebof the current loss/duplicate ranges are
> the final matrix and `docs/TELEBOF_RACE.md` §3.4; the numbers in 5.1/5.3
> below are only a historical snapshot.

### 5.1 s1b, 5 000 mixed updates

| Bot | Run | exit | handled | errors | lost | dup | completed | all 3 types | wall, ms |
|---|---|---:|---:|---:|---:|---:|---|---:|---:|
| baseline | 1 | 0 | 5 000 | 0 | 0 | 0 | true | true | 497 |
| TelegramBots | 1 | 0 | 5 000 | 0 | 0 | 0 | true | true | 941 |
| pengrad | 1 | 0 | 5 000 | 0 | 0 | 0 | true | true | 786 |
| Telebof naive | r1 | 0 | 4 999 | 1 | **68** | **67** | false | false | 516 |
| Telebof naive | r2 | 0 | 4 999 | 1 | **43** | **42** | false | false | 530 |
| Telebof naive | r3 | 0 | 5 000 | 0 | **96** | **96** | true | false | 539 |
| Telebof `numThreads=1` | r1 | 0 | 5 000 | 0 | 0 | 0 | true | true | 734 |
| Telebof `numThreads=1` | r2 | 0 | 5 000 | 0 | 0 | 0 | true | true | 743 |
| Telebof `numThreads=1` | r3 | 0 | 5 000 | 0 | 0 | 0 | true | true | 667 |

`wall` — from the bot's metrics (from the start of processing), excluding JVM startup.
For Telebof naive `all types=false` because of lost `message`/`callback_query`
(see 5.5). `numThreads=1` is a mitigation, not a naive default.
For Telebof naive r3 `completed=true` is an artifact of the mock finishing by
`expectedSends` (all 5 000 sends arrived), not by all unique
replies; therefore the acceptance criterion is `lost`/`duplicates` and type coverage.


### 5.2 s1a, 50 000 mixed updates without sending

| Bot | exit | handled | errors | done_handled | completed | wall, ms |
|---|---:|---:|---:|---:|---|---:|
| baseline | 0 | 50 000 | 0 | 50 000 | true | 1 110 |
| TelegramBots | 0 | 50 000 | 0 | 50 000 | true | 1 278 |
| pengrad | 0 | 50 000 | 0 | 50 000 | true | 1 039 |
| Telebof naive | 0 | 50 000 | 0 | 50 000 | true | 901 |

In all four runs `errors=0`, `done_handled=50000`, the mock finished
by `/_control/done`. `counts.lost=50000` in the mock for s1a is the expected
value because the scenario does not do `sendMessage`; the acceptance criterion is
`handled`/`done_handled`, not mock correlation.


### 5.3 s2, 1 000 updates with `DB_DELAY_MS=50`

| Bot | Run | exit | handled | errors | lost | dup | reply tput/s | duration, ms | completed | all 3 types |
|---|---|---:|---:|---:|---:|---:|---:|---:|---|---:|
| baseline (`THREADS=64`) | 1 | 0 | 1 000 | 0 | 0 | 0 | **1 113.96** | 898 | true | true |
| TelegramBots | 1 | 0 | 1 000 | 0 | 0 | 0 | 19.19 | 52 110 | true | true |
| pengrad | 1 | 0 | 1 000 | 0 | 0 | 0 | 19.26 | 51 927 | true | true |
| Telebof naive | r1 | 0 | 1 000 | 0 | **10** | **10** | 38.17 | 25 937 | true | false |
| Telebof naive | r2 | 0 | 1 000 | 0 | **12** | **12** | 38.10 | 25 931 | true | false |
| Telebof naive | r3 | 0 | 1 000 | 0 | **21** | **21** | 37.71 | 25 959 | true | false |
| Telebof `numThreads=1` | r1 | 0 | 1 000 | 0 | 0 | 0 | 19.29 | 51 829 | true | true |
| Telebof `numThreads=1` | r2 | 0 | 1 000 | 0 | 0 | 0 | 19.31 | 51 797 | true | true |
| Telebof `numThreads=1` | r3 | 0 | 1 000 | 0 | 0 | 0 | 19.30 | 51 811 | true | true |

Expected ceilings of the default models: TelegramBots/pengrad — one
handler thread, `1000 / 0.05 ≈ 20` updates/s; Telebof — two threads,
`≈ 40` updates/s. The actual 19.2–19.3 and 37.7–38.2 are close to the ceiling.
Baseline with 64 threads gives 1 114 updates/s and serves as the "bare JDK" ceiling.


### 5.4 s3, 5 000 sendMessage

| Bot | mode | delay, ms | send_messages | errors | bot conns | max in-flight | send duration, ms | wall, ms |
|---|---|---:|---:|---:|---:|---:|---:|---:|
| baseline | sync | 0 | 5 000 | 0 | 1 | 1 | 1 003 | 1 036 |
| baseline | sync | 30 | 5 000 | 0 | 1 | 1 | 156 662 | 156 724 |
| baseline | async | 0 | 5 000 | 0 | **3 740** | 4 | 384 | 507 |
| baseline | async | 30 | 5 000 | 0 | **3 091** | **1 114** | 378 | 464 |
| TelegramBots | sync | 0 | 5 000 | 0 | 1 | 1 | 797 | 854 |
| TelegramBots | sync | 30 | 5 000 | 0 | 1 | 1 | 155 910 | 156 000 |
| TelegramBots | async | 0 | 5 000 | 0 | 5 | 4 | 360 | 418 |
| TelegramBots | async | 30 | 5 000 | 0 | **5** | **5** | 31 189 | 31 279 |
| pengrad | sync | 0 | 5 000 | 0 | 1 | 1 | 580 | 614 |
| pengrad | sync | 30 | 5 000 | 0 | 1 | 1 | 154 775 | 154 839 |
| pengrad | async | 0 | 5 000 | 0 | 5 | 4 | 286 | 328 |
| pengrad | async | 30 | 5 000 | 0 | **5** | **5** | 31 069 | 31 136 |
| Telebof | sync | 0 | 5 000 | 0 | 1 | 1 | 618 | 642 |
| Telebof | sync | 30 | 5 000 | 0 | 1 | 1 | 154 833 | 154 894 |
| Telebof | async | 0 | 5 000 | 0 | 5 | 4 | 312 | 346 |
| Telebof | async | 30 | 5 000 | 0 | **5** | **5** | 31 142 | 31 209 |

All 16 runs: `send_messages=5000`, `errors=0`, `uncorrelated_sends=5000`.
Sync — one thread, one connection, `max_in_flight=1`, duration
`5000 × delay`. Async in the three libraries goes through the OkHttp dispatcher:
5 connections and 5 in-flight at `delay=30`; at `delay=0` the mock manages
to reply faster, so the maximum is 4. Baseline async uses
`HttpClient.sendAsync` without a pool limit and opens thousands of connections
(3 091–3 740); at `delay=30` up to 1 114 requests are in flight simultaneously.
This is not comparable to the 5-connection pool of the libraries, but it shows the
"bare JDK" ceiling.


### 5.5 Telebof: repeatability of losses/duplicates

| Series | lost | dup | errors | completed | comment |
|---|---:|---:|---:|---|---|
| s1b naive r1 | 68 | 67 | 1 | false | client error `BadRequest` |
| s1b naive r2 | 43 | 42 | 1 | false | `getUpdates` response ended up in `sendMessage` |
| s1b naive r3 | 96 | 96 | 0 | true | no errors, but 96 bodies lost/duplicated |
| s1b `numThreads=1` r1–r3 | 0 | 0 | 0 | true | 3/3 lossless |
| s2 naive r1 | 10 | 10 | 0 | true | 2 handler threads |
| s2 naive r2 | 12 | 12 | 0 | true | 2 handler threads |
| s2 naive r3 | 21 | 21 | 0 | true | 2 handler threads |
| s2 `numThreads=1` r1–r3 | 0 | 0 | 0 | true | 3/3 lossless |

Type coverage in s1b (first 5 000 corpus lines: 4 284 `message`,
228 `edited_message`, 488 `callback_query`):

- baseline / TelegramBots / pengrad / Telebof `numThreads=1`: 4 284 / 228 /
  488 — all types received a reply;
- Telebof naive r1: 4 223 / 225 / 484; r2 and r3 — similarly, part of
  `message` and `callback_query` was lost. `edited_message` suffers less often
  because there are fewer of them in the corpus, not because it is safer.

### 5.6 JVM metrics (representative runs)

`wall` — from the start of processing to completion; `CPU` — CPU time
of the process (may exceed wall on a multi-core machine); heap/RSS — peak
values; GC — total across all collectors.

| Bot | Scenario | wall, ms | CPU, ms | heap peak, MiB | RSS peak, MiB | GC count/time, ms | threads peak |
|---|---|---:|---:|---:|---:|---|---:|
| baseline | s1b | 497 | 4 880 | 151.4 | 335.5 | 3 / 6 | 35 |
| TelegramBots | s1b | 941 | 3 680 | 193.7 | 466.1 | 5 / 13 | 35 |
| pengrad | s1b | 786 | 2 070 | 187.0 | 289.6 | 3 / 6 | 12 |
| Telebof naive r1 | s1b | 516 | 2 750 | 182.1 | 347.4 | 3 / 9 | 14 |
| Telebof `numThreads=1` r1 | s1b | 734 | 2 440 | 176.2 | 332.3 | 4 / 12 | 12 |
| baseline (`THREADS=64`) | s2 | 929 | 3 620 | 41.5 | 161.9 | 2 / 4 | 96 |
| TelegramBots | s2 | 52 173 | 5 260 | 136.5 | 280.4 | 4 / 17 | 32 |
| pengrad | s2 | 51 960 | 4 580 | 112.2 | 220.7 | 2 / 7 | 11 |
| Telebof `numThreads=1` | s2 | 51 869 | 4 620 | 110.2 | 228.7 | 2 / 9 | 12 |
| baseline | s3 async d30 | 464 | 5 070 | 115.6 | 359.3 | 5 / 31 | 235 |
| TelegramBots | s3 async d30 | 31 279 | 7 800 | 120.2 | 259.9 | 3 / 12 | 22 |
| pengrad | s3 async d30 | 31 136 | 7 280 | 123.7 | 240.6 | 3 / 20 | 23 |
| Telebof | s3 async d30 | 31 209 | 7 710 | 83.4 | 221.7 | 3 / 16 | 27 |

Full JSON metrics of each run were written to `METRICS_OUT` and also contain
`jdk`, `jvm_flags`, `scenario`, `mode`, `send_mode`, `db_delay_ms`,
`expected`, `send_count`, `threads`, `executor`.


## 6. Analysis of results

> The analysis below refers to acceptance series 5.1–5.6 (a historical snapshot).
> The current Telebof numbers are the final matrix and
> `docs/TELEBOF_RACE.md` §3.4; the numbers 43–96/10–21 below should not be
> carried into the article as final.

### s1b and s1a

`s1b` (5 000 mixed updates) was fully passed by baseline, TelegramBots and
pengrad: `lost=0, duplicates=0, errors=0`, all three types (`message`,
`edited_message`, `callback_query`) received a reply. This is also confirmed by
coverage via `/_control/dump`.

Telebof in naive mode (`numThreads=2`) in this series consistently lost and
duplicated sends: 43–96 lost and 42–96 duplicates per 5 000 updates
(historical snapshot; in the final matrix s1b N=5000 tt2 — 11–442/10–440).
In two of the three
runs there was also a client error (`handled=4999, errors=1`): in r1 —
`BadRequest`, in r2 — the `getUpdates` response ended up in `sendMessage` and was not
parsed as `Message` (`Expected BEGIN_OBJECT but was BEGIN_ARRAY`).
This is exactly the `Request.Builder` race that is reproduced in
`repro-telebof-race` and described in `docs/TELEBOF_RACE.md`. With
`TELEBOF_NUM_THREADS=1` all 3/3 s1b runs passed lossless.

`s1a` (50 000 updates, without sending) was passed by all four bots:
`handled=50000, errors=0, done_handled=50000`, the mock finished by
`/_control/done`. Telebof has no concurrent `sendMessage` here, so
the race does not manifest.

### s2

Throughput matched the default models:

- TelegramBots and pengrad — one handler thread, `50 ms` per update:
  actual **19.19–19.26** updates/s at a ceiling of ≈20;
- Telebof — two handler threads: **37.71–38.17** updates/s at a ceiling of ≈40;
- baseline with `THREADS=64` — **1 113.96** updates/s, i.e. the "bare JDK"
  ceiling is roughly 58 times higher than the default TelegramBots/pengrad.

But naive Telebof achieves its high throughput at the cost of
losses: 10–21 lost/duplicates per 1 000 updates in this series
(historical snapshot; in the final matrix — 45–123). With `numThreads=1` it
runs lossless but drops to 19.3 updates/s — like the single-threaded
TelegramBots/pengrad.

### s3

All 16 runs sent 5 000 `sendMessage` with `errors=0`.

- **sync**: one thread, one connection, `max_in_flight=1`; duration
  exactly `5000 × delay` (≈155–157 s at 30 ms).
- **async, libraries**: the OkHttp dispatcher gives 5 connections and 5 in-flight
  at `delay=30`; duration ≈31 s = `5000 / 5 × 30 ms`. At `delay=0`
  the mock replies faster than 5 requests can accumulate, so
  the maximum is 4.
- **async, baseline**: `HttpClient.sendAsync` without a pool limit
  opens 3 091–3 740 connections; at `delay=30` up to 1 114 requests are
  in flight simultaneously, so 5 000 sends take 378–384 ms instead of
  30 s. This is the JDK ceiling, but not a connection model comparable to the libraries.

Telebof in s3 is safe: `Broadcast` submits all async requests sequentially
from a single thread, so the builder is not used concurrently; sync mode
is also single-threaded.

### Metrics

- baseline is expectedly the lightest by heap/RSS in s1b (151 MiB heap,
  335 MiB RSS), but in s2 with 64 threads and s3 async it raises threads peak
  to 96 and 235.
- TelegramBots in s1b is the heaviest by RSS (466 MiB) because of OkHttp and
  the default pools; in s2 RSS is 280 MiB.
- pengrad and Telebof in s1b/s2 are noticeably lighter (110–187 MiB heap,
  220–347 MiB RSS).
- CPU time in s2 for TelegramBots/pengrad/Telebof is almost the same
  (4.6–5.3 s), although wall differs by 2.6×: the threads mostly sleep
  in `Thread.sleep(50)` rather than burn CPU.
- GC is short everywhere: 2–5 collections, 4–31 ms total.

### Acceptance

- baseline, TelegramBots, pengrad — pass s1b, s1a, s2, s3.
- Telebof naive — passes s1a and s3, but **fails s1b/s2** on
  lost/duplicates because of the library race.
- Telebof `numThreads=1` — passes s1b/s2 in these runs, but this is a
  mitigation, not a naive default, and it does not provide a structural guarantee under
  dense polling.


## 7. Limitations and discrepancies

- Telebof 2.3.0 has a race on the shared `Request.Builder` in `Api.java`
  (details: `docs/TELEBOF_RACE.md`). Therefore s1b/s2 for the naive bot
  (`numThreads=2`) produce `lost`/`duplicates`, although `errors` may be 0:
  the sends are formally successful, but some bodies are sent again and some are not.
- `numThreads=1` removes handler-handler contention: in acceptance
  3/3 s1b and 3/3 s2 passed with `lost=0, duplicates=0, errors=0`. But this is not a
  structural guarantee: the single handler still shares the builder with the
  polling thread. In the repro with dense polling, one sender produced
  `lost=21, client_errors=13`; under normal long poll — 0/0.
  Guaranteed lossless operation without a fork requires external serialization of all
  `Api` calls (including `getUpdates`) or webhook mode.
- Telebof does not provide `update_id` in the handler API; a
  recording filter with reflection over `Filter.update` is used. Without it,
  `u<update_id>:` correlation is impossible.
- The mock finishes the s1b/s2 scenario by `expectedSends` or by all replies.
  With Telebof duplicates, `completed` may be `true` while `lost>0`; the report
  uses `counts.unique_replied`, `lost`, `duplicates`, not just the
  `completed` flag.
- s2 baseline ran with `THREADS=64`, while the library bots ran with their
  default model. These are different concurrency models; baseline shows
  the "bare JDK" ceiling, not the library default.
- s3 delay=0 on 5 000 sends — cold start/JIT; for a stable picture,
  50 000 + `WARMUP=5000` are needed (`docs/S3_D0_ANALYSIS.md`). Async may not
  have time to reach 5 in-flight; at delay=30 the picture is more stable.
- HTTP/1.1, localhost, no TLS; network latencies and losses are not modeled.
- `MODE=tuned` is implemented in `bot-*` (rules — `docs/TUNING_RULES.md`);
  this acceptance series used naive mode.

## 8. Summary

| Bot | s1b 5000 | s1a 50000 | s2 1000 | s3 5000 |
|---|---|---|---|---|
| baseline | PASS | PASS | PASS (1114/s) | PASS |
| TelegramBots 10.4.0 | PASS | PASS | PASS (19.2/s) | PASS |
| pengrad 10.4.0 | PASS | PASS | PASS (19.3/s) | PASS |
| Telebof 2.3.0 naive (`numThreads=2`) | **FAIL**: 43–96/42–96 (hist.; final 11–442/10–440) | PASS | **FAIL**: 10–21/10–21 (hist.; final 45–123) | PASS |
| Telebof 2.3.0 `numThreads=1` (mitigation) | PASS 3/3 | PASS | PASS 3/3 (19.3/s) | PASS |

Conclusion: the single `bot-common` handler and baseline work lossless in all
scenarios. TelegramBots and pengrad with naive defaults pass acceptance
fully. Telebof 2.3.0 with the naive default fails s1b/s2 because of the
confirmed race on the shared `Request.Builder`; this is a library problem,
not an error in the handler or the mock. The practical measure without a fork is
`numThreads=1` (lossless in 6/6 runs), but under dense polling it is not
a structural guarantee; a guarantee requires serialization of all
`Api` calls or a fork/local builder.


## 8. Addendum (2026-12-04): metrics window, warm-up, tuned, runner

### 8.1 Metrics window and the source of peak heap

`bot-common/Metrics` now computes:

- `wall_ms`, `cpu_ms`, `gc_count`, `gc_time_ms` — delta from the start of the window
  (the start of processing of the first event numbered `WARMUP + 1`) to the completion
  of the scenario;
- `cpu_total_ms`, `gc_count_total`, `gc_time_ms_total` — the same values
  from JVM startup;
- `heap_peak_bytes` — peak heap from the GC log `-Xlog:gc*:file=...`
  (`GC_LOG`), `heap_peak_window_bytes` — peak only inside the window,
  `heap_peak_sampled_bytes` — the old sampling peak;
- `heap_peak_source` — `gc-log` or `sampled` (fallback if the GC log is
  unavailable or has no collections yet).

Peak heap is taken from the GC log, not from JFR: the log is already written by the runner,
requires no separate recording, and does not add a JFR thread to the hot
process. Lines of the form
`Pause Young ... 123M->45M(2048M)` are parsed; the "before" value is the used heap before
collection. For the window, only the tail of the file after the offset captured in
`windowStart()` is read.

Mock completion for scenarios with updates is now only by
`unique_replied == updates` (s3 — by `expectedSends`). Therefore duplicates
can no longer produce `completed=true` with `lost>0`.

### 8.2 New baseline metrics, s1b (5 000 updates)

> **SUPERSEDED (2026-12-04).** The table below was taken before the introduction of
> window-normalized metrics and before the final matrix. It is useful only as a
> history of the transition from `-Xms256m -Xmx1g` to `-Xms2g -Xmx2g`; do not take
> its numbers into the article. The current s1b numbers are in `runner/matrix-final.json` and
> `analysis/en/` (columns `throughput_window`, `cpu_us_per_event`,
> `gc_ms_per_1k_events`).

Medians of 3 runner runs (pinned, `-Xms2g -Xmx2g -XX:+UseG1GC`):

| Metric | Before (old report) | After | Comment |
|---|---:|---:|---|
| wall, ms | 497 | **305.7** | window from the first event, not from the start of polling |
| CPU, ms | **4 880** | **2 970** | −39%; window + pinning + 2g heap |
| CPU total from JVM startup, ms | — | 3 480 | new counter |
| heap peak, MiB | 151.4 | 156.0 (GC-log) | sampling gave 130.9 MiB |
| RSS peak, MiB | 335.5 | 284.7 | |
| GC count/time, ms | 3 / 6 | 2 / 5 | window |
| threads peak | 35 | 30 | |

The discrepancy with the previous 4 880 ms is explained by three factors: (1) the old
`cpu_ms` was counted from `Metrics.start()` to the end and included more
pre-first-event work; (2) the new run uses `-Xms2g -Xmx2g` instead of
`-Xms256m -Xmx1g`, hence less GC/heap growth; (3) the new run is
pinned to P-cores, without contention with the mock. `cpu_total_ms` (3 480)
shows that even the full CPU budget of the process is lower than the old
4 880 ms.

### 8.3 Warm-up: s1a, WARMUP=0 versus WARMUP=5000 (recalculation)

Baseline, 50 000 updates, 7 runs per configuration, `results/20261204-032043`.
The metrics window opens at event `WARMUP + 1`, so the cold run has
50 000 events in the window and the warm run has 45 000. Absolute `wall`
cannot be compared: the windows are of different lengths. The comparison is by
`throughput_window` (events/s),
`cpu_us_per_event` and `gc_ms_per_1k_events`:

| WARMUP | events in window | throughput_window, ev/s | CV | cpu_us/event | window CPU, ms | gc_ms/1k | wall, ms | wall CV | runs |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 0 | 50 000 | 44 225.5 | 1.3% | 41.40 | 2 070 | 0.080 | 1 130.6 | 1.3% | 7/7 |
| 5 000 | 45 000 | **46 479.2** | 0.6% | **35.11** | 1 580 | **0.044** | **968.2** | 0.6% | 7/7 |

Corrected conclusion: by **normalized throughput**, warm-up
gives **+5.1%** (44.2 → 46.5 thousand events/s), by **CPU per event −15.2%**
(41.4 → 35.1 µs), by **GC per 1k events −45%** (0.080 → 0.044 ms).
The absolute `wall` dropped by 14.4%, but this is mainly a consequence of the smaller window
(45 000 versus 50 000 events): the previous "−11.5% wall" from the old version
of this section was exactly the effect of the smaller window, not an 11.5% speedup.
The remainder is real JIT/GC warm-up: it shows up in `cpu_us_per_event` but
not in throughput, which is within 5%.

### 8.4 Tuned s2: THREADS=50 and virtual

> **N and WARMUP differ between naive and tuned.** In the final matrix,
> tuned s2 runs with `N=5000`, `WARMUP=500` (10%), while naive s2 runs with `N=1000`,
> `WARMUP=100`. What is compared is steady-state throughput
> (`throughput_window`), not absolute `wall`: the windows and the number of events are
> different. The table below is the old pilot at `N=1000`, `WARMUP=0`; it is
> kept only as history and is not the final comparison.

1 000 updates, `DB_DELAY_MS=50`, `CONCURRENCY=50`, 3 runs per row,
`lost=0`, `duplicates=0`:

| Bot | THREADS | DB_POOL | tput median, upd/s | wall median, ms | CV tput |
|---|---|---:|---:|---:|---:|
| TelegramBots | 50 | 50 | 815.7 | 1 087.7 | 0.6% |
| TelegramBots | virtual | 0 | **3 535.3** | 147.0 | 1.4% |
| pengrad | 50 | 50 | 882.5 | 1 083.6 | 0.6% |
| pengrad | virtual | 0 | **5 361.7** | 131.5 | 1.7% |
| baseline (for context) | 50 | 50 | 899.0 | 1 083.3 | — |
| baseline (for context) | virtual | 0 | 5 433–5 618 | 163–170 | — |

For `THREADS=50` the theoretical ceiling is `50 / 0.05 = 1 000` updates/s;
the actual 816–883 is 82–88% of the ceiling (the rest is the cost of 1 000
`sendMessage` and batch boundaries). Virtual threads with `DB_POOL=0` remove
the sleep limit but are bounded not by the 50 ms but by the cost of sending:
1 000 synchronous `sendMessage` take ~80–100 ms even at
`CONCURRENCY=200`, hence 3.5–5.4 thousand updates/s, not 20 thousand. If
`DB_POOL=50` is kept for virtual threads, you get ~850–925 updates/s — the same
bottleneck as with fixed 50.

Separately, regarding pengrad and sync sending with virtual threads: at
`CONCURRENCY=50` the mock sees `bot_opened=51` (50 send connections + one
long-poll) and `max_active=52` with the control request; at `CONCURRENCY=200` —
201/202. This confirms that `Semaphore(CONCURRENCY)` + `ConnectionPool`
really limit the sync path, unlike baseline virtual without a
limit: 722–841 bot connections. TelegramBots with `executeAsync().get()` gives
the same 51/52 through the Dispatcher.

### 8.5 Telebof: overhead of the recording filter

Microbenchmark: the same bot, s1a, 50 000 updates, `numThreads=2`, without
sends; 7 runs with `TELEBOF_FILTER=off` and 7 with `on`.

| Variant | wall median, ms | wall CV | CPU median, ms | CPU CV |
|---|---:|---:|---:|---:|
| filter off | 1 057.4 | 0.9% | 1 730 | 2.2% |
| filter on | 1 065.3 | 0.5% | 1 760 | 2.2% |
| difference | **+0.75%** | — | **+1.7%** | — |

That is, the recording filter (`IdentityHashMap` + reflection over
`Filter.update`) costs less than 1% wall and ~2% CPU on an s1a-like load.
In s1a it is now not used: trivial filters and
a local counter are registered; in s1b/s2 it remains for `update_id` correlation.

### 8.6 Runner: a series of 3×s1b for each bot

`python3 runner/runner.py run --matrix runner/matrix-acceptance.json`
(12 runs, a fresh mock and JVM for each, 3 s pause, pinning).
Artifacts: `results/20261204-030256/`.

| Bot | Valid | tput median, upd/s | wall median, ms | CPU median, ms | Invalid |
|---|---:|---:|---:|---:|---|
| baseline | 3/3 | 15 038 | 305.7 | 2 970 | 0 |
| TelegramBots | 3/3 | 6 301 | 656.0 | 2 390 | 0 |
| pengrad | 3/3 | 6 878 | 675.2 | 1 480 | 0 |
| Telebof naive | **0/3** | — | — | — | 3/3 (timeout, lost 21/35/412, dup 19/35/412) |

Result: 9/12 valid, 3/12 (25%) invalid; the entire share is Telebof naive.
Invalid runs are saved and marked `valid=false`; they are excluded from
performance statistics. The runner correctly marked the Telebof group
as `no valid` rather than "stable" with zero.

### 8.7 Telebof: separate experiments

**Update 2026-12-04:** JDK 25.0.5.1 is installed, the experiment is done.
`useVirtualThread(true)` on JDK 25 **does not hang** (JEP 491): s1a 50 000 —
3/3 valid, ~48 thousand updates/s; s1b N=5000 and s2 N=1000 complete but
remain invalid because of the `Request.Builder` race (lost 289–349 / dup
241–283 per 5000; lost 45–79 / dup 43–75 per 1000). That is, the hang is gone, but the
race remains. This is the full JDK 25 result.

30 runs of `numThreads=1` in s1b: 22/30 valid, 8/30 (26.7%)
invalid (4 — duplicates only, 4 — timeout with lost/errors).

### 8.8 Normalized metrics and final matrix

Since 2026-12-04 `bot-common/Metrics` writes `events_in_window`,
`sends_in_window`, `throughput_window`, `cpu_us_per_event`,
`gc_ms_per_1k_events` and `alloc_bytes_per_event` (via
`ThreadMXBean.getTotalThreadAllocatedBytes()`); `runner summarize`
aggregates the same quantities and compares groups by them, not by absolute
`wall`. For cold/warm and naive/tuned the windows are of different lengths, so the old
`wall` percentages are no longer used. `heap_peak`/`rss_peak` at
`-Xms2g -Xmx2g` remain only metadata; for memory, `alloc_bytes_per_event` is compared,
and the `mem256` mini-series records OOM with a separate
status.

The final matrix is `runner/matrix-final.json` (553 runs): s1a 50 000,
cold/warm; s1b `N=50000` and `N=5000` (Telebof: 5 and 30 runs), s2 naive
`N=1000, WARMUP=100`, tuned `N=500/2000/5000` with `WARMUP=10%`; s3
sync/async/tuned with 0/30 ms, runs=5; a separate `mem256` mini-series
(`-Xms256m -Xmx256m`) for s1b and s3 async d30.
The runner preflight requires the `performance` governor, the absence of extraneous
`java` processes, and writes temperature/frequency to the metadata. For Telebof
`summary.md` always marks rows `survivor-only (invalid X%)`.

### 8.9 Final series (2026-12-04)

Artifacts: `results/20261204-041344/` (`summary.md`, `summary.csv`,
`PROGRESS.md`) and `analysis/en/` and `analysis/ru/` (`CLAIMS.md`, `plots/`). The matrix is
`runner/matrix-final.json`, 553 runs: 492 valid, 61 invalid
(11.0%). All invalid are Telebof naive: s1b `tt1` 21/30 at N=5000 and 0/5
at N=50000, `tt2` 0/30 and 0/5; s2 naive 0/7. OOM was not recorded in any
series, including `mem256` (`-Xms256m -Xmx256m`). The runner's early exit
triggered in 59 runs. Among valid groups there are no groups with CV > 10%;
invalid groups are marked `no valid`/`unstable`.

**Update:** JDK 25 was installed later; Telebof virtual threads were checked
separately (see §8.7). s3 sync d0 on 5 000 sends —
cold start; in steady state (50 000, `WARMUP=5000`) TelegramBots 24.3 thousand
messages/s versus 28.8 thousand for pengrad. Analysis — `docs/S3_D0_ANALYSIS.md`.
