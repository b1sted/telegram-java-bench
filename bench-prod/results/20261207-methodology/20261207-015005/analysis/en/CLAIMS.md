# CLAIMS

Source: `results/20261207-methodology/20261207-015005`

Every number below is taken from the listed run directories; `runs_glob` is relative to the results root.

Groups whose throughput or wall-time CV exceeds 10% are marked `unstable` in `summary.md`; their medians are still reported but should be treated as noisy.

| claim | value | valid | runs_glob |
|---|---|---|---|
| w3 baseline HTTPS/H2 delay=30 ms conc=1 throughput | 32.2 messages/s | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-1-* |
| w3 baseline HTTPS/H2 delay=30 ms conc=1 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-1-* |
| w3 baseline HTTPS/H2 delay=30 ms conc=10 throughput | 318.5 messages/s | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-10-* |
| w3 baseline HTTPS/H2 delay=30 ms conc=10 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-10-* |
| w3 baseline HTTPS/H2 delay=30 ms conc=2 throughput | 64.5 messages/s | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-2-* |
| w3 baseline HTTPS/H2 delay=30 ms conc=2 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-2-* |
| w3 baseline HTTPS/H2 delay=30 ms conc=20 throughput | 633.3 messages/s | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-20-* |
| w3 baseline HTTPS/H2 delay=30 ms conc=20 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-20-* |
| w3 baseline HTTPS/H2 delay=30 ms conc=5 throughput | 161.1 messages/s | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-5-* |
| w3 baseline HTTPS/H2 delay=30 ms conc=5 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-5-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=1 throughput | 32.5 messages/s | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-1-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=1 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-1-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=10 throughput | 290.8 messages/s | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-10-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=10 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-10-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=2 throughput | 32.9 messages/s | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-2-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=2 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-2-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=20 throughput | 616.7 messages/s | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-20-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=20 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-20-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=5 throughput | 128.9 messages/s | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-5-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=5 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-5-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=1 throughput | 32.4 messages/s | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-1-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=1 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-1-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=10 throughput | 291.2 messages/s | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-10-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=10 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-10-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=2 throughput | 32.8 messages/s | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-2-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=2 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-2-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=20 throughput | 616.6 messages/s | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-20-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=20 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-20-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=5 throughput | 122.1 messages/s | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-5-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=5 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-5-* |
| overall valid fraction | 45/45 (100.0%) | 45/45 | 20261207-015005/* |

