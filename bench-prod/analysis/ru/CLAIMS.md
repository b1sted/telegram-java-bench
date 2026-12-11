# CLAIMS

Источник: `results/20261205-144354`

Все числа ниже взяты из перечисленных каталогов прогонов; `runs_glob` указан относительно корня results.

Группы, у которых CV пропускной способности или времени превышает 10%, помечены как `unstable` в `summary.md`; их медианы всё равно приведены, но к ним следует относиться как к шумным.

| утверждение | значение | валидных | runs_glob |
|---|---|---|---|
| w1 baseline/javalin, ack=async: пропускная способность | 9154.7 событий/с | 5/5 | 20261205-144354/baseline-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w1 baseline/netty, ack=async: пропускная способность | 13526.2 событий/с | 5/5 | 20261205-144354/baseline-w1-prod-netty-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 baseline/javalin, ack=reply: пропускная способность | 13003.2 событий/с | 5/5 | 20261205-144354/baseline-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 baseline/javalin: задержка ack p95 | 4.415 мс | 5/5 | 20261205-144354/baseline-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 baseline/netty, ack=reply: пропускная способность | 19922.0 событий/с | 5/5 | 20261205-144354/baseline-w2-prod-netty-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 baseline/netty: задержка ack p95 | 2.445 мс | 5/5 | 20261205-144354/baseline-w2-prod-netty-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w1 pengrad/javalin, ack=async: пропускная способность | 7758.0 событий/с | 5/5 | 20261205-144354/pengrad-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w1 pengrad/netty, ack=async: пропускная способность | 8455.3 событий/с | 5/5 | 20261205-144354/pengrad-w1-prod-netty-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w1 pengrad/tomcat, ack=async: пропускная способность | 8042.8 событий/с | 4/5 | 20261205-144354/pengrad-w1-prod-tomcat-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w1 pengrad/tomcat-vt, ack=async: пропускная способность | 7880.5 событий/с | 5/5 | 20261205-144354/pengrad-w1-prod-tomcat-vt-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 pengrad/javalin, ack=reply: пропускная способность | 15701.9 событий/с | 5/5 | 20261205-144354/pengrad-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 pengrad/javalin: задержка ack p95 | 4.030 мс | 5/5 | 20261205-144354/pengrad-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 pengrad/netty, ack=reply: пропускная способность | 16577.5 событий/с | 5/5 | 20261205-144354/pengrad-w2-prod-netty-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 pengrad/netty: задержка ack p95 | 4.133 мс | 5/5 | 20261205-144354/pengrad-w2-prod-netty-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 pengrad/tomcat, ack=reply: пропускная способность | 17875.1 событий/с | 3/5 | 20261205-144354/pengrad-w2-prod-tomcat-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 pengrad/tomcat: задержка ack p95 | 3.568 мс | 3/5 | 20261205-144354/pengrad-w2-prod-tomcat-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 pengrad/tomcat-vt, ack=reply: пропускная способность | 16932.2 событий/с | 5/5 | 20261205-144354/pengrad-w2-prod-tomcat-vt-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 pengrad/tomcat-vt: задержка ack p95 | 4.256 мс | 5/5 | 20261205-144354/pengrad-w2-prod-tomcat-vt-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w1 telebof/javalin, ack=async: пропускная способность | 8057.9 событий/с | 2/2 | 20261205-144354/telebof-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-telebof-race-* |
| w2 telebof/javalin, ack=reply: пропускная способность | 16085.8 событий/с | 2/2 | 20261205-144354/telebof-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-telebof-race-* |
| w2 telebof/javalin: задержка ack p95 | 3.658 мс | 2/2 | 20261205-144354/telebof-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-telebof-race-* |
| w1 telegrambots/telegrambots, ack=async: пропускная способность | 16416.8 событий/с | 5/5 | 20261205-144354/telegrambots-w1-prod-telegrambots-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 telegrambots/telegrambots, ack=reply: пропускная способность | 12982.0 событий/с | 5/5 | 20261205-144354/telegrambots-w2-prod-telegrambots-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w2 telegrambots/telegrambots: задержка ack p95 | 5.747 мс | 5/5 | 20261205-144354/telegrambots-w2-prod-telegrambots-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-* |
| w3 baseline HTTP/1.1, задержка 0 мс, conc=5: пропускная способность | 35070.0 сообщений/с | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 baseline HTTP/1.1, задержка 0 мс, conc=5: версии HTTP | h1=20000 h2=0 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 baseline HTTP/1.1, задержка 30 мс, conc=5: пропускная способность | 165.2 сообщений/с | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 baseline HTTP/1.1, задержка 30 мс, conc=5: версии HTTP | h1=10000 h2=0 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 baseline HTTPS/1.1, задержка 0 мс, conc=5: пропускная способность | 25053.4 сообщений/с | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 baseline HTTPS/1.1, задержка 0 мс, conc=5: версии HTTP | h1=20000 h2=0 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 baseline HTTPS/1.1, задержка 30 мс, conc=5: пропускная способность | 165.1 сообщений/с | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 baseline HTTPS/1.1, задержка 30 мс, conc=5: версии HTTP | h1=10000 h2=0 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 baseline HTTPS/H2, задержка 0 мс, conc=5: пропускная способность | 12791.3 сообщений/с | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 baseline HTTPS/H2, задержка 0 мс, conc=5: версии HTTP | h1=0 h2=20000 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 baseline HTTPS/H2, задержка 30 мс, conc=5: пропускная способность | 164.4 сообщений/с | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 baseline HTTPS/H2, задержка 30 мс, conc=5: версии HTTP | h1=0 h2=10000 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 baseline HTTP/1.1, задержка 0 мс, conc=64: пропускная способность | 47498.9 сообщений/с | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 baseline HTTP/1.1, задержка 0 мс, conc=64: версии HTTP | h1=20000 h2=0 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 baseline HTTP/1.1, задержка 30 мс, conc=64: пропускная способность | 2075.1 сообщений/с | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 baseline HTTP/1.1, задержка 30 мс, conc=64: версии HTTP | h1=10000 h2=0 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 baseline HTTPS/1.1, задержка 0 мс, conc=64: пропускная способность | 29351.6 сообщений/с | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 baseline HTTPS/1.1, задержка 0 мс, conc=64: версии HTTP | h1=20000 h2=0 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 baseline HTTPS/1.1, задержка 30 мс, conc=64: пропускная способность | 2076.1 сообщений/с | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 baseline HTTPS/1.1, задержка 30 мс, conc=64: версии HTTP | h1=10000 h2=0 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 baseline HTTPS/H2, задержка 0 мс, conc=64: пропускная способность | 14063.8 сообщений/с | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 baseline HTTPS/H2, задержка 0 мс, conc=64: версии HTTP | h1=0 h2=20000 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 baseline HTTPS/H2, задержка 30 мс, conc=64: пропускная способность | 2080.3 сообщений/с | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 baseline HTTPS/H2, задержка 30 мс, conc=64: версии HTTP | h1=0 h2=10000 | 5/5 | 20261205-144354/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 pengrad HTTP/1.1, задержка 0 мс, conc=5: пропускная способность | 51714.4 сообщений/с | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 pengrad HTTP/1.1, задержка 0 мс, conc=5: версии HTTP | h1=20000 h2=0 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 pengrad HTTP/1.1, задержка 30 мс, conc=5: пропускная способность | 165.5 сообщений/с | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 pengrad HTTP/1.1, задержка 30 мс, conc=5: версии HTTP | h1=10000 h2=0 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 pengrad HTTPS/1.1, задержка 0 мс, conc=5: пропускная способность | 31804.8 сообщений/с | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 pengrad HTTPS/1.1, задержка 0 мс, conc=5: версии HTTP | h1=20000 h2=0 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 pengrad HTTPS/1.1, задержка 30 мс, conc=5: пропускная способность | 165.4 сообщений/с | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 pengrad HTTPS/1.1, задержка 30 мс, conc=5: версии HTTP | h1=10000 h2=0 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 pengrad HTTPS/H2, задержка 0 мс, conc=5: пропускная способность | 14774.0 сообщений/с | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 pengrad HTTPS/H2, задержка 0 мс, conc=5: версии HTTP | h1=0 h2=20000 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=5: пропускная способность | 113.9 сообщений/с | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=5: версии HTTP | h1=0 h2=10000 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 pengrad HTTP/1.1, задержка 0 мс, conc=64: пропускная способность | 64055.4 сообщений/с | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 pengrad HTTP/1.1, задержка 0 мс, conc=64: версии HTTP | h1=20000 h2=0 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 pengrad HTTP/1.1, задержка 30 мс, conc=64: пропускная способность | 2088.4 сообщений/с | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 pengrad HTTP/1.1, задержка 30 мс, conc=64: версии HTTP | h1=10000 h2=0 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 pengrad HTTPS/1.1, задержка 0 мс, conc=64: пропускная способность | 35342.5 сообщений/с | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 pengrad HTTPS/1.1, задержка 0 мс, conc=64: версии HTTP | h1=20000 h2=0 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 pengrad HTTPS/1.1, задержка 30 мс, conc=64: пропускная способность | 2084.6 сообщений/с | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 pengrad HTTPS/1.1, задержка 30 мс, conc=64: версии HTTP | h1=10000 h2=0 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 pengrad HTTPS/H2, задержка 0 мс, conc=64: пропускная способность | 16544.9 сообщений/с | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 pengrad HTTPS/H2, задержка 0 мс, conc=64: версии HTTP | h1=0 h2=20000 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=64: пропускная способность | 2061.1 сообщений/с | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=64: версии HTTP | h1=0 h2=10000 | 5/5 | 20261205-144354/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telebof HTTP/1.1, задержка 0 мс, conc=5: пропускная способность | 47148.0 сообщений/с | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telebof HTTP/1.1, задержка 0 мс, conc=5: версии HTTP | h1=20000 h2=0 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telebof HTTP/1.1, задержка 30 мс, conc=5: пропускная способность | 165.3 сообщений/с | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telebof HTTP/1.1, задержка 30 мс, conc=5: версии HTTP | h1=10000 h2=0 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telebof HTTPS/1.1, задержка 0 мс, conc=5: пропускная способность | 30175.2 сообщений/с | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telebof HTTPS/1.1, задержка 0 мс, conc=5: версии HTTP | h1=20000 h2=0 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telebof HTTPS/1.1, задержка 30 мс, conc=5: пропускная способность | 165.2 сообщений/с | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telebof HTTPS/1.1, задержка 30 мс, conc=5: версии HTTP | h1=10000 h2=0 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telebof HTTPS/H2, задержка 0 мс, conc=5: пропускная способность | 14467.8 сообщений/с | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telebof HTTPS/H2, задержка 0 мс, conc=5: версии HTTP | h1=0 h2=20000 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telebof HTTPS/H2, задержка 30 мс, conc=5: пропускная способность | 114.7 сообщений/с | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telebof HTTPS/H2, задержка 30 мс, conc=5: версии HTTP | h1=0 h2=10000 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telebof HTTP/1.1, задержка 0 мс, conc=64: пропускная способность | 56780.2 сообщений/с | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telebof HTTP/1.1, задержка 0 мс, conc=64: версии HTTP | h1=20000 h2=0 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telebof HTTP/1.1, задержка 30 мс, conc=64: пропускная способность | 2081.2 сообщений/с | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telebof HTTP/1.1, задержка 30 мс, conc=64: версии HTTP | h1=10000 h2=0 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telebof HTTPS/1.1, задержка 0 мс, conc=64: пропускная способность | 34407.5 сообщений/с | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telebof HTTPS/1.1, задержка 0 мс, conc=64: версии HTTP | h1=20000 h2=0 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telebof HTTPS/1.1, задержка 30 мс, conc=64: пропускная способность | 2078.5 сообщений/с | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telebof HTTPS/1.1, задержка 30 мс, conc=64: версии HTTP | h1=10000 h2=0 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telebof HTTPS/H2, задержка 0 мс, conc=64: пропускная способность | 17429.5 сообщений/с | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telebof HTTPS/H2, задержка 0 мс, conc=64: версии HTTP | h1=0 h2=20000 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telebof HTTPS/H2, задержка 30 мс, conc=64: пропускная способность | 2058.3 сообщений/с | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telebof HTTPS/H2, задержка 30 мс, conc=64: версии HTTP | h1=0 h2=10000 | 5/5 | 20261205-144354/telebof-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telegrambots HTTP/1.1, задержка 0 мс, conc=5: пропускная способность | 47491.8 сообщений/с | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telegrambots HTTP/1.1, задержка 0 мс, conc=5: версии HTTP | h1=20000 h2=0 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telegrambots HTTP/1.1, задержка 30 мс, conc=5: пропускная способность | 165.3 сообщений/с | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telegrambots HTTP/1.1, задержка 30 мс, conc=5: версии HTTP | h1=10000 h2=0 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telegrambots HTTPS/1.1, задержка 0 мс, conc=5: пропускная способность | 29606.0 сообщений/с | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telegrambots HTTPS/1.1, задержка 0 мс, conc=5: версии HTTP | h1=20000 h2=0 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telegrambots HTTPS/1.1, задержка 30 мс, conc=5: пропускная способность | 164.9 сообщений/с | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telegrambots HTTPS/1.1, задержка 30 мс, conc=5: версии HTTP | h1=10000 h2=0 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telegrambots HTTPS/H2, задержка 0 мс, conc=5: пропускная способность | 14381.4 сообщений/с | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telegrambots HTTPS/H2, задержка 0 мс, conc=5: версии HTTP | h1=0 h2=20000 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc5-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=5: пропускная способность | 110.1 сообщений/с | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=5: версии HTTP | h1=0 h2=10000 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc5-* |
| w3 telegrambots HTTP/1.1, задержка 0 мс, conc=64: пропускная способность | 65909.5 сообщений/с | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telegrambots HTTP/1.1, задержка 0 мс, conc=64: версии HTTP | h1=20000 h2=0 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telegrambots HTTP/1.1, задержка 30 мс, conc=64: пропускная способность | 2085.2 сообщений/с | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telegrambots HTTP/1.1, задержка 30 мс, conc=64: версии HTTP | h1=10000 h2=0 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telegrambots HTTPS/1.1, задержка 0 мс, conc=64: пропускная способность | 33844.4 сообщений/с | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telegrambots HTTPS/1.1, задержка 0 мс, conc=64: версии HTTP | h1=20000 h2=0 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telegrambots HTTPS/1.1, задержка 30 мс, conc=64: пропускная способность | 2071.4 сообщений/с | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telegrambots HTTPS/1.1, задержка 30 мс, conc=64: версии HTTP | h1=10000 h2=0 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telegrambots HTTPS/H2, задержка 0 мс, conc=64: пропускная способность | 16830.9 сообщений/с | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telegrambots HTTPS/H2, задержка 0 мс, conc=64: версии HTTP | h1=0 h2=20000 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc20000-n0-w2000-conc64-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=64: пропускная способность | 2062.4 сообщений/с | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=64: версии HTTP | h1=0 h2=10000 | 5/5 | 20261205-144354/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc10000-n0-w1000-conc64-* |
| w4 baseline, download 20 МБ bytes, Xmx2048m: пропускная способность | 64.3 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 baseline, download 20 МБ bytes, Xmx2048m: GC | паузы GC 119.5 мс суммарно, куча 1047 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 baseline, download 20 МБ stream, Xmx2048m: пропускная способность | 79.3 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 baseline, download 20 МБ stream, Xmx2048m: GC | паузы GC 11.8 мс суммарно, куча 152 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 baseline, upload 20 МБ bytes, Xmx2048m: пропускная способность | 34.9 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 baseline, upload 20 МБ bytes, Xmx2048m: GC | паузы GC 107.7 мс суммарно, куча 589 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 baseline, upload 20 МБ stream, Xmx2048m: пропускная способность | 35.6 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 baseline, upload 20 МБ stream, Xmx2048m: GC | паузы GC 107.5 мс суммарно, куча 578 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 baseline, download 100 КБ bytes, Xmx2048m: пропускная способность | 358.0 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 baseline, download 100 КБ bytes, Xmx2048m: GC | паузы GC 4.3 мс суммарно, куча 75 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 baseline, download 100 КБ stream, Xmx2048m: пропускная способность | 358.0 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 baseline, download 100 КБ stream, Xmx2048m: GC | паузы GC 4.4 мс суммарно, куча 75 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 baseline, download 5 МБ bytes, Xmx2048m: пропускная способность | 155.0 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 baseline, download 5 МБ bytes, Xmx2048m: GC | паузы GC 49.2 мс суммарно, куча 422 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 baseline, download 5 МБ stream, Xmx2048m: пропускная способность | 177.4 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 baseline, download 5 МБ stream, Xmx2048m: GC | паузы GC 13.1 мс суммарно, куча 116 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 baseline, upload 100 КБ bytes, Xmx2048m: пропускная способность | 346.7 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 baseline, upload 100 КБ bytes, Xmx2048m: GC | паузы GC 4.2 мс суммарно, куча 76 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 baseline, upload 100 КБ stream, Xmx2048m: пропускная способность | 344.1 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 baseline, upload 100 КБ stream, Xmx2048m: GC | паузы GC 4.2 мс суммарно, куча 75 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 baseline, upload 5 МБ bytes, Xmx2048m: пропускная способность | 123.6 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 baseline, upload 5 МБ bytes, Xmx2048m: GC | паузы GC 36.0 мс суммарно, куча 231 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 baseline, upload 5 МБ stream, Xmx2048m: пропускная способность | 120.3 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 baseline, upload 5 МБ stream, Xmx2048m: GC | паузы GC 39.6 мс суммарно, куча 241 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 baseline, download 20 МБ bytes, Xmx512m: пропускная способность | 58.6 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap512m-* |
| w4 baseline, download 20 МБ bytes, Xmx512m: GC | паузы GC 139.0 мс суммарно, куча 511 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap512m-* |
| w4 baseline, download 20 МБ stream, Xmx512m: пропускная способность | 80.8 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 baseline, download 20 МБ stream, Xmx512m: GC | паузы GC 12.8 мс суммарно, куча 333 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 baseline, upload 20 МБ bytes, Xmx512m: пропускная способность | 36.8 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap512m-* |
| w4 baseline, upload 20 МБ bytes, Xmx512m: GC | паузы GC 79.1 мс суммарно, куча 510 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap512m-* |
| w4 baseline, upload 20 МБ stream, Xmx512m: пропускная способность | 38.2 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 baseline, upload 20 МБ stream, Xmx512m: GC | паузы GC 74.3 мс суммарно, куча 511 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 baseline, download 100 КБ bytes, Xmx512m: пропускная способность | 357.1 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 baseline, download 100 КБ bytes, Xmx512m: GC | паузы GC 7.0 мс суммарно, куча 41 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 baseline, download 100 КБ stream, Xmx512m: пропускная способность | 355.9 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 baseline, download 100 КБ stream, Xmx512m: GC | паузы GC 7.2 мс суммарно, куча 41 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 baseline, download 5 МБ bytes, Xmx512m: пропускная способность | 158.5 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 baseline, download 5 МБ bytes, Xmx512m: GC | паузы GC 15.3 мс суммарно, куча 482 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 baseline, download 5 МБ stream, Xmx512m: пропускная способность | 177.2 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w4 baseline, download 5 МБ stream, Xmx512m: GC | паузы GC 11.6 мс суммарно, куча 286 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w4 baseline, upload 100 КБ bytes, Xmx512m: пропускная способность | 345.5 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 baseline, upload 100 КБ bytes, Xmx512m: GC | паузы GC 7.0 мс суммарно, куча 41 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 baseline, upload 100 КБ stream, Xmx512m: пропускная способность | 345.1 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 baseline, upload 100 КБ stream, Xmx512m: GC | паузы GC 7.1 мс суммарно, куча 41 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 baseline, upload 5 МБ bytes, Xmx512m: пропускная способность | 119.6 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 baseline, upload 5 МБ bytes, Xmx512m: GC | паузы GC 22.5 мс суммарно, куча 307 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 baseline, upload 5 МБ stream, Xmx512m: пропускная способность | 117.7 событий/с | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w4 baseline, upload 5 МБ stream, Xmx512m: GC | паузы GC 30.4 мс суммарно, куча 291 МиБ | 5/5 | 20261205-144354/baseline-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w4 pengrad, download 20 МБ bytes, Xmx2048m: пропускная способность | 61.5 событий/с | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 pengrad, download 20 МБ bytes, Xmx2048m: GC | паузы GC 9.2 мс суммарно, куча 2029 МиБ | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 pengrad, download 20 МБ stream, Xmx2048m: пропускная способность | 86.5 событий/с | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 pengrad, download 20 МБ stream, Xmx2048m: GC | паузы GC 5.3 мс суммарно, куча 112 МиБ | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 pengrad, download 100 КБ bytes, Xmx2048m: пропускная способность | 359.9 событий/с | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 pengrad, download 100 КБ bytes, Xmx2048m: GC | паузы GC 9.0 мс суммарно, куча 104 МиБ | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 pengrad, download 100 КБ stream, Xmx2048m: пропускная способность | 364.2 событий/с | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 pengrad, download 100 КБ stream, Xmx2048m: GC | паузы GC 9.1 мс суммарно, куча 104 МиБ | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 pengrad, download 5 МБ bytes, Xmx2048m: пропускная способность | 156.5 событий/с | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 pengrad, download 5 МБ bytes, Xmx2048m: GC | паузы GC 9.1 мс суммарно, куча 110 МиБ | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 pengrad, download 5 МБ stream, Xmx2048m: пропускная способность | 195.9 событий/с | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 pengrad, download 5 МБ stream, Xmx2048m: GC | паузы GC 8.2 мс суммарно, куча 110 МиБ | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 pengrad, download 20 МБ bytes, Xmx512m: пропускная способность | 58.9 событий/с | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap512m-* |
| w4 pengrad, download 20 МБ bytes, Xmx512m: GC | паузы GC 36.2 мс суммарно, куча 500 МиБ | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap512m-* |
| w4 pengrad, download 20 МБ stream, Xmx512m: пропускная способность | 86.8 событий/с | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 pengrad, download 20 МБ stream, Xmx512m: GC | паузы GC 8.0 мс суммарно, куча 62 МиБ | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 pengrad, download 100 КБ bytes, Xmx512m: пропускная способность | 358.7 событий/с | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 pengrad, download 100 КБ bytes, Xmx512m: GC | паузы GC 8.5 мс суммарно, куча 42 МиБ | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 pengrad, download 100 КБ stream, Xmx512m: пропускная способность | 363.0 событий/с | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 pengrad, download 100 КБ stream, Xmx512m: GC | паузы GC 8.7 мс суммарно, куча 45 МиБ | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 pengrad, download 5 МБ bytes, Xmx512m: пропускная способность | 164.3 событий/с | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 pengrad, download 5 МБ bytes, Xmx512m: GC | паузы GC 19.1 мс суммарно, куча 506 МиБ | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 pengrad, download 5 МБ stream, Xmx512m: пропускная способность | 195.3 событий/с | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w4 pengrad, download 5 МБ stream, Xmx512m: GC | паузы GC 8.5 мс суммарно, куча 51 МиБ | 5/5 | 20261205-144354/pengrad-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w4 telebof, download 20 МБ stream, Xmx512m: пропускная способность | 90.2 событий/с | 1/2 | 20261205-144354/telebof-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 telebof, download 20 МБ stream, Xmx512m: GC | паузы GC 7.6 мс суммарно, куча 48 МиБ | 1/2 | 20261205-144354/telebof-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 telebof, download 100 КБ bytes, Xmx512m: пропускная способность | 355.8 событий/с | 1/2 | 20261205-144354/telebof-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 telebof, download 100 КБ bytes, Xmx512m: GC | паузы GC 8.7 мс суммарно, куча 52 МиБ | 1/2 | 20261205-144354/telebof-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 telegrambots, download 20 МБ bytes, Xmx2048m: пропускная способность | 67.9 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 telegrambots, download 20 МБ bytes, Xmx2048m: GC | паузы GC 94.3 мс суммарно, куча 663 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 telegrambots, download 20 МБ stream, Xmx2048m: пропускная способность | 86.1 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 telegrambots, download 20 МБ stream, Xmx2048m: GC | паузы GC 4.1 мс суммарно, куча 93 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 telegrambots, upload 20 МБ bytes, Xmx2048m: пропускная способность | 42.0 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 telegrambots, upload 20 МБ bytes, Xmx2048m: GC | паузы GC 98.9 мс суммарно, куча 1044 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap2g-* |
| w4 telegrambots, upload 20 МБ stream, Xmx2048m: пропускная способность | 40.8 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 telegrambots, upload 20 МБ stream, Xmx2048m: GC | паузы GC 99.3 мс суммарно, куча 1045 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs20971520-fmstream-rnone-sc0-n30-w0-heap2g-* |
| w4 telegrambots, download 100 КБ bytes, Xmx2048m: пропускная способность | 330.5 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 telegrambots, download 100 КБ bytes, Xmx2048m: GC | паузы GC 4.3 мс суммарно, куча 80 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 telegrambots, download 100 КБ stream, Xmx2048m: пропускная способность | 336.2 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 telegrambots, download 100 КБ stream, Xmx2048m: GC | паузы GC 4.6 мс суммарно, куча 80 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 telegrambots, download 5 МБ bytes, Xmx2048m: пропускная способность | 151.8 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 telegrambots, download 5 МБ bytes, Xmx2048m: GC | паузы GC 39.3 мс суммарно, куча 386 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 telegrambots, download 5 МБ stream, Xmx2048m: пропускная способность | 181.9 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 telegrambots, download 5 МБ stream, Xmx2048m: GC | паузы GC 4.2 мс суммарно, куча 86 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 telegrambots, upload 100 КБ bytes, Xmx2048m: пропускная способность | 328.1 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 telegrambots, upload 100 КБ bytes, Xmx2048m: GC | паузы GC 4.1 мс суммарно, куча 80 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmbytes-rnone-sc0-n100-w0-heap2g-* |
| w4 telegrambots, upload 100 КБ stream, Xmx2048m: пропускная способность | 323.6 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 telegrambots, upload 100 КБ stream, Xmx2048m: GC | паузы GC 4.3 мс суммарно, куча 80 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmstream-rnone-sc0-n100-w0-heap2g-* |
| w4 telegrambots, upload 5 МБ bytes, Xmx2048m: пропускная способность | 135.9 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 telegrambots, upload 5 МБ bytes, Xmx2048m: GC | паузы GC 38.2 мс суммарно, куча 617 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap2g-* |
| w4 telegrambots, upload 5 МБ stream, Xmx2048m: пропускная способность | 138.0 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 telegrambots, upload 5 МБ stream, Xmx2048m: GC | паузы GC 40.5 мс суммарно, куча 615 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n60-w0-heap2g-* |
| w4 telegrambots, download 20 МБ bytes, Xmx512m: пропускная способность | 64.4 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap512m-* |
| w4 telegrambots, download 20 МБ bytes, Xmx512m: GC | паузы GC 112.7 мс суммарно, куча 502 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmbytes-rnone-sc0-n30-w0-heap512m-* |
| w4 telegrambots, download 20 МБ stream, Xmx512m: пропускная способность | 85.5 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 telegrambots, download 20 МБ stream, Xmx512m: GC | паузы GC 5.9 мс суммарно, куча 67 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs20971520-fmstream-rnone-sc0-n30-w0-heap512m-* |
| w4 telegrambots, download 100 КБ bytes, Xmx512m: пропускная способность | 329.3 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 telegrambots, download 100 КБ bytes, Xmx512m: GC | паузы GC 11.0 мс суммарно, куча 80 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 telegrambots, download 100 КБ stream, Xmx512m: пропускная способность | 327.1 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 telegrambots, download 100 КБ stream, Xmx512m: GC | паузы GC 10.8 мс суммарно, куча 80 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 telegrambots, download 5 МБ bytes, Xmx512m: пропускная способность | 143.9 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 telegrambots, download 5 МБ bytes, Xmx512m: GC | паузы GC 64.6 мс суммарно, куча 334 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 telegrambots, download 5 МБ stream, Xmx512m: пропускная способность | 181.7 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w4 telegrambots, download 5 МБ stream, Xmx512m: GC | паузы GC 7.4 мс суммарно, куча 56 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fdownload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w4 telegrambots, upload 100 КБ bytes, Xmx512m: пропускная способность | 320.7 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 telegrambots, upload 100 КБ bytes, Xmx512m: GC | паузы GC 11.5 мс суммарно, куча 80 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmbytes-rnone-sc0-n100-w0-heap512m-* |
| w4 telegrambots, upload 100 КБ stream, Xmx512m: пропускная способность | 315.5 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 telegrambots, upload 100 КБ stream, Xmx512m: GC | паузы GC 10.8 мс суммарно, куча 80 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs102400-fmstream-rnone-sc0-n100-w0-heap512m-* |
| w4 telegrambots, upload 5 МБ bytes, Xmx512m: пропускная способность | 136.2 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 telegrambots, upload 5 МБ bytes, Xmx512m: GC | паузы GC 51.9 мс суммарно, куча 500 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmbytes-rnone-sc0-n60-w0-heap512m-* |
| w4 telegrambots, upload 5 МБ stream, Xmx512m: пропускная способность | 138.7 событий/с | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w4 telegrambots, upload 5 МБ stream, Xmx512m: GC | паузы GC 57.0 мс суммарно, куча 511 МиБ | 5/5 | 20261205-144354/telegrambots-w4-prod-javalin-async-h1-tls0-fupload-fs5242880-fmstream-rnone-sc0-n60-w0-heap512m-* |
| w5 baseline, none: время доставки | 379 мс, доставлено 138/1200 | 5/5 | 20261205-144354/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-* |
| w5 baseline, none: ответы 429 | 1062 | 5/5 | 20261205-144354/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-* |
| w5 baseline, proactive: время доставки | 23046 мс, доставлено 1200/1200 | 5/5 | 20261205-144354/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-* |
| w5 baseline, proactive: ответы 429 | 0 | 5/5 | 20261205-144354/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-* |
| w5 baseline, reactive: время доставки | 11923 мс, доставлено 1200/1200 | 5/5 | 20261205-144354/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-* |
| w5 baseline, reactive: ответы 429 | 11 | 5/5 | 20261205-144354/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-* |
| w5 pengrad, none: время доставки | 329 мс, доставлено 131/1200 | 5/5 | 20261205-144354/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-* |
| w5 pengrad, none: ответы 429 | 1069 | 5/5 | 20261205-144354/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-* |
| w5 pengrad, proactive: время доставки | 23062 мс, доставлено 1200/1200 | 5/5 | 20261205-144354/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-* |
| w5 pengrad, proactive: ответы 429 | 0 | 5/5 | 20261205-144354/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-* |
| w5 pengrad, reactive: время доставки | 11870 мс, доставлено 1200/1200 | 5/5 | 20261205-144354/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-* |
| w5 pengrad, reactive: ответы 429 | 11 | 5/5 | 20261205-144354/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-* |
| w5 telebof, none: время доставки | 359 мс, доставлено 134/1200 | 2/2 | 20261205-144354/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-* |
| w5 telebof, none: ответы 429 | 1066 | 2/2 | 20261205-144354/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-* |
| w5 telebof, proactive: время доставки | 23063 мс, доставлено 1200/1200 | 2/2 | 20261205-144354/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-* |
| w5 telebof, proactive: ответы 429 | 0 | 2/2 | 20261205-144354/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-* |
| w5 telebof, reactive: время доставки | 11886 мс, доставлено 1200/1200 | 2/2 | 20261205-144354/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-* |
| w5 telebof, reactive: ответы 429 | 11 | 2/2 | 20261205-144354/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-* |
| w5 telegrambots, none: время доставки | 440 мс, доставлено 135/1200 | 5/5 | 20261205-144354/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-* |
| w5 telegrambots, none: ответы 429 | 1065 | 5/5 | 20261205-144354/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-* |
| w5 telegrambots, proactive: время доставки | 23135 мс, доставлено 1200/1200 | 5/5 | 20261205-144354/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-* |
| w5 telegrambots, proactive: ответы 429 | 0 | 5/5 | 20261205-144354/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-* |
| w5 telegrambots, reactive: время доставки | 11981 мс, доставлено 1200/1200 | 5/5 | 20261205-144354/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-* |
| w5 telegrambots, reactive: ответы 429 | 11 | 5/5 | 20261205-144354/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-* |
| общая доля валидных прогонов | 654/689 (94.9%) | 654/689 | 20261205-144354/* |

