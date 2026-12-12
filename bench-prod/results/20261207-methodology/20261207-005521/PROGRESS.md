# Progress

- matrix: `runner/matrix-prod-methodology.json`
- started: 20261207-005521
- jdk: `default`
- resume: `python3 runner/runner.py run --matrix runner/matrix-prod-methodology.json --resume --run-dir results/20261207-methodology/20261207-005521`


## Preflight 20261207-005521
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`default`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 1 (allowed by --allow-java)
- sensors: temp=[16.8, 27.8, 48.0] C, freq=3994.2/4769.8/5302.3 MHz (min/avg/max)

- [1/20] `baseline-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-1`: ok (5.7s)
- [2/20] `baseline-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-2`: ok (5.7s)
- [3/20] `baseline-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-3`: ok (5.7s)
- [4/20] `baseline-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-4`: ok (5.7s)
- [5/20] `baseline-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-5`: ok (5.7s)
- [6/20] `pengrad-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-1`: ok (5.7s)
- [7/20] `pengrad-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-2`: ok (5.7s)
- [8/20] `pengrad-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-3`: ok (5.2s)
- [9/20] `pengrad-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-4`: ok (5.7s)
- [10/20] `pengrad-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-5`: ok (5.6s)
- [11/20] `baseline-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-1`: ok (5.1s)
- [12/20] `baseline-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-2`: ok (5.1s)
- [13/20] `baseline-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-3`: ok (5.2s)
- [14/20] `baseline-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-4`: ok (5.2s)
- [15/20] `baseline-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-5`: ok (5.1s)
- [16/20] `pengrad-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-1`: ok (5.0s)
- [17/20] `pengrad-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-2`: ok (4.9s)
- [18/20] `pengrad-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-3`: ok (5.0s)
- [19/20] `pengrad-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-4`: ok (5.0s)
- [20/20] `pengrad-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-5`: ok (5.0s)

Finished 2026-12-07T00:57:49: 20 runs, 0 invalid this session, 0 skipped.
