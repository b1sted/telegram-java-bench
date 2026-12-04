# Runner summary

Source: `results/20261204-1555-s3-sync-d0-50k`

All throughput/CPU/GC columns are window-normalized: events in the measured window (after WARMUP) divided by the window wall time. `scope` marks Telebof rows as `survivor-only`: statistics use valid runs only.

| bot | mode | scenario | tag | threads | conc | db_pool | delay | warmup | tt | filter | send | runs (valid/total) | invalid | scope | events win | sends win | tput win median | tput win p95 | tput win CV | cpu us/event | gc ms/1k | alloc B/event | wall median ms | wall CV | p95 latency ms | OOM | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| baseline | naive | s3 | sync-d0-50k | 1 | 0 | 0 | 0 | 0 |  |  | sync 0ms n50000 | 3/3 | 0% | all-valid | 50000 | 50000 | 14480.3 | 14507.6 | 0.7% | 181.80 | 0.06 | 22135 | 3453.0 | 0.7% | 0.0 | 0 | stable |
| pengrad | naive | s3 | sync-d0-50k | 1 | 0 | 0 | 0 | 0 |  |  | sync 0ms n50000 | 3/3 | 0% | all-valid | 50000 | 50000 | 21299.0 | 21839.2 | 2.0% | 77.00 | 0.06 | 18226 | 2347.5 | 2.0% | 0.0 | 0 | stable |
| telebof | naive | s3 | sync-d0-50k | 1 | 0 | 0 | 0 | 0 |  |  | sync 0ms n50000 | 3/3 | 0% | **survivor-only (invalid 0%)** | 50000 | 50000 | 21337.7 | 21761.6 | 1.6% | 80.40 | 0.06 | 18088 | 2343.3 | 1.6% | 0.0 | 0 | stable |
| telegrambots | naive | s3 | sync-d0-50k | 1 | 0 | 0 | 0 | 0 |  |  | sync 0ms n50000 | 3/3 | 0% | all-valid | 50000 | 50000 | 17513.1 | 17561.5 | 0.4% | 106.20 | 0.10 | 18465 | 2855.0 | 0.4% | 0.0 | 0 | stable |
