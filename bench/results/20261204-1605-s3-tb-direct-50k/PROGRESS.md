# Progress

- matrix: `results/20261204-1605-s3-tb-direct-50k/matrix.json`
- started: 20261204-165723
- jdk: `/usr/lib/jvm/java-21-openjdk`
- resume: `python3 runner/runner.py run --matrix results/20261204-1605-s3-tb-direct-50k/matrix.json --resume --run-dir results/20261204-1605-s3-tb-direct-50k`


## Preflight 20261204-165723
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`/usr/lib/jvm/java-21-openjdk`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 0
- jdk25: not found (JDK 25 experiment skipped)
- sensors: temp=[16.8, 27.8, 49.0] C, freq=3997.9/4729.9/5360.9 MHz (min/avg/max)

- [1/6] `telegrambots-naive-s3-t1-c0-p0-w0-n0-sc50000-smsync-sd0-tb50k-default-1`: valid (4.5s)
- [2/6] `telegrambots-naive-s3-t1-c0-p0-w0-n0-sc50000-smsync-sd0-tb50k-default-2`: valid (4.2s)
- [3/6] `telegrambots-naive-s3-t1-c0-p0-w0-n0-sc50000-smsync-sd0-tb50k-default-3`: valid (4.5s)
- [4/6] `telegrambots-naive-s3-t1-c0-p0-w0-n0-sc50000-smsync-sd0-tdd1-tb50k-direct-1`: valid (4.1s)
- [5/6] `telegrambots-naive-s3-t1-c0-p0-w0-n0-sc50000-smsync-sd0-tdd1-tb50k-direct-2`: valid (4.2s)
- [6/6] `telegrambots-naive-s3-t1-c0-p0-w0-n0-sc50000-smsync-sd0-tdd1-tb50k-direct-3`: valid (4.2s)

Finished 2026-12-04T16:58:01: 6 runs, 0 invalid this session, 0 skipped.
