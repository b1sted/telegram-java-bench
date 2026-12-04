# Runner summary

Source: `results/20261204-1435-s3-c1-d0`

All throughput/CPU/GC columns are window-normalized: events in the measured window (after WARMUP) divided by the window wall time. `scope` marks Telebof rows as `survivor-only`: statistics use valid runs only.

| bot | mode | scenario | tag | threads | conc | db_pool | delay | warmup | tt | filter | send | runs (valid/total) | invalid | scope | events win | sends win | tput win median | tput win p95 | tput win CV | cpu us/event | gc ms/1k | alloc B/event | wall median ms | wall CV | p95 latency ms | OOM | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| baseline | tuned | s3 | c1-d0 | 1 | 1 | 0 | 0 | 0 |  |  | async 0ms n5000 | 5/5 | 0% | all-valid | 5000 | 5000 | 4831.8 | 4950.9 | 1.5% | 552.00 | 0.40 | 24951 | 1034.8 | 1.4% | 0.0 | 0 | stable |
| pengrad | tuned | s3 | c1-d0 | 1 | 1 | 0 | 0 | 0 |  |  | async 0ms n5000 | 5/5 | 0% | all-valid | 5000 | 5000 | 6366.3 | 6567.5 | 2.7% | 336.00 | 0.20 | 22204 | 785.4 | 2.7% | 0.0 | 0 | stable |
| telebof | tuned | s3 | c1-d0 | 1 | 1 | 0 | 0 | 0 |  |  | async 0ms n5000 | 5/5 | 0% | **survivor-only (invalid 0%)** | 5000 | 5000 | 6037.6 | 6280.4 | 3.0% | 380.00 | 0.20 | 21836 | 828.1 | 2.9% | 0.0 | 0 | stable |
| telegrambots | tuned | s3 | c1-d0 | 1 | 1 | 0 | 0 | 0 |  |  | async 0ms n5000 | 5/5 | 0% | all-valid | 5000 | 5000 | 5193.3 | 5349.1 | 2.2% | 416.00 | 0.60 | 24404 | 962.8 | 2.2% | 0.0 | 0 | stable |
