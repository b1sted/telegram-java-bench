# Summary

Source: `results/20261211-164051`

- runs: 147
- valid: 132 (89.8%)
- groups: 39

## w1

- groups: 3
- runs: 15
- valid: 15

| scenario | bot | webhook_engine_label | webhook_ack_mode | updates | runs_valid | runs_total | throughput_window_median | throughput_window_cv | ack_p95_ms_median | webhook_ack_ok_median | lost_median | duplicates_median | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| w1 | pengrad | javalin | async | 10000 | 5 | 5 | 1.07e+04 | 8.2% | 22.1 | 1e+04 | 0 | 0 | False |
| w1 | pengrad | javalin | async | 10000 | 5 | 5 | 1.64e+04 | 6.4% | 11.7 | 1e+04 | 0 | 0 | False |
| w1 | pengrad | javalin | async | 10000 | 5 | 5 | 1.1e+04 | 27.1% | 18.9 | 1e+04 | 0 | 0 | True |

## w3

- groups: 24
- runs: 72
- valid: 72

| bot | transport | mock_send_delay_ms | concurrency | send_count | runs_valid | runs_total | throughput_window_median | throughput_window_cv | http_h1_median | http_h2_median | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|
| pengrad | HTTPS/H2 | 30 | 0 | 1500 | 3 | 3 | 253 | 0.4% | 0 | 1.5e+03 | False |
| pengrad | HTTPS/H2 | 30 | 0 | 1500 | 3 | 3 | 29.4 | 0.0% | 0 | 1.5e+03 | False |
| pengrad | HTTPS/H2 | 30 | 0 | 1500 | 3 | 3 | 113 | 0.3% | 0 | 1.5e+03 | False |
| pengrad | HTTPS/H2 | 30 | 2 | 1500 | 3 | 3 | 32.8 | 0.0% | 0 | 1.5e+03 | False |
| pengrad | HTTPS/H2 | 30 | 2 | 1500 | 3 | 3 | 32.8 | 0.0% | 0 | 1.5e+03 | False |
| pengrad | HTTPS/H2 | 30 | 3 | 1500 | 3 | 3 | 32.8 | 0.0% | 0 | 1.5e+03 | False |
| pengrad | HTTPS/H2 | 30 | 5 | 1500 | 3 | 3 | 126 | 1.3% | 0 | 1.5e+03 | False |
| pengrad | HTTPS/H2 | 30 | 5 | 1500 | 3 | 3 | 126 | 1.1% | 0 | 1.5e+03 | False |
| pengrad | HTTPS/H2 | 30 | 6 | 1500 | 3 | 3 | 127 | 0.5% | 0 | 1.5e+03 | False |
| pengrad | HTTPS/H2 | 30 | 10 | 1500 | 3 | 3 | 290 | 0.4% | 0 | 1.5e+03 | False |
| pengrad | HTTPS/H2 | 30 | 10 | 1500 | 3 | 3 | 288 | 0.3% | 0 | 1.5e+03 | False |
| pengrad | HTTPS/H2 | 30 | 11 | 1500 | 3 | 3 | 290 | 0.3% | 0 | 1.5e+03 | False |
| telegrambots | HTTPS/H2 | 30 | 0 | 1500 | 3 | 3 | 253 | 0.2% | 0 | 1.5e+03 | False |
| telegrambots | HTTPS/H2 | 30 | 0 | 1500 | 3 | 3 | 29.4 | 0.1% | 0 | 1.5e+03 | False |
| telegrambots | HTTPS/H2 | 30 | 0 | 1500 | 3 | 3 | 115 | 0.3% | 0 | 1.5e+03 | False |
| telegrambots | HTTPS/H2 | 30 | 2 | 1500 | 3 | 3 | 32.8 | 0.0% | 0 | 1.5e+03 | False |
| telegrambots | HTTPS/H2 | 30 | 2 | 1500 | 3 | 3 | 32.8 | 0.1% | 0 | 1.5e+03 | False |
| telegrambots | HTTPS/H2 | 30 | 3 | 1500 | 3 | 3 | 32.8 | 0.1% | 0 | 1.5e+03 | False |
| telegrambots | HTTPS/H2 | 30 | 5 | 1500 | 3 | 3 | 120 | 1.1% | 0 | 1.5e+03 | False |
| telegrambots | HTTPS/H2 | 30 | 5 | 1500 | 3 | 3 | 127 | 0.8% | 0 | 1.5e+03 | False |
| telegrambots | HTTPS/H2 | 30 | 6 | 1500 | 3 | 3 | 129 | 0.8% | 0 | 1.5e+03 | False |
| telegrambots | HTTPS/H2 | 30 | 10 | 1500 | 3 | 3 | 291 | 0.4% | 0 | 1.5e+03 | False |
| telegrambots | HTTPS/H2 | 30 | 10 | 1500 | 3 | 3 | 294 | 0.4% | 0 | 1.5e+03 | False |
| telegrambots | HTTPS/H2 | 30 | 11 | 1500 | 3 | 3 | 293 | 0.4% | 0 | 1.5e+03 | False |

## w5

- groups: 12
- runs: 60
- valid: 45

| bot | rate_limit_mode | send_count | runs_valid | runs_total | send_duration_ms_median | send_duration_ms_cv | send_messages_median | rate_limited_429_median | loss_median | unstable |
|---|---|---|---|---|---|---|---|---|---|---|
| baseline | proactive | 1200 | 5 | 5 | 4.18e+04 | 0.0% | 1.2e+03 | 0 | 0 | False |
| baseline | proactive | 1200 | 5 | 5 | 4.18e+04 | 0.0% | 1.2e+03 | 0 | 0 | False |
| pengrad | proactive | 1200 | 5 | 5 | 4.18e+04 | 0.0% | 1.2e+03 | 0 | 0 | False |
| pengrad | proactive | 1200 | 5 | 5 | 4.18e+04 | 0.0% | 1.2e+03 | 0 | 0 | False |
| telegrambots | proactive | 1200 | 5 | 5 | 4.18e+04 | 0.0% | 1.2e+03 | 0 | 0 | False |
| telegrambots | proactive | 1200 | 5 | 5 | 4.18e+04 | 0.0% | 1.2e+03 | 0 | 0 | False |
| baseline | reactive | 1200 | 0 | 5 | 0 | 0.0% | 0 | 0 | 0 | False |
| baseline | reactive | 1200 | 5 | 5 | 8.01e+04 | 0.0% | 1.2e+03 | 312 | 0 | False |
| pengrad | reactive | 1200 | 0 | 5 | 0 | 0.0% | 0 | 0 | 0 | False |
| pengrad | reactive | 1200 | 5 | 5 | 8.01e+04 | 0.0% | 1.2e+03 | 312 | 0 | False |
| telegrambots | reactive | 1200 | 0 | 5 | 0 | 0.0% | 0 | 0 | 0 | False |
| telegrambots | reactive | 1200 | 5 | 5 | 8.01e+04 | 0.0% | 1.2e+03 | 312 | 0 | False |

## Stability (CV > 10%)

The following groups exceed 10% CV in throughput or wall time. Their medians above are still reported, but the spread is large and any comparison involving them should be qualified.

| scenario | bot | tag | webhook_engine_label | runs_valid | runs_total | throughput_window_cv | wall_ms_cv |
|---|---|---|---|---|---|---|---|
| w1 | pengrad | ablation-secret-bytes | javalin | 5 | 5 | 27.1% | 25.6% |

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
