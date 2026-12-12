# Results

> Русская версия: [README_RU.md](README_RU.md)

This directory keeps the aggregated output of the benchmark runs that back the
reports in `../docs/`. See [`../../EVIDENCE.md`](../../EVIDENCE.md) for the
evidence index: the review-only diagnostic series, their matrices, run counts
and reproduction commands. A series directory contains:

| File | Meaning |
| :--- | :--- |
| `summary.md` | Human-readable table produced by `runner/runner.py summarize` |
| `summary.csv` | The same table in machine-readable form |
| `matrix.json` | The matrix that produced the series |
| `host.json` | Host, JDK, governor, and frequency metadata captured by the runner |
| `PROGRESS.md` | Per-run progress log, when the runner wrote one |

The raw `run.json` files for every published series are stored in git so the
analysis can be rebuilt from source data. Other per-run artifacts (`bot.log`,
`mock.log`, `gc.log`, `dump.csv`, `metrics.json`) are **not stored unpacked in
`main`**: they are large and are not needed to read the reports or rebuild the
plots. In the `review/full-evidence` branch they are packed into a per-series
`raw-artifacts.tar.zst` with a `raw-artifacts.manifest.json` hash manifest. JFR
recordings themselves are not stored in the repository; the `*-jfr*` series
names identify the run configurations.

Paths inside `run.json` are relative to `bench/` (for example,
`results/<timestamp>/<run>/bot.log`), so a series can be moved between machines
without rewriting its metadata.

To regenerate a series, use the matrix and the instructions in
`../docs/RUNNER.md`. Raw artifacts that are not stored unpacked in git are
available from the `review/full-evidence` archives or from the author on
request.

```bash
# restore the raw logs and dumps of a series from its archive
python3 scripts/results.py restore --series bench/results/20261211-163043
```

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

Diagnostic series (raw logs in `review/full-evidence`):

| Series | What it contains |
| :--- | :--- |
| `20261211-163043` | 10-of-10 diagnostic matrix: s3 concurrency sweep, ordered/unordered and heap-limit checks (42 runs) |
| `20261204-1340-pending-jfr` | JFR for s1b cold/warm and s3 sync d0 |
| `20261204-1350-pending-jfr2`, `20261204-1355-pending-jfr3`, `20261204-1400-pending-jfr4`, `20261204-1405-pending-jfr5` | Follow-up JFR runs for TelegramBots and pengrad |
| `20261204-1445-s3-jfr-50k`, `20261204-1448-s3-jfr-50k`, `20261204-1520-s3-direct-jfr` | JFR for the 50k s3 runs |
| `20261204-1455-s3-direct-dispatcher`, `20261204-1530-s3-naive-direct` | Direct-dispatcher diagnostics |
| `20261204-1505-s3-okhttp5`, `20261204-1615-s3-okhttp5-50k`, `20261204-1708-s3-okhttp5-check` | OkHttp 5 diagnostics |

Most JFR and early diagnostic series are raw evidence without `summary.md`;
`20261211-163043` has a summary. [`../../EVIDENCE.md`](../../EVIDENCE.md) lists
which series have a summary, which runner matrix produced each one, and the
number of valid runs.

The JSON files in this directory are the acceptance and calibration summaries
produced by `../scripts/acceptance-smoke.sh` and `../scripts/calibrate.sh`.
