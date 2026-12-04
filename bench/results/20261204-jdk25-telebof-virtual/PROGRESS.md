# Progress

- matrix: `results/20261204-jdk25-telebof-virtual/matrix.json`
- started: 20261204-161821
- jdk: `default`
- resume: `python3 runner/runner.py run --matrix results/20261204-jdk25-telebof-virtual/matrix.json --resume --run-dir results/20261204-jdk25-telebof-virtual`


## Preflight 20261204-161821
- governor: performance
- jdk: java version "25.0.5.1" 2026-11-17 LTS (`default`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 0
- jdk25: not found (JDK 25 experiment skipped)
- sensors: temp=[16.8, 27.8, 46.0] C, freq=3990.5/4640.9/5300.0 MHz (min/avg/max)

- [1/10] `telebof-naive-s1b-t1-c0-p0-w0-n200-tt200-tv1-jdk25-virtual-smoke-1`: **INVALID** bot_exited_mock_incomplete, lost=12, duplicates=10, not_completed (7.3s)
- [2/10] `telebof-naive-s1a-t1-c0-p0-w0-n50000-tt200-tv1-jdk25-virtual-s1a-1`: valid (3.1s)
- [3/10] `telebof-naive-s1a-t1-c0-p0-w0-n50000-tt200-tv1-jdk25-virtual-s1a-2`: valid (3.0s)
- [4/10] `telebof-naive-s1a-t1-c0-p0-w0-n50000-tt200-tv1-jdk25-virtual-s1a-3`: valid (3.0s)
- [5/10] `telebof-naive-s1b-t1-c0-p0-w0-n5000-tt200-tv1-jdk25-virtual-s1b-1`: **INVALID** bot_exited_mock_incomplete, lost=320, duplicates=256, errors=3, not_completed (7.4s)
- [6/10] `telebof-naive-s1b-t1-c0-p0-w0-n5000-tt200-tv1-jdk25-virtual-s1b-2`: **INVALID** bot_exited_mock_incomplete, lost=349, duplicates=283, errors=4, not_completed (7.3s)
- [7/10] `telebof-naive-s1b-t1-c0-p0-w0-n5000-tt200-tv1-jdk25-virtual-s1b-3`: **INVALID** bot_exited_mock_incomplete, lost=289, duplicates=241, errors=2, not_completed (7.3s)
- [8/10] `telebof-naive-s2-t1-c0-p0-w0-n1000-tt200-tv1-jdk25-virtual-s2-1`: **INVALID** bot_exited_mock_incomplete, lost=45, duplicates=43, not_completed (7.3s)
- [9/10] `telebof-naive-s2-t1-c0-p0-w0-n1000-tt200-tv1-jdk25-virtual-s2-2`: **INVALID** bot_exited_mock_incomplete, lost=58, duplicates=58, not_completed (7.3s)
- [10/10] `telebof-naive-s2-t1-c0-p0-w0-n1000-tt200-tv1-jdk25-virtual-s2-3`: **INVALID** bot_exited_mock_incomplete, lost=79, duplicates=75, not_completed (7.3s)

Finished 2026-12-04T16:19:42: 10 runs, 7 invalid this session, 0 skipped.
