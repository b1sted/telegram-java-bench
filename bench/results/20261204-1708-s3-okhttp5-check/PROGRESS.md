# Progress

- matrix: `runner/matrix-s3-okhttp5.json`
- started: 20261204-170623
- jdk: `/usr/lib/jvm/java-21-openjdk`
- resume: `python3 runner/runner.py run --matrix runner/matrix-s3-okhttp5.json --resume --run-dir results/20261204-1708-s3-okhttp5-check`


## Preflight 20261204-170623
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`/usr/lib/jvm/java-21-openjdk`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 0
- jdk25: not found (JDK 25 experiment skipped)
- sensors: temp=[16.8, 27.8, 54.0] C, freq=3965.6/4722.8/5300.2 MHz (min/avg/max)

- [1/6] `telegrambots5-tuned-s3-t1-c0-p0-w0-n0-sc500-smsync-sd0-okhttp5-smoke-1`: valid (2.1s)
- [2/6] `telegrambots5-tuned-s3-t1-c0-p0-w0-n0-sc5000-smsync-sd0-okhttp5-sync-d0-1`: valid (2.7s)
- [3/6] `telegrambots5-tuned-s3-t1-c0-p0-w0-n0-sc5000-smsync-sd0-okhttp5-sync-d0-2`: valid (2.7s)
- [4/6] `telegrambots5-tuned-s3-t1-c0-p0-w0-n0-sc5000-smsync-sd0-okhttp5-sync-d0-3`: valid (2.7s)
- [5/6] `telegrambots5-tuned-s3-t1-c0-p0-w0-n0-sc5000-smsync-sd0-okhttp5-sync-d0-4`: valid (2.7s)
- [6/6] `telegrambots5-tuned-s3-t1-c0-p0-w0-n0-sc5000-smsync-sd0-okhttp5-sync-d0-5`: valid (2.7s)

Finished 2026-12-04T17:06:51: 6 runs, 0 invalid this session, 0 skipped.
