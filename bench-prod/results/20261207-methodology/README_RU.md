# Diagnostic series `20261207-methodology`

> English version: [README.md](README.md)

Контрольные серии к статье `java-telegram-bots-production`. Сняты на том же
стенде (i5-14600KF, `performance`, JDK 21.0.13.1) после основной серии
`20261205-144354`.

## 1. Webhook: дефолтный пул Jetty

Матрица: `runner/matrix-prod-methodology.json`, тег `control-default-jetty`.
`THREADS=16` (пул обработчиков), `WEBHOOK_THREADS=default` (Jetty сам выбирает
пул).

| Javalin, дефолтный пул | w1 async, апд./с | w1 p95, мс | w2 reply, апд./с | w2 p95, мс |
| :--- | ---: | ---: | ---: | ---: |
| baseline | 11 576 | 19,5 | 8 943 | 7,8 |
| pengrad | 8 822 | 25,0 | 12 370 | 6,1 |

Вывод: дефолтный пул сам по себе не воспроизводит 16,4 тыс./с встроенного
`telegrambots-webhook`; основной вклад даёт потоковый разбор тела, а не размер
пула.

## 2. HTTP 429: реалистичный burst

Матрица: `runner/matrix-prod-methodology.json`, тег `realistic-burst`.
Мок: 30 запросов/с глобально, 1/с на чат, `burst` 30 глобально и 1 на чат.
`proactive`: 28/с глобально + 1/с на чат.

| Стратегия | Доставлено | Время | 429 |
| :--- | ---: | ---: | ---: |
| none | 39–41 | 0,30–0,40 с | 1 159–1 161 |
| reactive | 1 200 | 41,3 с | 39 |
| proactive | 1 200 | 42,9 с | 4 |

Вывод: двукратный выигрыш `reactive` из модели с `burst = 100` был артефактом
щедрого burst; на реалистичной модели разница ~4%.

## 3. HTTP/2 и малый параллелизм

Матрица: `runner/matrix-prod-methodology.json`, теги `h2-concurrency-*`;
дополнительно `h2-perhost-plus1-*` и `h2-sem6-disp*`.

H2, задержка 30 мс, 1 500 отправок, 3 прогона:

| CONCURRENCY | baseline | pengrad | TelegramBots |
| ---: | ---: | ---: | ---: |
| 1 | 32,2 | 32,5 | 32,4 |
| 2 | 64,5 | 32,9 | 32,8 |
| 5 | 161,1 | 128,9 | 122,1 |
| 10 | 318,5 | 290,8 | 291,2 |
| 20 | 633,3 | 616,7 | 616,6 |

OkHttp на H2 использует `min(CONCURRENCY, maxRequestsPerHost) - 1` стримов.
Поднять только `maxRequestsPerHost` недостаточно; если поднять оба лимита до
`N + 1`, эффективная конкурентность возвращается к `N` (при `N = 5`:
163,3/с у pengrad и 162,1/с у TelegramBots).

## Артефакты

- `20261207-005521` — webhook control.
- `20261207-005901` — realistic 429.
- `20261207-012907` — H2 concurrency sweep, initial pass.
- `20261207-015005` — H2 concurrency sweep.
- `20261207-021458` — H2 `maxRequestsPerHost = N + 1`.
- `20261207-022403` — H2 `CONCURRENCY = N + 1`, `maxRequestsPerHost = N` и `N + 1`.
- `20261207-005803` — smoke-прогон реалистичной модели 429 (`20261207-methodology-smoke`).

Анализ каждой серии генерируется в `analysis/en/` и `analysis/ru/`.
