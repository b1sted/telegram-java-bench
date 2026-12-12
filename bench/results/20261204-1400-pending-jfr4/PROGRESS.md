# Progress

- matrix: `runner/matrix-pending-jfr4.json`
- started: 20261204-134536
- jdk: `default`
- resume: `python3 runner/runner.py run --matrix runner/matrix-pending-jfr4.json --resume --run-dir results/20261204-1400-pending-jfr4`


## Preflight 20261204-134536
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`default`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 0
- jdk25: not found (JDK 25 experiment skipped)
- sensors: temp=[16.8, 27.8, 55.0] C, freq=3914.6/4774.9/5304.6 MHz (min/avg/max)

- [1/2] `telegrambots-naive-s1b-t1-c0-p0-w0-n50000-jfr4-s1b-cold-1`: valid (5.1s)
- [2/2] `telegrambots-naive-s3-t1-c0-p0-w0-n0-sc10000-smsync-sd0-jfr4-s3-sync-d0-1`: valid (3.5s)

Finished 2026-12-04T13:45:49: 2 runs, 0 invalid this session, 0 skipped.
