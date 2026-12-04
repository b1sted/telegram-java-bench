# Runner summary

Source: `results/20261204-1625-s3-async-d0-50k`

All throughput/CPU/GC columns are window-normalized: events in the measured window (after WARMUP) divided by the window wall time. `scope` marks Telebof rows as `survivor-only`: statistics use valid runs only.

| bot | mode | scenario | tag | threads | conc | db_pool | delay | warmup | tt | filter | send | runs (valid/total) | invalid | scope | events win | sends win | tput win median | tput win p95 | tput win CV | cpu us/event | gc ms/1k | alloc B/event | wall median ms | wall CV | p95 latency ms | OOM | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| baseline | naive | s3 | async-d0-50k | 1 | 0 | 0 | 0 | 0 |  |  | async 0ms n50000 | 3/3 | 0% | all-valid | 50000 | 50000 | 12845.9 | 16302.9 | 20.1% | 565.40 | 3.60 | 33821 | 3892.3 | 18.8% | 0.0 | 0 | **unstable** |
| pengrad | naive | s3 | async-d0-50k | 1 | 0 | 0 | 0 | 0 |  |  | async 0ms n50000 | 3/3 | 0% | all-valid | 50000 | 50000 | 40517.5 | 43114.2 | 4.9% | 135.40 | 0.12 | 19583 | 1234.0 | 4.8% | 0.0 | 0 | stable |
| telebof | naive | s3 | async-d0-50k | 1 | 0 | 0 | 0 | 0 |  |  | async 0ms n50000 | 3/3 | 0% | **survivor-only (invalid 0%)** | 50000 | 50000 | 42615.2 | 43419.8 | 1.8% | 141.40 | 0.12 | 19457 | 1173.3 | 1.8% | 0.0 | 0 | stable |
| telegrambots | naive | s3 | async-d0-50k | 1 | 0 | 0 | 0 | 0 |  |  | async 0ms n50000 | 3/3 | 0% | all-valid | 50000 | 50000 | 38500.4 | 38725.3 | 1.1% | 154.00 | 0.20 | 18537 | 1298.7 | 1.1% | 0.0 | 0 | stable |
