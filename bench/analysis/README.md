# Analysis

Stage-3 post-processing for a runner results directory.

```bash
python3 -m pip install -r analysis/requirements.txt
python3 analysis/analyze.py --results results/<ts> --out analysis
```

Outputs:

- `plots/` — PNG and SVG:
  - `s1a_*`, `s1b_*` — `throughput_window` and `cpu_us_per_event`
    (median + IQR), cold/warm for s1a and N=5000/50000 for s1b;
  - `s2_throughput_vs_threads`, `s2_db_pool20*` — tuned sweep and
    DB_POOL=20 variant with the ideal `THREADS/0.05` line;
  - `s3_time_by_delay`, `s3_connections_by_delay`,
    `s3_time_vs_concurrency_d0/d30` — broadcast time, TCP connections and
    ideal `N/CONCURRENCY × delay`;
  - `telebof_valid_vs_n` — valid fraction for Telebof s1b at N=5000/50000.
- `tables/` — CSV and Markdown generated locally (not stored in git):
  - `reliability`, `telebof_reliability` — valid/total by group;
  - `s1_memory` — heap/RSS/GC/alloc; heap/RSS are metadata only;
  - `s2`, `s2`-related, `s3`, `s3_plateau`;
  - `claims` — the same claims as `CLAIMS.md`.
- `CLAIMS.md` — every number from the main matrix with `runs_glob`
  pointing to the run directories under `results/`.
- `runs.csv`, `groups.csv` — flattened per-run and per-group data generated
  locally (not stored in git).

`mem_limits.py` is a separate aggregator for the heap-limit series
(`runner/matrix-memlimits.json`): it writes `docs/MEM_LIMITS.md` with the
per-run OOM/GC/live-set/wall/throughput table and the bot × heap summary.

Performance statistics use valid runs only; `unstable` is `CV > 10%` for
`throughput_window` or `wall`. Telebof groups are survivor-only by
construction. No conclusions are added beyond the tables and plots.
