# Heap limits: s1b N=50000, WARMUP=0

> Русская версия: [MEM_LIMITS_RU.md](MEM_LIMITS_RU.md)

Date: 2026-12-04. Series: `results/20261204-memlimits`.

An additional series for the article: the same s1b scenario (50,000
updates, a `sendMessage` for each, `WARMUP=0`) was run with
`-Xms=-Xmx ∈ {256m, 512m, 1g}`, 5 runs per point
"bot × heap". Bots: `baseline`, `pengrad`, `TelegramBots`;
`mode=naive`, as in the main s1b N=50000 series.

## 1. Environment and methodology

- Host: Intel Core i5-14600KF, 20 logical CPUs, governor `performance`.
- Temperature: `thermal_zone2` 43–46 °C according to `run.json`; P-cores
  5.3 GHz, E-cores ~4.0 GHz.
- JDK: OpenJDK 21.0.13.1; bot and mock on the same JDK, fresh JVM per run.
- Heap: `-Xms256m -Xmx256m`, `-Xms512m -Xmx512m`, `-Xms1g -Xmx1g`,
  `-XX:+UseG1GC`; the mock stays at `-Xms2g -Xmx2g`.
- In the Gradle start scripts there is a default `-Xms256m -Xmx1g`; the runner
  adds its own `-Xms/-Xmx` last, so the last set is effective. In
  `metrics.jvm_flags` both are visible, and `heap_max_bytes` in
  `gc.log` equals 256/512/1024 MiB — this is the check.
- Pinning: bot on CPUs 0–11 (P-cores), mock and runner — on 12–19 (E-cores).
- `baseline` — 8 threads, `pengrad` — 1, `TelegramBots` — 1;
  mock: 4 event loops, `sendMessage` delay 0 ms.
- Pause between runs 3 s; fresh mock and `POST /_control/reset` on each run.
- OOM is determined by `OutOfMemoryError` in `bot.log`; the thread is taken from
  `Exception in thread "..."` or from the slf4j prefix `[thread] ERROR`.
- GC pauses, total GC time and live set are computed from `gc.log`.
  This is the whole log, including startup collections; `metrics.gc_count` /
  `gc_time_ms` in the window may be 0–2 less.
  Live set after GC — the maximum `after` in lines like
  `Pause Young ... 556M->263M(2048M) 6.078ms`; old regions — the last
  value of `Old regions: N->M`.
- `wall` and `throughput` — from `metrics.json` (window after `WARMUP=0`).
  If there are no metrics (OOM), the mock window is used and `†` is placed; such
  numbers are not comparable with valid runs.
- Validity — by runner: `lost=0`, `duplicates=0`, `errors=0`,
  `completed=true`, `exit=0`.

Total runs: **45**, valid: **45**, OOM: **0**,
invalid without OOM: **0**. The condition for the rule "if at a point
all 5 runs gave OOM, do not repeat the point" did not arise: there is no OOM
at any point.

## 2. Table "bot × heap × outcome"

| bot | heap | outcome | valid/total | OOM | OOM thread(s) | GC pauses, median | GC, ms, median | live set after GC, MiB, median | wall, ms, median | throughput, events/s, median |
|---|---:|---|---:|---:|---|---:|---:|---:|---:|---:|
| baseline | 256m | valid 5/5 | 5/5 | 0/5 | — | 17 | 14.8 | 9.0 | 1,468.9 | 34,039.6 |
| baseline | 512m | valid 5/5 | 5/5 | 0/5 | — | 9 | 10.6 | 9.0 | 1,492.1 | 33,509.4 |
| baseline | 1g | valid 5/5 | 5/5 | 0/5 | — | 5 | 7.0 | 9.0 | 1,514.3 | 33,017.7 |
| pengrad | 256m | valid 5/5 | 5/5 | 0/5 | — | 18 | 22.4 | 7.0 | 2,653.5 | 18,842.8 |
| pengrad | 512m | valid 5/5 | 5/5 | 0/5 | — | 9 | 8.4 | 6.0 | 2,620.6 | 19,079.8 |
| pengrad | 1g | valid 5/5 | 5/5 | 0/5 | — | 5 | 8.7 | 6.0 | 2,720.6 | 18,378.4 |
| telegrambots | 256m | valid 5/5 | 5/5 | 0/5 | — | 253 | 1,351.9 | 255.0 | 3,692.3 | 13,541.6 |
| telegrambots | 512m | valid 5/5 | 5/5 | 0/5 | — | 32 | 142.7 | 509.0 | 2,461.4 | 20,313.6 |
| telegrambots | 1g | valid 5/5 | 5/5 | 0/5 | — | 14 | 87.0 | 333.0 | 2,433.9 | 20,543.3 |

`†` — metrics taken from the mock window because the bot did not manage to write
`metrics.json`. There are no such rows in this series.

## 3. Per run

| bot | heap | run | status | OOM | OOM thread | GC pauses | GC, ms | live max, MiB | live last, MiB | old regions | wall, ms | throughput, events/s | valid |
|---|---:|---:|---|---:|---|---:|---:|---:|---:|---:|---:|---:|---|
| baseline | 256m | 1 | ok | no | — | 17 | 14.3 | 9.0 | 9.0 | 7 | 1,505.1 | 33,221.0 | yes |
| baseline | 256m | 2 | ok | no | — | 17 | 15.0 | 8.0 | 8.0 | 7 | 1,481.5 | 33,748.9 | yes |
| baseline | 256m | 3 | ok | no | — | 17 | 15.1 | 9.0 | 9.0 | 7 | 1,467.7 | 34,067.7 | yes |
| baseline | 256m | 4 | ok | no | — | 17 | 14.8 | 9.0 | 9.0 | 7 | 1,437.0 | 34,795.5 | yes |
| baseline | 256m | 5 | ok | no | — | 17 | 14.2 | 9.0 | 8.0 | 7 | 1,468.9 | 34,039.6 | yes |
| baseline | 512m | 1 | ok | no | — | 9 | 10.7 | 9.0 | 9.0 | 6 | 1,478.5 | 33,818.5 | yes |
| baseline | 512m | 2 | ok | no | — | 9 | 10.4 | 8.0 | 8.0 | 6 | 1,492.1 | 33,509.4 | yes |
| baseline | 512m | 3 | ok | no | — | 9 | 10.0 | 9.0 | 8.0 | 6 | 1,517.9 | 32,939.2 | yes |
| baseline | 512m | 4 | ok | no | — | 9 | 10.6 | 9.0 | 7.0 | 6 | 1,519.7 | 32,902.0 | yes |
| baseline | 512m | 5 | ok | no | — | 9 | 10.7 | 9.0 | 9.0 | 6 | 1,491.2 | 33,528.9 | yes |
| baseline | 1g | 1 | ok | no | — | 5 | 6.8 | 9.0 | 9.0 | 7 | 1,520.6 | 32,881.6 | yes |
| baseline | 1g | 2 | ok | no | — | 5 | 7.2 | 9.0 | 8.0 | 7 | 1,503.9 | 33,246.9 | yes |
| baseline | 1g | 3 | ok | no | — | 5 | 7.0 | 8.0 | 7.0 | 7 | 1,525.7 | 32,772.8 | yes |
| baseline | 1g | 4 | ok | no | — | 5 | 7.3 | 9.0 | 8.0 | 7 | 1,483.1 | 33,712.1 | yes |
| baseline | 1g | 5 | ok | no | — | 5 | 6.4 | 8.0 | 7.0 | 7 | 1,514.3 | 33,017.7 | yes |
| pengrad | 256m | 1 | ok | no | — | 18 | 22.0 | 6.0 | 6.0 | 7 | 2,653.5 | 18,842.8 | yes |
| pengrad | 256m | 2 | ok | no | — | 18 | 23.4 | 7.0 | 6.0 | 7 | 2,627.6 | 19,028.7 | yes |
| pengrad | 256m | 3 | ok | no | — | 18 | 22.3 | 7.0 | 6.0 | 7 | 2,655.6 | 18,828.5 | yes |
| pengrad | 256m | 4 | ok | no | — | 18 | 22.4 | 7.0 | 6.0 | 7 | 2,729.3 | 18,319.9 | yes |
| pengrad | 256m | 5 | ok | no | — | 18 | 23.2 | 7.0 | 6.0 | 7 | 2,626.3 | 19,038.1 | yes |
| pengrad | 512m | 1 | ok | no | — | 9 | 8.4 | 6.0 | 5.0 | 6 | 2,665.4 | 18,758.8 | yes |
| pengrad | 512m | 2 | ok | no | — | 9 | 8.4 | 6.0 | 5.0 | 6 | 2,618.1 | 19,098.0 | yes |
| pengrad | 512m | 3 | ok | no | — | 9 | 8.6 | 7.0 | 6.0 | 6 | 2,620.6 | 19,079.8 | yes |
| pengrad | 512m | 4 | ok | no | — | 9 | 8.7 | 6.0 | 5.0 | 6 | 2,635.5 | 18,972.0 | yes |
| pengrad | 512m | 5 | ok | no | — | 9 | 8.4 | 6.0 | 5.0 | 6 | 2,610.1 | 19,156.3 | yes |
| pengrad | 1g | 1 | ok | no | — | 5 | 8.5 | 6.0 | 6.0 | 2 | 2,728.5 | 18,325.1 | yes |
| pengrad | 1g | 2 | ok | no | — | 5 | 8.8 | 6.0 | 6.0 | 2 | 2,720.6 | 18,378.4 | yes |
| pengrad | 1g | 3 | ok | no | — | 5 | 8.1 | 6.0 | 6.0 | 2 | 2,734.1 | 18,287.3 | yes |
| pengrad | 1g | 4 | ok | no | — | 5 | 8.9 | 6.0 | 6.0 | 2 | 2,701.8 | 18,506.2 | yes |
| pengrad | 1g | 5 | ok | no | — | 5 | 8.7 | 6.0 | 6.0 | 2 | 2,669.4 | 18,731.0 | yes |
| telegrambots | 256m | 1 | ok | no | — | 288 | 1,945.5 | 255.0 | 91.0 | 90 | 4,286.4 | 11,664.9 | yes |
| telegrambots | 256m | 2 | ok | no | — | 253 | 1,397.8 | 255.0 | 62.0 | 130 | 3,796.9 | 13,168.5 | yes |
| telegrambots | 256m | 3 | ok | no | — | 211 | 905.4 | 253.0 | 70.0 | 135 | 3,219.4 | 15,530.8 | yes |
| telegrambots | 256m | 4 | ok | no | — | 253 | 1,351.9 | 255.0 | 93.0 | 93 | 3,692.3 | 13,541.6 | yes |
| telegrambots | 256m | 5 | ok | no | — | 234 | 1,205.0 | 254.0 | 64.0 | 131 | 3,558.5 | 14,051.0 | yes |
| telegrambots | 512m | 1 | ok | no | — | 42 | 164.7 | 508.0 | 216.0 | 212 | 2,443.7 | 20,460.4 | yes |
| telegrambots | 512m | 2 | ok | no | — | 37 | 142.7 | 510.0 | 220.0 | 217 | 2,461.5 | 20,313.2 | yes |
| telegrambots | 512m | 3 | ok | no | — | 30 | 137.9 | 508.0 | 224.0 | 220 | 2,461.4 | 20,313.6 | yes |
| telegrambots | 512m | 4 | ok | no | — | 32 | 148.4 | 509.0 | 269.0 | 262 | 2,427.5 | 20,597.2 | yes |
| telegrambots | 512m | 5 | ok | no | — | 30 | 142.7 | 510.0 | 221.0 | 216 | 2,508.3 | 19,933.9 | yes |
| telegrambots | 1g | 1 | ok | no | — | 14 | 87.5 | 318.0 | 318.0 | 300 | 2,385.0 | 20,964.4 | yes |
| telegrambots | 1g | 2 | ok | no | — | 13 | 87.0 | 337.0 | 253.0 | 245 | 2,421.2 | 20,650.7 | yes |
| telegrambots | 1g | 3 | ok | no | — | 14 | 85.8 | 322.0 | 322.0 | 310 | 2,448.6 | 20,419.9 | yes |
| telegrambots | 1g | 4 | ok | no | — | 14 | 89.0 | 337.0 | 253.0 | 232 | 2,433.9 | 20,543.3 | yes |
| telegrambots | 1g | 5 | ok | no | — | 13 | 82.7 | 333.0 | 287.0 | 258 | 2,451.1 | 20,398.9 | yes |

`run` — the run number in the directory name; the directories are in
`results/20261204-memlimits/`.

## 4. What the series showed

- **OOM did not reproduce.** In none of the 45 runs is there an `OutOfMemoryError`
  in `bot.log`; the OOM thread therefore does not apply. TelegramBots at
  256m does not crash but goes into GC thrash: the heap is almost always full,
  G1 performs hundreds of young collections, but manages to free space.

- **TelegramBots: degradation in GC, not in OOM.** Medians over 5 runs:
  1g — 20,543.3 events/s, pauses: 14,
  87.0 ms GC, live set 333.0 MiB;
  512m — 20,313.6 events/s, pauses: 32,
  142.7 ms GC, live set 509.0 MiB;
  256m — 13,541.6 events/s, pauses: 253,
  1,351.9 ms GC, live set 255.0 MiB.
  At 512m the live set hits the heap (≈509 of 512 MiB), at 256m —
  too (≈255 of 256 MiB). This is consistent with the consumer's queue,
  which stretches to the entire available heap rather than retaining
  a fixed ~338 MiB. Therefore "338 MiB" from the 2g series is not a
  lower bound, but how much fits at 1–2g.

- **512m is a transitional mode.** Versus 1g: GC time 142.7
  vs 87.0 ms (×1.6), pauses:
  32 vs 14, and throughput
  hardly changes (20,313.6 vs 20,543.3).
  That is, at 512m there is still throughput headroom, but GC already works
  noticeably more. At 256m the headroom ends: throughput drops to
  13,541.6 (−34% vs 1g),
  the group CV is 10.3%, the runner marks it `unstable`.

- **baseline and pengrad are stable on all three heaps.** baseline:
  33,017.7 (1g) and 34,039.6 (256m) events/s;
  pengrad: 18,378.4 (1g) and 18,842.8 (256m).
  Their live set is 6–9 MiB, the number of pauses grows from 5 to 17–18, but
  total GC time remains 7–22 ms; throughput does not degrade.
  The baseline 256m vs 1g difference (≈+3%) is small and non-monotonic; it is not
  used as a conclusion (group CV 1.7%).

- **Comparison with 2g.** In the main series (`results/20261204-041344`, 10
  runs, 2g, 48 °C) TelegramBots had ≈20.6 thousand events/s, 11 pauses,
  84.5 ms GC and a live set of 338 MiB. The new 1g gives ≈20.5 thousand, 14 pauses,
  87 ms and 333 MiB — within noise. So for this scenario 1g
  is sufficient; 512m and 256m are already modes of GC pressure.

- **Limitation.** The live set here is the maximum `after` over pause lines,
  not `jcmd GC.class_histogram`. It shows how much remained
  after a collection, but does not name the holding object; for TelegramBots
  the queue holder is confirmed separately in `docs/GC_ANALYSIS.md`.
  The absolute `wall` at 256m includes more GC pauses and is therefore longer.

## 5. Reproduction

```bash
cd bench
JAVA_HOME=/usr/lib/jvm/java-21-openjdk \
PATH=/usr/lib/jvm/java-21-openjdk/bin:$PATH \
python3 runner/runner.py run \
  --matrix runner/matrix-memlimits.json \
  --run-dir results/20261204-memlimits
python3 analysis/mem_limits.py \
  --results results/20261204-memlimits \
  --out docs/MEM_LIMITS.md
```
