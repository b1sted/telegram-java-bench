# Summary

Source: `results/20261207-methodology/20261207-005901`

- runs: 51
- valid: 51 (100.0%)
- groups: 12

## w5

- groups: 12
- runs: 51
- valid: 51

| bot | rate_limit_mode | send_count | runs_valid | runs_total | send_duration_ms_median | send_duration_ms_cv | send_messages_median | rate_limited_429_median | loss_median | unstable |
|---|---|---|---|---|---|---|---|---|---|---|
| baseline | none | 1200 | 5 | 5 | 369 | 0.5% | 41 | 1.16e+03 | 1.16e+03 | False |
| pengrad | none | 1200 | 5 | 5 | 303 | 0.2% | 39 | 1.16e+03 | 1.16e+03 | False |
| telebof | none | 1200 | 2 | 2 | 333 | 0.1% | 40 | 1.16e+03 | 1.16e+03 | False |
| telegrambots | none | 1200 | 5 | 5 | 403 | 3.7% | 40 | 1.16e+03 | 1.16e+03 | False |
| baseline | proactive | 1200 | 5 | 5 | 4.29e+04 | 4.8% | 1.2e+03 | 4 | 0 | False |
| pengrad | proactive | 1200 | 5 | 5 | 4.29e+04 | 0.0% | 1.2e+03 | 4 | 0 | False |
| telebof | proactive | 1200 | 2 | 2 | 4.29e+04 | 0.1% | 1.2e+03 | 4 | 0 | False |
| telegrambots | proactive | 1200 | 5 | 5 | 4.29e+04 | 0.0% | 1.2e+03 | 4 | 0 | False |
| baseline | reactive | 1200 | 5 | 5 | 4.13e+04 | 0.0% | 1.2e+03 | 39 | 0 | False |
| pengrad | reactive | 1200 | 5 | 5 | 4.13e+04 | 0.0% | 1.2e+03 | 39 | 0 | False |
| telebof | reactive | 1200 | 2 | 2 | 4.13e+04 | 0.0% | 1.2e+03 | 39 | 0 | False |
| telegrambots | reactive | 1200 | 5 | 5 | 4.14e+04 | 0.0% | 1.2e+03 | 39 | 0 | False |

## Plots

- `plots/w1_w2_webhook_throughput.{pdf,eps,svg,png}`
- `plots/w2_ack_latency_p95.{pdf,eps,svg,png}`
- `plots/w3_tls_h2_throughput.{pdf,eps,svg,png}`
- `plots/w4_files_throughput.{pdf,eps,svg,png}`
- `plots/w4_files_gc_memory.{pdf,eps,svg,png}`
- `plots/w4_files_20mb_by_bot_throughput.{pdf,eps,svg,png}`
- `plots/w4_files_20mb_by_bot_memory.{pdf,eps,svg,png}`
- `plots/w5_429_strategies.{pdf,eps,svg,png}`

Tables are in `tables/`; every claim is in `CLAIMS.md`.
