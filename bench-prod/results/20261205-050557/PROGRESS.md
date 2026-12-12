# Progress

- matrix: `runner/matrix-prod-smoke.json`
- started: 20261205-050557
- jdk: `default`
- resume: `python3 runner/runner.py run --matrix runner/matrix-prod-smoke.json --resume --run-dir results/20261205-050557`


## Preflight 20261205-050557
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`default`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 0
- sensors: temp=[16.8, 27.8, 47.0] C, freq=3987.4/4714.4/5300.1 MHz (min/avg/max)

- [1/17] `baseline-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n800-w100-1`: ok (4.7s)
- [2/17] `pengrad-w1-prod-netty-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n800-w100-1`: ok (4.6s)
- [3/17] `baseline-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n800-w100-1`: ok (4.6s)
- [4/17] `telegrambots-w2-prod-telegrambots-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n800-w100-1`: ok (4.8s)
- [5/17] `baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc800-n0-w100-1`: ok (4.0s)
- [6/17] `baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc800-n0-w100-1`: ok (4.4s)
- [7/17] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc800-n0-w100-1`: ok (4.7s)
- [8/17] `baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc400-n0-w50-1`: ok (4.3s)
- [9/17] `baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc400-n0-w50-1`: ok (4.8s)
- [10/17] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc400-n0-w50-1`: ok (4.7s)
- [11/17] `baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n40-w0-1`: ok (4.7s)
- [12/17] `baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n20-w0-1`: ok (4.6s)
- [13/17] `baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n10-w0-1`: ok (4.7s)
- [14/17] `baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n10-w0-1`: ok (4.6s)
- [15/17] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc300-n0-w0-1`: diagnostic (6.0s)
- [16/17] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc300-n0-w0-1`: ok (6.1s)
- [17/17] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc300-n0-w0-1`: ok (6.6s)

Finished 2026-12-05T05:07:37: 17 runs, 0 invalid this session, 0 skipped.
