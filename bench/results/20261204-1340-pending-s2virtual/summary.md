# Runner summary

Source: `results/20261204-1340-pending-s2virtual`

All throughput/CPU/GC columns are window-normalized: events in the measured window (after WARMUP) divided by the window wall time. `scope` marks Telebof rows as `survivor-only`: statistics use valid runs only.

| bot | mode | scenario | tag | threads | conc | db_pool | delay | warmup | tt | filter | send | runs (valid/total) | invalid | scope | events win | sends win | tput win median | tput win p95 | tput win CV | cpu us/event | gc ms/1k | alloc B/event | wall median ms | wall CV | p95 latency ms | OOM | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| baseline | tuned | s2 |  | virtual | 200 | 0 | 50 | 3000 |  |  |  | 5/5 | 0% | all-valid | 27000 | 27000 | 25522.0 | 25929.8 | 0.9% | 280.37 | 0.18 | 78139 | 1057.9 | 0.9% | 59.4 | 0 | stable |
| pengrad | tuned | s2 |  | virtual | 200 | 0 | 50 | 3000 |  |  |  | 5/5 | 0% | all-valid | 27000 | 27000 | 31057.5 | 32179.2 | 3.1% | 198.15 | 0.22 | 68124 | 869.4 | 3.1% | 55.7 | 0 | stable |
| telegrambots | tuned | s2 |  | virtual | 200 | 0 | 50 | 3000 |  |  |  | 5/5 | 0% | all-valid | 27000 | 27000 | 27543.9 | 27707.2 | 0.5% | 259.63 | 0.22 | 54003 | 980.3 | 0.5% | 56.7 | 0 | stable |
