# Summary

Source: `results/20261207-methodology/20261207-005521`

- runs: 20
- valid: 20 (100.0%)
- groups: 4

## w1

- groups: 2
- runs: 10
- valid: 10

| scenario | bot | webhook_engine_label | webhook_ack_mode | updates | runs_valid | runs_total | throughput_window_median | throughput_window_cv | ack_p95_ms_median | webhook_ack_ok_median | lost_median | duplicates_median | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| w1 | baseline | javalin | async | 10000 | 5 | 5 | 1.16e+04 | 5.1% | 19.5 | 1e+04 | 0 | 0 | False |
| w1 | pengrad | javalin | async | 10000 | 5 | 5 | 8.82e+03 | 23.8% | 25 | 1e+04 | 0 | 0 | True |

## w2

- groups: 2
- runs: 10
- valid: 10

| scenario | bot | webhook_engine_label | webhook_ack_mode | updates | runs_valid | runs_total | throughput_window_median | throughput_window_cv | ack_p95_ms_median | webhook_ack_ok_median | lost_median | duplicates_median | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| w2 | baseline | javalin | reply | 10000 | 5 | 5 | 8.94e+03 | 3.4% | 7.81 | 1e+04 | 0 | 0 | False |
| w2 | pengrad | javalin | reply | 10000 | 5 | 5 | 1.24e+04 | 2.7% | 6.05 | 1e+04 | 0 | 0 | False |

## Stability (CV > 10%)

The following groups exceed 10% CV in throughput or wall time. Their medians above are still reported, but the spread is large and any comparison involving them should be qualified.

| scenario | bot | tag | webhook_engine_label | runs_valid | runs_total | throughput_window_cv | wall_ms_cv |
|---|---|---|---|---|---|---|---|
| w1 | pengrad | control-default-jetty | javalin | 5 | 5 | 23.8% | 19.7% |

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
