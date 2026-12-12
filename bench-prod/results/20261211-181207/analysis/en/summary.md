# Summary

Source: `results/20261211-181207`

- runs: 30
- valid: 30 (100.0%)
- groups: 6

## w3

- groups: 6
- runs: 30
- valid: 30

| bot | transport | mock_send_delay_ms | concurrency | send_count | runs_valid | runs_total | throughput_window_median | throughput_window_cv | http_h1_median | http_h2_median | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|
| baseline | HTTPS/1.1 | 0 | 64 | 5000 | 5 | 5 | 3.46e+03 | 4.1% | 5e+03 | 0 | False |
| baseline | HTTPS/H2 | 0 | 64 | 5000 | 5 | 5 | 2.5e+03 | 4.5% | 0 | 5e+03 | False |
| pengrad | HTTPS/1.1 | 0 | 64 | 5000 | 5 | 5 | 3.32e+03 | 1.8% | 5e+03 | 0 | False |
| pengrad | HTTPS/H2 | 0 | 64 | 5000 | 5 | 5 | 2.82e+03 | 1.7% | 0 | 5e+03 | False |
| telegrambots | HTTPS/1.1 | 0 | 64 | 5000 | 5 | 5 | 3.3e+03 | 7.7% | 5e+03 | 0 | False |
| telegrambots | HTTPS/H2 | 0 | 64 | 5000 | 5 | 5 | 2.89e+03 | 2.5% | 0 | 5e+03 | False |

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
