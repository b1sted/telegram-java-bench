# Сводка

Источник: `results/20261207-methodology/20261207-022403`

- прогонов: 12
- валидных: 12 (100.0%)
- групп: 4

## w3

- групп: 4
- прогонов: 12
- валидных: 12

| библиотека | транспорт | задержка мока, мс | параллелизм | сообщений | валидных | прогонов | пропускная способность, медиана | CV пропускной способности | HTTP/1.1, медиана | HTTP/2, медиана | нестабильно |
|---|---|---|---|---|---|---|---|---|---|---|---|
| pengrad | HTTPS/H2 | 30 | 6 | 1500 | 3 | 3 | 130 | 0.0% | 0 | 1.5e+03 | нет |
| pengrad | HTTPS/H2 | 30 | 6 | 1500 | 3 | 3 | 163 | 0.3% | 0 | 1.5e+03 | нет |
| telegrambots | HTTPS/H2 | 30 | 6 | 1500 | 3 | 3 | 131 | 0.2% | 0 | 1.5e+03 | нет |
| telegrambots | HTTPS/H2 | 30 | 6 | 1500 | 3 | 3 | 162 | 0.5% | 0 | 1.5e+03 | нет |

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
