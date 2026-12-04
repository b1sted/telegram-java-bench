# Runner summary

Source: `results/20261204-1605-s3-tb-direct-50k`

All throughput/CPU/GC columns are window-normalized: events in the measured window (after WARMUP) divided by the window wall time. `scope` marks Telebof rows as `survivor-only`: statistics use valid runs only.

| bot | mode | scenario | tag | threads | conc | db_pool | delay | warmup | tt | filter | send | runs (valid/total) | invalid | scope | events win | sends win | tput win median | tput win p95 | tput win CV | cpu us/event | gc ms/1k | alloc B/event | wall median ms | wall CV | p95 latency ms | OOM | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| telegrambots | naive | s3 | tb50k-default | 1 | 0 | 0 | 0 | 0 |  |  | sync 0ms n50000 | 3/3 | 0% | all-valid | 50000 | 50000 | 17712.1 | 19309.2 | 5.8% | 108.40 | 0.10 | 18473 | 2822.9 | 5.6% | 0.0 | 0 | stable |
| telegrambots | naive | s3 | tb50k-direct | 1 | 0 | 0 | 0 | 0 |  |  | sync 0ms n50000 | 3/3 | 0% | all-valid | 50000 | 50000 | 19426.5 | 20027.2 | 2.0% | 95.80 | 0.10 | 18327 | 2573.8 | 1.9% | 0.0 | 0 | stable |
