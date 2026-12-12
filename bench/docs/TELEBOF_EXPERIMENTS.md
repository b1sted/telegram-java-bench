# Telebof 2.3.0: separate experiments

> Русская версия: [TELEBOF_EXPERIMENTS_RU.md](TELEBOF_EXPERIMENTS_RU.md)

Date: 2026-12-04. The main tuned matrix excludes Telebof
(`tuned_supported=false`, `numThreads=1`). Here are two experiments outside
the matrix: virtual threads on JDK 25 and 30 runs of `numThreads=1` in s1b.

## (a) `useVirtualThread(true)` on JDK 25

**Status: completed 2026-12-04 on JDK 25.0.5.1.**
Environment: system JDK 25.0.5.1 (2026-11-17 LTS), `TELEBOF_VIRTUAL=true`,
`TELEBOF_NUM_THREADS=200`, `MODE=naive`, `-Djdk.tracePinnedThreads=full`.
Matrix: `runner/matrix-jdk25-telebof-virtual.json`; results:
`results/20261204-jdk25-telebof-virtual`.

| Scenario | Valid | wall | tput | lost | dup | errors | timeout |
|---|---:|---:|---:|---:|---:|---:|---:|
| s1a, 50,000, no send | **3/3** | 1.03–1.05 s | 47.5–48.5k/s | 0 | 0 | 0 | false |
| s1b, N=200 (smoke) | 0/1 | 46 ms | 4.3k/s | 12 | 10 | 0 | false |
| s1b, N=5000 | 0/3 | 0.40–0.41 s | 12.1–12.4k/s | 289–349 | 241–283 | 2–4 | false |
| s2, N=1000, 50 ms | 0/3 | 0.14 s | 6.9–7.3k/s | 45–79 | 43–75 | 0 | false |

**Conclusion.** The JEP 491 hypothesis is confirmed as far as the hang is
concerned: on JDK 25 `useVirtualThread(true)` does not hang, all 10 runs
completed, `timed_out=false`, and the logs contain no
`reason:MONITOR`/`onPinned`. s1a 50,000 without send — 3/3 valid,
~48k updates/s. But the `Request.Builder` race remains: s1b/s2 are
invalid on lost/dup, and with 200 concurrent handlers the losses are
larger than with 2 threads (289–349 vs 43–96 on 5000). Virtual threads
remove pinning but do not make the builder thread-safe.

Reproduction:

```bash
cd bench
python3 runner/runner.py run \
  --matrix runner/matrix-jdk25-telebof-virtual.json \
  --run-dir results/20261204-jdk25-telebof-virtual
```

## (b) 30 runs of `numThreads=1` in s1b

Series: `runner/matrix-experiments.json`, entry
`{"bot":"telebof","mode":"tuned","scenario":"s1b","threads":1,
"updates":5000,"runs":30}`. A fresh mock and a fresh JVM on every run,
mock pinned to E-cores, bot on P-cores, `WARMUP=0`, `DB_DELAY_MS=0`,
`JAVA_OPTS=-Xms2g -Xmx2g -XX:+UseG1GC`, GC log enabled.

Result (`results/20261204-025826/summary.md`):

| Metric | Value |
|---|---:|
| Runs | 30 |
| Valid | **22** |
| Invalid | **8 (26.7%)** |
| Of which `duplicates>0` only | 4 |
| Of which `timeout` + `lost` + `errors` | 4 |
| `lost` in invalid | 1, 1, 1, 2 |
| `duplicates` in invalid | 1, 1, 2, 2 |
| `errors` in invalid | 1, 1, 1, 2 |
| Throughput median (valid) | 8,041 updates/s |
| Wall median (valid) | 579.8 ms |
| CV throughput / wall | 3.0% / 3.3% |

Conclusion: `numThreads=1` **does not provide a structural guarantee**. Even a single
handler thread shares `Request.Builder` with the polling thread; in 8/30 runs
duplicates or losses/errors appeared, and in 4 of them the mock did not finish on
unique responses and the run was marked `timeout`. This refines the earlier
conclusion "3/3 lossless" from `docs/TELEBOF_RACE.md`: on a short series there were no losses,
while over 30 runs the invalid fraction is 27%.

For comparison, naive `numThreads=2` in s1b consistently produces dozens of
`lost`/`duplicates` (see `docs/BOTS_REPORT.md`), while Telebof's tuned mode
(`numThreads=1`, `tuned_supported=false`) remains the only
relatively safe, but not guaranteed, option without a fork or
external serialization of all `Api` calls.
