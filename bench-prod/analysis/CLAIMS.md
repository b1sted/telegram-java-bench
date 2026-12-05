# CLAIMS

Source: `results/20261205-143741`

Every number below is taken from the listed run directories; `runs_glob` is relative to the results root.

| claim | value | valid | runs_glob |
|---|---|---|---|
| w1 baseline/javalin ack=async throughput | 8847.9 events/s | 1/1 | 20261205-143741/baseline-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 baseline/javalin ack=reply throughput | 15938.3 events/s | 1/1 | 20261205-143741/baseline-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 baseline/javalin ack p95 | 4.223 ms | 1/1 | 20261205-143741/baseline-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w1 pengrad/netty ack=async throughput | 8594.7 events/s | 1/1 | 20261205-143741/pengrad-w1-prod-netty-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 telegrambots/telegrambots ack=reply throughput | 10125.3 events/s | 1/1 | 20261205-143741/telegrambots-w2-prod-telegrambots-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 telegrambots/telegrambots ack p95 | 7.246 ms | 1/1 | 20261205-143741/telegrambots-w2-prod-telegrambots-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w3 baseline HTTPS/H2 delay=0 ms conc=5 throughput | 13058.4 messages/s | 1/1 | 20261205-143741/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 baseline HTTPS/H2 delay=0 ms conc=5 HTTP versions | h1=0 h2=20000 | 1/1 | 20261205-143741/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 baseline HTTP/1.1 delay=0 ms conc=64 throughput | 47430.8 messages/s | 1/1 | 20261205-143741/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 baseline HTTP/1.1 delay=0 ms conc=64 HTTP versions | h1=20000 h2=0 | 1/1 | 20261205-143741/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 baseline HTTP/1.1 delay=30 ms conc=64 throughput | 2072.7 messages/s | 1/1 | 20261205-143741/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 baseline HTTP/1.1 delay=30 ms conc=64 HTTP versions | h1=10000 h2=0 | 1/1 | 20261205-143741/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 baseline HTTPS/1.1 delay=0 ms conc=64 throughput | 31169.1 messages/s | 1/1 | 20261205-143741/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 baseline HTTPS/1.1 delay=0 ms conc=64 HTTP versions | h1=20000 h2=0 | 1/1 | 20261205-143741/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 baseline HTTPS/1.1 delay=30 ms conc=64 throughput | 2064.8 messages/s | 1/1 | 20261205-143741/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 baseline HTTPS/1.1 delay=30 ms conc=64 HTTP versions | h1=10000 h2=0 | 1/1 | 20261205-143741/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 baseline HTTPS/H2 delay=0 ms conc=64 throughput | 13034.9 messages/s | 1/1 | 20261205-143741/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 baseline HTTPS/H2 delay=0 ms conc=64 HTTP versions | h1=0 h2=20000 | 1/1 | 20261205-143741/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 baseline HTTPS/H2 delay=30 ms conc=64 throughput | 2075.1 messages/s | 1/1 | 20261205-143741/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 baseline HTTPS/H2 delay=30 ms conc=64 HTTP versions | h1=0 h2=10000 | 1/1 | 20261205-143741/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w4 baseline download 20 MB stream Xmx512m throughput | 79.8 events/s | 1/1 | 20261205-143741/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-* |
| w4 baseline download 20 MB stream Xmx512m GC | GC pause 12.3 ms total, heap 333 MiB | 1/1 | 20261205-143741/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-* |
| w4 baseline download 100 KB stream Xmx512m throughput | 356.9 events/s | 1/1 | 20261205-143741/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-* |
| w4 baseline download 100 KB stream Xmx512m GC | GC pause 7.4 ms total, heap 41 MiB | 1/1 | 20261205-143741/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-* |
| w4 baseline download 5 MB bytes Xmx512m throughput | 160.6 events/s | 1/1 | 20261205-143741/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-* |
| w4 baseline download 5 MB bytes Xmx512m GC | GC pause 12.3 ms total, heap 493 MiB | 1/1 | 20261205-143741/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-* |
| w4 baseline upload 5 MB stream Xmx512m throughput | 113.0 events/s | 1/1 | 20261205-143741/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n60-w0-* |
| w4 baseline upload 5 MB stream Xmx512m GC | GC pause 22.6 ms total, heap 289 MiB | 1/1 | 20261205-143741/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n60-w0-* |
| w5 baseline none delivery time | 420 ms, delivered 142/1200 | 1/1 | 20261205-143741/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-* |
| w5 baseline none 429 responses | 1058 | 1/1 | 20261205-143741/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-* |
| w5 baseline proactive delivery time | 23048 ms, delivered 1200/1200 | 1/1 | 20261205-143741/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-* |
| w5 baseline proactive 429 responses | 0 | 1/1 | 20261205-143741/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-* |
| w5 baseline reactive delivery time | 11949 ms, delivered 1200/1200 | 1/1 | 20261205-143741/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-* |
| w5 baseline reactive 429 responses | 11 | 1/1 | 20261205-143741/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-* |
| overall valid fraction | 18/18 (100.0%) | 18/18 | 20261205-143741/* |

