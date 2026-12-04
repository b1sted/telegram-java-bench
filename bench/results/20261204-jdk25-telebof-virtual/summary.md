# Runner summary

Source: `results/20261204-jdk25-telebof-virtual`

All throughput/CPU/GC columns are window-normalized: events in the measured window (after WARMUP) divided by the window wall time. `scope` marks Telebof rows as `survivor-only`: statistics use valid runs only.

| bot | mode | scenario | tag | threads | conc | db_pool | delay | warmup | tt | filter | send | runs (valid/total) | invalid | scope | events win | sends win | tput win median | tput win p95 | tput win CV | cpu us/event | gc ms/1k | alloc B/event | wall median ms | wall CV | p95 latency ms | OOM | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| telebof | naive | s1a | jdk25-virtual-s1a | 1 | 0 | 0 | 0 | 0 | 200 |  |  | 3/3 | 0% | **survivor-only (invalid 0%)** | 50000 | 0 | 48309.0 | 48522.9 | 1.1% | 40.20 | 0.06 | 40644 | 1035.0 | 1.1% | 0.0 | 0 | stable |
| telebof | naive | s1b | jdk25-virtual-smoke | 1 | 0 | 0 | 0 | 0 | 200 |  |  | 0/1 | 100% | **survivor-only (invalid 100%)** | 0 | 0 | 0.0 | 0.0 | 0.0% | 0.00 | 0.00 | 0 | 0.0 | 0.0% | 0.0 | 0 | **no valid** |
| telebof | naive | s1b | jdk25-virtual-s1b | 1 | 0 | 0 | 0 | 0 | 200 |  |  | 0/3 | 100% | **survivor-only (invalid 100%)** | 0 | 0 | 0.0 | 0.0 | 0.0% | 0.00 | 0.00 | 0 | 0.0 | 0.0% | 0.0 | 0 | **no valid** |
| telebof | naive | s2 | jdk25-virtual-s2 | 1 | 0 | 0 | 50 | 0 | 200 |  |  | 0/3 | 100% | **survivor-only (invalid 100%)** | 0 | 0 | 0.0 | 0.0 | 0.0% | 0.00 | 0.00 | 0 | 0.0 | 0.0% | 0.0 | 0 | **no valid** |
