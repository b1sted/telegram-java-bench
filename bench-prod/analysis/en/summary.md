# Summary

Source: `results/20261205-144354`

- runs: 689
- valid: 654 (94.9%)
- groups: 148

## w1

- groups: 8
- runs: 37
- valid: 36

| scenario | bot | webhook_engine_label | webhook_ack_mode | updates | runs_valid | runs_total | throughput_window_median | throughput_window_cv | ack_p95_ms_median | webhook_ack_ok_median | lost_median | duplicates_median | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| w1 | baseline | javalin | async | 10000 | 5 | 5 | 9.15e+03 | 4.7% | 11.3 | 1e+04 | 0 | 0 | False |
| w1 | baseline | netty | async | 10000 | 5 | 5 | 1.35e+04 | 17.3% | 11.1 | 1e+04 | 0 | 0 | True |
| w1 | pengrad | javalin | async | 10000 | 5 | 5 | 7.76e+03 | 20.6% | 12.6 | 1e+04 | 0 | 0 | True |
| w1 | pengrad | netty | async | 10000 | 5 | 5 | 8.46e+03 | 9.9% | 17.2 | 1e+04 | 0 | 0 | False |
| w1 | pengrad | tomcat | async | 10000 | 4 | 5 | 8.04e+03 | 2.7% | 12.3 | 1e+04 | 0 | 0 | False |
| w1 | pengrad | tomcat-vt | async | 10000 | 5 | 5 | 7.88e+03 | 2.8% | 11.2 | 1e+04 | 0 | 0 | False |
| w1 | telebof | javalin | async | 10000 | 2 | 2 | 8.06e+03 | 6.3% | 13.1 | 1e+04 | 211 | 206 | False |
| w1 | telegrambots | telegrambots | async | 10000 | 5 | 5 | 1.64e+04 | 9.7% | 14.3 | 1e+04 | 0 | 0 | True |

## w2

- groups: 8
- runs: 37
- valid: 35

| scenario | bot | webhook_engine_label | webhook_ack_mode | updates | runs_valid | runs_total | throughput_window_median | throughput_window_cv | ack_p95_ms_median | webhook_ack_ok_median | lost_median | duplicates_median | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| w2 | baseline | javalin | reply | 10000 | 5 | 5 | 1.3e+04 | 13.9% | 4.42 | 1e+04 | 0 | 0 | True |
| w2 | baseline | netty | reply | 10000 | 5 | 5 | 1.99e+04 | 0.4% | 2.45 | 1e+04 | 0 | 0 | False |
| w2 | pengrad | javalin | reply | 10000 | 5 | 5 | 1.57e+04 | 2.7% | 4.03 | 1e+04 | 0 | 0 | False |
| w2 | pengrad | netty | reply | 10000 | 5 | 5 | 1.66e+04 | 18.7% | 4.13 | 1e+04 | 0 | 0 | True |
| w2 | pengrad | tomcat | reply | 10000 | 3 | 5 | 1.79e+04 | 2.0% | 3.57 | 1e+04 | 0 | 0 | False |
| w2 | pengrad | tomcat-vt | reply | 10000 | 5 | 5 | 1.69e+04 | 3.8% | 4.26 | 1e+04 | 0 | 0 | False |
| w2 | telebof | javalin | reply | 10000 | 2 | 2 | 1.61e+04 | 0.8% | 3.66 | 1e+04 | 0 | 0 | False |
| w2 | telegrambots | telegrambots | reply | 10000 | 5 | 5 | 1.3e+04 | 23.6% | 5.75 | 1e+04 | 0 | 0 | True |

## w3

- groups: 48
- runs: 240
- valid: 240

| bot | transport | mock_send_delay_ms | concurrency | send_count | runs_valid | runs_total | throughput_window_median | throughput_window_cv | http_h1_median | http_h2_median | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|
| baseline | HTTP/1.1 | 0 | 5 | 20000 | 5 | 5 | 3.51e+04 | 1.8% | 2e+04 | 0 | False |
| baseline | HTTP/1.1 | 0 | 64 | 20000 | 5 | 5 | 4.75e+04 | 0.9% | 2e+04 | 0 | False |
| baseline | HTTP/1.1 | 30 | 5 | 10000 | 5 | 5 | 165 | 0.1% | 1e+04 | 0 | False |
| baseline | HTTP/1.1 | 30 | 64 | 10000 | 5 | 5 | 2.08e+03 | 0.1% | 1e+04 | 0 | False |
| baseline | HTTPS/1.1 | 0 | 5 | 20000 | 5 | 5 | 2.51e+04 | 3.7% | 2e+04 | 0 | False |
| baseline | HTTPS/1.1 | 0 | 64 | 20000 | 5 | 5 | 2.94e+04 | 11.9% | 2e+04 | 0 | True |
| baseline | HTTPS/1.1 | 30 | 5 | 10000 | 5 | 5 | 165 | 0.0% | 1e+04 | 0 | False |
| baseline | HTTPS/1.1 | 30 | 64 | 10000 | 5 | 5 | 2.08e+03 | 0.1% | 1e+04 | 0 | False |
| baseline | HTTPS/H2 | 0 | 5 | 20000 | 5 | 5 | 1.28e+04 | 3.5% | 0 | 2e+04 | False |
| baseline | HTTPS/H2 | 0 | 64 | 20000 | 5 | 5 | 1.41e+04 | 5.4% | 0 | 2e+04 | False |
| baseline | HTTPS/H2 | 30 | 5 | 10000 | 5 | 5 | 164 | 0.0% | 0 | 1e+04 | False |
| baseline | HTTPS/H2 | 30 | 64 | 10000 | 5 | 5 | 2.08e+03 | 0.3% | 0 | 1e+04 | False |
| pengrad | HTTP/1.1 | 0 | 5 | 20000 | 5 | 5 | 5.17e+04 | 2.0% | 2e+04 | 0 | False |
| pengrad | HTTP/1.1 | 0 | 64 | 20000 | 5 | 5 | 6.41e+04 | 1.8% | 2e+04 | 0 | False |
| pengrad | HTTP/1.1 | 30 | 5 | 10000 | 5 | 5 | 166 | 0.0% | 1e+04 | 0 | False |
| pengrad | HTTP/1.1 | 30 | 64 | 10000 | 5 | 5 | 2.09e+03 | 0.1% | 1e+04 | 0 | False |
| pengrad | HTTPS/1.1 | 0 | 5 | 20000 | 5 | 5 | 3.18e+04 | 1.9% | 2e+04 | 0 | False |
| pengrad | HTTPS/1.1 | 0 | 64 | 20000 | 5 | 5 | 3.53e+04 | 1.8% | 2e+04 | 0 | False |
| pengrad | HTTPS/1.1 | 30 | 5 | 10000 | 5 | 5 | 165 | 0.0% | 1e+04 | 0 | False |
| pengrad | HTTPS/1.1 | 30 | 64 | 10000 | 5 | 5 | 2.08e+03 | 0.1% | 1e+04 | 0 | False |
| pengrad | HTTPS/H2 | 0 | 5 | 20000 | 5 | 5 | 1.48e+04 | 2.7% | 0 | 2e+04 | False |
| pengrad | HTTPS/H2 | 0 | 64 | 20000 | 5 | 5 | 1.65e+04 | 0.7% | 0 | 2e+04 | False |
| pengrad | HTTPS/H2 | 30 | 5 | 10000 | 5 | 5 | 114 | 3.0% | 0 | 1e+04 | False |
| pengrad | HTTPS/H2 | 30 | 64 | 10000 | 5 | 5 | 2.06e+03 | 0.2% | 0 | 1e+04 | False |
| telebof | HTTP/1.1 | 0 | 5 | 20000 | 5 | 5 | 4.71e+04 | 1.5% | 2e+04 | 0 | False |
| telebof | HTTP/1.1 | 0 | 64 | 20000 | 5 | 5 | 5.68e+04 | 0.7% | 2e+04 | 0 | False |
| telebof | HTTP/1.1 | 30 | 5 | 10000 | 5 | 5 | 165 | 0.0% | 1e+04 | 0 | False |
| telebof | HTTP/1.1 | 30 | 64 | 10000 | 5 | 5 | 2.08e+03 | 0.1% | 1e+04 | 0 | False |
| telebof | HTTPS/1.1 | 0 | 5 | 20000 | 5 | 5 | 3.02e+04 | 2.4% | 2e+04 | 0 | False |
| telebof | HTTPS/1.1 | 0 | 64 | 20000 | 5 | 5 | 3.44e+04 | 11.7% | 2e+04 | 0 | True |
| telebof | HTTPS/1.1 | 30 | 5 | 10000 | 5 | 5 | 165 | 0.1% | 1e+04 | 0 | False |
| telebof | HTTPS/1.1 | 30 | 64 | 10000 | 5 | 5 | 2.08e+03 | 0.1% | 1e+04 | 0 | False |
| telebof | HTTPS/H2 | 0 | 5 | 20000 | 5 | 5 | 1.45e+04 | 1.9% | 0 | 2e+04 | False |
| telebof | HTTPS/H2 | 0 | 64 | 20000 | 5 | 5 | 1.74e+04 | 2.5% | 0 | 2e+04 | False |
| telebof | HTTPS/H2 | 30 | 5 | 10000 | 5 | 5 | 115 | 1.2% | 0 | 1e+04 | False |
| telebof | HTTPS/H2 | 30 | 64 | 10000 | 5 | 5 | 2.06e+03 | 0.5% | 0 | 1e+04 | False |
| telegrambots | HTTP/1.1 | 0 | 5 | 20000 | 5 | 5 | 4.75e+04 | 1.6% | 2e+04 | 0 | False |
| telegrambots | HTTP/1.1 | 0 | 64 | 20000 | 5 | 5 | 6.59e+04 | 2.2% | 2e+04 | 0 | False |
| telegrambots | HTTP/1.1 | 30 | 5 | 10000 | 5 | 5 | 165 | 0.0% | 1e+04 | 0 | False |
| telegrambots | HTTP/1.1 | 30 | 64 | 10000 | 5 | 5 | 2.09e+03 | 0.1% | 1e+04 | 0 | False |
| telegrambots | HTTPS/1.1 | 0 | 5 | 20000 | 5 | 5 | 2.96e+04 | 4.5% | 2e+04 | 0 | False |
| telegrambots | HTTPS/1.1 | 0 | 64 | 20000 | 5 | 5 | 3.38e+04 | 2.4% | 2e+04 | 0 | False |
| telegrambots | HTTPS/1.1 | 30 | 5 | 10000 | 5 | 5 | 165 | 0.0% | 1e+04 | 0 | False |
| telegrambots | HTTPS/1.1 | 30 | 64 | 10000 | 5 | 5 | 2.07e+03 | 0.1% | 1e+04 | 0 | False |
| telegrambots | HTTPS/H2 | 0 | 5 | 20000 | 5 | 5 | 1.44e+04 | 4.7% | 0 | 2e+04 | False |
| telegrambots | HTTPS/H2 | 0 | 64 | 20000 | 5 | 5 | 1.68e+04 | 1.4% | 0 | 2e+04 | False |
| telegrambots | HTTPS/H2 | 30 | 5 | 10000 | 5 | 5 | 110 | 2.6% | 0 | 1e+04 | False |
| telegrambots | HTTPS/H2 | 30 | 64 | 10000 | 5 | 5 | 2.06e+03 | 0.3% | 0 | 1e+04 | False |

## w4

- groups: 72
- runs: 324
- valid: 292

| bot | file_op | file_size_bytes | file_mode | xmx_mib | updates | runs_valid | runs_total | throughput_window_median | throughput_window_cv | gc_log_pause_ms_median | heap_mib_median | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| baseline | download | 102400 | bytes | 512 | 100 | 5 | 5 | 357 | 0.2% | 7.03 | 41 | False |
| baseline | download | 102400 | bytes | 2.05e+03 | 100 | 5 | 5 | 358 | 0.3% | 4.26 | 75 | False |
| pengrad | download | 102400 | bytes | 512 | 100 | 5 | 5 | 359 | 0.7% | 8.47 | 42 | False |
| pengrad | download | 102400 | bytes | 2.05e+03 | 100 | 5 | 5 | 360 | 0.5% | 8.96 | 104 | False |
| telebof | download | 102400 | bytes | 512 | 100 | 1 | 2 | 356 | 0.0% | 8.69 | 52 | False |
| telebof | download | 102400 | bytes | 2.05e+03 | 100 | 0 | 2 | 0 | 0.0% | 0 | 0 | False |
| telegrambots | download | 102400 | bytes | 512 | 100 | 5 | 5 | 329 | 1.9% | 11 | 80 | False |
| telegrambots | download | 102400 | bytes | 2.05e+03 | 100 | 5 | 5 | 331 | 1.5% | 4.33 | 80 | False |
| baseline | download | 102400 | stream | 512 | 100 | 5 | 5 | 356 | 0.6% | 7.21 | 41 | False |
| baseline | download | 102400 | stream | 2.05e+03 | 100 | 5 | 5 | 358 | 0.3% | 4.45 | 75 | False |
| pengrad | download | 102400 | stream | 512 | 100 | 5 | 5 | 363 | 0.4% | 8.71 | 45 | False |
| pengrad | download | 102400 | stream | 2.05e+03 | 100 | 5 | 5 | 364 | 0.4% | 9.1 | 104 | False |
| telebof | download | 102400 | stream | 512 | 100 | 0 | 2 | 0 | 0.0% | 0 | 0 | False |
| telebof | download | 102400 | stream | 2.05e+03 | 100 | 0 | 2 | 0 | 0.0% | 0 | 0 | False |
| telegrambots | download | 102400 | stream | 512 | 100 | 5 | 5 | 327 | 0.5% | 10.8 | 80 | False |
| telegrambots | download | 102400 | stream | 2.05e+03 | 100 | 5 | 5 | 336 | 1.9% | 4.55 | 80 | False |
| baseline | download | 5242880 | bytes | 512 | 60 | 5 | 5 | 158 | 2.3% | 15.3 | 482 | False |
| baseline | download | 5242880 | bytes | 2.05e+03 | 60 | 5 | 5 | 155 | 1.8% | 49.2 | 422 | False |
| pengrad | download | 5242880 | bytes | 512 | 60 | 5 | 5 | 164 | 2.6% | 19.1 | 506 | False |
| pengrad | download | 5242880 | bytes | 2.05e+03 | 60 | 5 | 5 | 156 | 0.6% | 9.09 | 110 | False |
| telebof | download | 5242880 | bytes | 512 | 60 | 0 | 2 | 0 | 0.0% | 0 | 0 | False |
| telebof | download | 5242880 | bytes | 2.05e+03 | 60 | 0 | 2 | 0 | 0.0% | 0 | 0 | False |
| telegrambots | download | 5242880 | bytes | 512 | 60 | 5 | 5 | 144 | 2.7% | 64.6 | 334 | False |
| telegrambots | download | 5242880 | bytes | 2.05e+03 | 60 | 5 | 5 | 152 | 0.5% | 39.3 | 386 | False |
| baseline | download | 5242880 | stream | 512 | 60 | 5 | 5 | 177 | 1.6% | 11.6 | 286 | False |
| baseline | download | 5242880 | stream | 2.05e+03 | 60 | 5 | 5 | 177 | 0.9% | 13.1 | 116 | False |
| pengrad | download | 5242880 | stream | 512 | 60 | 5 | 5 | 195 | 0.7% | 8.47 | 51 | False |
| pengrad | download | 5242880 | stream | 2.05e+03 | 60 | 5 | 5 | 196 | 0.6% | 8.24 | 110 | False |
| telebof | download | 5242880 | stream | 512 | 60 | 0 | 2 | 0 | 0.0% | 0 | 0 | False |
| telebof | download | 5242880 | stream | 2.05e+03 | 60 | 0 | 2 | 0 | 0.0% | 0 | 0 | False |
| telegrambots | download | 5242880 | stream | 512 | 60 | 5 | 5 | 182 | 2.4% | 7.39 | 56 | False |
| telegrambots | download | 5242880 | stream | 2.05e+03 | 60 | 5 | 5 | 182 | 2.9% | 4.24 | 86 | False |
| baseline | download | 20971520 | bytes | 512 | 30 | 5 | 5 | 58.6 | 3.1% | 139 | 511 | False |
| baseline | download | 20971520 | bytes | 2.05e+03 | 30 | 5 | 5 | 64.3 | 4.1% | 119 | 1.05e+03 | False |
| pengrad | download | 20971520 | bytes | 512 | 30 | 5 | 5 | 58.9 | 3.9% | 36.2 | 500 | False |
| pengrad | download | 20971520 | bytes | 2.05e+03 | 30 | 5 | 5 | 61.5 | 4.1% | 9.16 | 2.03e+03 | False |
| telebof | download | 20971520 | bytes | 512 | 30 | 0 | 2 | 0 | 0.0% | 0 | 0 | False |
| telebof | download | 20971520 | bytes | 2.05e+03 | 30 | 0 | 2 | 0 | 0.0% | 0 | 0 | False |
| telegrambots | download | 20971520 | bytes | 512 | 30 | 5 | 5 | 64.4 | 3.0% | 113 | 502 | False |
| telegrambots | download | 20971520 | bytes | 2.05e+03 | 30 | 5 | 5 | 67.9 | 1.0% | 94.3 | 663 | False |
| baseline | download | 20971520 | stream | 512 | 30 | 5 | 5 | 80.8 | 1.1% | 12.8 | 333 | False |
| baseline | download | 20971520 | stream | 2.05e+03 | 30 | 5 | 5 | 79.3 | 1.5% | 11.8 | 152 | False |
| pengrad | download | 20971520 | stream | 512 | 30 | 5 | 5 | 86.8 | 2.7% | 8.01 | 62 | False |
| pengrad | download | 20971520 | stream | 2.05e+03 | 30 | 5 | 5 | 86.5 | 4.8% | 5.31 | 112 | False |
| telebof | download | 20971520 | stream | 512 | 30 | 1 | 2 | 90.2 | 0.0% | 7.63 | 48 | False |
| telebof | download | 20971520 | stream | 2.05e+03 | 30 | 0 | 2 | 0 | 0.0% | 0 | 0 | False |
| telegrambots | download | 20971520 | stream | 512 | 30 | 5 | 5 | 85.5 | 1.7% | 5.85 | 67 | False |
| telegrambots | download | 20971520 | stream | 2.05e+03 | 30 | 5 | 5 | 86.1 | 1.8% | 4.13 | 93 | False |
| baseline | upload | 102400 | bytes | 512 | 100 | 5 | 5 | 345 | 1.4% | 7.03 | 41 | False |
| baseline | upload | 102400 | bytes | 2.05e+03 | 100 | 5 | 5 | 347 | 1.0% | 4.15 | 76 | False |
| telegrambots | upload | 102400 | bytes | 512 | 100 | 5 | 5 | 321 | 4.5% | 11.5 | 80 | False |
| telegrambots | upload | 102400 | bytes | 2.05e+03 | 100 | 5 | 5 | 328 | 1.4% | 4.12 | 80 | False |
| baseline | upload | 102400 | stream | 512 | 100 | 5 | 5 | 345 | 0.8% | 7.13 | 41 | False |
| baseline | upload | 102400 | stream | 2.05e+03 | 100 | 5 | 5 | 344 | 1.3% | 4.18 | 75 | False |
| telegrambots | upload | 102400 | stream | 512 | 100 | 5 | 5 | 316 | 4.3% | 10.8 | 80 | False |
| telegrambots | upload | 102400 | stream | 2.05e+03 | 100 | 5 | 5 | 324 | 0.4% | 4.28 | 80 | False |
| baseline | upload | 5242880 | bytes | 512 | 60 | 5 | 5 | 120 | 1.6% | 22.5 | 307 | False |
| baseline | upload | 5242880 | bytes | 2.05e+03 | 60 | 5 | 5 | 124 | 2.0% | 36 | 231 | False |
| telegrambots | upload | 5242880 | bytes | 512 | 60 | 5 | 5 | 136 | 2.0% | 51.9 | 500 | False |
| telegrambots | upload | 5242880 | bytes | 2.05e+03 | 60 | 5 | 5 | 136 | 1.2% | 38.2 | 617 | False |
| baseline | upload | 5242880 | stream | 512 | 60 | 5 | 5 | 118 | 2.5% | 30.4 | 291 | False |
| baseline | upload | 5242880 | stream | 2.05e+03 | 60 | 5 | 5 | 120 | 1.2% | 39.6 | 241 | False |
| telegrambots | upload | 5242880 | stream | 512 | 60 | 5 | 5 | 139 | 1.9% | 57 | 511 | False |
| telegrambots | upload | 5242880 | stream | 2.05e+03 | 60 | 5 | 5 | 138 | 3.0% | 40.5 | 615 | False |
| baseline | upload | 20971520 | bytes | 512 | 30 | 5 | 5 | 36.8 | 1.7% | 79.1 | 510 | False |
| baseline | upload | 20971520 | bytes | 2.05e+03 | 30 | 5 | 5 | 34.9 | 1.8% | 108 | 589 | False |
| telegrambots | upload | 20971520 | bytes | 512 | 30 | 0 | 5 | 0 | 0.0% | 0 | 0 | False |
| telegrambots | upload | 20971520 | bytes | 2.05e+03 | 30 | 5 | 5 | 42 | 1.8% | 98.9 | 1.04e+03 | False |
| baseline | upload | 20971520 | stream | 512 | 30 | 5 | 5 | 38.2 | 1.7% | 74.3 | 511 | False |
| baseline | upload | 20971520 | stream | 2.05e+03 | 30 | 5 | 5 | 35.6 | 2.8% | 107 | 578 | False |
| telegrambots | upload | 20971520 | stream | 512 | 30 | 0 | 5 | 0 | 0.0% | 0 | 0 | False |
| telegrambots | upload | 20971520 | stream | 2.05e+03 | 30 | 5 | 5 | 40.8 | 1.4% | 99.3 | 1.04e+03 | False |

## w5

- groups: 12
- runs: 51
- valid: 51

| bot | rate_limit_mode | send_count | runs_valid | runs_total | send_duration_ms_median | send_duration_ms_cv | send_messages_median | rate_limited_429_median | loss_median | unstable |
|---|---|---|---|---|---|---|---|---|---|---|
| baseline | none | 1200 | 5 | 5 | 379 | 1.2% | 138 | 1.06e+03 | 1.06e+03 | False |
| pengrad | none | 1200 | 5 | 5 | 329 | 3.9% | 131 | 1.07e+03 | 1.07e+03 | False |
| telebof | none | 1200 | 2 | 2 | 359 | 0.0% | 134 | 1.07e+03 | 1.07e+03 | False |
| telegrambots | none | 1200 | 5 | 5 | 440 | 2.4% | 135 | 1.06e+03 | 1.06e+03 | False |
| baseline | proactive | 1200 | 5 | 5 | 2.3e+04 | 0.0% | 1.2e+03 | 0 | 0 | False |
| pengrad | proactive | 1200 | 5 | 5 | 2.31e+04 | 0.0% | 1.2e+03 | 0 | 0 | False |
| telebof | proactive | 1200 | 2 | 2 | 2.31e+04 | 0.0% | 1.2e+03 | 0 | 0 | False |
| telegrambots | proactive | 1200 | 5 | 5 | 2.31e+04 | 0.0% | 1.2e+03 | 0 | 0 | False |
| baseline | reactive | 1200 | 5 | 5 | 1.19e+04 | 0.1% | 1.2e+03 | 11 | 0 | False |
| pengrad | reactive | 1200 | 5 | 5 | 1.19e+04 | 0.0% | 1.2e+03 | 11 | 0 | False |
| telebof | reactive | 1200 | 2 | 2 | 1.19e+04 | 0.0% | 1.2e+03 | 11 | 0 | False |
| telegrambots | reactive | 1200 | 5 | 5 | 1.2e+04 | 0.1% | 1.2e+03 | 11 | 0 | False |

## Stability (CV > 10%)

The following groups exceed 10% CV in throughput or wall time. Their medians above are still reported, but the spread is large and any comparison involving them should be qualified.

| scenario | bot | tag | webhook_engine_label | runs_valid | runs_total | throughput_window_cv | wall_ms_cv |
|---|---|---|---|---|---|---|---|
| w1 | baseline |  | netty | 5 | 5 | 17.3% | 17.4% |
| w1 | pengrad |  | javalin | 5 | 5 | 20.6% | 16.5% |
| w1 | telegrambots |  | telegrambots | 5 | 5 | 9.7% | 11.1% |
| w2 | baseline |  | javalin | 5 | 5 | 13.9% | 13.3% |
| w2 | pengrad |  | netty | 5 | 5 | 18.7% | 21.4% |
| w2 | telegrambots |  | telegrambots | 5 | 5 | 23.6% | 25.8% |
| w3 | baseline | conc64 | javalin | 5 | 5 | 11.9% | 10.4% |
| w3 | telebof | conc64 | javalin | 5 | 5 | 11.7% | 10.4% |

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
