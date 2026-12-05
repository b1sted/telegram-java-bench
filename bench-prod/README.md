# bench-prod: production-like benchmark for w1..w5

`bench-prod` extends the original `bench/` harness with webhook servers, TLS,
HTTP/2, file transfer and 429 strategies. The runner orchestrates `prod-mock`
and the `webhook-*` / `prod-*` bots; the analysis module produces academic
plots and `CLAIMS.md`.

The scenarios are:

| Scenario | Path | What is measured |
|---|---|---|
| `w1` | webhook | webhook throughput and ACK health |
| `w2` | webhook | ACK latency, loss and duplicates |
| `w3` | outbound | HTTP/1.1 vs HTTPS/1.1 vs HTTPS/H2 |
| `w4` | webhook + files | `getFile`/download and `sendDocument` upload |
| `w5` | outbound | `none` / `reactive` / `proactive` 429 strategies |

## Requirements

- JDK 21 for the Gradle build. The runner uses `java` from `PATH` unless a
  matrix entry sets `jdk` (or `PROD_JAVA_HOME` is exported).
- Python 3.11+ for the runner. The analysis additionally needs
  `matplotlib`, `numpy` and `pandas`.
- Linux with `taskset` and the `performance` CPU governor for comparable
  absolute numbers. The runner refuses to start on another governor unless
  `--allow-powersave` is passed.

## Build

```bash
cd bench-prod
JAVA_HOME=/usr/lib/jvm/java-21-openjdk ./gradlew build installDist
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
JAVA_HOME=/usr/lib/jvm/java-21-openjdk ./gradlew :corpus-gen:installDist -q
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
written to `results/webhook-calibration/calibration.md`.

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

### Matrix fields

Common fields:

```json
{"bot": "baseline", "mode": "prod", "scenario": "w1",
 "threads": 16, "updates": 5000, "warmup": 500, "runs": 5}
```

- `bot`: `baseline`, `telegrambots`, `pengrad`, `telebof`. The runner selects
  `webhook-<bot>` for `w1`/`w2`/`w4` and `prod-<bot>` for `w3`/`w5`.
- `scenario`: `w1`..`w5`.
- `tls`, `http_protocol`: `h1` or `h2`. `h2` requires `tls: true`.
- `webhook_engine`: `javalin`, `tomcat`, `tomcat-vt`, `netty`. TelegramBots
  uses its own server; Telebof supports only Javalin.
- `webhook_ack_mode`: `sync`, `async`, `reply`.
- `webhook_concurrency`, `webhook_target_rps`, `secret_token`.
- `file_op`: `none`, `download`, `upload`; `file_size_bytes`, `file_mode`
  (`stream` or `bytes`).
- `rate_limit_mode`: `none`, `reactive`, `proactive`; `rate_global`,
  `rate_per_chat` (bot-side proactive buckets); `rate_limit_global_mock`,
  `rate_limit_per_chat_mock`, `rate_limit_burst`, `retry_after_sec`
  (mock-side 429 policy).
- `send_count`, `send_mode` (`sync`/`async`), `concurrency`, `db_pool`,
  `delay_ms`, `mock_send_delay_ms`, `java_opts`, `tag`, `jdk`,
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

### CPU isolation

The runner uses the same split as `bench/`: bot on P-cores `0-11`, mock and
runner on E-cores `12-19`, applied with `taskset` and `sched_setaffinity`.
A matrix can override the split with `cpu.bot` / `cpu.system`.

## Analysis

```bash
cd bench-prod
python3 analysis/analyze.py \
  --results results/<timestamp> \
  --out /tmp/prod-analysis-smoke
```

The analysis writes:

- `runs.csv`, `groups.csv`;
- `tables/reliability`, `tables/w1_w2`, `tables/w3`, `tables/w4`,
  `tables/w5`, `tables/claims`;
- `CLAIMS.md`, `summary.md`;
- `plots/w1_w2_webhook_throughput`, `plots/w2_ack_latency_p95`,
  `plots/w3_tls_h2_throughput`, `plots/w4_files_throughput`,
  `plots/w4_files_gc_memory`, `plots/w5_429_strategies` in
  `pdf`, `eps`, `svg` and 600 DPI `png`.

The style is the academic style from `bench/analysis`: serif fonts,
black-and-white-readable colors with hatches, IQR error bars, value labels
above the whiskers, and legends outside the plotting area so they do not
overlap data.
