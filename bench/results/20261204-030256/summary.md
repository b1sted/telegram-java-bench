# Runner summary

Source: `results/20261204-030256`

All throughput/CPU/GC columns are window-normalized: events in the measured window (after WARMUP) divided by the window wall time. `scope` marks Telebof rows as `survivor-only`: statistics use valid runs only.

| bot | mode | scenario | tag | threads | conc | db_pool | delay | warmup | tt | filter | send | runs (valid/total) | invalid | scope | events win | sends win | tput win median | tput win p95 | tput win CV | cpu us/event | gc ms/1k | wall median ms | wall CV | p95 latency ms | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| baseline | naive | s1b |  | 8 | 0 | 0 | 0 | 0 |  |  |  | 3/3 | 0% | all-valid | 5000 | 5000 | 16358.5 | 16461.9 | 0.5% | 594.00 | 1.00 | 305.7 | 0.5% | 92.7 | stable |
| pengrad | naive | s1b |  | 1 | 0 | 0 | 0 | 0 |  |  |  | 3/3 | 0% | all-valid | 5000 | 5000 | 7405.8 | 7479.9 | 0.8% | 296.00 | 1.00 | 675.2 | 0.8% | 22.9 | stable |
| telebof | naive | s1b |  | 1 | 0 | 0 | 0 | 0 | 2 |  |  | 0/3 | 100% | **survivor-only (invalid 100%)** | 0 | 0 | 0.0 | 0.0 | 0.0% | 0.00 | 0.00 | 0.0 | 0.0% | 0.0 | **no valid** |
| telegrambots | naive | s1b |  | 1 | 0 | 0 | 0 | 0 |  |  |  | 3/3 | 0% | all-valid | 5000 | 5000 | 7622.5 | 7841.3 | 1.9% | 478.00 | 2.20 | 656.0 | 1.9% | 483.1 | stable |
