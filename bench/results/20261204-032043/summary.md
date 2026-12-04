# Runner summary

Source: `results/20261204-032043`

All throughput/CPU/GC columns are window-normalized: events in the measured window (after WARMUP) divided by the window wall time. `scope` marks Telebof rows as `survivor-only`: statistics use valid runs only.

| bot | mode | scenario | tag | threads | conc | db_pool | delay | warmup | tt | filter | send | runs (valid/total) | invalid | scope | events win | sends win | tput win median | tput win p95 | tput win CV | cpu us/event | gc ms/1k | wall median ms | wall CV | p95 latency ms | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| baseline | naive | s1a |  | 8 | 0 | 0 | 0 | 0 |  |  |  | 7/7 | 0% | all-valid | 50000 | 0 | 44225.5 | 44879.9 | 1.3% | 41.40 | 0.08 | 1130.6 | 1.3% | 0.0 | stable |
| baseline | naive | s1a |  | 8 | 0 | 0 | 0 | 5000 |  |  |  | 7/7 | 0% | all-valid | 45000 | 0 | 46479.2 | 46844.2 | 0.6% | 35.11 | 0.04 | 968.2 | 0.6% | 0.0 | stable |
