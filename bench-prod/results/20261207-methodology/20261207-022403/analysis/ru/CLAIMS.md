# CLAIMS

Источник: `results/20261207-methodology/20261207-022403`

Все числа ниже взяты из перечисленных каталогов прогонов; `runs_glob` указан относительно корня results.

Группы, у которых CV пропускной способности или времени превышает 10%, помечены как `unstable` в `summary.md`; их медианы всё равно приведены, но к ним следует относиться как к шумным.

| утверждение | значение | валидных | runs_glob |
|---|---|---|---|
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=6: пропускная способность | 130.2 сообщений/с | 3/3 | 20261207-022403/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-disp5-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=6: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-022403/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-disp5-* |
| w3 pengrad HTTPS/H2, задержка 30 мс, conc=6: пропускная способность | 163.3 сообщений/с | 3/3 | 20261207-022403/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-disp5-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=6: пропускная способность | 131.0 сообщений/с | 3/3 | 20261207-022403/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-disp5-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=6: версии HTTP | h1=0 h2=1500 | 3/3 | 20261207-022403/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-disp5-* |
| w3 telegrambots HTTPS/H2, задержка 30 мс, conc=6: пропускная способность | 162.1 сообщений/с | 3/3 | 20261207-022403/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-disp5-* |
| общая доля валидных прогонов | 12/12 (100.0%) | 12/12 | 20261207-022403/* |

