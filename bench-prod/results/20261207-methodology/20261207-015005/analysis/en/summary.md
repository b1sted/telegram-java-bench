# Summary

Source: `results/20261207-methodology/20261207-015005`

- runs: 45
- valid: 45 (100.0%)
- groups: 15

## w3

- groups: 15
- runs: 45
- valid: 45

| bot | transport | mock_send_delay_ms | concurrency | send_count | runs_valid | runs_total | throughput_window_median | throughput_window_cv | http_h1_median | http_h2_median | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|
| baseline | HTTPS/H2 | 30 | 1 | 1500 | 3 | 3 | 32.2 | 0.2% | 0 | 1.5e+03 | False |
| baseline | HTTPS/H2 | 30 | 2 | 1500 | 3 | 3 | 64.5 | 0.5% | 0 | 1.5e+03 | False |
| baseline | HTTPS/H2 | 30 | 5 | 1500 | 3 | 3 | 161 | 0.1% | 0 | 1.5e+03 | False |
| baseline | HTTPS/H2 | 30 | 10 | 1500 | 3 | 3 | 319 | 0.7% | 0 | 1.5e+03 | False |
| baseline | HTTPS/H2 | 30 | 20 | 1500 | 3 | 3 | 633 | 0.1% | 0 | 1.5e+03 | False |
| pengrad | HTTPS/H2 | 30 | 1 | 1500 | 3 | 3 | 32.5 | 0.2% | 0 | 1.5e+03 | False |
| pengrad | HTTPS/H2 | 30 | 2 | 1500 | 3 | 3 | 32.9 | 0.0% | 0 | 1.5e+03 | False |
| pengrad | HTTPS/H2 | 30 | 5 | 1500 | 3 | 3 | 129 | 1.6% | 0 | 1.5e+03 | False |
| pengrad | HTTPS/H2 | 30 | 10 | 1500 | 3 | 3 | 291 | 0.6% | 0 | 1.5e+03 | False |
| pengrad | HTTPS/H2 | 30 | 20 | 1500 | 3 | 3 | 617 | 1.1% | 0 | 1.5e+03 | False |
| telegrambots | HTTPS/H2 | 30 | 1 | 1500 | 3 | 3 | 32.4 | 0.2% | 0 | 1.5e+03 | False |
| telegrambots | HTTPS/H2 | 30 | 2 | 1500 | 3 | 3 | 32.8 | 0.1% | 0 | 1.5e+03 | False |
| telegrambots | HTTPS/H2 | 30 | 5 | 1500 | 3 | 3 | 122 | 2.2% | 0 | 1.5e+03 | False |
| telegrambots | HTTPS/H2 | 30 | 10 | 1500 | 3 | 3 | 291 | 0.5% | 0 | 1.5e+03 | False |
| telegrambots | HTTPS/H2 | 30 | 20 | 1500 | 3 | 3 | 617 | 0.0% | 0 | 1.5e+03 | False |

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
