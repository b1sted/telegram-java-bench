# Diagnostic series `20261207-methodology`

> Русская версия: [README_RU.md](README_RU.md)

Control series for the article `java-telegram-bots-production`. Captured on the
same bench (i5-14600KF, `performance`, JDK 21.0.13.1) after the main series
`20261205-144354`.

## 1. Webhook: default Jetty pool

Matrix: `runner/matrix-prod-methodology.json`, tag `control-default-jetty`.
`THREADS=16` (handler pool), `WEBHOOK_THREADS=default` (Jetty picks the pool
itself).

| Javalin, default pool | w1 async, updates/s | w1 p95, ms | w2 reply, updates/s | w2 p95, ms |
| :--- | ---: | ---: | ---: | ---: |
| baseline | 11,576 | 19.5 | 8,943 | 7.8 |
| pengrad | 8,822 | 25.0 | 12,370 | 6.1 |

Conclusion: the default pool on its own does not reproduce the 16.4k/s of the
built-in `telegrambots-webhook`; the main contribution comes from streaming
body parsing, not from the pool size.

## 2. HTTP 429: realistic burst

Matrix: `runner/matrix-prod-methodology.json`, tag `realistic-burst`.
Mock: 30 requests/s globally, 1/s per chat, `burst` 30 globally and 1 per chat.
`proactive`: 28/s globally + 1/s per chat.

| Strategy | Delivered | Time | 429 |
| :--- | ---: | ---: | ---: |
| none | 39–41 | 0.30–0.40 s | 1,159–1,161 |
| reactive | 1,200 | 41.3 s | 39 |
| proactive | 1,200 | 42.9 s | 4 |

Conclusion: the twofold gain of `reactive` in the model with `burst = 100` was
an artifact of the generous burst; on the realistic model the difference is ~4%.

## 3. HTTP/2 and low concurrency

Matrix: `runner/matrix-prod-methodology.json`, tags `h2-concurrency-*`;
additionally `h2-perhost-plus1-*` and `h2-sem6-disp*`.

H2, 30 ms latency, 1,500 sends, 3 runs:

| CONCURRENCY | baseline | pengrad | TelegramBots |
| ---: | ---: | ---: | ---: |
| 1 | 32.2 | 32.5 | 32.4 |
| 2 | 64.5 | 32.9 | 32.8 |
| 5 | 161.1 | 128.9 | 122.1 |
| 10 | 318.5 | 290.8 | 291.2 |
| 20 | 633.3 | 616.7 | 616.6 |

OkHttp on H2 uses `min(CONCURRENCY, maxRequestsPerHost) - 1` streams. Raising
only `maxRequestsPerHost` is not enough; if both limits are raised to `N + 1`,
the effective concurrency returns to `N` (at `N = 5`: 163.3/s for pengrad and
162.1/s for TelegramBots).

## Artifacts

- `20261207-005521` — webhook control.
- `20261207-005901` — realistic 429.
- `20261207-012907` — H2 concurrency sweep, initial pass.
- `20261207-015005` — H2 concurrency sweep.
- `20261207-021458` — H2 `maxRequestsPerHost = N + 1`.
- `20261207-022403` — H2 `CONCURRENCY = N + 1`, `maxRequestsPerHost = N` and `N + 1`.
- `20261207-005803` — smoke run of the realistic 429 model (`20261207-methodology-smoke`).

The analysis for each series is generated in `analysis/en/` and `analysis/ru/`.
