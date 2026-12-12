# CLAIMS

Источник: `results/20261207-methodology/20261207-015005`

Все числа ниже взяты из перечисленных каталогов прогонов; `runs_glob` указан относительно корня results.

Группы, у которых CV пропускной способности или времени превышает 10%, помечены как `unstable` в `summary.md`; их медианы всё равно приведены, но к ним следует относиться как к шумным.

| утверждение | значение | валидных | runs_glob |
|---|---|---|---|
| w3 baseline HTTPS/H2, задержка 30 мс, conc=1: пропускная способность | 32.2 сообщений/с | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-1-* |
| w3 baseline HTTPS/H2, задержка 30 мс, conc=1: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-1-* |
| w3 baseline HTTPS/H2, задержка 30 мс, conc=10: пропускная способность | 318.5 сообщений/с | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-10-* |
| w3 baseline HTTPS/H2, задержка 30 мс, conc=10: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-10-* |
| w3 baseline HTTPS/H2, задержка 30 мс, conc=2: пропускная способность | 64.5 сообщений/с | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-2-* |
| w3 baseline HTTPS/H2, задержка 30 мс, conc=2: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-2-* |
| w3 baseline HTTPS/H2, задержка 30 мс, conc=20: пропускная способность | 633.3 сообщений/с | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-20-* |
| w3 baseline HTTPS/H2, задержка 30 мс, conc=20: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-20-* |
| w3 baseline HTTPS/H2, задержка 30 мс, conc=5: пропускная способность | 161.1 сообщений/с | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-5-* |
| w3 baseline HTTPS/H2, задержка 30 мс, conc=5: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-015005/baseline-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-5-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=1: пропускная способность | 32.5 сообщений/с | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-1-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=1: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-1-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=10: пропускная способность | 290.8 сообщений/с | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-10-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=10: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-10-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=2: пропускная способность | 32.9 сообщений/с | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-2-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=2: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-2-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=20: пропускная способность | 616.7 сообщений/с | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-20-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=20: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-20-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=5: пропускная способность | 128.9 сообщений/с | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-5-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=5: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-015005/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-5-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=1: пропускная способность | 32.4 сообщений/с | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-1-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=1: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-1-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=10: пропускная способность | 291.2 сообщений/с | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-10-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=10: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-10-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=2: пропускная способность | 32.8 сообщений/с | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-2-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=2: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-2-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=20: пропускная способность | 616.6 сообщений/с | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-20-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=20: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-20-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=5: пропускная способность | 122.1 сообщений/с | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-5-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=5: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-015005/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-concurrency-5-* |
| общая доля валидных прогонов | 45/45 (100.0%) | 45/45 | 20261207-015005/* |

