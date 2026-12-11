# Analysis

Post-processing for a `bench-prod` runner results directory.

```bash
python3 -m pip install -r analysis/requirements.txt
python3 analysis/analyze.py --results results/<timestamp> --out analysis
```

`analyze.py` reads `*/run.json` below the results directory. If those files are
absent, it reuses the `runs.csv` written by an earlier pass from `--out`. The
default `--out analysis` therefore rebuilds the published tables and plots from
the cached data stored in this directory.

Outputs:

- `runs.csv`, `groups.csv` — flattened per-run and per-group data;
- `tables/` — `reliability`, `w1_w2`, `w3`, `w4`, `w5` and `claims` in CSV and
  Markdown;
- `CLAIMS.md` — every published number with the `runs_glob` that produced it;
- `summary.md` — per-scenario medians, CV and valid-run counts;
- `plots/` — PDF, EPS, SVG and 600 DPI PNG:
  - `w1_w2_webhook_throughput` — webhook throughput for libraries and engines;
  - `w2_ack_latency_p95` — webhook ACK latency p95;
  - `w3_tls_h2_throughput` — HTTP/1.1 vs HTTPS/1.1 vs HTTPS/2;
  - `w4_files_throughput` and `w4_files_gc_memory` — file transfer and heap
    pressure for `bytes`, `stream` and the patched `stream-api` mode;
  - `w5_429_strategies` — `none`, `reactive` and `proactive` under 429.

Performance statistics use valid runs only. Groups whose throughput or wall
time CV exceeds 10% are marked `unstable` in `summary.md`; their medians are
still reported but should be treated as noisy. Telebof groups are survivor-only
by construction. No conclusions are added beyond the tables and plots.
