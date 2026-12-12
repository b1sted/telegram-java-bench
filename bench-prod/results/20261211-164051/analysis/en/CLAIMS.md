# CLAIMS

Source: `results/20261211-164051`

Every number below is taken from the listed run directories; `runs_glob` is relative to the results root.

Groups whose throughput or wall-time CV exceeds 10% are marked `unstable` in `summary.md`; their medians are still reported but should be treated as noisy.

| claim | value | valid | runs_glob |
|---|---|---|---|
| w1 pengrad/javalin ack=async throughput | 10672.5 events/s | 5/5 | 20261211-164051/pengrad-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-ablation-nosecret-bytes-* |
| w1 pengrad/javalin ack=async throughput | 16372.9 events/s | 5/5 | 20261211-164051/pengrad-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-ablation-nosecret-bytes-* |
| w1 pengrad/javalin ack=async throughput | 11040.4 events/s | 5/5 | 20261211-164051/pengrad-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-ablation-nosecret-bytes-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=0 throughput | 253.1 messages/s | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-nosem-host10-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=0 HTTP versions | h1=0 h2=1500 | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-nosem-host10-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=0 throughput | 29.4 messages/s | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-nosem-host10-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=0 throughput | 113.3 messages/s | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-nosem-host10-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=10 throughput | 290.1 messages/s | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem10-host10-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=10 HTTP versions | h1=0 h2=1500 | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem10-host10-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=10 throughput | 288.4 messages/s | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem10-host10-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=11 throughput | 290.3 messages/s | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem11-host10-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=11 HTTP versions | h1=0 h2=1500 | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem11-host10-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=2 throughput | 32.8 messages/s | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem2-host2-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=2 HTTP versions | h1=0 h2=1500 | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem2-host2-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=3 throughput | 32.8 messages/s | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem3-host2-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=3 HTTP versions | h1=0 h2=1500 | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem3-host2-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=5 throughput | 126.4 messages/s | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem5-host5-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=5 HTTP versions | h1=0 h2=1500 | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem5-host5-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=5 throughput | 126.5 messages/s | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem5-host5-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=6 throughput | 127.5 messages/s | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-host5-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=6 HTTP versions | h1=0 h2=1500 | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-host5-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=0 throughput | 253.0 messages/s | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-nosem-host10-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=0 HTTP versions | h1=0 h2=1500 | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-nosem-host10-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=0 throughput | 29.4 messages/s | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-nosem-host10-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=0 throughput | 115.2 messages/s | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-nosem-host10-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=10 throughput | 291.4 messages/s | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem10-host10-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=10 HTTP versions | h1=0 h2=1500 | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem10-host10-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=10 throughput | 293.6 messages/s | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem10-host10-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=11 throughput | 292.9 messages/s | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem11-host10-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=11 HTTP versions | h1=0 h2=1500 | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem11-host10-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=2 throughput | 32.8 messages/s | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem2-host2-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=2 HTTP versions | h1=0 h2=1500 | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem2-host2-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=3 throughput | 32.8 messages/s | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem3-host2-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=3 HTTP versions | h1=0 h2=1500 | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem3-host2-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=5 throughput | 119.9 messages/s | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem5-host5-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=5 HTTP versions | h1=0 h2=1500 | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem5-host5-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=5 throughput | 127.1 messages/s | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem5-host5-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=6 throughput | 128.9 messages/s | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-host5-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=6 HTTP versions | h1=0 h2=1500 | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-host5-* |
| w5 baseline proactive delivery time | 41822 ms, delivered 1200/1200 | 5/5 | 20261211-164051/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-nonblocking-proactive-t8-* |
| w5 baseline proactive 429 responses | 0 | 5/5 | 20261211-164051/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-nonblocking-proactive-t8-* |
| w5 baseline proactive delivery time | 41819 ms, delivered 1200/1200 | 5/5 | 20261211-164051/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-nonblocking-proactive-t8-* |
| w5 baseline reactive delivery time | 80073 ms, delivered 1200/1200 | 5/5 | 20261211-164051/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-starvation-reactive-t8-* |
| w5 baseline reactive 429 responses | 312 | 5/5 | 20261211-164051/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-starvation-reactive-t8-* |
| w5 pengrad proactive delivery time | 41822 ms, delivered 1200/1200 | 5/5 | 20261211-164051/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-nonblocking-proactive-t8-* |
| w5 pengrad proactive 429 responses | 0 | 5/5 | 20261211-164051/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-nonblocking-proactive-t8-* |
| w5 pengrad proactive delivery time | 41821 ms, delivered 1200/1200 | 5/5 | 20261211-164051/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-nonblocking-proactive-t8-* |
| w5 pengrad reactive delivery time | 80075 ms, delivered 1200/1200 | 5/5 | 20261211-164051/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-starvation-reactive-t8-* |
| w5 pengrad reactive 429 responses | 312 | 5/5 | 20261211-164051/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-starvation-reactive-t8-* |
| w5 telegrambots proactive delivery time | 41805 ms, delivered 1200/1200 | 5/5 | 20261211-164051/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-nonblocking-proactive-t8-* |
| w5 telegrambots proactive 429 responses | 0 | 5/5 | 20261211-164051/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-nonblocking-proactive-t8-* |
| w5 telegrambots reactive delivery time | 80150 ms, delivered 1200/1200 | 5/5 | 20261211-164051/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-starvation-reactive-t8-* |
| w5 telegrambots reactive 429 responses | 312 | 5/5 | 20261211-164051/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-starvation-reactive-t8-* |
| overall valid fraction | 132/147 (89.8%) | 132/147 | 20261211-164051/* |

