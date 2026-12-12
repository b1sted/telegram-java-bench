# CLAIMS

Источник: `results/20261211-164051`

Все числа ниже взяты из перечисленных каталогов прогонов; `runs_glob` указан относительно корня results.

Группы, у которых CV пропускной способности или времени превышает 10%, помечены как `unstable` в `summary.md`; их медианы всё равно приведены, но к ним следует относиться как к шумным.

| утверждение | значение | валидных | runs_glob |
|---|---|---|---|
| w1 pengrad/javalin, ack=async: пропускная способность | 10672.5 событий/с | 5/5 | 20261211-164051/pengrad-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-ablation-nosecret-bytes-* |
| w1 pengrad/javalin, ack=async: пропускная способность | 16372.9 событий/с | 5/5 | 20261211-164051/pengrad-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-ablation-nosecret-bytes-* |
| w1 pengrad/javalin, ack=async: пропускная способность | 11040.4 событий/с | 5/5 | 20261211-164051/pengrad-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-ablation-nosecret-bytes-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=0: пропускная способность | 253.1 сообщений/с | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-nosem-host10-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=0: версии HTTP | h1=0 h2=1500 | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-nosem-host10-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=0: пропускная способность | 29.4 сообщений/с | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-nosem-host10-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=0: пропускная способность | 113.3 сообщений/с | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-nosem-host10-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=10: пропускная способность | 290.1 сообщений/с | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem10-host10-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=10: версии HTTP | h1=0 h2=1500 | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem10-host10-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=10: пропускная способность | 288.4 сообщений/с | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem10-host10-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=11: пропускная способность | 290.3 сообщений/с | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem11-host10-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=11: версии HTTP | h1=0 h2=1500 | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem11-host10-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=2: пропускная способность | 32.8 сообщений/с | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem2-host2-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=2: версии HTTP | h1=0 h2=1500 | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem2-host2-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=3: пропускная способность | 32.8 сообщений/с | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem3-host2-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=3: версии HTTP | h1=0 h2=1500 | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem3-host2-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=5: пропускная способность | 126.4 сообщений/с | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem5-host5-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=5: версии HTTP | h1=0 h2=1500 | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem5-host5-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=5: пропускная способность | 126.5 сообщений/с | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem5-host5-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=6: пропускная способность | 127.5 сообщений/с | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-host5-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=6: версии HTTP | h1=0 h2=1500 | 3/3 | 20261211-164051/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-host5-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=0: пропускная способность | 253.0 сообщений/с | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-nosem-host10-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=0: версии HTTP | h1=0 h2=1500 | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-nosem-host10-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=0: пропускная способность | 29.4 сообщений/с | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-nosem-host10-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=0: пропускная способность | 115.2 сообщений/с | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-nosem-host10-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=10: пропускная способность | 291.4 сообщений/с | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem10-host10-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=10: версии HTTP | h1=0 h2=1500 | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem10-host10-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=10: пропускная способность | 293.6 сообщений/с | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem10-host10-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=11: пропускная способность | 292.9 сообщений/с | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem11-host10-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=11: версии HTTP | h1=0 h2=1500 | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem11-host10-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=2: пропускная способность | 32.8 сообщений/с | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem2-host2-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=2: версии HTTP | h1=0 h2=1500 | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem2-host2-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=3: пропускная способность | 32.8 сообщений/с | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem3-host2-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=3: версии HTTP | h1=0 h2=1500 | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem3-host2-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=5: пропускная способность | 119.9 сообщений/с | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem5-host5-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=5: версии HTTP | h1=0 h2=1500 | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem5-host5-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=5: пропускная способность | 127.1 сообщений/с | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem5-host5-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=6: пропускная способность | 128.9 сообщений/с | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-host5-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=6: версии HTTP | h1=0 h2=1500 | 3/3 | 20261211-164051/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-host5-* |
| w5 baseline, proactive: время доставки | 41822 мс, доставлено 1200/1200 | 5/5 | 20261211-164051/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-nonblocking-proactive-t8-* |
| w5 baseline, proactive: ответы 429 | 0 | 5/5 | 20261211-164051/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-nonblocking-proactive-t8-* |
| w5 baseline, proactive: время доставки | 41819 мс, доставлено 1200/1200 | 5/5 | 20261211-164051/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-nonblocking-proactive-t8-* |
| w5 baseline, reactive: время доставки | 80073 мс, доставлено 1200/1200 | 5/5 | 20261211-164051/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-starvation-reactive-t8-* |
| w5 baseline, reactive: ответы 429 | 312 | 5/5 | 20261211-164051/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-starvation-reactive-t8-* |
| w5 pengrad, proactive: время доставки | 41822 мс, доставлено 1200/1200 | 5/5 | 20261211-164051/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-nonblocking-proactive-t8-* |
| w5 pengrad, proactive: ответы 429 | 0 | 5/5 | 20261211-164051/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-nonblocking-proactive-t8-* |
| w5 pengrad, proactive: время доставки | 41821 мс, доставлено 1200/1200 | 5/5 | 20261211-164051/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-nonblocking-proactive-t8-* |
| w5 pengrad, reactive: время доставки | 80075 мс, доставлено 1200/1200 | 5/5 | 20261211-164051/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-starvation-reactive-t8-* |
| w5 pengrad, reactive: ответы 429 | 312 | 5/5 | 20261211-164051/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-starvation-reactive-t8-* |
| w5 telegrambots, proactive: время доставки | 41805 мс, доставлено 1200/1200 | 5/5 | 20261211-164051/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-nonblocking-proactive-t8-* |
| w5 telegrambots, proactive: ответы 429 | 0 | 5/5 | 20261211-164051/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-nonblocking-proactive-t8-* |
| w5 telegrambots, reactive: время доставки | 80150 мс, доставлено 1200/1200 | 5/5 | 20261211-164051/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-starvation-reactive-t8-* |
| w5 telegrambots, reactive: ответы 429 | 312 | 5/5 | 20261211-164051/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-starvation-reactive-t8-* |
| общая доля валидных прогонов | 132/147 (89.8%) | 132/147 | 20261211-164051/* |

