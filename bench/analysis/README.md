# Analysis

> Русская версия: [README_RU.md](README_RU.md)

Stage-3 post-processing for a runner results directory.

The production-like analysis (`w1..w5`) lives in
[`../../bench-prod/analysis/`](../../bench-prod/analysis/README.md).

The scripts and requirements are shared at the top level; the generated output
is split by language so English and Russian plots/tables live side by side:

```
analysis/
├── analyze.py
├── mem_limits.py
├── requirements.txt
├── en/            # English plots, tables and CLAIMS.md
└── ru/            # Russian plots, tables and CLAIMS.md
```

```bash
python3 -m pip install -r analysis/requirements.txt
python3 analysis/analyze.py --results results/<ts> --out analysis/en --lang en
python3 analysis/analyze.py --results results/<ts> --out analysis/ru --lang ru
```

`analyze.py` reads `*/run.json` below the results directory. If those files are
absent, it reuses the `runs.csv` written by an earlier pass from the language
directory (`--out`).

`--lang` localizes the plots, Markdown table headers and `CLAIMS.md`.
`summary.md`/`summary.csv` are produced by `runner/runner.py summarize`. CSV
files keep the canonical English column names; the localized claim text is
stored in `tables/claims.csv` as well.

Outputs per language (`analysis/en/` and `analysis/ru/`):

- `plots/` — PDF, EPS, SVG, and 600 DPI PNG:
  - `s1a_*`, `s1b_*` — `throughput_window` and `cpu_us_per_event`
    (median + IQR), paired bars: cold/warm for s1a and N=5000/50000 for s1b;
  - `s2_throughput_vs_threads`, `s2_db_pool20*` — tuned sweep and
    DB_POOL=20 variant with paired THREADS=50/virtual bars and the ideal
    `THREADS/0.05` line;
  - `s3_time_by_delay`, `s3_connections_by_delay`,
    `s3_time_vs_concurrency_d0/d30` — broadcast time, TCP connections and
    ideal `N/CONCURRENCY × delay`;
  - `s3_steady` — 50k sendMessage steady-state series;
  - `telebof_valid_vs_n` — valid fraction for Telebof s1b at N=5000/50000.
- `tables/` — CSV and Markdown generated locally; the full-evidence branch
  stores them for audit:
  - `reliability`, `telebof_reliability` — valid/total by group;
  - `s1_memory` — heap/RSS/GC/alloc; heap/RSS are metadata only;
  - `s2`, `s2`-related, `s3`, `s3_plateau`;
  - `claims` — the same claims as `CLAIMS.md`.
- `CLAIMS.md` — every number from the main matrix with `runs_glob`
  pointing to the run directories under `results/`.
- `CLAIMS_EXTRA.md` — numbers from the follow-up and diagnostic series
  (stored in `review/full-evidence`).
- `runs.csv`, `groups.csv` — flattened per-run and per-group data (stored in
  `review/full-evidence`).

`mem_limits.py` is a separate aggregator for the heap-limit series
(`runner/matrix-memlimits.json`): it writes `docs/MEM_LIMITS.md` with the
per-run OOM/GC/live-set/wall/throughput table and the bot × heap summary.

Performance statistics use valid runs only; `unstable` is `CV > 10%` for
`throughput_window` or `wall`. Telebof groups are survivor-only by
construction. No conclusions are added beyond the tables and plots.
