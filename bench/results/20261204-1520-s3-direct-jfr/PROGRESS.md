# Progress

- matrix: `runner/matrix-s3-direct-jfr.json`
- started: 20261204-164812
- jdk: `/usr/lib/jvm/java-21-openjdk`
- resume: `python3 runner/runner.py run --matrix runner/matrix-s3-direct-jfr.json --resume --run-dir results/20261204-1520-s3-direct-jfr`


## Preflight 20261204-164812
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`/usr/lib/jvm/java-21-openjdk`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 0
- jdk25: not found (JDK 25 experiment skipped)
- sensors: temp=[16.8, 27.8, 51.0] C, freq=3966.1/4668.6/5300.0 MHz (min/avg/max)

- [1/1] `telegrambots-tuned-s3-t1-c0-p0-w0-n0-sc10000-smsync-sd0-tdd1-jfr-direct-1`: valid (3.3s)

Finished 2026-12-04T16:48:17: 1 runs, 0 invalid this session, 0 skipped.
