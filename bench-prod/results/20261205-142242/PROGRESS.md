# Progress

- matrix: `runner/matrix-prod-smoke.json`
- started: 20261205-142242
- jdk: `/usr/lib/jvm/java-21-openjdk`
- resume: `python3 runner/runner.py run --matrix runner/matrix-prod-smoke.json --resume --run-dir results/20261205-142242`


## Preflight 20261205-142242
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`/usr/lib/jvm/java-21-openjdk`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 0
- sensors: temp=[16.8, 27.8, 48.0] C, freq=3975.2/4764.7/5300.0 MHz (min/avg/max)

- [1/18] `baseline-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-1`: ok (5.8s)
- [2/18] `pengrad-w1-prod-netty-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-1`: ok (4.9s)
- [3/18] `baseline-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-1`: ok (5.0s)
- [4/18] `telegrambots-w2-prod-telegrambots-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-1`: ok (5.7s)
- [5/18] `baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-1`: ok (4.6s)
- [6/18] `baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-1`: ok (5.3s)
- [7/18] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-1`: ok (6.2s)
- [8/18] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-1`: ok (6.5s)
- [9/18] `baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-1`: ok (8.8s)
- [10/18] `baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-1`: ok (9.3s)
- [11/18] `baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-1`: ok (9.3s)
- [12/18] `baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-1`: ok (4.8s)
- [13/18] `baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-1`: ok (4.7s)
- [14/18] `baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-1`: ok (4.7s)
- [15/18] `baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n60-w0-1`: ok (4.7s)
- [16/18] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-1`: diagnostic (6.3s)
- [17/18] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-1`: ok (66.2s)
- [18/18] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-1`: ok (66.3s)

Finished 2026-12-05T14:26:50: 18 runs, 0 invalid this session, 0 skipped.
