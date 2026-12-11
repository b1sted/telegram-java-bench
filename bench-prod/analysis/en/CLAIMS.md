# CLAIMS

Source: `results/20261205-144354`

Every number below is taken from the listed run directories; `runs_glob` is relative to the results root.

Groups whose throughput or wall-time CV exceeds 10% are marked `unstable` in `summary.md`; their medians are still reported but should be treated as noisy.

| claim | value | valid | runs_glob |
|---|---|---|---|
| w1 baseline/javalin ack=async throughput | 9154.7 events/s | 5/5 | 20261205-144354/baseline-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w1 baseline/netty ack=async throughput | 13526.2 events/s | 5/5 | 20261205-144354/baseline-w1-prod-netty-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 baseline/javalin ack=reply throughput | 13003.2 events/s | 5/5 | 20261205-144354/baseline-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 baseline/javalin ack p95 | 4.415 ms | 5/5 | 20261205-144354/baseline-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 baseline/netty ack=reply throughput | 19922.0 events/s | 5/5 | 20261205-144354/baseline-w2-prod-netty-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 baseline/netty ack p95 | 2.445 ms | 5/5 | 20261205-144354/baseline-w2-prod-netty-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w1 pengrad/javalin ack=async throughput | 7758.0 events/s | 5/5 | 20261205-144354/pengrad-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w1 pengrad/netty ack=async throughput | 8455.3 events/s | 5/5 | 20261205-144354/pengrad-w1-prod-netty-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w1 pengrad/tomcat ack=async throughput | 8042.8 events/s | 4/5 | 20261205-144354/pengrad-w1-prod-tomcat-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w1 pengrad/tomcat-vt ack=async throughput | 7880.5 events/s | 5/5 | 20261205-144354/pengrad-w1-prod-tomcat-vt-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 pengrad/javalin ack=reply throughput | 15701.9 events/s | 5/5 | 20261205-144354/pengrad-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 pengrad/javalin ack p95 | 4.030 ms | 5/5 | 20261205-144354/pengrad-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 pengrad/netty ack=reply throughput | 16577.5 events/s | 5/5 | 20261205-144354/pengrad-w2-prod-netty-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 pengrad/netty ack p95 | 4.133 ms | 5/5 | 20261205-144354/pengrad-w2-prod-netty-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 pengrad/tomcat ack=reply throughput | 17875.1 events/s | 3/5 | 20261205-144354/pengrad-w2-prod-tomcat-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 pengrad/tomcat ack p95 | 3.568 ms | 3/5 | 20261205-144354/pengrad-w2-prod-tomcat-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 pengrad/tomcat-vt ack=reply throughput | 16932.2 events/s | 5/5 | 20261205-144354/pengrad-w2-prod-tomcat-vt-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 pengrad/tomcat-vt ack p95 | 4.256 ms | 5/5 | 20261205-144354/pengrad-w2-prod-tomcat-vt-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w1 telebof/javalin ack=async throughput | 8057.9 events/s | 2/2 | 20261205-144354/telebof-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-telebof-race-* |
| w2 telebof/javalin ack=reply throughput | 16085.8 events/s | 2/2 | 20261205-144354/telebof-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-telebof-race-* |
| w2 telebof/javalin ack p95 | 3.658 ms | 2/2 | 20261205-144354/telebof-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-telebof-race-* |
| w1 telegrambots/telegrambots ack=async throughput | 16416.8 events/s | 5/5 | 20261205-144354/telegrambots-w1-prod-telegrambots-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 telegrambots/telegrambots ack=reply throughput | 12982.0 events/s | 5/5 | 20261205-144354/telegrambots-w2-prod-telegrambots-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 telegrambots/telegrambots ack p95 | 5.747 ms | 5/5 | 20261205-144354/telegrambots-w2-prod-telegrambots-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w3 baseline HTTP/1.1 delay=0 ms conc=5 throughput | 35070.0 messages/s | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 baseline HTTP/1.1 delay=0 ms conc=5 HTTP versions | h1=20000 h2=0 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 baseline HTTP/1.1 delay=30 ms conc=5 throughput | 165.2 messages/s | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 baseline HTTP/1.1 delay=30 ms conc=5 HTTP versions | h1=10000 h2=0 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 baseline HTTPS/1.1 delay=0 ms conc=5 throughput | 25053.4 messages/s | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 baseline HTTPS/1.1 delay=0 ms conc=5 HTTP versions | h1=20000 h2=0 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 baseline HTTPS/1.1 delay=30 ms conc=5 throughput | 165.1 messages/s | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 baseline HTTPS/1.1 delay=30 ms conc=5 HTTP versions | h1=10000 h2=0 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 baseline HTTPS/H2 delay=0 ms conc=5 throughput | 12791.3 messages/s | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 baseline HTTPS/H2 delay=0 ms conc=5 HTTP versions | h1=0 h2=20000 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 baseline HTTPS/H2 delay=30 ms conc=5 throughput | 164.4 messages/s | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 baseline HTTPS/H2 delay=30 ms conc=5 HTTP versions | h1=0 h2=10000 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 baseline HTTP/1.1 delay=0 ms conc=64 throughput | 47498.9 messages/s | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 baseline HTTP/1.1 delay=0 ms conc=64 HTTP versions | h1=20000 h2=0 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 baseline HTTP/1.1 delay=30 ms conc=64 throughput | 2075.1 messages/s | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 baseline HTTP/1.1 delay=30 ms conc=64 HTTP versions | h1=10000 h2=0 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 baseline HTTPS/1.1 delay=0 ms conc=64 throughput | 29351.6 messages/s | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 baseline HTTPS/1.1 delay=0 ms conc=64 HTTP versions | h1=20000 h2=0 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 baseline HTTPS/1.1 delay=30 ms conc=64 throughput | 2076.1 messages/s | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 baseline HTTPS/1.1 delay=30 ms conc=64 HTTP versions | h1=10000 h2=0 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 baseline HTTPS/H2 delay=0 ms conc=64 throughput | 14063.8 messages/s | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 baseline HTTPS/H2 delay=0 ms conc=64 HTTP versions | h1=0 h2=20000 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 baseline HTTPS/H2 delay=30 ms conc=64 throughput | 2080.3 messages/s | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 baseline HTTPS/H2 delay=30 ms conc=64 HTTP versions | h1=0 h2=10000 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 pengrad HTTP/1.1 delay=0 ms conc=5 throughput | 51714.4 messages/s | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 pengrad HTTP/1.1 delay=0 ms conc=5 HTTP versions | h1=20000 h2=0 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 pengrad HTTP/1.1 delay=30 ms conc=5 throughput | 165.5 messages/s | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 pengrad HTTP/1.1 delay=30 ms conc=5 HTTP versions | h1=10000 h2=0 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 pengrad HTTPS/1.1 delay=0 ms conc=5 throughput | 31804.8 messages/s | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 pengrad HTTPS/1.1 delay=0 ms conc=5 HTTP versions | h1=20000 h2=0 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 pengrad HTTPS/1.1 delay=30 ms conc=5 throughput | 165.4 messages/s | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 pengrad HTTPS/1.1 delay=30 ms conc=5 HTTP versions | h1=10000 h2=0 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 pengrad HTTPS/H2 delay=0 ms conc=5 throughput | 14774.0 messages/s | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 pengrad HTTPS/H2 delay=0 ms conc=5 HTTP versions | h1=0 h2=20000 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=5 throughput | 113.9 messages/s | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=5 HTTP versions | h1=0 h2=10000 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 pengrad HTTP/1.1 delay=0 ms conc=64 throughput | 64055.4 messages/s | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 pengrad HTTP/1.1 delay=0 ms conc=64 HTTP versions | h1=20000 h2=0 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 pengrad HTTP/1.1 delay=30 ms conc=64 throughput | 2088.4 messages/s | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 pengrad HTTP/1.1 delay=30 ms conc=64 HTTP versions | h1=10000 h2=0 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 pengrad HTTPS/1.1 delay=0 ms conc=64 throughput | 35342.5 messages/s | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 pengrad HTTPS/1.1 delay=0 ms conc=64 HTTP versions | h1=20000 h2=0 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 pengrad HTTPS/1.1 delay=30 ms conc=64 throughput | 2084.6 messages/s | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 pengrad HTTPS/1.1 delay=30 ms conc=64 HTTP versions | h1=10000 h2=0 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 pengrad HTTPS/H2 delay=0 ms conc=64 throughput | 16544.9 messages/s | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 pengrad HTTPS/H2 delay=0 ms conc=64 HTTP versions | h1=0 h2=20000 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=64 throughput | 2061.1 messages/s | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=64 HTTP versions | h1=0 h2=10000 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telebof HTTP/1.1 delay=0 ms conc=5 throughput | 47148.0 messages/s | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telebof HTTP/1.1 delay=0 ms conc=5 HTTP versions | h1=20000 h2=0 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telebof HTTP/1.1 delay=30 ms conc=5 throughput | 165.3 messages/s | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telebof HTTP/1.1 delay=30 ms conc=5 HTTP versions | h1=10000 h2=0 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telebof HTTPS/1.1 delay=0 ms conc=5 throughput | 30175.2 messages/s | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telebof HTTPS/1.1 delay=0 ms conc=5 HTTP versions | h1=20000 h2=0 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telebof HTTPS/1.1 delay=30 ms conc=5 throughput | 165.2 messages/s | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telebof HTTPS/1.1 delay=30 ms conc=5 HTTP versions | h1=10000 h2=0 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telebof HTTPS/H2 delay=0 ms conc=5 throughput | 14467.8 messages/s | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telebof HTTPS/H2 delay=0 ms conc=5 HTTP versions | h1=0 h2=20000 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telebof HTTPS/H2 delay=30 ms conc=5 throughput | 114.7 messages/s | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telebof HTTPS/H2 delay=30 ms conc=5 HTTP versions | h1=0 h2=10000 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telebof HTTP/1.1 delay=0 ms conc=64 throughput | 56780.2 messages/s | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telebof HTTP/1.1 delay=0 ms conc=64 HTTP versions | h1=20000 h2=0 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telebof HTTP/1.1 delay=30 ms conc=64 throughput | 2081.2 messages/s | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telebof HTTP/1.1 delay=30 ms conc=64 HTTP versions | h1=10000 h2=0 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telebof HTTPS/1.1 delay=0 ms conc=64 throughput | 34407.5 messages/s | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telebof HTTPS/1.1 delay=0 ms conc=64 HTTP versions | h1=20000 h2=0 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telebof HTTPS/1.1 delay=30 ms conc=64 throughput | 2078.5 messages/s | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telebof HTTPS/1.1 delay=30 ms conc=64 HTTP versions | h1=10000 h2=0 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telebof HTTPS/H2 delay=0 ms conc=64 throughput | 17429.5 messages/s | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telebof HTTPS/H2 delay=0 ms conc=64 HTTP versions | h1=0 h2=20000 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telebof HTTPS/H2 delay=30 ms conc=64 throughput | 2058.3 messages/s | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telebof HTTPS/H2 delay=30 ms conc=64 HTTP versions | h1=0 h2=10000 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telegrambots HTTP/1.1 delay=0 ms conc=5 throughput | 47491.8 messages/s | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telegrambots HTTP/1.1 delay=0 ms conc=5 HTTP versions | h1=20000 h2=0 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telegrambots HTTP/1.1 delay=30 ms conc=5 throughput | 165.3 messages/s | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telegrambots HTTP/1.1 delay=30 ms conc=5 HTTP versions | h1=10000 h2=0 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telegrambots HTTPS/1.1 delay=0 ms conc=5 throughput | 29606.0 messages/s | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telegrambots HTTPS/1.1 delay=0 ms conc=5 HTTP versions | h1=20000 h2=0 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telegrambots HTTPS/1.1 delay=30 ms conc=5 throughput | 164.9 messages/s | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telegrambots HTTPS/1.1 delay=30 ms conc=5 HTTP versions | h1=10000 h2=0 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telegrambots HTTPS/H2 delay=0 ms conc=5 throughput | 14381.4 messages/s | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telegrambots HTTPS/H2 delay=0 ms conc=5 HTTP versions | h1=0 h2=20000 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=5 throughput | 110.1 messages/s | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=5 HTTP versions | h1=0 h2=10000 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telegrambots HTTP/1.1 delay=0 ms conc=64 throughput | 65909.5 messages/s | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telegrambots HTTP/1.1 delay=0 ms conc=64 HTTP versions | h1=20000 h2=0 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telegrambots HTTP/1.1 delay=30 ms conc=64 throughput | 2085.2 messages/s | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telegrambots HTTP/1.1 delay=30 ms conc=64 HTTP versions | h1=10000 h2=0 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telegrambots HTTPS/1.1 delay=0 ms conc=64 throughput | 33844.4 messages/s | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telegrambots HTTPS/1.1 delay=0 ms conc=64 HTTP versions | h1=20000 h2=0 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telegrambots HTTPS/1.1 delay=30 ms conc=64 throughput | 2071.4 messages/s | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telegrambots HTTPS/1.1 delay=30 ms conc=64 HTTP versions | h1=10000 h2=0 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telegrambots HTTPS/H2 delay=0 ms conc=64 throughput | 16830.9 messages/s | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telegrambots HTTPS/H2 delay=0 ms conc=64 HTTP versions | h1=0 h2=20000 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=64 throughput | 2062.4 messages/s | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=64 HTTP versions | h1=0 h2=10000 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w4 baseline download 20 MB bytes Xmx2048m throughput | 64.3 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 baseline download 20 MB bytes Xmx2048m GC | GC pause 119.5 ms total, heap 1047 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 baseline download 20 MB stream Xmx2048m throughput | 79.3 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 baseline download 20 MB stream Xmx2048m GC | GC pause 11.8 ms total, heap 152 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 baseline upload 20 MB bytes Xmx2048m throughput | 34.9 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 baseline upload 20 MB bytes Xmx2048m GC | GC pause 107.7 ms total, heap 589 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 baseline upload 20 MB stream Xmx2048m throughput | 35.6 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 baseline upload 20 MB stream Xmx2048m GC | GC pause 107.5 ms total, heap 578 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 baseline download 100 KB bytes Xmx2048m throughput | 358.0 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 baseline download 100 KB bytes Xmx2048m GC | GC pause 4.3 ms total, heap 75 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 baseline download 100 KB stream Xmx2048m throughput | 358.0 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 baseline download 100 KB stream Xmx2048m GC | GC pause 4.4 ms total, heap 75 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 baseline download 5 MB bytes Xmx2048m throughput | 155.0 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 baseline download 5 MB bytes Xmx2048m GC | GC pause 49.2 ms total, heap 422 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 baseline download 5 MB stream Xmx2048m throughput | 177.4 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 baseline download 5 MB stream Xmx2048m GC | GC pause 13.1 ms total, heap 116 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 baseline upload 100 KB bytes Xmx2048m throughput | 346.7 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 baseline upload 100 KB bytes Xmx2048m GC | GC pause 4.2 ms total, heap 76 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 baseline upload 100 KB stream Xmx2048m throughput | 344.1 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 baseline upload 100 KB stream Xmx2048m GC | GC pause 4.2 ms total, heap 75 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 baseline upload 5 MB bytes Xmx2048m throughput | 123.6 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 baseline upload 5 MB bytes Xmx2048m GC | GC pause 36.0 ms total, heap 231 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 baseline upload 5 MB stream Xmx2048m throughput | 120.3 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 baseline upload 5 MB stream Xmx2048m GC | GC pause 39.6 ms total, heap 241 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 baseline download 20 MB bytes Xmx512m throughput | 58.6 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap512m-* |
| w4 baseline download 20 MB bytes Xmx512m GC | GC pause 139.0 ms total, heap 511 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap512m-* |
| w4 baseline download 20 MB stream Xmx512m throughput | 80.8 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 baseline download 20 MB stream Xmx512m GC | GC pause 12.8 ms total, heap 333 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 baseline upload 20 MB bytes Xmx512m throughput | 36.8 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap512m-* |
| w4 baseline upload 20 MB bytes Xmx512m GC | GC pause 79.1 ms total, heap 510 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap512m-* |
| w4 baseline upload 20 MB stream Xmx512m throughput | 38.2 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 baseline upload 20 MB stream Xmx512m GC | GC pause 74.3 ms total, heap 511 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 baseline download 100 KB bytes Xmx512m throughput | 357.1 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 baseline download 100 KB bytes Xmx512m GC | GC pause 7.0 ms total, heap 41 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 baseline download 100 KB stream Xmx512m throughput | 355.9 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 baseline download 100 KB stream Xmx512m GC | GC pause 7.2 ms total, heap 41 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 baseline download 5 MB bytes Xmx512m throughput | 158.5 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 baseline download 5 MB bytes Xmx512m GC | GC pause 15.3 ms total, heap 482 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 baseline download 5 MB stream Xmx512m throughput | 177.2 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w4 baseline download 5 MB stream Xmx512m GC | GC pause 11.6 ms total, heap 286 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w4 baseline upload 100 KB bytes Xmx512m throughput | 345.5 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 baseline upload 100 KB bytes Xmx512m GC | GC pause 7.0 ms total, heap 41 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 baseline upload 100 KB stream Xmx512m throughput | 345.1 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 baseline upload 100 KB stream Xmx512m GC | GC pause 7.1 ms total, heap 41 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 baseline upload 5 MB bytes Xmx512m throughput | 119.6 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 baseline upload 5 MB bytes Xmx512m GC | GC pause 22.5 ms total, heap 307 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 baseline upload 5 MB stream Xmx512m throughput | 117.7 events/s | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w4 baseline upload 5 MB stream Xmx512m GC | GC pause 30.4 ms total, heap 291 MiB | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w4 pengrad download 20 MB bytes Xmx2048m throughput | 61.5 events/s | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 pengrad download 20 MB bytes Xmx2048m GC | GC pause 9.2 ms total, heap 2029 MiB | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 pengrad download 20 MB stream Xmx2048m throughput | 86.5 events/s | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 pengrad download 20 MB stream Xmx2048m GC | GC pause 5.3 ms total, heap 112 MiB | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 pengrad download 100 KB bytes Xmx2048m throughput | 359.9 events/s | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 pengrad download 100 KB bytes Xmx2048m GC | GC pause 9.0 ms total, heap 104 MiB | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 pengrad download 100 KB stream Xmx2048m throughput | 364.2 events/s | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 pengrad download 100 KB stream Xmx2048m GC | GC pause 9.1 ms total, heap 104 MiB | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 pengrad download 5 MB bytes Xmx2048m throughput | 156.5 events/s | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 pengrad download 5 MB bytes Xmx2048m GC | GC pause 9.1 ms total, heap 110 MiB | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 pengrad download 5 MB stream Xmx2048m throughput | 195.9 events/s | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 pengrad download 5 MB stream Xmx2048m GC | GC pause 8.2 ms total, heap 110 MiB | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 pengrad download 20 MB bytes Xmx512m throughput | 58.9 events/s | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap512m-* |
| w4 pengrad download 20 MB bytes Xmx512m GC | GC pause 36.2 ms total, heap 500 MiB | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap512m-* |
| w4 pengrad download 20 MB stream Xmx512m throughput | 86.8 events/s | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 pengrad download 20 MB stream Xmx512m GC | GC pause 8.0 ms total, heap 62 MiB | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 pengrad download 100 KB bytes Xmx512m throughput | 358.7 events/s | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 pengrad download 100 KB bytes Xmx512m GC | GC pause 8.5 ms total, heap 42 MiB | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 pengrad download 100 KB stream Xmx512m throughput | 363.0 events/s | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 pengrad download 100 KB stream Xmx512m GC | GC pause 8.7 ms total, heap 45 MiB | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 pengrad download 5 MB bytes Xmx512m throughput | 164.3 events/s | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 pengrad download 5 MB bytes Xmx512m GC | GC pause 19.1 ms total, heap 506 MiB | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 pengrad download 5 MB stream Xmx512m throughput | 195.3 events/s | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w4 pengrad download 5 MB stream Xmx512m GC | GC pause 8.5 ms total, heap 51 MiB | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w4 telebof download 20 MB stream Xmx512m throughput | 90.2 events/s | 1/2 | 20261205-144354/telebof-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 telebof download 20 MB stream Xmx512m GC | GC pause 7.6 ms total, heap 48 MiB | 1/2 | 20261205-144354/telebof-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 telebof download 100 KB bytes Xmx512m throughput | 355.8 events/s | 1/2 | 20261205-144354/telebof-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 telebof download 100 KB bytes Xmx512m GC | GC pause 8.7 ms total, heap 52 MiB | 1/2 | 20261205-144354/telebof-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 telegrambots download 20 MB bytes Xmx2048m throughput | 67.9 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 telegrambots download 20 MB bytes Xmx2048m GC | GC pause 94.3 ms total, heap 663 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 telegrambots download 20 MB stream Xmx2048m throughput | 86.1 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 telegrambots download 20 MB stream Xmx2048m GC | GC pause 4.1 ms total, heap 93 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 telegrambots upload 20 MB bytes Xmx2048m throughput | 42.0 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 telegrambots upload 20 MB bytes Xmx2048m GC | GC pause 98.9 ms total, heap 1044 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 telegrambots upload 20 MB stream Xmx2048m throughput | 40.8 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 telegrambots upload 20 MB stream Xmx2048m GC | GC pause 99.3 ms total, heap 1045 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 telegrambots download 100 KB bytes Xmx2048m throughput | 330.5 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 telegrambots download 100 KB bytes Xmx2048m GC | GC pause 4.3 ms total, heap 80 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 telegrambots download 100 KB stream Xmx2048m throughput | 336.2 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 telegrambots download 100 KB stream Xmx2048m GC | GC pause 4.6 ms total, heap 80 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 telegrambots download 5 MB bytes Xmx2048m throughput | 151.8 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 telegrambots download 5 MB bytes Xmx2048m GC | GC pause 39.3 ms total, heap 386 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 telegrambots download 5 MB stream Xmx2048m throughput | 181.9 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 telegrambots download 5 MB stream Xmx2048m GC | GC pause 4.2 ms total, heap 86 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 telegrambots upload 100 KB bytes Xmx2048m throughput | 328.1 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 telegrambots upload 100 KB bytes Xmx2048m GC | GC pause 4.1 ms total, heap 80 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 telegrambots upload 100 KB stream Xmx2048m throughput | 323.6 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 telegrambots upload 100 KB stream Xmx2048m GC | GC pause 4.3 ms total, heap 80 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 telegrambots upload 5 MB bytes Xmx2048m throughput | 135.9 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 telegrambots upload 5 MB bytes Xmx2048m GC | GC pause 38.2 ms total, heap 617 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 telegrambots upload 5 MB stream Xmx2048m throughput | 138.0 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 telegrambots upload 5 MB stream Xmx2048m GC | GC pause 40.5 ms total, heap 615 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 telegrambots download 20 MB bytes Xmx512m throughput | 64.4 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap512m-* |
| w4 telegrambots download 20 MB bytes Xmx512m GC | GC pause 112.7 ms total, heap 502 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap512m-* |
| w4 telegrambots download 20 MB stream Xmx512m throughput | 85.5 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 telegrambots download 20 MB stream Xmx512m GC | GC pause 5.9 ms total, heap 67 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 telegrambots download 100 KB bytes Xmx512m throughput | 329.3 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 telegrambots download 100 KB bytes Xmx512m GC | GC pause 11.0 ms total, heap 80 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 telegrambots download 100 KB stream Xmx512m throughput | 327.1 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 telegrambots download 100 KB stream Xmx512m GC | GC pause 10.8 ms total, heap 80 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 telegrambots download 5 MB bytes Xmx512m throughput | 143.9 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 telegrambots download 5 MB bytes Xmx512m GC | GC pause 64.6 ms total, heap 334 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 telegrambots download 5 MB stream Xmx512m throughput | 181.7 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w4 telegrambots download 5 MB stream Xmx512m GC | GC pause 7.4 ms total, heap 56 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w4 telegrambots upload 100 KB bytes Xmx512m throughput | 320.7 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 telegrambots upload 100 KB bytes Xmx512m GC | GC pause 11.5 ms total, heap 80 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 telegrambots upload 100 KB stream Xmx512m throughput | 315.5 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 telegrambots upload 100 KB stream Xmx512m GC | GC pause 10.8 ms total, heap 80 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 telegrambots upload 5 MB bytes Xmx512m throughput | 136.2 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 telegrambots upload 5 MB bytes Xmx512m GC | GC pause 51.9 ms total, heap 500 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 telegrambots upload 5 MB stream Xmx512m throughput | 138.7 events/s | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w4 telegrambots upload 5 MB stream Xmx512m GC | GC pause 57.0 ms total, heap 511 MiB | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w5 baseline none delivery time | 379 ms, delivered 138/1200 | 5/5 | 20261205-144354/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-* |
| w5 baseline none 429 responses | 1062 | 5/5 | 20261205-144354/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-* |
| w5 baseline proactive delivery time | 23046 ms, delivered 1200/1200 | 5/5 | 20261205-144354/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-* |
| w5 baseline proactive 429 responses | 0 | 5/5 | 20261205-144354/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-* |
| w5 baseline reactive delivery time | 11923 ms, delivered 1200/1200 | 5/5 | 20261205-144354/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-* |
| w5 baseline reactive 429 responses | 11 | 5/5 | 20261205-144354/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-* |
| w5 pengrad none delivery time | 329 ms, delivered 131/1200 | 5/5 | 20261205-144354/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-* |
| w5 pengrad none 429 responses | 1069 | 5/5 | 20261205-144354/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-* |
| w5 pengrad proactive delivery time | 23062 ms, delivered 1200/1200 | 5/5 | 20261205-144354/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-* |
| w5 pengrad proactive 429 responses | 0 | 5/5 | 20261205-144354/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-* |
| w5 pengrad reactive delivery time | 11870 ms, delivered 1200/1200 | 5/5 | 20261205-144354/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-* |
| w5 pengrad reactive 429 responses | 11 | 5/5 | 20261205-144354/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-* |
| w5 telebof none delivery time | 359 ms, delivered 134/1200 | 2/2 | 20261205-144354/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-* |
| w5 telebof none 429 responses | 1066 | 2/2 | 20261205-144354/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-* |
| w5 telebof proactive delivery time | 23063 ms, delivered 1200/1200 | 2/2 | 20261205-144354/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-* |
| w5 telebof proactive 429 responses | 0 | 2/2 | 20261205-144354/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-* |
| w5 telebof reactive delivery time | 11886 ms, delivered 1200/1200 | 2/2 | 20261205-144354/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-* |
| w5 telebof reactive 429 responses | 11 | 2/2 | 20261205-144354/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-* |
| w5 telegrambots none delivery time | 440 ms, delivered 135/1200 | 5/5 | 20261205-144354/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-* |
| w5 telegrambots none 429 responses | 1065 | 5/5 | 20261205-144354/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-* |
| w5 telegrambots proactive delivery time | 23135 ms, delivered 1200/1200 | 5/5 | 20261205-144354/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-* |
| w5 telegrambots proactive 429 responses | 0 | 5/5 | 20261205-144354/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-* |
| w5 telegrambots reactive delivery time | 11981 ms, delivered 1200/1200 | 5/5 | 20261205-144354/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-* |
| w5 telegrambots reactive 429 responses | 11 | 5/5 | 20261205-144354/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-* |
| overall valid fraction | 654/689 (94.9%) | 654/689 | 20261205-144354/* |

