# CLAIMS

Источник: `results/20261207-methodology/20261207-005901`

Все числа ниже взяты из перечисленных каталогов прогонов; `runs_glob` указан относительно корня results.

Группы, у которых CV пропускной способности или времени превышает 10%, помечены как `unstable` в `summary.md`; их медианы всё равно приведены, но к ним следует относиться как к шумным.

| утверждение | значение | валидных | runs_glob |
|---|---|---|---|
| w5 baseline, none: время доставки | 369 мс, доставлено 41/1200 | 5/5 | 20261207-005901/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-* |
| w5 baseline, none: ответы 429 | 1159 | 5/5 | 20261207-005901/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-* |
| w5 baseline, proactive: время доставки | 42895 мс, доставлено 1200/1200 | 5/5 | 20261207-005901/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-* |
| w5 baseline, proactive: ответы 429 | 4 | 5/5 | 20261207-005901/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-* |
| w5 baseline, reactive: время доставки | 41342 мс, доставлено 1200/1200 | 5/5 | 20261207-005901/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-* |
| w5 baseline, reactive: ответы 429 | 39 | 5/5 | 20261207-005901/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-* |
| w5 pengrad, none: время доставки | 303 мс, доставлено 39/1200 | 5/5 | 20261207-005901/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-* |
| w5 pengrad, none: ответы 429 | 1161 | 5/5 | 20261207-005901/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-* |
| w5 pengrad, proactive: время доставки | 42895 мс, доставлено 1200/1200 | 5/5 | 20261207-005901/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-* |
| w5 pengrad, proactive: ответы 429 | 4 | 5/5 | 20261207-005901/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-* |
| w5 pengrad, reactive: время доставки | 41270 мс, доставлено 1200/1200 | 5/5 | 20261207-005901/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-* |
| w5 pengrad, reactive: ответы 429 | 39 | 5/5 | 20261207-005901/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-* |
| w5 telebof, none: время доставки | 333 мс, доставлено 40/1200 | 2/2 | 20261207-005901/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-* |
| w5 telebof, none: ответы 429 | 1160 | 2/2 | 20261207-005901/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-* |
| w5 telebof, proactive: время доставки | 42865 мс, доставлено 1200/1200 | 2/2 | 20261207-005901/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-* |
| w5 telebof, proactive: ответы 429 | 4 | 2/2 | 20261207-005901/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-* |
| w5 telebof, reactive: время доставки | 41295 мс, доставлено 1200/1200 | 2/2 | 20261207-005901/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-* |
| w5 telebof, reactive: ответы 429 | 39 | 2/2 | 20261207-005901/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-* |
| w5 telegrambots, none: время доставки | 403 мс, доставлено 40/1200 | 5/5 | 20261207-005901/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-* |
| w5 telegrambots, none: ответы 429 | 1160 | 5/5 | 20261207-005901/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-* |
| w5 telegrambots, proactive: время доставки | 42870 мс, доставлено 1200/1200 | 5/5 | 20261207-005901/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-* |
| w5 telegrambots, proactive: ответы 429 | 4 | 5/5 | 20261207-005901/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-* |
| w5 telegrambots, reactive: время доставки | 41387 мс, доставлено 1200/1200 | 5/5 | 20261207-005901/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-* |
| w5 telegrambots, reactive: ответы 429 | 39 | 5/5 | 20261207-005901/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-* |
| общая доля валидных прогонов | 51/51 (100.0%) | 51/51 | 20261207-005901/* |

