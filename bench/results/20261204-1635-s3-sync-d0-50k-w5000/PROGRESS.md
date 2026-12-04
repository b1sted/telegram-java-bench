# Progress

- matrix: `results/20261204-1635-s3-sync-d0-50k-w5000/matrix.json`
- started: 20261204-170049
- jdk: `/usr/lib/jvm/java-21-openjdk`
- resume: `python3 runner/runner.py run --matrix results/20261204-1635-s3-sync-d0-50k-w5000/matrix.json --resume --run-dir results/20261204-1635-s3-sync-d0-50k-w5000`


## Preflight 20261204-170049
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`/usr/lib/jvm/java-21-openjdk`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 0
- jdk25: not found (JDK 25 experiment skipped)
- sensors: temp=[16.8, 27.8, 50.0] C, freq=3991.4/4729.8/5303.1 MHz (min/avg/max)

- [1/12] `baseline-naive-s3-t1-c0-p0-w5000-n0-sc50000-smsync-sd0-sync-d0-50k-w5000-1`: valid (5.4s)
- [2/12] `baseline-naive-s3-t1-c0-p0-w5000-n0-sc50000-smsync-sd0-sync-d0-50k-w5000-2`: valid (5.3s)
- [3/12] `baseline-naive-s3-t1-c0-p0-w5000-n0-sc50000-smsync-sd0-sync-d0-50k-w5000-3`: valid (5.4s)
- [4/12] `telegrambots-naive-s3-t1-c0-p0-w5000-n0-sc50000-smsync-sd0-sync-d0-50k-w5000-1`: valid (4.5s)
- [5/12] `telegrambots-naive-s3-t1-c0-p0-w5000-n0-sc50000-smsync-sd0-sync-d0-50k-w5000-2`: valid (4.4s)
- [6/12] `telegrambots-naive-s3-t1-c0-p0-w5000-n0-sc50000-smsync-sd0-sync-d0-50k-w5000-3`: valid (4.4s)
- [7/12] `pengrad-naive-s3-t1-c0-p0-w5000-n0-sc50000-smsync-sd0-sync-d0-50k-w5000-1`: valid (3.9s)
- [8/12] `pengrad-naive-s3-t1-c0-p0-w5000-n0-sc50000-smsync-sd0-sync-d0-50k-w5000-2`: valid (3.9s)
- [9/12] `pengrad-naive-s3-t1-c0-p0-w5000-n0-sc50000-smsync-sd0-sync-d0-50k-w5000-3`: valid (3.8s)
- [10/12] `telebof-naive-s3-t1-c0-p0-w5000-n0-sc50000-smsync-sd0-sync-d0-50k-w5000-1`: valid (3.9s)
- [11/12] `telebof-naive-s3-t1-c0-p0-w5000-n0-sc50000-smsync-sd0-sync-d0-50k-w5000-2`: valid (3.9s)
- [12/12] `telebof-naive-s3-t1-c0-p0-w5000-n0-sc50000-smsync-sd0-sync-d0-50k-w5000-3`: valid (4.0s)

Finished 2026-12-04T17:02:07: 12 runs, 0 invalid this session, 0 skipped.
