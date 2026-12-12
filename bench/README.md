# Benchmark harness

> Русская версия: [README_RU.md](README_RU.md)

Benchmark harness for Java Telegram Bot API libraries:
TelegramBots 10.4.0, pengrad/java-telegram-bot-api 10.4.0, Telebof 2.3.0.

This repository contains a corpus generator, validators, a mock server,
a calibration utility, a Telebof race reproduction module, and benchmark bots.
The runner and analysis are not included as separate modules; acceptance
results and analysis are in `docs/BOTS_REPORT.md` and `docs/TELEBOF_RACE.md`.
See [`docs/README.md`](docs/README.md) for the full documentation index.

The companion production-like harness (webhook, TLS/HTTP2, files and HTTP 429)
lives in [`../bench-prod/`](../bench-prod/README.md).

## Modules

| Module | Purpose |
|---|---|
| `corpus-gen` | deterministic generator of `corpus-<N>.jsonl` + `.meta.json` |
| `corpus-validate-common` | shared validation scaffold (Gson reference + neutral view models) |
| `corpus-validate-telegrambots` | `validate` for TelegramBots / Jackson 3 |
| `corpus-validate-pengrad` | `validate` for pengrad / Gson |
| `corpus-validate-telebof` | `validate` for Telebof / Gson |
| `mock-server` | Netty Bot API + control API + metrics |
| `mock-calibrate` | external load generator for mock server calibration |
| `repro-telebof-race` | minimal reproduction of the `Request.Builder` race in Telebof 2.3.0 |
| `bot-common` | shared `UpdateView`, handler, env config, metrics, shutdown |
| `bot-baseline` | baseline on `java.net.http.HttpClient` + Jackson |
| `bot-telegrambots` | naive bot on TelegramBots 10.4.0 |
| `bot-pengrad` | naive bot on pengrad 10.4.0 |
| `bot-telebof` | naive/tuned bot on Telebof 2.3.0 |
| `runner` | Python-stdlib runner for the run matrix and aggregation (`docs/RUNNER.md`) |

## Requirements

- JDK 21 (`options.release = 21`). Gradle 8.13 must run on JDK 21 too; set
  `JAVA_HOME` if your default JDK is newer.
- Linux with native epoll (automatic fallback to NIO if unavailable).
- Gradle wrapper 8.13 is already in the repository.
- Library versions are pinned exactly. Other dependency versions are
  stable releases (Netty 4.1.115.Final, HdrHistogram 2.1.12,
  JUnit 5.11.4, Gson 2.11.0).

## Build

```bash
cd bench
./gradlew build
```

`build` compiles all modules and runs the unit tests of `corpus-gen` and
`mock-server`.

## Corpus generation

```bash
./gradlew :corpus-gen:installDist
corpus-gen/build/install/corpus-gen/bin/corpus-gen \
  --seed 42 --count 50000 --out corpus/corpus-50000.jsonl
```

CLI:

| Option | Default | Meaning |
|---|---:|---|
| `--seed` | `42` | seed for `java.util.Random` |
| `--count` | `50000` | number of updates |
| `--out` | `corpus-<N>.jsonl` | path to the JSONL |
| `--share-message` | `0.60` | share of regular `message` |
| `--share-reply` | `0.15` | share of `message` with `reply_to_message` |
| `--share-callback` | `0.10` | share of `callback_query` |
| `--share-command` | `0.10` | share of commands `/cmd1..20` |
| `--share-edited` | `0.05` | share of `edited_message` |
| `--profile` | `full` | `full` or `messages` (top-level `message` only; convenient for smoke bots) |

Metadata is written alongside: `corpus-50000.meta.json`. It includes seed,
count, file SHA-256, `sizeBytes`, `avgBytes`, `p50Bytes`, `p95Bytes`,
`maxBytes`, the distribution by type, and the total number of entities and commands.

### Corpus format

- One Bot API `Update` per line, no pretty-printing.
- `update_id` starts at `1_000_000` and strictly increases without gaps.
- Text is 300–4000 characters (except short commands); Latin, Cyrillic,
  emoji (surrogate pairs), newlines.
- `entities[].offset/length` are in UTF-16 code units, as in Telegram.
- About 5000 chats: positive `chat.id` for private, negative for
  group/supergroup. The distribution across chats is Zipf-like.
- `from.id` comes from ~5000 users.
- Only Bot API schema fields; no unknown fields.
- The text of regular messages starts with `u<update_id>:`. Commands look like
  `/cmdN u<update_id>: ...`, so that a smoke bot that echoes the text
  preserves the correlation prefix.

Determinism is verified by a test: two runs with the same seed produce the
same SHA-256.

## Validation

```bash
./gradlew validateAll -Pcorpus=corpus/corpus-50000.jsonl
# or individually:
./gradlew :corpus-validate-telegrambots:validate -Pcorpus=corpus/corpus-50000.jsonl
./gradlew :corpus-validate-pengrad:validate      -Pcorpus=corpus/corpus-50000.jsonl
./gradlew :corpus-validate-telebof:validate      -Pcorpus=corpus/corpus-50000.jsonl
```

Each task:

- reads every line and deserializes it with its library's model;
- compares the number of updates with the number of lines;
- on a sample (1000 by default) independently parses the JSON with Gson and checks
  `update_id`, text length, number of entities, and the presence and content of
  `reply_to_message` / `callback_query`;
- prints a table row
  `library × updates × errors × deserialize_ms × total_ms × sample_errors`
  and `VALIDATE_ROW ...` for machine collection.

The task fails if there are deserialization errors or sample mismatches.

## Mock server

```bash
./gradlew :mock-server:installDist
mock-server/build/install/mock-server/bin/mock-server \
  --port=8080 \
  --corpus=corpus/corpus-50000.jsonl \
  --event-loops=4 \
  --hold-max-seconds=1
```

CLI/env:

| CLI | Env | Default |
|---|---|---:|
| `--port` | `MOCK_PORT` | `8080` |
| `--corpus` | `MOCK_CORPUS` | `corpus/corpus-50000.jsonl` |
| `--event-loops` | `MOCK_EVENT_LOOPS` | `4` |
| `--hold-max-seconds` | `MOCK_HOLD_MAX_SECONDS` | `0` (no limit) |
| `--host` | `MOCK_HOST` | `0.0.0.0` |

`MOCK_DEBUG=1` enables a diagnostic request log (do not use it on
load runs).

Mock:

- loads the JSONL into `byte[][]` at startup;
- assembles the `getUpdates` response via `CompositeByteBuf` from pre-built bytes,
  without re-serialization;
- uses epoll on Linux, NIO otherwise;
- makes no `Thread.sleep` or blocking calls in the event loop; `sendMessage`
  and long-poll delays are event-loop timers.

### Bot API

Path: `POST /bot<token>/<method>`, method case-insensitive.
Both `application/json` and `application/x-www-form-urlencoded` are supported.

| Method | Response |
|---|---|
| `getMe` | `{"ok":true,"result":{User}}` |
| `deleteWebhook`, `setWebhook`, `setMyCommands`, `deleteMyCommands`, `setMyDescription`, `setMyName`, `setMyProfilePhoto`, `setChatMenuButton` | `{"ok":true,"result":true}` |
| `getUpdates` | `{"ok":true,"result":[Update,...]}` |
| `sendMessage` | a valid `Message` echoing `chat_id`/`text` |
| unknown method | HTTP 404 `{"ok":false,"error_code":404,"description":"Not Found"}` |
| request parse error | HTTP 400 in Telegram format, `protocolErrors++` |

`getUpdates` semantics:

- `offset` acknowledges all updates with `update_id < offset`;
- `offset=-1` → empty result, state unchanged;
- `limit` — default 100, maximum 100;
- `timeout` — long polling: if no updates are available, the request is held until
  `min(timeout, --hold-max-seconds)` and returns an empty array; when
  data appears (scenario change), pending requests are woken up;
- after the scenario completes, empty `getUpdates` requests respond immediately.

`sendMessage`:

- `sendMessageDelayMs` — response delay via an event-loop timer;
- `retryAfterRatio` — share of requests that receive HTTP 429 with
  `parameters.retry_after`;
- `message_id` grows monotonically;
- `date` — current Unix second;
- `chat.type` — `private` for `id >= 0`, otherwise `group`.

Correlation: the mock looks for `u<update_id>:` in the first 64 characters of the
`sendMessage` text. Regular messages start with this prefix; commands look
like `/cmdN u<id>: ...`. If there is no prefix, the response is counted as a generic
`sendMessage` (scenario s3).

### Control API

All responses are JSON. Control requests are not included in `requests.by_method` and are not
counted as Bot API traffic.

```bash
# reset state and metrics
curl -X POST http://127.0.0.1:8080/_control/reset

# scenario s1: serve the first 50000 updates
# warmupUpdates excludes the first N update_ids from throughput and latency
curl -X POST http://127.0.0.1:8080/_control/scenario \
  -H 'Content-Type: application/json' \
  -d '{"name":"s1","updates":50000,"expectedSends":50000,"warmupUpdates":5000,"holdMaxSeconds":1}'

# scenario s3: no updates, wait for 2000 sendMessage
curl -X POST http://127.0.0.1:8080/_control/scenario \
  -H 'Content-Type: application/json' \
  -d '{"name":"s3","updates":0,"expectedSends":2000,"holdMaxSeconds":1}'

# current metrics
curl http://127.0.0.1:8080/_control/stats

# blocking wait for completion (returns completed=false on timeout)
curl 'http://127.0.0.1:8080/_control/await?timeoutSec=60'

# variant without sendMessage: the bot reports how many it handled
curl -X POST http://127.0.0.1:8080/_control/done \
  -H 'Content-Type: application/json' -d '{"handled":50000}'

# detailed CSV log
curl 'http://127.0.0.1:8080/_control/dump?path=/tmp/run.csv'
```

A scenario completes when:

- all `updates` received at least one unique correlated reply
  (`unique_replied == updates`), or
- for s3 (no updates) `expectedSends` successful `sendMessage` calls have been
  accumulated, or
- `/_control/done` is received.

For scenarios with updates, `expectedSends` no longer completes the run:
otherwise duplicates could produce `completed=true` with `lost>0`. `warmupUpdates`
excludes the first N `update_id`s from the `window_*` throughput and from the latency
histogram; counts (`unique_replied`, `lost`, `duplicates`) still
include the warm-up.

`/_control/dump` writes CSV:

```text
update_id,t_delivered_ns,t_first_reply_ns,deliveries,replies
```

Times are nanoseconds relative to the start of the run; `-1` means "the event
did not occur".

### Metrics

`/_control/stats` contains:

- `counts`: `updates`, `delivered_unique`, `unique_replied`, `lost`,
  `duplicates`, `redeliveries`, `updates_redelivered`, `send_messages`,
  `send_attempts`, `uncorrelated_sends`, `done_handled`;
- `time`: first/last delivery, first/last reply, durations,
  throughput over the intervals `[first delivery, last reply]` and
  `[first delivery, last delivery]`;
- `latency_ns` / `latency_ms`: HdrHistogram p50/p90/p95/p99/max;
- `requests`: total, by method, by path case (`lower/upper/mixed`),
  `protocol_errors`, HTTP versions;
- `connections`: `opened`, `bot_opened`, `active`, `max_active`,
  `max_in_flight`, `requests_per_connection`,
  `bot_requests_per_connection`;
- `bytes`: in/out;
- `server`: transport, event loops, port, corpus, base update id.

All times use the mock's `System.nanoTime()`.

## Calibration

```bash
./gradlew :mock-calibrate:installDist
# the mock is already running, e.g. on 18080
mock-calibrate/build/install/mock-calibrate/bin/mock-calibrate \
  --url=http://127.0.0.1:18080 --mode=sendMessage \
  --connections=128 --duration=10 --warmup=2 --mock-pid=<pid>

mock-calibrate/build/install/mock-calibrate/bin/mock-calibrate \
  --url=http://127.0.0.1:18080 --mode=getUpdates \
  --connections=128 --duration=10 --warmup=2 --mock-pid=<pid>
```

Or with a single command:

```bash
scripts/calibrate.sh
```

`getUpdates` calibration uses `offset=0&limit=100&timeout=0`, so the
response always contains the first 100 updates. RPS is multiplied by 100 to
estimate "updates/s".

## Smoke acceptance

```bash
scripts/generate-corpora.sh
scripts/acceptance-smoke.sh
```

The script builds `smoke/`, starts the mock on 8080, and runs:

- startup of all three libraries;
- `handler200`;
- `async2000` with `sendMessageDelayMs=20`;
- s1 on 50,000 message-only updates with TelegramBots (`mode=custom`,
  `threads=128`).

Detailed results are in `docs/MOCK_REPORT.md`.

## Bots

```bash
./gradlew :bot-baseline:installDist :bot-telegrambots:installDist \
          :bot-pengrad:installDist :bot-telebof:installDist \
          :repro-telebof-race:installDist
```

Bots read configuration from env (`MOCK_URL`, `TOKEN`, `SCENARIO`,
`DB_DELAY_MS`, `EXPECTED`, `SEND_COUNT`, `SEND_MODE`, `MODE`, `THREADS`,
`EXECUTOR`, `CONCURRENCY`, `DB_POOL`, `WARMUP`, `METRICS_OUT`) and
use the shared `bot-common` handler. `MODE=tuned` for TelegramBots,
pengrad, and the baseline is described in `docs/TUNING_RULES.md`; Telebof tuned is
`numThreads=1` with `tuned_supported=false`. Acceptance, bot × scenario tables,
JVM metrics, and discrepancies are in `docs/BOTS_REPORT.md`.
The Telebof race reproduction and mitigation are in `docs/TELEBOF_RACE.md`.

## Telebof race reproduction

```bash
scripts/repro-telebof-race.sh [output-dir]
```

The script runs 20,000 `sendMessage` calls on 2/4/16 threads (send-only,
dense polling, and 2 s long polling) for Telebof, pengrad, and TelegramBots.
By default it writes logs and `results.txt` under
`results/repro-telebof-race/<timestamp>/`; this repository keeps only summaries,
and the raw per-run artifacts are not stored in git. Numbers vary from run
to run; the article uses a range, see `docs/TELEBOF_RACE.md` §3.4.

## Limitations

- Smoke applications from `smoke/` handle only top-level `message`;
  therefore the `messages` profile is used for them. The full mixed corpus
  is checked by the validators.
- `callback_query` and `edited_message` are ignored by the smoke bots; a
  lossless s1 on a mixed corpus requires a bot that handles them.
- Telebof 2.3.0 has a race in `Api.Request.Builder` under concurrent
  `sendMessage`: even 2 threads can duplicate/lose text. This is
  a library issue; the reproduction, numbers, and mitigation are in
  `docs/TELEBOF_RACE.md`, and the bot results are in `docs/BOTS_REPORT.md`.
- The mock does not generate new updates during a run; "data appearing"
  is implemented via a scenario change/reset.
- HTTP/1.1, no TLS; HTTP/2 is not negotiated.
