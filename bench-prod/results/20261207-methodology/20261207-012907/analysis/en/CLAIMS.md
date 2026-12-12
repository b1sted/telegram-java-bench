# CLAIMS

Source: `results/20261207-methodology/20261207-012907`

Every number below is taken from the listed run directories; `runs_glob` is relative to the results root.

Groups whose throughput or wall-time CV exceeds 10% are marked `unstable` in `summary.md`; their medians are still reported but should be treated as noisy.

| claim | value | valid | runs_glob |
|---|---|---|---|
| w3 baseline HTTPS/H2 delay=30 ms conc=20 throughput | 639.3 messages/s | 3/3 | 20261207-012907/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-* |
| w3 baseline HTTPS/H2 delay=30 ms conc=20 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-012907/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=20 throughput | 609.6 messages/s | 3/3 | 20261207-012907/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=20 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-012907/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=20 throughput | 615.9 messages/s | 3/3 | 20261207-012907/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=20 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-012907/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-* |
| overall valid fraction | 9/9 (100.0%) | 9/9 | 20261207-012907/* |

