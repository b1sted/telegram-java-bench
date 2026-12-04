# Runner summary

Source: `results/20261204-memlimits`

All throughput/CPU/GC columns are window-normalized: events in the measured window (after WARMUP) divided by the window wall time. `scope` marks Telebof rows as `survivor-only`: statistics use valid runs only.

| bot | mode | scenario | tag | threads | conc | db_pool | delay | warmup | tt | filter | send | runs (valid/total) | invalid | scope | events win | sends win | tput win median | tput win p95 | tput win CV | cpu us/event | gc ms/1k | alloc B/event | wall median ms | wall CV | p95 latency ms | OOM | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| baseline | naive | s1b | heap1g | 8 | 0 | 0 | 0 | 0 |  |  |  | 5/5 | 0% | all-valid | 50000 | 50000 | 33017.7 | 33619.1 | 1.1% | 231.40 | 0.12 | 56327 | 1514.3 | 1.1% | 91.4 | 0 | stable |
| baseline | naive | s1b | heap256m | 8 | 0 | 0 | 0 | 0 |  |  |  | 5/5 | 0% | all-valid | 50000 | 50000 | 34039.6 | 34649.9 | 1.7% | 229.40 | 0.26 | 56366 | 1468.9 | 1.7% | 86.6 | 0 | stable |
| baseline | naive | s1b | heap512m | 8 | 0 | 0 | 0 | 0 |  |  |  | 5/5 | 0% | all-valid | 50000 | 50000 | 33509.4 | 33760.6 | 1.2% | 230.60 | 0.16 | 56390 | 1492.1 | 1.2% | 85.0 | 0 | stable |
| pengrad | naive | s1b | heap1g | 1 | 0 | 0 | 0 | 0 |  |  |  | 5/5 | 0% | all-valid | 50000 | 50000 | 18378.4 | 18686.0 | 1.0% | 82.60 | 0.16 | 59162 | 2720.6 | 1.0% | 7.2 | 0 | stable |
| pengrad | naive | s1b | heap256m | 1 | 0 | 0 | 0 | 0 |  |  |  | 5/5 | 0% | all-valid | 50000 | 50000 | 18842.8 | 19036.2 | 1.6% | 81.60 | 0.40 | 59151 | 2653.5 | 1.6% | 6.7 | 0 | stable |
| pengrad | naive | s1b | heap512m | 1 | 0 | 0 | 0 | 0 |  |  |  | 5/5 | 0% | all-valid | 50000 | 50000 | 19079.8 | 19144.7 | 0.8% | 84.00 | 0.14 | 59156 | 2620.6 | 0.8% | 6.7 | 0 | stable |
| telegrambots | naive | s1b | heap1g | 1 | 0 | 0 | 0 | 0 |  |  |  | 5/5 | 0% | all-valid | 50000 | 50000 | 20543.3 | 20901.7 | 1.1% | 135.60 | 1.68 | 49561 | 2433.9 | 1.1% | 1310.7 | 0 | stable |
| telegrambots | naive | s1b | heap256m | 1 | 0 | 0 | 0 | 0 |  |  |  | 5/5 | 0% | all-valid | 50000 | 50000 | 13541.6 | 15234.8 | 10.3% | 342.40 | 26.90 | 49590 | 3692.3 | 10.5% | 2355.1 | 0 | **unstable** |
| telegrambots | naive | s1b | heap512m | 1 | 0 | 0 | 0 | 0 |  |  |  | 5/5 | 0% | all-valid | 50000 | 50000 | 20313.6 | 20569.9 | 1.2% | 147.40 | 2.72 | 49574 | 2461.4 | 1.2% | 1286.6 | 0 | stable |
