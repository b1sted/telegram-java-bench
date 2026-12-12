# Summary

Source: `results/20261207-methodology/20261207-022403`

- runs: 12
- valid: 12 (100.0%)
- groups: 4

## w3

- groups: 4
- runs: 12
- valid: 12

| bot | transport | mock_send_delay_ms | concurrency | send_count | runs_valid | runs_total | throughput_window_median | throughput_window_cv | http_h1_median | http_h2_median | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|
| pengrad | HTTPS/H2 | 30 | 6 | 1500 | 3 | 3 | 130 | 0.0% | 0 | 1.5e+03 | False |
| pengrad | HTTPS/H2 | 30 | 6 | 1500 | 3 | 3 | 163 | 0.3% | 0 | 1.5e+03 | False |
| telegrambots | HTTPS/H2 | 30 | 6 | 1500 | 3 | 3 | 131 | 0.2% | 0 | 1.5e+03 | False |
| telegrambots | HTTPS/H2 | 30 | 6 | 1500 | 3 | 3 | 162 | 0.5% | 0 | 1.5e+03 | False |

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
