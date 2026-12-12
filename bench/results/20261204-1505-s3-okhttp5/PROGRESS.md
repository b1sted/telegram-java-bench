# Progress

- matrix: `runner/matrix-s3-okhttp5.json`
- started: 20261204-164429
- jdk: `/usr/lib/jvm/java-21-openjdk`
- resume: `python3 runner/runner.py run --matrix runner/matrix-s3-okhttp5.json --resume --run-dir results/20261204-1505-s3-okhttp5`


## Preflight 20261204-164429
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`/usr/lib/jvm/java-21-openjdk`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 0
- jdk25: not found (JDK 25 experiment skipped)
- sensors: temp=[16.8, 27.8, 51.0] C, freq=3976.9/4772.0/5300.0 MHz (min/avg/max)

- [1/6] `telegrambots5-tuned-s3-t1-c0-p0-w0-n0-sc500-smsync-sd0-okhttp5-smoke-1`: **INVALID** bot_exited_mock_incomplete, send_messages=0, errors=1, not_completed (7.4s)
- [2/6] `telegrambots5-tuned-s3-t1-c0-p0-w0-n0-sc5000-smsync-sd0-okhttp5-sync-d0-1`: **INVALID** bot_exited_mock_incomplete, send_messages=0, errors=1, not_completed (7.4s)
- [3/6] `telegrambots5-tuned-s3-t1-c0-p0-w0-n0-sc5000-smsync-sd0-okhttp5-sync-d0-2`: **INVALID** bot_exited_mock_incomplete, send_messages=0, errors=1, not_completed (7.4s)
- [4/6] `telegrambots5-tuned-s3-t1-c0-p0-w0-n0-sc5000-smsync-sd0-okhttp5-sync-d0-3`: **INVALID** bot_exited_mock_incomplete, send_messages=0, errors=1, not_completed (7.4s)
- [5/6] `telegrambots5-tuned-s3-t1-c0-p0-w0-n0-sc5000-smsync-sd0-okhttp5-sync-d0-4`: **INVALID** bot_exited_mock_incomplete, send_messages=0, errors=1, not_completed (7.4s)
- [6/6] `telegrambots5-tuned-s3-t1-c0-p0-w0-n0-sc5000-smsync-sd0-okhttp5-sync-d0-5`: **INVALID** bot_exited_mock_incomplete, send_messages=0, errors=1, not_completed (7.4s)

Finished 2026-12-04T16:45:26: 6 runs, 6 invalid this session, 0 skipped.
