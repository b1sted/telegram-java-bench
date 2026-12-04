# Runner summary

Source: `results/20261204-1510-s3-okhttp5`

All throughput/CPU/GC columns are window-normalized: events in the measured window (after WARMUP) divided by the window wall time. `scope` marks Telebof rows as `survivor-only`: statistics use valid runs only.

| bot | mode | scenario | tag | threads | conc | db_pool | delay | warmup | tt | filter | send | runs (valid/total) | invalid | scope | events win | sends win | tput win median | tput win p95 | tput win CV | cpu us/event | gc ms/1k | alloc B/event | wall median ms | wall CV | p95 latency ms | OOM | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| telegrambots5 | tuned | s3 | okhttp5-smoke | 1 | 0 | 0 | 0 | 0 |  |  | sync 0ms n500 | 1/1 | 0% | all-valid | 500 | 500 | 1158.7 | 1158.7 | 0.0% | 1720.00 | 0.00 | 79280 | 431.5 | 0.0% | 0.0 | 0 | stable |
| telegrambots5 | tuned | s3 | okhttp5-sync-d0 | 1 | 0 | 0 | 0 | 0 |  |  | sync 0ms n5000 | 5/5 | 0% | all-valid | 5000 | 5000 | 4989.5 | 5159.3 | 2.6% | 404.00 | 0.40 | 25075 | 1002.1 | 2.6% | 0.0 | 0 | stable |
