# Progress

- matrix: `runner/matrix-prod-methodology.json`
- started: 20261207-012907
- jdk: `default`
- resume: `python3 runner/runner.py run --matrix runner/matrix-prod-methodology.json --resume --run-dir results/20261207-methodology/20261207-012907`


## Preflight 20261207-012907
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`default`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 1 (allowed by --allow-java)
- sensors: temp=[16.8, 27.8, 48.0] C, freq=3842.5/4744.8/5300.0 MHz (min/avg/max)

- [1/45] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-1`: ok (50.6s)
- [2/45] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-2`: ok (50.5s)
- [3/45] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-3`: ok (50.4s)
- [4/45] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-1`: ok (27.6s)
- [5/45] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-2`: ok (27.6s)
- [6/45] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-3`: ok (27.6s)
- [7/45] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-1`: ok (13.7s)
- [8/45] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-2`: ok (13.7s)
- [9/45] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-3`: ok (13.7s)
- [10/45] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-1`: ok (9.2s)
- [11/45] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-2`: ok (9.1s)
- [12/45] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-3`: ok (9.0s)
- [13/45] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-1`: ok (6.8s)
- [14/45] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-2`: ok (6.8s)
- [15/45] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-3`: ok (6.7s)
- [16/45] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-1`: ok (50.2s)
- [17/45] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-2`: ok (50.5s)
- [18/45] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-3`: ok (50.7s)
- [19/45] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-1`: ok (50.1s)
- [20/45] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-2`: ok (50.0s)
- [21/45] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-3`: ok (50.1s)
- [22/45] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-1`: ok (16.5s)
- [23/45] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-2`: ok (16.2s)
- [24/45] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-3`: ok (16.0s)
- [25/45] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-1`: ok (9.6s)
- [26/45] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-2`: ok (9.6s)
- [27/45] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-3`: ok (9.6s)
- [28/45] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-1`: ok (6.9s)
- [29/45] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-2`: ok (6.8s)
- [30/45] `pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-3`: ok (6.8s)
- [31/45] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-1`: ok (50.8s)
- [32/45] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-2`: ok (50.9s)
- [33/45] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-3`: ok (51.0s)
- [34/45] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-1`: ok (50.2s)
- [35/45] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-2`: ok (50.1s)
- [36/45] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-3`: ok (50.2s)
- [37/45] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-1`: ok (16.8s)
- [38/45] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-2`: ok (16.6s)
- [39/45] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-3`: ok (17.4s)
- [40/45] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-1`: ok (9.7s)
- [41/45] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-2`: ok (9.9s)
- [42/45] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-3`: ok (9.8s)
- [43/45] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-1`: ok (7.1s)
- [44/45] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-2`: ok (7.0s)
- [45/45] `telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-3`: ok (7.0s)

Finished 2026-12-07T01:49:26: 45 runs, 0 invalid this session, 0 skipped.
