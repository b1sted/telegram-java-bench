# CLAIMS

Source: `results/20261207-methodology/20261207-005521`

Every number below is taken from the listed run directories; `runs_glob` is relative to the results root.

Groups whose throughput or wall-time CV exceeds 10% are marked `unstable` in `summary.md`; their medians are still reported but should be treated as noisy.

| claim | value | valid | runs_glob |
|---|---|---|---|
| w1 baseline/javalin ack=async throughput | 11575.8 events/s | 5/5 | 20261207-005521/baseline-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-* |
| w2 baseline/javalin ack=reply throughput | 8942.9 events/s | 5/5 | 20261207-005521/baseline-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-* |
| w2 baseline/javalin ack p95 | 7.807 ms | 5/5 | 20261207-005521/baseline-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-* |
| w1 pengrad/javalin ack=async throughput | 8821.5 events/s | 5/5 | 20261207-005521/pengrad-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-* |
| w2 pengrad/javalin ack=reply throughput | 12369.8 events/s | 5/5 | 20261207-005521/pengrad-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-* |
| w2 pengrad/javalin ack p95 | 6.050 ms | 5/5 | 20261207-005521/pengrad-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-* |
| overall valid fraction | 20/20 (100.0%) | 20/20 | 20261207-005521/* |

