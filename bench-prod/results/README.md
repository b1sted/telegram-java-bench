# Results

This directory keeps the published output of the production-like runs that back
the analysis in `../analysis/en/` and `../analysis/ru/` and the top-level
README.

A series directory normally contains:

| File | Meaning |
| :--- | :--- |
| `summary.md` | Human-readable table produced by `runner/runner.py summarize` |
| `matrix.json` | The matrix that produced the series |
| `host.json` | Host, JDK, governor and frequency metadata captured by the runner |
| `PROGRESS.md` | Per-run progress log, when the runner wrote one |
| `<run>/run.json` | Per-run configuration, metrics, stats and validation result |

`main` stores `summary.md`, `matrix.json`, `host.json` and the raw `run.json`
files for the published final series. Per-run `bot.log`, `mock.log`, `gc.log`,
`dump.csv` and `metrics.json` are not stored here: they are large and are not
needed to rebuild the tables or plots. They are stored in the
`review/full-evidence` branch together with the early smoke/diagnostic series.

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

Calibration output is in `calibration-webhook.txt` and
`webhook-calibration/calibration.md`.

To regenerate a series, use the matrix and the instructions in
`../README.md`. Raw artifacts that are not stored in `main` are kept in
`review/full-evidence` or can be regenerated from the matrices.
