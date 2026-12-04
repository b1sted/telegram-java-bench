# Runner summary

Source: `results/20261204-1340-pending-warmup`

All throughput/CPU/GC columns are window-normalized: events in the measured window (after WARMUP) divided by the window wall time. `scope` marks Telebof rows as `survivor-only`: statistics use valid runs only.

| bot | mode | scenario | tag | threads | conc | db_pool | delay | warmup | tt | filter | send | runs (valid/total) | invalid | scope | events win | sends win | tput win median | tput win p95 | tput win CV | cpu us/event | gc ms/1k | alloc B/event | wall median ms | wall CV | p95 latency ms | OOM | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| baseline | naive | s1b |  | 8 | 0 | 0 | 0 | 5000 |  |  |  | 5/5 | 0% | all-valid | 45000 | 45000 | 32399.3 | 33731.3 | 2.4% | 208.44 | 0.07 | 53997 | 1388.9 | 2.4% | 96.9 | 0 | stable |
| baseline | naive | s1b |  | 8 | 0 | 0 | 0 | 10000 |  |  |  | 5/5 | 0% | all-valid | 40000 | 40000 | 35884.8 | 42387.3 | 12.5% | 192.75 | 0.05 | 53939 | 1114.7 | 11.8% | 85.0 | 0 | **unstable** |
| pengrad | naive | s1b |  | 1 | 0 | 0 | 0 | 5000 |  |  |  | 5/5 | 0% | all-valid | 45000 | 45000 | 19720.6 | 20184.8 | 2.0% | 69.33 | 0.04 | 59014 | 2281.9 | 2.1% | 6.0 | 0 | stable |
| pengrad | naive | s1b |  | 1 | 0 | 0 | 0 | 10000 |  |  |  | 5/5 | 0% | all-valid | 40000 | 40000 | 21598.7 | 21809.8 | 1.0% | 49.00 | 0.05 | 59012 | 1852.0 | 1.0% | 4.9 | 0 | stable |
| telegrambots | naive | s1b |  | 1 | 0 | 0 | 0 | 5000 |  |  |  | 5/5 | 0% | all-valid | 45000 | 45000 | 24828.9 | 25337.5 | 2.7% | 75.11 | 0.96 | 28778 | 1812.4 | 2.7% | 1465.9 | 0 | stable |
| telegrambots | naive | s1b |  | 1 | 0 | 0 | 0 | 10000 |  |  |  | 5/5 | 0% | all-valid | 40000 | 40000 | 27403.2 | 27929.1 | 1.6% | 49.75 | 0.53 | 18332 | 1459.7 | 1.6% | 1521.5 | 0 | stable |
