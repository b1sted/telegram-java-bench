# bench-prod: production-like benchmark for w1..w5

> Русская версия: [README_RU.md](README_RU.md)

`bench-prod` extends the original [`bench/`](../bench/) harness with webhook
servers, TLS, HTTP/2, file transfer and 429 strategies. The runner orchestrates
`prod-mock` and the `webhook-*` / `prod-*` bots; the analysis module produces
academic plots and `CLAIMS.md`.

The published final matrix contains **689 runs, 654 valid** across four bots
(`baseline`, TelegramBots 10.4.0, pengrad 10.4.0, Telebof 2.3.0), four webhook
engines and the w1..w5 sweeps. The top-level [`README.md`](../README.md) puts
this series together with the long-polling benchmark.

The scenarios are:

| Scenario | Path | What is measured |
|---|---|---|
| `w1` | webhook | webhook throughput and ACK health |
| `w2` | webhook | ACK latency, loss and duplicates |
| `w3` | outbound | HTTP/1.1 vs HTTPS/1.1 vs HTTPS/H2 |
| `w4` | webhook + files | `getFile`/download and `sendDocument` upload |
| `w5` | outbound | `none` / `reactive` / `proactive` 429 strategies |

## Modules

| Module | Purpose |
|---|---|
| `prod-mock` | Netty mock with webhook pusher, TLS/ALPN, file endpoints and a global/per-chat 429 limiter |
| `prod-calibrate` | dummy webhook target for calibrating `WebhookPusher` |
| `prod-common` | shared webhook servers (Javalin, Tomcat, Netty), rate limiting, files, metrics |
| `webhook-baseline` | webhook bot on `java.net.http.HttpClient` + Jackson |
| `webhook-telegrambots` | webhook bot on TelegramBots 10.4.0 |
| `webhook-pengrad` | webhook bot on pengrad 10.4.0 |
| `webhook-telebof` | webhook bot on Telebof 2.3.0 (Javalin only) |
| `prod-baseline` | outbound bot on `java.net.http.HttpClient` + Jackson |
| `prod-telegrambots` | outbound bot on TelegramBots 10.4.0 |
| `prod-pengrad` | outbound bot on pengrad 10.4.0 |
| `prod-telebof` | outbound bot on Telebof 2.3.0 |
| `runner` | Python-stdlib runner, matrices and aggregation |
| `analysis` | tables, claims and publication plots (`en/`, `ru/`) |

## Requirements

- JDK 21 for the Gradle build. The runner uses `java` from `PATH` unless a
  matrix entry sets `jdk` (or `PROD_JAVA_HOME` is exported).
- Python 3.11+ for the runner. The analysis additionally needs
  `matplotlib`, `numpy` and `pandas`; pinned versions are in
  [`analysis/requirements.txt`](analysis/requirements.txt).
- Linux with `taskset` and the `performance` CPU governor for comparable
  absolute numbers. The runner refuses to start on another governor unless
  `--allow-powersave` is passed.
- The corpus generator from `../bench/` and the Gradle wrapper in this
  directory.

## Build

```bash
cd bench-prod
JAVA_HOME=/path/to/jdk-21 ./gradlew build installDist
```

This builds `prod-mock`, `prod-calibrate`, `prod-common`, the four webhook
bots and the four outbound bots.

## Certificates

The generated TLS material is ignored by git. Create a local CA, a server
certificate for `127.0.0.1`/`localhost`, and a PKCS#12 truststore:

```bash
cd bench-prod
scripts/gen-certs.sh
```

Default truststore password: `changeit` (override with `CERT_STORE_PASS`).
The runner adds these JVM options to the bot when `tls: true`:

```text
-Djavax.net.ssl.trustStore=certs/truststore.p12
-Djavax.net.ssl.trustStorePassword=changeit
-Djavax.net.ssl.trustStoreType=PKCS12
```

## Corpus

The mock needs a sequential JSONL corpus. Generate it with the existing
`bench/corpus-gen` module, writing into `bench-prod/corpus/`:

```bash
cd bench
JAVA_HOME=/path/to/jdk-21 ./gradlew :corpus-gen:installDist -q
mkdir -p ../bench-prod/corpus
corpus-gen/build/install/corpus-gen/bin/corpus-gen \
  --seed 42 --count 50000 --out ../bench-prod/corpus/corpus-50000.jsonl
```

Matrices use `corpus/corpus-50000.jsonl` relative to `bench-prod/`. The
runner also accepts `--corpus /path/to/corpus.jsonl`.

## Calibration

Calibrate the webhook pusher against the dummy target in `prod-calibrate` with
the same P/E-core split as the runner:

```bash
cd bench-prod
python3 runner/runner.py calibrate-webhook \
  --corpus corpus/corpus-50000.jsonl \
  --connections 128 --duration 10 --scenario-updates 50000
```

The mock runs on the E-cores (`12-19`) and the load generator on the P-cores
(`0-11`). Add `--tls` to calibrate the TLS/HTTP1.1 control path. Output is
written to `results/webhook-calibration/calibration.md` and, by default, to
`results/calibration-webhook.txt`.

`WebhookPusher` keeps a pool of `webhook_concurrency` HTTP/1.1 keep-alive
connections and never opens a connection per POST. On the reference host the
pusher reaches about 61k req/s at 16-128 connections against the dummy target,
so `w1`/`w2` measure the bot rather than the load generator. The final matrix
uses 64 connections for `w1`, 32 for `w2`, 10k updates and a 1k warm-up.

## Run

Fast smoke matrix (all w1..w5, one run per point):

```bash
cd bench-prod
python3 runner/runner.py run \
  --matrix runner/matrix-prod-smoke.json \
  --allow-powersave
```

Full article matrix (5 runs per point, engine/library/TLS/file/heap/429
sweeps):

```bash
python3 runner/runner.py run \
  --matrix runner/matrix-prod-final.json \
  --results results
```

Resume an interrupted series:

```bash
python3 runner/runner.py run \
  --matrix runner/matrix-prod-final.json --resume
```

Useful flags: `--only w3` (substring filter), `--no-pin`, `--allow-java`,
`--allow-powersave`, `--corpus`, `--pause`, `--redo-invalid`.

### Fixed pengrad build / `getFileStream()` (w4)

The published `pengrad` adapter is compiled against 10.4.0. To compare the
patched library's `getFileStream(File)` API without changing that baseline,
build a second install distribution with the fixed jar:

```bash
# 1. Build the fixed library jar (in the java-telegram-bot-api checkout)
(cd ~/src/java-telegram-bot-api && ./gradlew :library:jar)

# 2. Create prod-pengrad/build/install/prod-pengrad-fixed
cd bench-prod
./gradlew :prod-pengrad:installFixedDist
```

`installFixedDist` uses
`~/src/java-telegram-bot-api/library/build/libs/library.jar` by default.
Override it with `-PpengradFixedJar=/path/to/library.jar` or the
`PENGRAD_FIXED_JAR` environment variable.

The runner exposes the second distribution as the `pengrad-fixed` bot. Its
`file_mode` supports three download paths:

| `file_mode` | pengrad API |
|---|---|
| `bytes` | `getFileContent(File)` — full `byte[]` |
| `stream` | `getFullFilePath()` + a manual OkHttp streaming read |
| `stream-api` | `getFileStream(File)` — the patched streaming API |

The adapter is still compiled against 10.4.0, so `stream-api` looks up
`getFileStream(File)` reflectively; it fails fast with a clear message if the
jar in the distribution does not contain it.

Run the dedicated 20 MB comparison (baseline `pengrad` + fixed
`pengrad-fixed`, 3 runs per point):

```bash
python3 runner/runner.py run \
  --matrix runner/matrix-prod-w4-stream-api.json \
  --allow-powersave --allow-java
```

### Matrix fields

Common fields:

```json
{"bot": "baseline", "mode": "prod", "scenario": "w1",
 "threads": 16, "updates": 10000, "warmup": 1000,
 "webhook_concurrency": 64, "runs": 5}
```

- `bot`: `baseline`, `telegrambots`, `pengrad`, `pengrad-fixed`, `telebof`.
  The runner selects `webhook-<bot>` for `w1`/`w2` and `prod-<bot>` for
  `w3`/`w4`/`w5`.
- `scenario`: `w1`..`w5`.
- `tls`, `http_protocol`: `h1` or `h2`. `h2` requires `tls: true`.
- `webhook_engine`: `javalin`, `tomcat`, `tomcat-vt`, `netty`. TelegramBots
  uses its own server; Telebof supports only Javalin.
- `webhook_ack_mode`: `sync`, `async`, `reply`.
- `webhook_threads`: `same` (default, reuse `threads`), `default` (leave
  Javalin/Jetty's own pool untouched), or a positive integer.
- `webhook_concurrency`, `webhook_target_rps`, `secret_token`.
- `file_op`: `none`, `download`, `upload`; `file_size_bytes`, `file_mode`
  (`stream`, `bytes`, or `stream-api` for the patched pengrad build).
- `rate_limit_mode`: `none`, `reactive`, `proactive`; `rate_global`,
  `rate_per_chat` (bot-side proactive buckets); `rate_limit_global_mock`,
  `rate_limit_per_chat_mock`, `rate_limit_burst`,
  `rate_limit_burst_global`, `rate_limit_burst_per_chat`, `retry_after_sec`
  (mock-side 429 policy). The two new burst fields override the legacy
  `rate_limit_burst` separately for the global and per-chat buckets.
- `send_count`, `send_mode` (`sync`/`async`), `concurrency`,
  `max_requests_per_host` (optional OkHttp dispatcher override),
  `db_pool`, `delay_ms`, `mock_send_delay_ms`, `java_opts`, `tag`, `jdk`,
  `timeout_sec`, `timeout_factor`.

The runner writes `results/<timestamp>/<run-name>/run.json` plus `metrics.json`,
`gc.log`, `dump.csv`, `bot.log` and `mock.log`. `matrix.json`, `host.json` and
`PROGRESS.md` are stored at the series root.

### Validity rules

- `w1`: `webhook_errors == 0`, `webhook_non_200 == 0`,
  `webhook_ack_ok == updates`, `errors == 0`, exit code 0.
- `w2`: the w1 checks plus `lost == 0`, `duplicates == 0`,
  `unique_replied == updates`.
- `w3`: `send_messages == send_count`, `errors == 0`, completed, exit code 0,
  and the expected HTTP version (`HTTP/2` for `h2`, otherwise `HTTP/1.1`)
  dominates `stats.requests.http_versions`.
- `w4`: `errors == 0`, completed, exit code 0, and
  `bytes_downloaded`/`bytes_uploaded` equals `file_size_bytes * updates`.
- `w5`: `reactive`/`proactive` require `send_messages == send_count` and
  `errors == 0`. `none` is kept as a valid diagnostic of the loss level; its
  `loss`, `rate_limited_429` and delivered count are recorded without failing
  the series.

Invalid runs are saved with `valid: false` and `invalid_reasons`, and are
excluded from performance statistics by the analysis.

### Preflight notes

- `w3` uses 20k sends and a 2k warm-up for `delay=0`, and 10k sends with a 1k
  warm-up for `delay=30 ms`, at concurrency 5 and 64. The earlier 2.6k msg/s
  HTTPS/H2 point was mostly cold start: with the larger window the same client
  reaches about 13k msg/s. H2 remains slower than HTTP/1.1 because both
  `java.net.http.HttpClient` and OkHttp multiplex all streams over one TLS
  connection, which is serviced by one Netty event loop; it is a real
  single-connection limit, not a missing flow-control window. The mock now
  advertises a 1 MiB stream window, 1024 concurrent streams and a 64 KiB
  header list, and counts H2 connections correctly.
- `w4` downloads run with 32 handler threads for 100 KB/5 MB and 16 threads
  for 20 MB, so `bytes` and `stream` overlap instead of running one file at a
  time. At 20 MB this makes `bytes` peak near the 512 MiB heap and produce
  visible GC pressure, while `stream` stays small.
- Telebof 2.3.0 is expected to lose or duplicate updates under a
  multithreaded webhook (upstream race #21). The runner caps `telebof` webhook
  timeouts at 90 s (`w1`/`w2`) or 120 s (`w4`) and adds
  `telebof_race_expected` to `invalid_reasons`, so these points do not sit on
  the generic 5-minute timeout.

### CPU isolation

The runner uses the same split as `bench/`: bot on P-cores `0-11`, mock and
runner on E-cores `12-19`, applied with `taskset` and `sched_setaffinity`.
A matrix can override the split with `cpu.bot` / `cpu.system`.

## Results and evidence

The published series is `results/20261205-144354` (689 runs, 654 valid, 148
groups). `main` keeps:

- `results/20261205-144354/{summary.md,matrix.json,host.json}`;
- raw `results/20261205-144354/*/run.json` for all 689 runs;
- the generated tables and plots in `analysis/en/` and `analysis/ru/`;
- the final and smoke matrices in `runner/`.

Per-run `bot.log`, `mock.log`, `gc.log`, `dump.csv`, `metrics.json` and the
early smoke/diagnostic series are stored in the
[`review/full-evidence`](https://github.com/b1sted/telegram-java-bench/tree/review/full-evidence)
branch. The calibration summaries stay in `results/`. See
[`results/README.md`](results/README.md) for the series map and
[`EVIDENCE.md`](../EVIDENCE.md) for the review-only series, their matrices,
run counts and reproduction commands.

## Analysis

```bash
cd bench-prod
python3 -m pip install -r analysis/requirements.txt
python3 analysis/analyze.py \
  --results results/<timestamp> \
  --out analysis/en --lang en
python3 analysis/analyze.py \
  --results results/<timestamp> \
  --out analysis/ru --lang ru
```

The analysis reads `*/run.json` below the results directory. If those files are
absent, it reuses the `runs.csv` written by an earlier pass from the `--out`
directory, so the published tables and plots can be rebuilt from `main` even
without the raw logs. Each command rewrites `runs.csv`, `groups.csv`,
`tables/` and `plots/` inside `analysis/en/` or `analysis/ru/`.

The analysis writes, per language:

- `runs.csv`, `groups.csv`;
- `tables/reliability`, `tables/w1_w2`, `tables/w3`, `tables/w4`,
  `tables/w5`, `tables/claims`;
- `CLAIMS.md`, `summary.md`;
- `plots/w1_w2_webhook_throughput`, `plots/w2_ack_latency_p95`,
  `plots/w3_tls_h2_throughput`, `plots/w4_files_throughput`,
  `plots/w4_files_gc_memory`, `plots/w4_files_20mb_by_bot_throughput`,
  `plots/w4_files_20mb_by_bot_memory`, `plots/w5_429_strategies` in
  `pdf`, `eps`, `svg` and 600 DPI `png`.

`--lang` applies to the plots, Markdown table headers, `CLAIMS.md` and
`summary.md`. The CSV files keep canonical English column names; the localized
claim text is written to `tables/claims.csv` too.

The style is the academic style from `bench/analysis`: serif fonts,
black-and-white-readable colors with hatches, IQR error bars, value labels
above the whiskers, and legends outside the plotting area so they do not
overlap data.
