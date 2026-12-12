# Progress

- matrix: `runner/matrix-prod-netem-10of10.json`
- started: 20261211-181207
- jdk: `default`
- resume: `python3 runner/runner.py run --matrix runner/matrix-prod-netem-10of10.json --resume --run-dir results/20261211-181207`


## Preflight 20261211-181207
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`default`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 0
- sensors: temp=[16.8, 27.8, 44.0] C, freq=3991.1/4711.2/5300.0 MHz (min/avg/max)

- [1/30] `baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-1`: ok (6.1s)
- [2/30] `baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-2`: ok (6.2s)
- [3/30] `baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-3`: ok (6.0s)
- [4/30] `baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-4`: ok (6.2s)
- [5/30] `baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-5`: ok (6.2s)
- [6/30] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-1`: ok (7.0s)
- [7/30] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-2`: ok (7.5s)
- [8/30] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-3`: ok (7.0s)
- [9/30] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-4`: ok (7.0s)
- [10/30] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-5`: ok (6.9s)
- [11/30] `pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-1`: ok (5.9s)
- [12/30] `pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-2`: ok (5.9s)
- [13/30] `pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-3`: ok (5.8s)
- [14/30] `pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-4`: ok (5.8s)
- [15/30] `pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-5`: ok (5.9s)
- [16/30] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-1`: ok (6.5s)
- [17/30] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-2`: ok (6.8s)
- [18/30] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-3`: ok (6.7s)
- [19/30] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-4`: ok (6.7s)
- [20/30] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-5`: ok (6.8s)
- [21/30] `telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-1`: ok (5.8s)
- [22/30] `telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-2`: ok (7.0s)
- [23/30] `telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-3`: ok (6.1s)
- [24/30] `telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-4`: ok (6.0s)
- [25/30] `telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-5`: ok (5.9s)
- [26/30] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-1`: ok (6.7s)
- [27/30] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-2`: ok (6.9s)
- [28/30] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-3`: ok (6.7s)
- [29/30] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-4`: ok (6.7s)
- [30/30] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-5`: ok (6.7s)

Finished 2026-12-11T18:16:22: 30 runs, 0 invalid this session, 0 skipped.
