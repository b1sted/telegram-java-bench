# Progress

- matrix: `runner/matrix-pending-jfr2.json`
- started: 20261204-134351
- jdk: `default`
- resume: `python3 runner/runner.py run --matrix runner/matrix-pending-jfr2.json --resume --run-dir results/20261204-1350-pending-jfr2`


## Preflight 20261204-134351
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`default`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 0
- jdk25: not found (JDK 25 experiment skipped)
- sensors: temp=[16.8, 27.8, 50.0] C, freq=3997.8/4768.2/5300.6 MHz (min/avg/max)

- [1/3] `telegrambots-naive-s1b-t1-c0-p0-w0-n50000-jfr2-s1b-cold-1`: valid (5.0s)
- [2/3] `telegrambots-naive-s1b-t1-c0-p0-w5000-n50000-jfr2-s1b-warm-1`: valid (5.0s)
- [3/3] `telegrambots-naive-s3-t1-c0-p0-w0-n0-sc5000-smsync-sd0-jfr2-s3-sync-d0-1`: **INVALID** bot_exited_mock_incomplete, exit=1, send_messages=0, not_completed (7.4s)

Finished 2026-12-04T13:44:14: 3 runs, 1 invalid this session, 0 skipped.
