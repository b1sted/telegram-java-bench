# CLAIMS

Источник: `results/20261207-methodology/20261207-012907`

Все числа ниже взяты из перечисленных каталогов прогонов; `runs_glob` указан относительно корня results.

Группы, у которых CV пропускной способности или времени превышает 10%, помечены как `unstable` в `summary.md`; их медианы всё равно приведены, но к ним следует относиться как к шумным.

| утверждение | значение | валидных | runs_glob |
|---|---|---|---|
| w3 baseline HTTPS/H2, задержка 30 мс, conc=20: пропускная способность | 639.3 сообщений/с | 3/3 | 20261207-012907/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-* |
| w3 baseline HTTPS/H2, задержка 30 мс, conc=20: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-012907/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=20: пропускная способность | 609.6 сообщений/с | 3/3 | 20261207-012907/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=20: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-012907/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=20: пропускная способность | 615.9 сообщений/с | 3/3 | 20261207-012907/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=20: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-012907/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-sweep-* |
| общая доля валидных прогонов | 9/9 (100.0%) | 9/9 | 20261207-012907/* |

