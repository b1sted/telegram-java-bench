# Progress

- matrix: `runner/matrix-prod-methodology.json`
- started: 20261207-005901
- jdk: `default`
- resume: `python3 runner/runner.py run --matrix runner/matrix-prod-methodology.json --resume --run-dir results/20261207-methodology/20261207-005901`


## Preflight 20261207-005901
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`default`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 1 (allowed by --allow-java)
- sensors: temp=[16.8, 27.8, 50.0] C, freq=3941.2/4770.0/5300.0 MHz (min/avg/max)

- [1/51] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-1`: diagnostic (6.2s)
- [2/51] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-2`: diagnostic (6.2s)
- [3/51] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-3`: diagnostic (6.3s)
- [4/51] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-4`: diagnostic (6.2s)
- [5/51] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-5`: diagnostic (6.3s)
- [6/51] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-1`: ok (45.2s)
- [7/51] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-2`: ok (45.3s)
- [8/51] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-3`: ok (45.2s)
- [9/51] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-4`: ok (45.2s)
- [10/51] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-5`: ok (45.2s)
- [11/51] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-1`: ok (46.8s)
- [12/51] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-2`: ok (46.7s)
- [13/51] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-3`: ok (51.7s)
- [14/51] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-4`: ok (46.7s)
- [15/51] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-5`: ok (47.7s)
- [16/51] `pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-1`: diagnostic (6.0s)
- [17/51] `pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-2`: diagnostic (5.9s)
- [18/51] `pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-3`: diagnostic (5.9s)
- [19/51] `pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-4`: diagnostic (5.9s)
- [20/51] `pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-5`: diagnostic (5.9s)
- [21/51] `pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-1`: ok (44.8s)
- [22/51] `pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-2`: ok (44.8s)
- [23/51] `pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-3`: ok (44.8s)
- [24/51] `pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-4`: ok (44.8s)
- [25/51] `pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-5`: ok (44.8s)
- [26/51] `pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-1`: ok (46.4s)
- [27/51] `pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-2`: ok (46.5s)
- [28/51] `pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-3`: ok (46.4s)
- [29/51] `pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-4`: ok (46.4s)
- [30/51] `pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-5`: ok (46.5s)
- [31/51] `telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-1`: diagnostic (6.0s)
- [32/51] `telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-2`: diagnostic (6.0s)
- [33/51] `telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-3`: diagnostic (6.0s)
- [34/51] `telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-4`: diagnostic (6.0s)
- [35/51] `telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-5`: diagnostic (6.1s)
- [36/51] `telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-1`: ok (45.0s)
- [37/51] `telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-2`: ok (45.0s)
- [38/51] `telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-3`: ok (45.1s)
- [39/51] `telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-4`: ok (45.0s)
- [40/51] `telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-5`: ok (45.0s)
- [41/51] `telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-1`: ok (46.6s)
- [42/51] `telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-2`: ok (46.5s)
- [43/51] `telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-3`: ok (46.4s)
- [44/51] `telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-4`: ok (46.6s)
- [45/51] `telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-5`: ok (46.5s)
- [46/51] `telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-1`: diagnostic (5.9s)
- [47/51] `telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-2`: diagnostic (5.9s)
- [48/51] `telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-1`: ok (44.8s)
- [49/51] `telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-2`: ok (44.8s)
- [50/51] `telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-1`: ok (46.5s)
- [51/51] `telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-2`: ok (46.4s)

Finished 2026-12-07T01:28:30: 51 runs, 0 invalid this session, 0 skipped.
