# Runner summary

Source: `results/20261211-163043`

All throughput/CPU/GC columns are window-normalized: events in the measured window (after WARMUP) divided by the window wall time. `scope` marks Telebof rows as `survivor-only`: statistics use valid runs only.

| bot | mode | scenario | tag | threads | conc | db_pool | delay | warmup | tt | filter | queue | stall | send | runs (valid/total) | invalid | scope | events win | sends win | tput win median | tput win p95 | tput win CV | cpu us/event | gc ms/1k | alloc B/event | wall median ms | wall CV | p95 latency ms | ooo median | OOM | unstable |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| baseline | tuned | s3 | async-d0-50k-c64 | 1 | 64 | 0 | 0 | 5000 |  |  | 0/unbounded | - | async 0ms n50000 | 5/5 | 0% | all-valid | 45000 | 45000 | 64283.3 | 65905.2 | 1.8% | 163.11 | 0.04 | 22992 | 700.0 | 1.7% | 0.0 | 0.0 | 0 | stable |
| baseline | tuned | s3 | async-d0-50k-c200 | 1 | 200 | 0 | 0 | 5000 |  |  | 0/unbounded | - | async 0ms n50000 | 5/5 | 0% | all-valid | 45000 | 45000 | 56333.9 | 56711.5 | 2.1% | 183.56 | 0.13 | 23082 | 798.8 | 2.1% | 0.0 | 0.0 | 0 | stable |
| pengrad | tuned | s2 | ordered-keyed | 50 | 50 | 0 | 10 | 500 |  |  | 0/unbounded/order | - |  | 5/5 | 0% | all-valid | 4500 | 4500 | 526.5 | 526.6 | 0.1% | 284.44 | 0.67 | 38800 | 8546.9 | 0.1% | 6262.1 | 0.0 | 0 | stable |
| pengrad | tuned | s2 | unordered | 50 | 50 | 0 | 10 | 500 |  |  | 0/unbounded | - |  | 5/5 | 0% | all-valid | 4500 | 4500 | 4764.9 | 4769.2 | 0.2% | 295.56 | 0.44 | 37453 | 944.4 | 0.2% | 850.9 | 270.0 | 0 | stable |
| telegrambots | naive | s2 | mem256-naive | 1 | 0 | 0 | 2 | 1000 |  |  | 0/unbounded | - |  | 3/3 | 0% | all-valid | 19000 | 19000 | 475.8 | 477.1 | 0.6% | 131.05 | 0.42 | 21703 | 39935.6 | 0.6% | 39862.7 | 0.0 | 0 | stable |
| telegrambots | tuned | s2 | mem256-bounded-cr | 50 | 50 | 0 | 2 | 1000 |  |  | 1024/caller_runs | - |  | 3/3 | 0% | all-valid | 19000 | 19000 | 20937.7 | 21188.4 | 0.9% | 296.84 | 0.32 | 49577 | 907.5 | 0.9% | 56.3 | 3798.0 | 0 | stable |
| telegrambots | tuned | s2 | mem256-unbounded | 50 | 50 | 0 | 2 | 1000 |  |  | 0/unbounded | - |  | 3/3 | 0% | all-valid | 19000 | 19000 | 20741.4 | 20748.0 | 0.7% | 292.11 | 0.53 | 49708 | 916.0 | 0.7% | 338.2 | 1118.0 | 0 | stable |
| telegrambots | tuned | s2 | ordered-keyed | 50 | 50 | 0 | 10 | 500 |  |  | 0/unbounded/order | - |  | 5/5 | 0% | all-valid | 4500 | 4500 | 522.4 | 523.1 | 0.1% | 491.11 | 1.33 | 37278 | 8614.4 | 0.1% | 6295.7 | 0.0 | 0 | stable |
| telegrambots | tuned | s2 | unordered | 50 | 50 | 0 | 10 | 500 |  |  | 0/unbounded | - |  | 5/5 | 0% | all-valid | 4500 | 4500 | 4694.7 | 4709.0 | 0.4% | 486.67 | 1.56 | 35171 | 958.5 | 0.4% | 849.9 | 375.0 | 0 | stable |
| telegrambots | tuned | s2 | mem256-bounded-vt | virtual | 200 | 0 | 2 | 1000 |  |  | 1024/semaphore | - |  | 3/3 | 0% | all-valid | 19000 | 19000 | 29562.5 | 29779.0 | 0.8% | 276.84 | 0.47 | 55146 | 642.7 | 0.8% | 9.8 | 4026.0 | 0 | stable |
