# Progress

- matrix: `results/20261204-1625-s3-async-d0-50k/matrix.json`
- started: 20261204-165905
- jdk: `/usr/lib/jvm/java-21-openjdk`
- resume: `python3 runner/runner.py run --matrix results/20261204-1625-s3-async-d0-50k/matrix.json --resume --run-dir results/20261204-1625-s3-async-d0-50k`


## Preflight 20261204-165905
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`/usr/lib/jvm/java-21-openjdk`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 0
- jdk25: not found (JDK 25 experiment skipped)
- sensors: temp=[16.8, 27.8, 52.0] C, freq=3950.5/4776.1/5300.1 MHz (min/avg/max)

- [1/12] `baseline-naive-s3-t1-c0-p0-w0-n0-sc50000-smasync-sd0-async-d0-50k-1`: valid (6.5s)
- [2/12] `baseline-naive-s3-t1-c0-p0-w0-n0-sc50000-smasync-sd0-async-d0-50k-2`: valid (5.1s)
- [3/12] `baseline-naive-s3-t1-c0-p0-w0-n0-sc50000-smasync-sd0-async-d0-50k-3`: valid (6.0s)
- [4/12] `telegrambots-naive-s3-t1-c0-p0-w0-n0-sc50000-smasync-sd0-async-d0-50k-1`: valid (3.0s)
- [5/12] `telegrambots-naive-s3-t1-c0-p0-w0-n0-sc50000-smasync-sd0-async-d0-50k-2`: valid (3.0s)
- [6/12] `telegrambots-naive-s3-t1-c0-p0-w0-n0-sc50000-smasync-sd0-async-d0-50k-3`: valid (3.0s)
- [7/12] `pengrad-naive-s3-t1-c0-p0-w0-n0-sc50000-smasync-sd0-async-d0-50k-1`: valid (2.9s)
- [8/12] `pengrad-naive-s3-t1-c0-p0-w0-n0-sc50000-smasync-sd0-async-d0-50k-2`: valid (2.8s)
- [9/12] `pengrad-naive-s3-t1-c0-p0-w0-n0-sc50000-smasync-sd0-async-d0-50k-3`: valid (2.9s)
- [10/12] `telebof-naive-s3-t1-c0-p0-w0-n0-sc50000-smasync-sd0-async-d0-50k-1`: valid (2.8s)
- [11/12] `telebof-naive-s3-t1-c0-p0-w0-n0-sc50000-smasync-sd0-async-d0-50k-2`: valid (2.8s)
- [12/12] `telebof-naive-s3-t1-c0-p0-w0-n0-sc50000-smasync-sd0-async-d0-50k-3`: valid (2.8s)

Finished 2026-12-04T17:00:13: 12 runs, 0 invalid this session, 0 skipped.
