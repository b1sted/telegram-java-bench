| bot | mode | scenario | updates | warmup | tag | telebof_num_threads | runs_valid | runs_total | oom_runs | early_exit_runs | heap_mib_median | rss_mib_median | gc_count_median | gc_time_ms_median | gc_ms_per_1k_events_median | alloc_bytes_per_event_median |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| baseline | naive | s1a | 50000 | 0 |  |  | 10 | 10 | 0 | 0 | 175 | 1.59e+03 | 2 | 4 | 0.08 | 3.36e+04 |
| baseline | naive | s1a | 50000 | 5000 |  |  | 10 | 10 | 0 | 0 | 175 | 1.59e+03 | 1 | 2 | 0.044 | 3.36e+04 |
| pengrad | naive | s1a | 50000 | 0 |  |  | 10 | 10 | 0 | 0 | 1.78e+03 | 1.74e+03 | 3 | 6 | 0.12 | 4.1e+04 |
| pengrad | naive | s1a | 50000 | 5000 |  |  | 10 | 10 | 0 | 0 | 1.78e+03 | 1.75e+03 | 2 | 4 | 0.089 | 4.09e+04 |
| telebof | naive | s1a | 50000 | 0 |  | 2 | 10 | 10 | 0 | 0 | 1.79e+03 | 1.77e+03 | 3 | 6 | 0.12 | 4.03e+04 |
| telebof | naive | s1a | 50000 | 5000 |  | 2 | 10 | 10 | 0 | 0 | 1.79e+03 | 1.77e+03 | 2 | 4 | 0.089 | 4.02e+04 |
| telegrambots | naive | s1a | 50000 | 0 |  |  | 10 | 10 | 0 | 0 | 210 | 1.5e+03 | 3 | 8 | 0.16 | 3.16e+04 |
| telegrambots | naive | s1a | 50000 | 5000 |  |  | 10 | 10 | 0 | 0 | 210 | 1.5e+03 | 2 | 4 | 0.089 | 3.16e+04 |
| baseline | naive | s1b | 5000 | 0 |  |  | 10 | 10 | 0 | 0 | 156 | 286 | 2 | 5 | 1 | 5.73e+04 |
| baseline | naive | s1b | 50000 | 0 |  |  | 10 | 10 | 0 | 0 | 1.58e+03 | 1.67e+03 | 3 | 7 | 0.14 | 5.64e+04 |
| pengrad | naive | s1b | 5000 | 0 |  |  | 10 | 10 | 0 | 0 | 146 | 260 | 2 | 5 | 1 | 5.97e+04 |
| pengrad | naive | s1b | 50000 | 0 |  |  | 10 | 10 | 0 | 0 | 1.58e+03 | 1.64e+03 | 3 | 6.5 | 0.13 | 5.92e+04 |
| telebof | naive | s1b | 5000 | 0 |  | 1 | 21 | 30 | 0 | 7 | 143 | 304 | 2 | 10 | 2 | 5.93e+04 |
| telegrambots | naive | s1b | 5000 | 0 |  |  | 10 | 10 | 0 | 0 | 158 | 415 | 2 | 12 | 2.4 | 5.03e+04 |
| telegrambots | naive | s1b | 50000 | 0 |  |  | 10 | 10 | 0 | 0 | 649 | 1.09e+03 | 13 | 91 | 1.82 | 4.96e+04 |
