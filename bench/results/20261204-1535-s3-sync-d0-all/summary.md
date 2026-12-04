# Runner summary

Source: `results/20261204-1535-s3-sync-d0-all`

All throughput/CPU/GC columns are window-normalized: events in the measured window (after WARMUP) divided by the window wall time. `scope` marks Telebof rows as `survivor-only`: statistics use valid runs only.

| bot | mode | scenario | tag | threads | conc | db_pool | delay | warmup | tt | filter | send | runs (valid/total) | invalid | scope | events win | sends win | tput win median | tput win p95 | tput win CV | cpu us/event | gc ms/1k | alloc B/event | wall median ms | wall CV | p95 latency ms | OOM | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| baseline | naive | s3 | sync-d0-all | 1 | 0 | 0 | 0 | 0 |  |  | sync 0ms n5000 | 5/5 | 0% | all-valid | 5000 | 5000 | 5017.7 | 5194.9 | 2.2% | 508.00 | 0.40 | 24589 | 996.5 | 2.2% | 0.0 | 0 | stable |
| pengrad | naive | s3 | sync-d0-all | 1 | 0 | 0 | 0 | 0 |  |  | sync 0ms n5000 | 5/5 | 0% | all-valid | 5000 | 5000 | 7051.8 | 7232.9 | 2.8% | 276.00 | 0.20 | 20819 | 709.0 | 2.8% | 0.0 | 0 | stable |
| telebof | naive | s3 | sync-d0-all | 1 | 0 | 0 | 0 | 0 |  |  | sync 0ms n5000 | 5/5 | 0% | **survivor-only (invalid 0%)** | 5000 | 5000 | 6627.1 | 6835.6 | 2.5% | 318.00 | 0.20 | 20384 | 754.5 | 2.5% | 0.0 | 0 | stable |
| telegrambots | naive | s3 | sync-d0-all | 1 | 0 | 0 | 0 | 0 |  |  | sync 0ms n5000 | 5/5 | 0% | all-valid | 5000 | 5000 | 5157.5 | 5220.0 | 1.0% | 438.00 | 0.40 | 24199 | 969.5 | 1.0% | 0.0 | 0 | stable |
