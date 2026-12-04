# Results

This directory keeps the aggregated output of the benchmark runs that back the
reports in `../docs/`. A series directory contains:

| File | Meaning |
| :--- | :--- |
| `summary.md` | Human-readable table produced by `runner/runner.py summarize` |
| `summary.csv` | The same table in machine-readable form |
| `matrix.json` | The matrix that produced the series |
| `host.json` | Host, JDK, governor, and frequency metadata captured by the runner |
| `PROGRESS.md` | Per-run progress log, when the runner wrote one |

Raw per-run artifacts (`bot.log`, `mock.log`, `gc.log`, `dump.csv`,
`metrics.json`, `run.json`, JFR recordings) are **not stored in git**. They are
large and are not needed to read the reports. The final series has 553 runs and
would add hundreds of megabytes.

To regenerate a series, use the matrix and the instructions in
`../docs/RUNNER.md`. The raw data behind the published summaries is available
from the author on request.

The main series referenced by the reports:

| Series | What it contains |
| :--- | :--- |
| `20261204-041344` | Final matrix: 553 runs, 492 valid |
| `20261204-memlimits` | Heap-limit series (`-Xmx256m`) |
| `20261204-jdk25-telebof-virtual` | Telebof on JDK 25 with virtual threads |
| `20261204-1340-pending-warmup` | Warm-up comparison for s1b |
| `20261204-1340-pending-s2virtual` | s2 with virtual threads, N=30000 |
| `20261204-1435`, `20261204-1510`, `20261204-1535`–`20261204-1635` | s3 diagnostics (selected series with summaries) |
| `20261204-025826`, `20261204-030256`, `20261204-032043` | Early acceptance and Telebof reliability experiments |

The JSON files in this directory are the acceptance and calibration summaries
produced by `../scripts/acceptance-smoke.sh` and `../scripts/calibrate.sh`.
