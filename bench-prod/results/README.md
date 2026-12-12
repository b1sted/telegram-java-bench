# Results

> Русская версия: [README_RU.md](README_RU.md)

This directory keeps the published output of the production-like runs that back
the analysis in `../analysis/en/` and `../analysis/ru/` and the top-level
README.

A series directory normally contains:

| File | Meaning |
| :--- | :--- |
| `summary.md` | Human-readable table produced by `../analysis/analyze.py` |
| `matrix.json` | The matrix that produced the series |
| `host.json` | Host, JDK, governor and frequency metadata captured by the runner |
| `PROGRESS.md` | Per-run progress log, when the runner wrote one |
| `<run>/run.json` | Per-run configuration, metrics, stats and validation result |

Paths inside `run.json` are relative to `bench-prod/` (for example,
`results/<timestamp>/<run>/bot.log`), so a series can be moved between
machines without rewriting its metadata.

Per-series analysis output, when generated, follows the same language split as
the top-level analysis: `analysis/en/` and `analysis/ru/`.

`main` stores `summary.md`, `matrix.json`, `host.json` and the raw `run.json`
files for the published final series. Per-run `bot.log`, `mock.log`, `gc.log`,
`dump.csv` and `metrics.json` are not needed to rebuild the tables or plots.
In the `review/full-evidence` branch they are packed into a per-series
`raw-artifacts.tar.zst` with a `raw-artifacts.manifest.json` hash manifest,
together with the early smoke/diagnostic series. The metadata files stay
unpacked so they remain diffable.

The published series:

| Series | What it contains |
| :--- | :--- |
| `20261205-144354` | Final matrix: 689 runs, 654 valid, 148 groups (w1..w5) |
| `20261205-050557` | First smoke pass (800 updates per webhook point) |
| `20261205-051446` | Second smoke pass after mock fixes |
| `20261205-142242` | Smoke pass with 10k updates and larger w3 windows |
| `20261205-143000` | w5 smoke retry (3 runs) |
| `20261205-143151` | Smoke pass with the final w3/w4 shapes |
| `20261205-143741` | Last smoke pass before the final matrix |
| `20261211-164051` | HTTP/2 10-of-10 diagnostic: semaphore/host sweep, secret/stream ablation, starvation and virtual-thread checks (147 runs, 132 valid) |
| `20261211-181207` | w3 netem diagnostic over a shaped network namespace (30 runs) |

The early smoke passes and the two `20261211-*` diagnostic series live only in
`review/full-evidence`; the final matrix and its `run.json` files are on
`main`.

Calibration output is in `calibration-webhook.txt` and
`webhook-calibration/calibration.md`.

To regenerate a series, use the matrix and the instructions in
`../README.md`. Raw artifacts that are not stored unpacked in `main` are kept
in `review/full-evidence` or can be regenerated from the matrices.

```bash
# restore the raw logs and dumps of a series from its archive
python3 scripts/results.py restore --series bench-prod/results/20261205-144354
```
