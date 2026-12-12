# s3 sync d0: why TelegramBots is slower

> Русская версия: [S3_D0_ANALYSIS_RU.md](S3_D0_ANALYSIS_RU.md)

Date: 2026-12-04. Question: in s3 sync with mock delay 0 ms, TelegramBots
showed 6.29 thousand messages/s vs 7.9–8.2 thousand for pengrad and Telebof.
The cause was not established. Below is the analysis.

## 1. The main point: 5,000 sends are not steady state

In the final s3 series, `send_count=5000`, `WARMUP=0` was used.
The first thousands of sends fall on JIT compilation of Jackson/OkHttp/Gson,
so the average throughput over 5,000 sends is a mixture of
cold start and steady state. `perf record` on such a run
shows that a noticeable share of CPU goes to the C2 compiler
(`PhaseChaitin`, `Compile::Compile`, `C2Compiler`), not to application code.

To see the steady state, we additionally captured 50,000 sends and/or
`WARMUP=5000`. All runs — JDK 21, `-Xms2g -Xmx2g`, governor
`performance`, fresh mock per run.

### Sync, 5,000 sends (as in the final series)

One series, 5 runs per bot (`results/20261204-1535-s3-sync-d0-all`):

| Bot | Messages/s | CPU, µs/event |
|---|---:|---:|
| baseline | 5,018 | 508 |
| TelegramBots | 5,158 | 438 |
| pengrad | 7,052 | 276 |
| Telebof | 6,627 | 318 |

The TelegramBots vs pengrad gap is ~27%. But this is mostly cold start.

### Sync, 5,000 sends, `WARMUP=1000`

`results/20261204-1545-s3-sync-d0-warm`, 5 runs:

| Bot | Messages/s | CPU, µs/event |
|---|---:|---:|
| baseline | 7,361 | 395 |
| TelegramBots | 8,874 | 265 |
| pengrad | 12,166 | 178 |
| Telebof | 10,859 | 220 |

The gap narrowed to ~27% in throughput, but the absolute numbers
grew 1.5–1.7×: the window no longer includes the first 1,000 sends.

### Sync, 50,000 sends, `WARMUP=5000`

`results/20261204-1635-s3-sync-d0-50k-w5000`, 3 runs:

| Bot | Messages/s | CPU, µs/event | µs/send (wall) |
|---|---:|---:|---:|
| baseline | 18,681 | 145.3 | 53.5 |
| TelegramBots | 24,337 | 70.2 | 41.1 |
| pengrad | 28,848 | 53.1 | 34.7 |
| Telebof | 27,671 | 62.4 | 36.1 |

In steady state TelegramBots is slower than pengrad by **15.6%**, than Telebof —
by **12%**. This is no longer 27%, but the gap is real and stable (CV 1.3–1.5%).

## 2. Where the gap goes

### 2.1. Sync-over-async path: ~5 µs/send

`TelegramBots.execute()` is implemented as `executeAsync().get()`: the request
goes to the OkHttp Dispatcher, the response is parsed on the dispatcher thread, and the calling
thread waits on a `CompletableFuture`. To check the contribution of this path, we added a
diagnostic mode: a `Dispatcher` with an executor that runs
`AsyncCall` on the calling thread (`TELEGRAMBOTS_DIRECT_DISPATCHER=true`).
This is not tuning for the article, but diagnostics.

50,000 sends, sync d0 (`results/20261204-1605-s3-tb-direct-50k`):

| Variant | Messages/s | CPU, µs/event |
|---|---:|---:|
| TelegramBots, default | 17,712 | 108.4 |
| TelegramBots, direct dispatcher | 19,427 | 95.8 |

The direct dispatcher gives **+9.7%** and removes ~5 µs/send. The remainder to
pengrad (21.3 thousand/s in the 50k series) is another ~9%, but this is no longer the dispatcher:
JFR on the direct run shows 98.8% of allocations on main, that is, the
handoff is indeed removed.

### 2.2. JSON/Jackson and the remaining residual: ~1.4 µs/send

After the direct dispatcher, a difference of ~1.4 µs/send remains (41.1 vs
34.7 µs in steady-state; the direct 50k run without warmup gives 51.5 vs 56.5 µs
for default, which is consistent with ~5 µs). Microbenchmarks:

| Operation | Time |
|---|---:|
| TelegramBots Jackson `writeValueAsString`, short text | ~0.34 µs |
| TelegramBots Jackson `readTree` (checking `ephemeral_message_parameters`) | ~0.22 µs |
| TelegramBots Jackson response parse | ~1.11 µs |
| pengrad Gson response parse | ~0.65 µs |
| URL build, TelegramBots `HttpUrl.Builder` | ~0.34 µs |
| URL build, pengrad `HttpUrl.get` | ~0.91 µs |

The sum of Jackson work (~1.7 µs) and the difference with Gson (~0.5 µs) is of the same order
as the residual ~1.4 µs/send. There is no separate "hot" method:
the JFR profile is distributed among Jackson, OkHttp interceptors, URL building,
and response parsing.

### 2.3. OkHttp 4.12 vs 5.x — not the cause

TelegramBots 10.4.0 uses OkHttp 4.12.0, pengrad — 5.3.2, Telebof —
5.0.0-alpha.12. We checked TelegramBots with OkHttp 5.3.2: the diagnostic
classpath is built by `scripts/make-telegrambots-okhttp5.sh`, and the
50,000-send sync d0 run gives 17.3 thousand/s, that is, **not faster** than
the stock 17.5 thousand/s. The OkHttp version
by itself does not explain the gap. This is diagnostics, not the main matrix.

### 2.4. Async d0: the same story with cold start

50,000 sends, async d0 (`results/20261204-1625-s3-async-d0-50k`):

| Bot | Messages/s | CPU, µs/event |
|---|---:|---:|
| baseline | 12,846 (CV 20.1%, unstable) | 565 |
| TelegramBots | 38,500 | 154 |
| pengrad | 40,518 | 135 |
| Telebof | 42,615 | 141 |

Async numbers are without `WARMUP` (50k already dilutes JIT). An attempt at
`WARMUP=5000` for async was not used: baseline async at 50k
is unstable (connection churn, errors), and the series did not produce a clean window.

In async, the TelegramBots vs pengrad/Telebof gap is ~5–10%, not 20–25%
as at 5,000 sends. The reason is the same: 5,000 is cold start; at 50,000
the JIT phase is diluted. Baseline async at 50,000 is unstable (CV 20.1%):
`HttpClient.sendAsync` opens many connections, and connection churn
dominates.

## 3. Conclusion

**Everything is fine with s3 sync d0 — 5,000 sends simply measure the wrong thing.**
This is a cold-start/JIT scenario, not steady-state throughput.

In steady-state (50,000 sends, `WARMUP=5000`):

- TelegramBots — 24.3 thousand/s, pengrad — 28.8 thousand/s, Telebof — 27.7 thousand/s;
- the TelegramBots gap is ~15.6% to pengrad;
- ~5 µs/send comes from the sync-over-async path (`executeAsync().get()` +
  Dispatcher); the direct dispatcher recovers ~10%;
- the remaining ~1.4 µs/send — Jackson 3 (serialization + repeated
  `readTree` + response parsing) and small TelegramBots overheads;
- the OkHttp version (4.12 vs 5.x) is not the cause.

For the article this means: the s3 d0 numbers at 5,000 sends must either be labeled
as cold start or replaced with 50,000 + `WARMUP=5000`. Comparing
libraries over 5,000 sends at 0 ms is not acceptable — the JIT share is too large.
