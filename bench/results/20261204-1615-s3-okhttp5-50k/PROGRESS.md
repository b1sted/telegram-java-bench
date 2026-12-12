# Progress

- matrix: `runner/matrix-s3-okhttp5-50k.json`
- started: 20261204-165819
- jdk: `/usr/lib/jvm/java-21-openjdk`
- resume: `python3 runner/runner.py run --matrix runner/matrix-s3-okhttp5-50k.json --resume --run-dir results/20261204-1615-s3-okhttp5-50k`


## Preflight 20261204-165819
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`/usr/lib/jvm/java-21-openjdk`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 0
- jdk25: not found (JDK 25 experiment skipped)
- sensors: temp=[16.8, 27.8, 53.0] C, freq=3992.6/4770.1/5300.0 MHz (min/avg/max)

- [1/3] `telegrambots5-naive-s3-t1-c0-p0-w0-n0-sc50000-smsync-sd0-okhttp5-50k-1`: valid (4.5s)
- [2/3] `telegrambots5-naive-s3-t1-c0-p0-w0-n0-sc50000-smsync-sd0-okhttp5-50k-2`: valid (4.5s)
- [3/3] `telegrambots5-naive-s3-t1-c0-p0-w0-n0-sc50000-smsync-sd0-okhttp5-50k-3`: valid (4.6s)

Finished 2026-12-04T16:58:39: 3 runs, 0 invalid this session, 0 skipped.
