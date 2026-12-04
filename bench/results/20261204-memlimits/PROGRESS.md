# Progress

- matrix: `results/20261204-memlimits/matrix.json`
- started: 20261204-173820
- jdk: `default`
- resume: `python3 runner/runner.py run --matrix results/20261204-memlimits/matrix.json --resume --run-dir results/20261204-memlimits`


## Preflight 20261204-173820
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`default`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 0
- jdk25: not found (JDK 25 experiment skipped)
- sensors: temp=[16.8, 27.8, 42.0] C, freq=3882.8/4773.1/5301.9 MHz (min/avg/max)

- [1/45] `baseline-naive-s1b-t8-c0-p0-w0-n50000-heap1g-1`: valid (3.5s)
- [2/45] `baseline-naive-s1b-t8-c0-p0-w0-n50000-heap1g-2`: valid (3.4s)
- [3/45] `baseline-naive-s1b-t8-c0-p0-w0-n50000-heap1g-3`: valid (3.5s)
- [4/45] `baseline-naive-s1b-t8-c0-p0-w0-n50000-heap1g-4`: valid (3.4s)
- [5/45] `baseline-naive-s1b-t8-c0-p0-w0-n50000-heap1g-5`: valid (3.4s)
- [6/45] `pengrad-naive-s1b-t1-c0-p0-w0-n50000-heap1g-1`: valid (4.3s)
- [7/45] `pengrad-naive-s1b-t1-c0-p0-w0-n50000-heap1g-2`: valid (4.3s)
- [8/45] `pengrad-naive-s1b-t1-c0-p0-w0-n50000-heap1g-3`: valid (4.3s)
- [9/45] `pengrad-naive-s1b-t1-c0-p0-w0-n50000-heap1g-4`: valid (4.3s)
- [10/45] `pengrad-naive-s1b-t1-c0-p0-w0-n50000-heap1g-5`: valid (4.2s)
- [11/45] `telegrambots-naive-s1b-t1-c0-p0-w0-n50000-heap1g-1`: valid (4.5s)
- [12/45] `telegrambots-naive-s1b-t1-c0-p0-w0-n50000-heap1g-2`: valid (4.5s)
- [13/45] `telegrambots-naive-s1b-t1-c0-p0-w0-n50000-heap1g-3`: valid (4.5s)
- [14/45] `telegrambots-naive-s1b-t1-c0-p0-w0-n50000-heap1g-4`: valid (4.6s)
- [15/45] `telegrambots-naive-s1b-t1-c0-p0-w0-n50000-heap1g-5`: valid (4.5s)
- [16/45] `baseline-naive-s1b-t8-c0-p0-w0-n50000-heap512m-1`: valid (3.4s)
- [17/45] `baseline-naive-s1b-t8-c0-p0-w0-n50000-heap512m-2`: valid (3.5s)
- [18/45] `baseline-naive-s1b-t8-c0-p0-w0-n50000-heap512m-3`: valid (3.5s)
- [19/45] `baseline-naive-s1b-t8-c0-p0-w0-n50000-heap512m-4`: valid (3.4s)
- [20/45] `baseline-naive-s1b-t8-c0-p0-w0-n50000-heap512m-5`: valid (3.4s)
- [21/45] `pengrad-naive-s1b-t1-c0-p0-w0-n50000-heap512m-1`: valid (4.2s)
- [22/45] `pengrad-naive-s1b-t1-c0-p0-w0-n50000-heap512m-2`: valid (4.2s)
- [23/45] `pengrad-naive-s1b-t1-c0-p0-w0-n50000-heap512m-3`: valid (4.2s)
- [24/45] `pengrad-naive-s1b-t1-c0-p0-w0-n50000-heap512m-4`: valid (4.2s)
- [25/45] `pengrad-naive-s1b-t1-c0-p0-w0-n50000-heap512m-5`: valid (4.2s)
- [26/45] `telegrambots-naive-s1b-t1-c0-p0-w0-n50000-heap512m-1`: valid (4.5s)
- [27/45] `telegrambots-naive-s1b-t1-c0-p0-w0-n50000-heap512m-2`: valid (4.6s)
- [28/45] `telegrambots-naive-s1b-t1-c0-p0-w0-n50000-heap512m-3`: valid (4.5s)
- [29/45] `telegrambots-naive-s1b-t1-c0-p0-w0-n50000-heap512m-4`: valid (4.5s)
- [30/45] `telegrambots-naive-s1b-t1-c0-p0-w0-n50000-heap512m-5`: valid (4.6s)
- [31/45] `baseline-naive-s1b-t8-c0-p0-w0-n50000-heap256m-1`: valid (3.4s)
- [32/45] `baseline-naive-s1b-t8-c0-p0-w0-n50000-heap256m-2`: valid (3.4s)
- [33/45] `baseline-naive-s1b-t8-c0-p0-w0-n50000-heap256m-3`: valid (3.4s)
- [34/45] `baseline-naive-s1b-t8-c0-p0-w0-n50000-heap256m-4`: valid (3.4s)
- [35/45] `baseline-naive-s1b-t8-c0-p0-w0-n50000-heap256m-5`: valid (3.4s)
- [36/45] `pengrad-naive-s1b-t1-c0-p0-w0-n50000-heap256m-1`: valid (4.2s)
- [37/45] `pengrad-naive-s1b-t1-c0-p0-w0-n50000-heap256m-2`: valid (4.2s)
- [38/45] `pengrad-naive-s1b-t1-c0-p0-w0-n50000-heap256m-3`: valid (4.2s)
- [39/45] `pengrad-naive-s1b-t1-c0-p0-w0-n50000-heap256m-4`: valid (4.3s)
- [40/45] `pengrad-naive-s1b-t1-c0-p0-w0-n50000-heap256m-5`: valid (4.2s)
- [41/45] `telegrambots-naive-s1b-t1-c0-p0-w0-n50000-heap256m-1`: valid (6.4s)
- [42/45] `telegrambots-naive-s1b-t1-c0-p0-w0-n50000-heap256m-2`: valid (5.9s)
- [43/45] `telegrambots-naive-s1b-t1-c0-p0-w0-n50000-heap256m-3`: valid (5.3s)
- [44/45] `telegrambots-naive-s1b-t1-c0-p0-w0-n50000-heap256m-4`: valid (5.8s)
- [45/45] `telegrambots-naive-s1b-t1-c0-p0-w0-n50000-heap256m-5`: valid (5.6s)

Finished 2026-12-04T17:43:46: 45 runs, 0 invalid this session, 0 skipped.
