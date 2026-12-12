# CLAIMS

Источник: `results/20261211-181207`

Все числа ниже взяты из перечисленных каталогов прогонов; `runs_glob` указан относительно корня results.

Группы, у которых CV пропускной способности или времени превышает 10%, помечены как `unstable` в `summary.md`; их медианы всё равно приведены, но к ним следует относиться как к шумным.

| утверждение | значение | валидных | runs_glob |
|---|---|---|---|
| w3 baseline HTTPS/1.1, задержка 0 мс, conc=64: пропускная способность | 3457.4 сообщений/с | 5/5 | 20261211-181207/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-* |
| w3 baseline HTTPS/1.1, задержка 0 мс, conc=64: версии HTTP | h1=5000 h2=0 | 5/5 | 20261211-181207/baseline-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-* |
| w3 baseline HTTPS/H2, задержка 0 мс, conc=64: пропускная способность | 2498.9 сообщений/с | 5/5 | 20261211-181207/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-* |
| w3 baseline HTTPS/H2, задержка 0 мс, conc=64: версии HTTP | h1=0 h2=5000 | 5/5 | 20261211-181207/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-* |
| w3 pengrad HTTPS/1.1, задержка 0 мс, conc=64: пропускная способность | 3319.2 сообщений/с | 5/5 | 20261211-181207/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-* |
| w3 pengrad HTTPS/1.1, задержка 0 мс, conc=64: версии HTTP | h1=5000 h2=0 | 5/5 | 20261211-181207/pengrad-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-* |
| w3 pengrad HTTPS/H2, задержка 0 мс, conc=64: пропускная способность | 2818.2 сообщений/с | 5/5 | 20261211-181207/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-* |
| w3 pengrad HTTPS/H2, задержка 0 мс, conc=64: версии HTTP | h1=0 h2=5000 | 5/5 | 20261211-181207/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-* |
| w3 telegrambots HTTPS/1.1, задержка 0 мс, conc=64: пропускная способность | 3304.9 сообщений/с | 5/5 | 20261211-181207/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-* |
| w3 telegrambots HTTPS/1.1, задержка 0 мс, conc=64: версии HTTP | h1=5000 h2=0 | 5/5 | 20261211-181207/telegrambots-w3-prod-javalin-async-h1-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h1-* |
| w3 telegrambots HTTPS/H2, задержка 0 мс, conc=64: пропускная способность | 2885.1 сообщений/с | 5/5 | 20261211-181207/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-* |
| w3 telegrambots HTTPS/H2, задержка 0 мс, conc=64: версии HTTP | h1=0 h2=5000 | 5/5 | 20261211-181207/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc5000-n0-w500-netem-h2-* |
| общая доля валидных прогонов | 30/30 (100.0%) | 30/30 | 20261211-181207/* |

