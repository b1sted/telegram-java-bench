# CLAIMS

Source: `results/20261207-methodology/20261207-021458`

Every number below is taken from the listed run directories; `runs_glob` is relative to the results root.

Groups whose throughput or wall-time CV exceeds 10% are marked `unstable` in `summary.md`; their medians are still reported but should be treated as noisy.

| claim | value | valid | runs_glob |
|---|---|---|---|
| w3 pengrad HTTPS/H2 delay=30 ms conc=10 throughput | 293.3 messages/s | 3/3 | 20261207-021458/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c10-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=10 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-021458/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c10-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=2 throughput | 32.9 messages/s | 3/3 | 20261207-021458/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c2-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=2 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-021458/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c2-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=5 throughput | 130.8 messages/s | 3/3 | 20261207-021458/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c5-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=5 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-021458/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c5-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=10 throughput | 294.2 messages/s | 3/3 | 20261207-021458/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c10-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=10 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-021458/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c10-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=2 throughput | 33.0 messages/s | 3/3 | 20261207-021458/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c2-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=2 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-021458/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c2-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=5 throughput | 130.3 messages/s | 3/3 | 20261207-021458/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c5-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=5 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-021458/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c5-* |
| overall valid fraction | 18/18 (100.0%) | 18/18 | 20261207-021458/* |

