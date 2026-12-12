# Сводка

Источник: `results/20261207-methodology/20261207-021458`

- прогонов: 18
- валидных: 18 (100.0%)
- групп: 6

## w3

- групп: 6
- прогонов: 18
- валидных: 18

| библиотека | транспорт | задержка мока, мс | параллелизм | сообщений | валидных | прогонов | пропускная способность, медиана | CV пропускной способности | HTTP/1.1, медиана | HTTP/2, медиана | нестабильно |
|---|---|---|---|---|---|---|---|---|---|---|---|
| pengrad | HTTPS/H2 | 30 | 2 | 1500 | 3 | 3 | 32.9 | 0.0% | 0 | 1.5e+03 | нет |
| pengrad | HTTPS/H2 | 30 | 5 | 1500 | 3 | 3 | 131 | 0.5% | 0 | 1.5e+03 | нет |
| pengrad | HTTPS/H2 | 30 | 10 | 1500 | 3 | 3 | 293 | 0.4% | 0 | 1.5e+03 | нет |
| telegrambots | HTTPS/H2 | 30 | 2 | 1500 | 3 | 3 | 33 | 0.0% | 0 | 1.5e+03 | нет |
| telegrambots | HTTPS/H2 | 30 | 5 | 1500 | 3 | 3 | 130 | 0.3% | 0 | 1.5e+03 | нет |
| telegrambots | HTTPS/H2 | 30 | 10 | 1500 | 3 | 3 | 294 | 0.5% | 0 | 1.5e+03 | нет |

## Графики

- `plots/w1_w2_webhook_throughput.{pdf,eps,svg,png}`
- `plots/w2_ack_latency_p95.{pdf,eps,svg,png}`
- `plots/w3_tls_h2_throughput.{pdf,eps,svg,png}`
- `plots/w4_files_throughput.{pdf,eps,svg,png}`
- `plots/w4_files_gc_memory.{pdf,eps,svg,png}`
- `plots/w4_files_20mb_by_bot_throughput.{pdf,eps,svg,png}`
- `plots/w4_files_20mb_by_bot_memory.{pdf,eps,svg,png}`
- `plots/w5_429_strategies.{pdf,eps,svg,png}`

Таблицы — в `tables/`; все утверждения — в `CLAIMS.md`.
