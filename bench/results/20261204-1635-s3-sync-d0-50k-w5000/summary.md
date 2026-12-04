# Runner summary

Source: `results/20261204-1635-s3-sync-d0-50k-w5000`

All throughput/CPU/GC columns are window-normalized: events in the measured window (after WARMUP) divided by the window wall time. `scope` marks Telebof rows as `survivor-only`: statistics use valid runs only.

| bot | mode | scenario | tag | threads | conc | db_pool | delay | warmup | tt | filter | send | runs (valid/total) | invalid | scope | events win | sends win | tput win median | tput win p95 | tput win CV | cpu us/event | gc ms/1k | alloc B/event | wall median ms | wall CV | p95 latency ms | OOM | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| baseline | naive | s3 | sync-d0-50k-w5000 | 1 | 0 | 0 | 0 | 5000 |  |  | sync 0ms n50000 | 3/3 | 0% | all-valid | 45000 | 45000 | 18680.6 | 18844.2 | 0.6% | 145.33 | 0.02 | 21855 | 2408.9 | 0.6% | 0.0 | 0 | stable |
| pengrad | naive | s3 | sync-d0-50k-w5000 | 1 | 0 | 0 | 0 | 5000 |  |  | sync 0ms n50000 | 3/3 | 0% | all-valid | 45000 | 45000 | 28847.5 | 29389.3 | 1.5% | 53.11 | 0.04 | 17951 | 1559.9 | 1.4% | 0.0 | 0 | stable |
| telebof | naive | s3 | sync-d0-50k-w5000 | 1 | 0 | 0 | 0 | 5000 |  |  | sync 0ms n50000 | 3/3 | 0% | **survivor-only (invalid 0%)** | 45000 | 45000 | 27670.9 | 28091.2 | 1.1% | 62.44 | 0.04 | 17834 | 1626.3 | 1.1% | 0.0 | 0 | stable |
| telegrambots | naive | s3 | sync-d0-50k-w5000 | 1 | 0 | 0 | 0 | 5000 |  |  | sync 0ms n50000 | 3/3 | 0% | all-valid | 45000 | 45000 | 24336.5 | 24477.6 | 1.3% | 70.22 | 0.07 | 17820 | 1849.1 | 1.3% | 0.0 | 0 | stable |
