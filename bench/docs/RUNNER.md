# Runner: reproducible run series

> Русская версия: [RUNNER_RU.md](RUNNER_RU.md)

Date: 2026-12-04. Module: `runner/runner.py` (Python 3, stdlib only).

Python was chosen because the task is process orchestration and
JSON/CSV processing; the stdlib `subprocess`/`json`/`statistics` provides this without dependencies
and without a separate JVM that would compete with the bot for CPU. Java would give
typing, but would require another process and a build.

## 1. Running

```bash
cd bench
./gradlew :mock-server:installDist :mock-calibrate:installDist \
          :bot-baseline:installDist :bot-telegrambots:installDist \
          :bot-pengrad:installDist :bot-telebof:installDist

python3 runner/runner.py run --matrix runner/matrix-acceptance.json
python3 runner/runner.py summarize --results results/<timestamp>
python3 runner/runner.py calibrate --cpus-system 12-19 --cpus-load 0-11
```

`runner/matrix.json` is an example of a full matrix (all scenarios from
`docs/BOTS_REPORT.md` + a sweep of `THREADS ∈ {1,10,50,200,virtual}` for tuned
TelegramBots/pengrad/baseline). `runner/matrix-acceptance.json` is a short
series of 3×s1b for each bot. `runner/matrix-final.json` is the final
matrix for the article (553 runs: s1a cold/warm; s1b N=50000/5000; s2 naive
N=1000 and tuned N=500/2000/5000; s3 0/30 ms; DB_POOL=20; a mini-series
`mem256` with `-Xms256m -Xmx256m`).

Additional matrices: `matrix-jdk25-telebof-virtual.json` (JDK 25),
`matrix-memlimits.json` (s1b N=50000, WARMUP=0, `-Xms=-Xmx`
256m/512m/1g, 3 bots × 3 heap × 5 runs),
`matrix-s3-sync-d0-50k-w5000.json`, `matrix-s3-async-d0-50k.json`,
`matrix-s3-tb-direct-50k.json`, `matrix-s3-okhttp5-50k.json` (s3 d0
analysis). Each published series also keeps a copy of its matrix in
`results/<timestamp>/matrix.json`.

Matrix entry:

```json
{"bot":"telegrambots","mode":"tuned","scenario":"s2",
 "threads":50,"concurrency":50,"db_pool":50,"delay_ms":50,
 "updates":1000,"warmup":0,"runs":3}
```

`delay_ms` is `DB_DELAY_MS` for s1/s2; for s3 the mock server delay is set by a
separate field `mock_send_delay_ms`. `threads` can be a number or
`"virtual"`. For Telebof, `telebof_num_threads` sets `numThreads`, and
`telebof_virtual: true` enables `TELEBOF_VIRTUAL=true` (only outside
`MODE=tuned`). `telegrambots_direct_dispatcher: true` is a diagnostic
mode: `AsyncCall` runs on the calling thread to measure the contribution of the
dispatcher hop in s3 d0; it is not part of the main matrix. The `jdk` field
overrides the JDK for the bot; to have the mock server run on the same JDK,
start the runner with the required `JAVA_HOME`/`PATH`.

## 2. What each run does

1. A free port, a fresh mock server process, `POST /_control/reset`,
   `POST /_control/scenario` with `updates`, `expectedSends`,
   `sendMessageDelayMs`, `holdMaxSeconds`, `warmupUpdates`.
2. A fresh JVM from `installDist`; entry env (`SCENARIO`, `EXPECTED`,
   `THREADS`, `CONCURRENCY`, `DB_POOL`, `WARMUP`, `MODE`, ...).
   `JAVA_OPTS`: `-Xms2g -Xmx2g -XX:+UseG1GC` +
   `-Xlog:gc*:file=<run>/gc.log`.
3. `GET /_control/await?timeoutSec=<expected×3>` is polled once per second.
   If the bot process has exited but the mock server has not finished within the next 5 s,
   the run is closed as invalid with the reason
   `bot_exited_mock_incomplete` (the full timeout remains for the case where
   the bot is still alive). On a full timeout, the bot and mock server are killed and the run
   is marked `timeout`.
4. Collection: `/_control/stats`, `/_control/dump`, `METRICS_OUT`, exit code,
   `gc.log`, JDK/library/git versions, host metadata.
5. Validity:
   - s1a: `handled == expected`, `errors == 0`, `completed`, `exit == 0`;
   - s1b/s2: `lost == 0 && duplicates == 0 && errors == 0 && completed &&
     exit == 0`;
   - s3: `send_messages == send_count && errors == 0 && completed &&
     exit == 0`.
   Invalid runs are saved but excluded from performance
   statistics; their share is counted separately.
6. A pause (3 s by default) and `pgrep` for leftover processes.

Result: `results/<timestamp>/<bot>-<mode>-<scenario>-t<threads>-c<conc>-p<db_pool>-w<warmup>-n<updates>[-tt<telebof_num_threads>][-f<filter>][-sc<send_count>-sm<send_mode>-sd<delay>][-<tag>]-<n>/`
with `run.json`, `metrics.json`, `gc.log`, `dump.csv`, `bot.log`, `mock.log`.
The parameters in the name are needed so that the `THREADS=1/10/50/200/virtual` sweep, different
N/warmup, `telebof_num_threads`, and s3 delays do not overwrite runs.

## 3. Aggregation

`runner summarize` groups by
`(bot, mode, scenario, threads, concurrency, db_pool, delay, updates, warmup,
filter, send_mode, send_delay, send_count, tag, jdk)` and, on valid runs,
computes median, p95, min/max, IQR, and CV; separately — `runs_valid/runs_total`
and `invalid_fraction`. It writes `summary.csv` and `summary.md`.

Comparison is based on window-normalized values, which are written by both
`bot-common/Metrics` and `runner summarize`:

- `events_in_window` (`updates_in_window`) — number of events after `WARMUP`;
  for s3, `sends_in_window` is shown alongside;
- `throughput_window` — `events_in_window / wall` (events/s);
- `cpu_us_per_event` — window `cpu_ms` / `events_in_window`, µs;
- `gc_ms_per_1k_events` — window `gc_time_ms` / `events_in_window` × 1000;
- `alloc_bytes_per_event` — delta of `com.sun.management.ThreadMXBean
  .getTotalThreadAllocatedBytes()` over the window / `events_in_window`.
  `alloc_source` = `threadmxbean` (or `unavailable` if the JVM does not
  support it). This is the only source for comparing allocations:
  `heap_peak`/`rss_peak` with `-Xms2g -Xmx2g` remain in `run.json`/CSV as
  metadata and are not used for comparing libraries.

Absolute `wall` remains in the table for diagnostics but is not a
comparison metric: cold/warm and naive/tuned have windows of different lengths.
A group is marked `unstable` if the CV of `throughput_window` or wall > 10%.
For Telebof, `summary.md` always says `survivor-only (invalid X%)`:
statistics are computed only on valid runs, and the invalid share
is shown alongside.

### s3 plateau and memory

For s3 with `mock_send_delay_ms=30` and `CONCURRENCY>0`, `summary.md` computes
`ratio = throughput_window / (CONCURRENCY / 0.03)`; `< 0.8` is marked
`ramp-limited`. A separate table `## s3 plateau check` shows the
actual and ideal throughput.

A matrix entry can override `java_opts` (the `java_opts` field) and
receive a `tag` for the run name. The mini-series `mem256` uses
`-Xms256m -Xmx256m -XX:+UseG1GC` and the tag `mem256`; OOM is recorded in
`run.json` as `oom=true` and `status="oom"` (otherwise `status="ok"` or
`"invalid"`). `summary.md` has an `OOM` column.

The `matrix-memlimits.json` series extends this to `-Xms=-Xmx ∈ {256m, 512m,
1g}`. `run.json` additionally records:

- `oom_threads` / `oom_messages` — thread(s) and text of `OutOfMemoryError`
  (from `Exception in thread "..."` or the slf4j prefix `[thread]`);
- `gc_log` — number and total time of pause lines, `after_gc_max/last/
  median`, last `Old regions`, `mixed_or_full`;
- `partial_metrics` — the mock server window if `metrics.json` was not written
  (e.g., OOM; marked `†` in the report);
- `heap_mib` — effective `-Xmx` (the last `-Xmx` in `java_opts`).

On OOM, the runner waits 5 s, then stops the run so that a thread that died
in the library does not burn the full timeout. Aggregation of the series —
`python3 analysis/mem_limits.py --results <dir> --out docs/MEM_LIMITS.md`.

### Preflight before a series

`runner run` checks before the first run:

1. all CPUs are in the `performance` governor; otherwise it stops with an error
   (bypass — `--allow-powersave`);
2. there are no extraneous `java` processes (e.g., a Gradle daemon); otherwise
   it stops with the hint `./gradlew --stop` (bypass — `--allow-java`);
3. temperature and current frequency are read from `/sys/class/thermal` and
   `/sys/devices/system/cpu/*/cpufreq/scaling_cur_freq` and written to
   `host.json` and to the `sensors` of each `run.json`.

All preflight facts (governor, JDK version, number of logical CPUs on bot/mock,
extraneous `java`, presence of `JAVA_HOME_25`) are appended to
`PROGRESS.md` before the first run.

### JDK 25

If `JAVA_HOME_25` is set, the runner copies the path into `matrix.json` (the
`jdk` field), starts the bot with that `JAVA_HOME`/`PATH`, and writes the JDK version to
`jdk` in each `run.json`. A matrix entry can override the JDK with the field
`"jdk": "/path/to/jdk"`. Without `JAVA_HOME_25`, the JDK from `PATH` is used
(currently 21.0.13.1).

### Progress and resume

Each run appends a line to `results/<ts>/PROGRESS.md`. An interrupted
series can be resumed:

```bash
python3 runner/runner.py run --matrix runner/matrix-final.json --resume
# or explicitly:
python3 runner/runner.py run --matrix runner/matrix-final.json \
  --resume --run-dir results/<ts>
```

`--resume` takes the latest directory with `matrix.json` (or `--run-dir`) and
skips runs that already have `run.json`. `--redo-invalid` restarts only invalid ones.
Run names include `updates`, `warmup`, `telebof_num_threads`, and for s3 —
`send_count`, `send_mode`, `mock_send_delay_ms`, so a sweep over N/delay does not overwrite neighboring
entries.

## 4. CPU isolation

`lscpu --extended` on the host (i5-14600KF, 20 logical CPUs):

| CPU | Type | CORE | MAXMHZ |
|---|---|---|---:|
| 0–11 | P-cores, 6 physical × SMT | 0–5 | 5300 |
| 12–19 | E-cores, 8 physical | 6–13 | 4000 |

Runner layout:

- bot: `0-11` (all logical P-core threads, including SMT);
- mock server and the runner itself: `12-19` (E-cores);
- `taskset -c` is applied to the mock server and the bot; the runner additionally
  does `sched_setaffinity` to the E-cores.

This is a compromise: P-cores give the bot maximum frequency, E-cores remain for the
mock server. With `THREADS=200`, 12 logical P-CPUs is a deliberate limitation
that is visible in the metrics.

### Mock server calibration under pinning

`MOCK_CPUS=12-19 LOAD_CPUS=0-11 scripts/calibrate.sh` (128 connections,
10 s after 2 s warm-up, 4 event loops, epoll):

| Mode | RPS | Updates/s | p50, ms | p99, ms | Errors |
|---|---:|---:|---:|---:|---:|
| `sendMessage` | **149 210.9** | — | 0.602 | 5.702 | 0 |
| `getUpdates` limit=100 | **27 359.6** | **2 735 959** | 4.461 | 11.174 | 0 |

For comparison: the fastest bot in the series is baseline s1a, ~50 000
updates/s (50 000 in ~1 s). The mock server delivers ~2.74M updates/s, i.e.
**≥ 50×**; the requirement of ≥10× is met with headroom. `sendMessage` 149k/s
versus ~5–7k/s for tuned bots in s2 — also >20×.

### Governor

The runner does not switch the governor itself (root is required), but before a series it requires
`performance` on all CPUs and stops if this is not the case. The bypass for
debug runs is `--allow-powersave`; then `host.json` keeps
`governor_warning`, and the absolute numbers of the series are not comparable with the reference ones.
On the current host the governor is `performance` (checked by preflight).
Temperature/frequency are written to `host.json` and `run.json` (`sensors`).

## 5. Limitations

- One host, localhost, HTTP/1.1, no TLS.
- Mock server and bot are separate processes but share the CPU socket; pinning reduces
  but does not eliminate the influence of JIT/GC and background processes.
- `expected_seconds` is an estimate, not an exact prediction; the timeout
  only triggers on clearly anomalous runs.
- `summary` does not filter by timestamp: specify a specific
  `results/<timestamp>` directory.

## 6. Runner acceptance

The `runner/matrix-acceptance.json` series (3×s1b per bot) was executed with one
command, without manual steps. Results: `results/20261204-030256/`.

| Bot | valid/total | tput median | wall median | CPU median |
|---|---:|---:|---:|---:|
| baseline | 3/3 | 15 038 upd/s | 305.7 ms | 2 970 ms |
| TelegramBots | 3/3 | 6 301 upd/s | 656.0 ms | 2 390 ms |
| pengrad | 3/3 | 6 878 upd/s | 675.2 ms | 1 480 ms |
| Telebof naive | 0/3 | — | — | — |

In total 9/12 valid, 3/12 (25%) invalid. The invalid ones are only Telebof
naive: timeout and `lost/duplicates` 21/19, 35/35, 412/412. They are saved,
marked `valid=false`, and excluded from statistics; in `summary.md` the
Telebof group is marked `no valid`. This is the check of the requirement "an invalid
Telebof naive run is marked and counted in the invalid share".

`run.json` of each run contains the fields `host` and `versions` (they are also
duplicated in the series' `host.json`): CPU model, governor, P/E mapping,
JDK and library versions, git commit of the libraries. The `powersave`
warning is recorded in `governor_warning`.
