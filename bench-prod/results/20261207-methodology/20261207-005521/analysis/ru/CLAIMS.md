# CLAIMS

Источник: `results/20261207-methodology/20261207-005521`

Все числа ниже взяты из перечисленных каталогов прогонов; `runs_glob` указан относительно корня results.

Группы, у которых CV пропускной способности или времени превышает 10%, помечены как `unstable` в `summary.md`; их медианы всё равно приведены, но к ним следует относиться как к шумным.

| утверждение | значение | валидных | runs_glob |
|---|---|---|---|
| w1 baseline/javalin, ack=async: пропускная способность | 11575.8 событий/с | 5/5 | 20261207-005521/baseline-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-* |
| w2 baseline/javalin, ack=reply: пропускная способность | 8942.9 событий/с | 5/5 | 20261207-005521/baseline-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-* |
| w2 baseline/javalin: задержка ack p95 | 7.807 мс | 5/5 | 20261207-005521/baseline-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-* |
| w1 pengrad/javalin, ack=async: пропускная способность | 8821.5 событий/с | 5/5 | 20261207-005521/pengrad-w1-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-* |
| w2 pengrad/javalin, ack=reply: пропускная способность | 12369.8 событий/с | 5/5 | 20261207-005521/pengrad-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-* |
| w2 pengrad/javalin: задержка ack p95 | 6.050 мс | 5/5 | 20261207-005521/pengrad-w2-prod-javalin-reply-h1-tls0-fnone-fs0-fmstream-rnone-sc0-n10000-w1000-control-default-jetty-* |
| общая доля валидных прогонов | 20/20 (100.0%) | 20/20 | 20261207-005521/* |

