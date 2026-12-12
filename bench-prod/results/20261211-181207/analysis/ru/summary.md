# Сводка

Источник: `results/20261211-181207`

- прогонов: 30
- валидных: 30 (100.0%)
- групп: 6

## w3

- групп: 6
- прогонов: 30
- валидных: 30

| библиотека | транспорт | задержка мока, мс | параллелизм | сообщений | валидных | прогонов | пропускная способность, медиана | CV пропускной способности | HTTP/1.1, медиана | HTTP/2, медиана | нестабильно |
|---|---|---|---|---|---|---|---|---|---|---|---|
| baseline | HTTPS/1.1 | 0 | 64 | 5000 | 5 | 5 | 3.46e+03 | 4.1% | 5e+03 | 0 | нет |
| baseline | HTTPS/H2 | 0 | 64 | 5000 | 5 | 5 | 2.5e+03 | 4.5% | 0 | 5e+03 | нет |
| pengrad | HTTPS/1.1 | 0 | 64 | 5000 | 5 | 5 | 3.32e+03 | 1.8% | 5e+03 | 0 | нет |
| pengrad | HTTPS/H2 | 0 | 64 | 5000 | 5 | 5 | 2.82e+03 | 1.7% | 0 | 5e+03 | нет |
| telegrambots | HTTPS/1.1 | 0 | 64 | 5000 | 5 | 5 | 3.3e+03 | 7.7% | 5e+03 | 0 | нет |
| telegrambots | HTTPS/H2 | 0 | 64 | 5000 | 5 | 5 | 2.89e+03 | 2.5% | 0 | 5e+03 | нет |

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
