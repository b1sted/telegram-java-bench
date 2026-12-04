# Runner summary

Source: `results/20261204-1545-s3-sync-d0-warm`

All throughput/CPU/GC columns are window-normalized: events in the measured window (after WARMUP) divided by the window wall time. `scope` marks Telebof rows as `survivor-only`: statistics use valid runs only.

| bot | mode | scenario | tag | threads | conc | db_pool | delay | warmup | tt | filter | send | runs (valid/total) | invalid | scope | events win | sends win | tput win median | tput win p95 | tput win CV | cpu us/event | gc ms/1k | alloc B/event | wall median ms | wall CV | p95 latency ms | OOM | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| baseline | naive | s3 | sync-d0-w1000 | 1 | 0 | 0 | 0 | 1000 |  |  | sync 0ms n5000 | 5/5 | 0% | all-valid | 4000 | 4000 | 7360.9 | 7739.5 | 2.9% | 395.00 | 0.50 | 23574 | 543.4 | 2.8% | 0.0 | 0 | stable |
| pengrad | naive | s3 | sync-d0-w1000 | 1 | 0 | 0 | 0 | 1000 |  |  | sync 0ms n5000 | 5/5 | 0% | all-valid | 4000 | 4000 | 12165.8 | 12426.4 | 5.3% | 177.50 | 0.25 | 18948 | 328.8 | 5.3% | 0.0 | 0 | stable |
| telebof | naive | s3 | sync-d0-w1000 | 1 | 0 | 0 | 0 | 1000 |  |  | sync 0ms n5000 | 5/5 | 0% | **survivor-only (invalid 0%)** | 4000 | 4000 | 10859.0 | 11465.0 | 6.6% | 220.00 | 0.25 | 18787 | 368.4 | 7.0% | 0.0 | 0 | stable |
| telegrambots | naive | s3 | sync-d0-w1000 | 1 | 0 | 0 | 0 | 1000 |  |  | sync 0ms n5000 | 5/5 | 0% | all-valid | 4000 | 4000 | 8873.5 | 9803.3 | 6.5% | 265.00 | 0.50 | 18619 | 450.8 | 6.3% | 0.0 | 0 | stable |
