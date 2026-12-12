# CLAIMS

Источник: `results/20261207-methodology/20261207-021458`

Все числа ниже взяты из перечисленных каталогов прогонов; `runs_glob` указан относительно корня results.

Группы, у которых CV пропускной способности или времени превышает 10%, помечены как `unstable` в `summary.md`; их медианы всё равно приведены, но к ним следует относиться как к шумным.

| утверждение | значение | валидных | runs_glob |
|---|---|---|---|
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=10: пропускная способность | 293.3 сообщений/с | 3/3 | 20261207-021458/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c10-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=10: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-021458/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c10-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=2: пропускная способность | 32.9 сообщений/с | 3/3 | 20261207-021458/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c2-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=2: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-021458/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c2-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=5: пропускная способность | 130.8 сообщений/с | 3/3 | 20261207-021458/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c5-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=5: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-021458/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c5-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=10: пропускная способность | 294.2 сообщений/с | 3/3 | 20261207-021458/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c10-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=10: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-021458/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c10-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=2: пропускная способность | 33.0 сообщений/с | 3/3 | 20261207-021458/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c2-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=2: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-021458/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c2-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=5: пропускная способность | 130.3 сообщений/с | 3/3 | 20261207-021458/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c5-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=5: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-021458/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-perhost-plus1-c5-* |
| общая доля валидных прогонов | 18/18 (100.0%) | 18/18 | 20261207-021458/* |

