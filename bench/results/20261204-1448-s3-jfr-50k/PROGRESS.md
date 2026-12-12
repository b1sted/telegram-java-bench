# Progress

- matrix: `runner/matrix-s3-jfr-50k.json`
- started: 20261204-163910
- jdk: `/usr/lib/jvm/java-21-openjdk`
- resume: `python3 runner/runner.py run --matrix runner/matrix-s3-jfr-50k.json --resume --run-dir results/20261204-1448-s3-jfr-50k`


## Preflight 20261204-163910
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`/usr/lib/jvm/java-21-openjdk`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 0
- jdk25: not found (JDK 25 experiment skipped)
- sensors: temp=[16.8, 27.8, 49.0] C, freq=3993.9/4768.6/5300.0 MHz (min/avg/max)

- [1/2] `telegrambots-naive-s3-t1-c0-p0-w0-n0-sc50000-smsync-sd0-jfr50k-tb-s3-sync-d0-1`: valid (5.0s)
- [2/2] `pengrad-naive-s3-t1-c0-p0-w0-n0-sc50000-smsync-sd0-jfr50k-pg-s3-sync-d0-1`: valid (4.3s)

Finished 2026-12-04T16:39:23: 2 runs, 0 invalid this session, 0 skipped.
