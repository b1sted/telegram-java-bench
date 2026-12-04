# Runner summary

Source: `results/20261204-1420-pending-baseline-warmup`

All throughput/CPU/GC columns are window-normalized: events in the measured window (after WARMUP) divided by the window wall time. `scope` marks Telebof rows as `survivor-only`: statistics use valid runs only.

| bot | mode | scenario | tag | threads | conc | db_pool | delay | warmup | tt | filter | send | runs (valid/total) | invalid | scope | events win | sends win | tput win median | tput win p95 | tput win CV | cpu us/event | gc ms/1k | alloc B/event | wall median ms | wall CV | p95 latency ms | OOM | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| baseline | naive | s1b |  | 8 | 0 | 0 | 0 | 10000 |  |  |  | 10/10 | 0% | all-valid | 40000 | 40000 | 38901.4 | 44275.9 | 11.8% | 182.50 | 0.05 | 54882 | 1035.5 | 11.8% | 30.6 | 0 | **unstable** |
