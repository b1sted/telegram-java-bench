# Progress

- matrix: `results/20261204-1545-s3-sync-d0-warm/matrix.json`
- started: 20261204-165335
- jdk: `/usr/lib/jvm/java-21-openjdk`
- resume: `python3 runner/runner.py run --matrix results/20261204-1545-s3-sync-d0-warm/matrix.json --resume --run-dir results/20261204-1545-s3-sync-d0-warm`


## Preflight 20261204-165335
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`/usr/lib/jvm/java-21-openjdk`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 0
- jdk25: not found (JDK 25 experiment skipped)
- sensors: temp=[16.8, 27.8, 56.0] C, freq=3995.8/4781.6/5309.5 MHz (min/avg/max)

- [1/20] `baseline-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-1`: valid (2.9s)
- [2/20] `baseline-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-2`: valid (3.0s)
- [3/20] `baseline-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-3`: valid (2.9s)
- [4/20] `baseline-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-4`: valid (3.0s)
- [5/20] `baseline-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-5`: valid (3.0s)
- [6/20] `telegrambots-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-1`: valid (2.6s)
- [7/20] `telegrambots-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-2`: valid (2.7s)
- [8/20] `telegrambots-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-3`: valid (2.6s)
- [9/20] `telegrambots-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-4`: valid (2.7s)
- [10/20] `telegrambots-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-5`: valid (2.7s)
- [11/20] `pengrad-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-1`: valid (2.3s)
- [12/20] `pengrad-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-2`: valid (2.3s)
- [13/20] `pengrad-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-3`: valid (2.3s)
- [14/20] `pengrad-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-4`: valid (2.4s)
- [15/20] `pengrad-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-5`: valid (2.3s)
- [16/20] `telebof-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-1`: valid (2.3s)
- [17/20] `telebof-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-2`: valid (2.4s)
- [18/20] `telebof-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-3`: valid (2.4s)
- [19/20] `telebof-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-4`: valid (2.4s)
- [20/20] `telebof-naive-s3-t1-c0-p0-w1000-n0-sc5000-smsync-sd0-sync-d0-w1000-5`: valid (2.4s)

Finished 2026-12-04T16:55:07: 20 runs, 0 invalid this session, 0 skipped.
