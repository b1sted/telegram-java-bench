# Progress

- matrix: `runner/matrix-10of10.json`
- started: 20261211-163043
- jdk: `default`
- resume: `python3 runner/runner.py run --matrix runner/matrix-10of10.json --resume --run-dir results/20261211-163043`


## Preflight 20261211-163043
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`default`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 0
- jdk25: not found (JDK 25 experiment skipped)
- sensors: temp=[16.8, 27.8, 49.0] C, freq=3912.2/4775.7/5304.4 MHz (min/avg/max)

- [1/42] `telegrambots-naive-s2-t1-c0-p0-w1000-n20000-mem256-naive-1`: valid (44.9s)
- [2/42] `telegrambots-naive-s2-t1-c0-p0-w1000-n20000-mem256-naive-2`: valid (44.3s)
- [3/42] `telegrambots-naive-s2-t1-c0-p0-w1000-n20000-mem256-naive-3`: valid (44.2s)
- [4/42] `telegrambots-tuned-s2-t50-c50-p0-w1000-n20000-mem256-unbounded-1`: valid (3.1s)
- [5/42] `telegrambots-tuned-s2-t50-c50-p0-w1000-n20000-mem256-unbounded-2`: valid (3.1s)
- [6/42] `telegrambots-tuned-s2-t50-c50-p0-w1000-n20000-mem256-unbounded-3`: valid (3.1s)
- [7/42] `telegrambots-tuned-s2-t50-c50-p0-w1000-n20000-qc1024-qpcaller_runs-mem256-bounded-cr-1`: valid (3.0s)
- [8/42] `telegrambots-tuned-s2-t50-c50-p0-w1000-n20000-qc1024-qpcaller_runs-mem256-bounded-cr-2`: valid (3.1s)
- [9/42] `telegrambots-tuned-s2-t50-c50-p0-w1000-n20000-qc1024-qpcaller_runs-mem256-bounded-cr-3`: valid (3.1s)
- [10/42] `telegrambots-tuned-s2-tvirtual-c200-p0-w1000-n20000-qc1024-qpsemaphore-mem256-bounded-vt-1`: valid (2.8s)
- [11/42] `telegrambots-tuned-s2-tvirtual-c200-p0-w1000-n20000-qc1024-qpsemaphore-mem256-bounded-vt-2`: valid (2.8s)
- [12/42] `telegrambots-tuned-s2-tvirtual-c200-p0-w1000-n20000-qc1024-qpsemaphore-mem256-bounded-vt-3`: valid (2.8s)
- [13/42] `pengrad-tuned-s2-t50-c50-p0-w500-n5000-unordered-1`: valid (2.7s)
- [14/42] `pengrad-tuned-s2-t50-c50-p0-w500-n5000-unordered-2`: valid (2.8s)
- [15/42] `pengrad-tuned-s2-t50-c50-p0-w500-n5000-unordered-3`: valid (2.8s)
- [16/42] `pengrad-tuned-s2-t50-c50-p0-w500-n5000-unordered-4`: valid (2.8s)
- [17/42] `pengrad-tuned-s2-t50-c50-p0-w500-n5000-unordered-5`: valid (2.7s)
- [18/42] `pengrad-tuned-s2-t50-c50-p0-w500-n5000-obc1-ordered-keyed-1`: valid (10.5s)
- [19/42] `pengrad-tuned-s2-t50-c50-p0-w500-n5000-obc1-ordered-keyed-2`: valid (10.4s)
- [20/42] `pengrad-tuned-s2-t50-c50-p0-w500-n5000-obc1-ordered-keyed-3`: valid (10.5s)
- [21/42] `pengrad-tuned-s2-t50-c50-p0-w500-n5000-obc1-ordered-keyed-4`: valid (10.5s)
- [22/42] `pengrad-tuned-s2-t50-c50-p0-w500-n5000-obc1-ordered-keyed-5`: valid (10.4s)
- [23/42] `telegrambots-tuned-s2-t50-c50-p0-w500-n5000-unordered-1`: valid (3.0s)
- [24/42] `telegrambots-tuned-s2-t50-c50-p0-w500-n5000-unordered-2`: valid (3.0s)
- [25/42] `telegrambots-tuned-s2-t50-c50-p0-w500-n5000-unordered-3`: valid (2.9s)
- [26/42] `telegrambots-tuned-s2-t50-c50-p0-w500-n5000-unordered-4`: valid (3.0s)
- [27/42] `telegrambots-tuned-s2-t50-c50-p0-w500-n5000-unordered-5`: valid (3.0s)
- [28/42] `telegrambots-tuned-s2-t50-c50-p0-w500-n5000-obc1-ordered-keyed-1`: valid (10.8s)
- [29/42] `telegrambots-tuned-s2-t50-c50-p0-w500-n5000-obc1-ordered-keyed-2`: valid (10.8s)
- [30/42] `telegrambots-tuned-s2-t50-c50-p0-w500-n5000-obc1-ordered-keyed-3`: valid (10.8s)
- [31/42] `telegrambots-tuned-s2-t50-c50-p0-w500-n5000-obc1-ordered-keyed-4`: valid (10.8s)
- [32/42] `telegrambots-tuned-s2-t50-c50-p0-w500-n5000-obc1-ordered-keyed-5`: valid (10.8s)
- [33/42] `baseline-tuned-s3-t1-c64-p0-w5000-n0-sc50000-smasync-sd0-async-d0-50k-c64-1`: valid (2.8s)
- [34/42] `baseline-tuned-s3-t1-c64-p0-w5000-n0-sc50000-smasync-sd0-async-d0-50k-c64-2`: valid (2.8s)
- [35/42] `baseline-tuned-s3-t1-c64-p0-w5000-n0-sc50000-smasync-sd0-async-d0-50k-c64-3`: valid (2.8s)
- [36/42] `baseline-tuned-s3-t1-c64-p0-w5000-n0-sc50000-smasync-sd0-async-d0-50k-c64-4`: valid (2.8s)
- [37/42] `baseline-tuned-s3-t1-c64-p0-w5000-n0-sc50000-smasync-sd0-async-d0-50k-c64-5`: valid (2.8s)
- [38/42] `baseline-tuned-s3-t1-c200-p0-w5000-n0-sc50000-smasync-sd0-async-d0-50k-c200-1`: valid (2.9s)
- [39/42] `baseline-tuned-s3-t1-c200-p0-w5000-n0-sc50000-smasync-sd0-async-d0-50k-c200-2`: valid (2.9s)
- [40/42] `baseline-tuned-s3-t1-c200-p0-w5000-n0-sc50000-smasync-sd0-async-d0-50k-c200-3`: valid (3.0s)
- [41/42] `baseline-tuned-s3-t1-c200-p0-w5000-n0-sc50000-smasync-sd0-async-d0-50k-c200-4`: valid (2.9s)
- [42/42] `baseline-tuned-s3-t1-c200-p0-w5000-n0-sc50000-smasync-sd0-async-d0-50k-c200-5`: valid (2.9s)

Finished 2026-12-11T16:37:32: 42 runs, 0 invalid this session, 0 skipped.
