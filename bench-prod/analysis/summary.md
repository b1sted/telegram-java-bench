# Summary

Source: `results/20261205-143741`

- runs: 18
- valid: 18 (100.0%)
- groups: 18

## w1

- groups: 2
- runs: 2
- valid: 2

| scenario | bot | webhook_engine_label | webhook_ack_mode | updates | runs_valid | runs_total | throughput_window_median | ack_p95_ms_median | webhook_ack_ok_median | lost_median | duplicates_median |
|---|---|---|---|---|---|---|---|---|---|---|---|
| w1 | baseline | javalin | async | 10000 | 1 | 1 | 8.85e+03 | 11.3 | 1e+04 | 0 | 0 |
| w1 | pengrad | netty | async | 10000 | 1 | 1 | 8.59e+03 | 15.8 | 1e+04 | 0 | 0 |

## w2

- groups: 2
- runs: 2
- valid: 2

| scenario | bot | webhook_engine_label | webhook_ack_mode | updates | runs_valid | runs_total | throughput_window_median | ack_p95_ms_median | webhook_ack_ok_median | lost_median | duplicates_median |
|---|---|---|---|---|---|---|---|---|---|---|---|
| w2 | baseline | javalin | reply | 10000 | 1 | 1 | 1.59e+04 | 4.22 | 1e+04 | 0 | 0 |
| w2 | telegrambots | telegrambots | reply | 10000 | 1 | 1 | 1.01e+04 | 7.25 | 1e+04 | 0 | 0 |

## w3

- groups: 7
- runs: 7
- valid: 7

| bot | transport | mock_send_delay_ms | concurrency | send_count | runs_valid | runs_total | throughput_window_median | http_h1_median | http_h2_median |
|---|---|---|---|---|---|---|---|---|---|
| baseline | HTTP/1.1 | 0 | 64 | 20000 | 1 | 1 | 4.74e+04 | 2e+04 | 0 |
| baseline | HTTP/1.1 | 30 | 64 | 10000 | 1 | 1 | 2.07e+03 | 1e+04 | 0 |
| baseline | HTTPS/1.1 | 0 | 64 | 20000 | 1 | 1 | 3.12e+04 | 2e+04 | 0 |
| baseline | HTTPS/1.1 | 30 | 64 | 10000 | 1 | 1 | 2.06e+03 | 1e+04 | 0 |
| baseline | HTTPS/H2 | 0 | 5 | 20000 | 1 | 1 | 1.31e+04 | 0 | 2e+04 |
| baseline | HTTPS/H2 | 0 | 64 | 20000 | 1 | 1 | 1.3e+04 | 0 | 2e+04 |
| baseline | HTTPS/H2 | 30 | 64 | 10000 | 1 | 1 | 2.08e+03 | 0 | 1e+04 |

## w4

- groups: 4
- runs: 4
- valid: 4

| bot | file_op | file_size_bytes | file_mode | xmx_mib | updates | runs_valid | runs_total | throughput_window_median | gc_log_pause_ms_median | heap_mib_median |
|---|---|---|---|---|---|---|---|---|---|---|
| baseline | download | 102400 | stream | 512 | 100 | 1 | 1 | 357 | 7.38 | 41 |
| baseline | download | 5242880 | bytes | 512 | 60 | 1 | 1 | 161 | 12.3 | 493 |
| baseline | download | 20971520 | stream | 512 | 30 | 1 | 1 | 79.8 | 12.3 | 333 |
| baseline | upload | 5242880 | stream | 512 | 60 | 1 | 1 | 113 | 22.6 | 289 |

## w5

- groups: 3
- runs: 3
- valid: 3

| bot | rate_limit_mode | send_count | runs_valid | runs_total | send_duration_ms_median | send_messages_median | rate_limited_429_median | loss_median |
|---|---|---|---|---|---|---|---|---|
| baseline | none | 1200 | 1 | 1 | 420 | 142 | 1.06e+03 | 1.06e+03 |
| baseline | proactive | 1200 | 1 | 1 | 2.3e+04 | 1.2e+03 | 0 | 0 |
| baseline | reactive | 1200 | 1 | 1 | 1.19e+04 | 1.2e+03 | 11 | 0 |

## Plots

- `plots/w1_w2_webhook_throughput.{pdf,eps,svg,png}`
- `plots/w2_ack_latency_p95.{pdf,eps,svg,png}`
- `plots/w3_tls_h2_throughput.{pdf,eps,svg,png}`
- `plots/w4_files_throughput.{pdf,eps,svg,png}`
- `plots/w4_files_gc_memory.{pdf,eps,svg,png}`
- `plots/w5_429_strategies.{pdf,eps,svg,png}`

Tables are in `tables/`; every claim is in `CLAIMS.md`.
