# Сводка

Источник: `results/20261207-methodology/20261207-005901`

- прогонов: 51
- валидных: 51 (100.0%)
- групп: 12

## w5

- групп: 12
- прогонов: 51
- валидных: 51

| библиотека | режим rate limit | сообщений | валидных | прогонов | длительность отправки, медиана, мс | CV длительности отправки | доставлено, медиана | ответов 429, медиана | потерь, медиана | нестабильно |
|---|---|---|---|---|---|---|---|---|---|---|
| baseline | none | 1200 | 5 | 5 | 369 | 0.5% | 41 | 1.16e+03 | 1.16e+03 | нет |
| pengrad | none | 1200 | 5 | 5 | 303 | 0.2% | 39 | 1.16e+03 | 1.16e+03 | нет |
| telebof | none | 1200 | 2 | 2 | 333 | 0.1% | 40 | 1.16e+03 | 1.16e+03 | нет |
| telegrambots | none | 1200 | 5 | 5 | 403 | 3.7% | 40 | 1.16e+03 | 1.16e+03 | нет |
| baseline | proactive | 1200 | 5 | 5 | 4.29e+04 | 4.8% | 1.2e+03 | 4 | 0 | нет |
| pengrad | proactive | 1200 | 5 | 5 | 4.29e+04 | 0.0% | 1.2e+03 | 4 | 0 | нет |
| telebof | proactive | 1200 | 2 | 2 | 4.29e+04 | 0.1% | 1.2e+03 | 4 | 0 | нет |
| telegrambots | proactive | 1200 | 5 | 5 | 4.29e+04 | 0.0% | 1.2e+03 | 4 | 0 | нет |
| baseline | reactive | 1200 | 5 | 5 | 4.13e+04 | 0.0% | 1.2e+03 | 39 | 0 | нет |
| pengrad | reactive | 1200 | 5 | 5 | 4.13e+04 | 0.0% | 1.2e+03 | 39 | 0 | нет |
| telebof | reactive | 1200 | 2 | 2 | 4.13e+04 | 0.0% | 1.2e+03 | 39 | 0 | нет |
| telegrambots | reactive | 1200 | 5 | 5 | 4.14e+04 | 0.0% | 1.2e+03 | 39 | 0 | нет |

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
