# CLAIMS

Source: `results/20261211-181207`

Every number below is taken from the listed run directories; `runs_glob` is relative to the results root.

Groups whose throughput or wall-time CV exceeds 10% are marked `unstable` in `summary.md`; their medians are still reported but should be treated as noisy.

| claim | value | valid | runs_glob |
|---|---|---|---|
| w3 baseline HTTPS/1.1 delay=0 ms conc=64 throughput | 3457.4 messages/s | 5/5 | 20261211-181207/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-* |
| w3 baseline HTTPS/1.1 delay=0 ms conc=64 HTTP versions | h1=5000 h2=0 | 5/5 | 20261211-181207/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-* |
| w3 baseline HTTPS/H2 delay=0 ms conc=64 throughput | 2498.9 messages/s | 5/5 | 20261211-181207/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-* |
| w3 baseline HTTPS/H2 delay=0 ms conc=64 HTTP versions | h1=0 h2=5000 | 5/5 | 20261211-181207/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-* |
| w3 pengrad HTTPS/1.1 delay=0 ms conc=64 throughput | 3319.2 messages/s | 5/5 | 20261211-181207/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-* |
| w3 pengrad HTTPS/1.1 delay=0 ms conc=64 HTTP versions | h1=5000 h2=0 | 5/5 | 20261211-181207/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-* |
| w3 pengrad HTTPS/H2 delay=0 ms conc=64 throughput | 2818.2 messages/s | 5/5 | 20261211-181207/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-* |
| w3 pengrad HTTPS/H2 delay=0 ms conc=64 HTTP versions | h1=0 h2=5000 | 5/5 | 20261211-181207/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-* |
| w3 telegrambots HTTPS/1.1 delay=0 ms conc=64 throughput | 3304.9 messages/s | 5/5 | 20261211-181207/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-* |
| w3 telegrambots HTTPS/1.1 delay=0 ms conc=64 HTTP versions | h1=5000 h2=0 | 5/5 | 20261211-181207/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-* |
| w3 telegrambots HTTPS/H2 delay=0 ms conc=64 throughput | 2885.1 messages/s | 5/5 | 20261211-181207/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-* |
| w3 telegrambots HTTPS/H2 delay=0 ms conc=64 HTTP versions | h1=0 h2=5000 | 5/5 | 20261211-181207/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-* |
| overall valid fraction | 30/30 (100.0%) | 30/30 | 20261211-181207/* |

