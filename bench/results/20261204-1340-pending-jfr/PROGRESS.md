# Progress

- matrix: `runner/matrix-pending-jfr.json`
- started: 20261204-134258
- jdk: `default`
- resume: `python3 runner/runner.py run --matrix runner/matrix-pending-jfr.json --resume --run-dir results/20261204-1340-pending-jfr`


## Preflight 20261204-134258
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`default`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 0
- jdk25: not found (JDK 25 experiment skipped)
- sensors: temp=[16.8, 27.8, 49.0] C, freq=3997.0/4776.0/5300.9 MHz (min/avg/max)

- [1/6] `telegrambots-naive-s1b-t1-c0-p0-w0-n50000-jfr-s1b-cold-1`: valid (5.0s)
- [2/6] `telegrambots-naive-s1b-t1-c0-p0-w0-n50000-jfr-s1b-cold-2`: valid (5.0s)
- [3/6] `telegrambots-naive-s1b-t1-c0-p0-w5000-n50000-jfr-s1b-warm-1`: valid (5.0s)
- [4/6] `telegrambots-naive-s1b-t1-c0-p0-w5000-n50000-jfr-s1b-warm-2`: valid (5.0s)
- [5/6] `telegrambots-naive-s3-t1-c0-p0-w0-n0-sc5000-smsync-sd0-jfr-s3-sync-d0-1`: valid (3.0s)
- [6/6] `telegrambots-naive-s3-t1-c0-p0-w0-n0-sc5000-smsync-sd0-jfr-s3-sync-d0-2`: valid (3.1s)

Finished 2026-12-04T13:43:37: 6 runs, 0 invalid this session, 0 skipped.
