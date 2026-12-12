# Evidence index

> Русская версия: [EVIDENCE_RU.md](EVIDENCE_RU.md)

`main` contains the published `run.json` files, summaries, matrices, tables and
plots. This branch adds the per-run artifacts that are too large for `main`
(`bot.log`, `mock.log`, `gc.log`, `dump.csv`, `metrics.json`) and the
exploratory series that back the diagnostics in the reports. Use this file to
find the matrix and the reproduction command for a series before reading its
raw files.

## Conventions

- Artifact paths in `run.json` (`files`) and the resume commands in
  `PROGRESS.md` are relative to the harness root (`bench/` or `bench-prod/`),
  so a series can be moved between machines.
- Every series keeps `matrix.json` and `host.json`; the runner also writes
  `PROGRESS.md` with the resume command.
- `summary.md` is produced by `analysis/analyze.py` for production-like series
  and by `runner/runner.py summarize` for long-polling series. Early smoke and
  JFR series are raw evidence and may not have a summary.
- JFR recordings are not stored in the repository. The `*-jfr*` series names
  identify the run configurations; the corresponding `run.json`, logs and
  matrices are kept here.
- Heavy per-run files are packed into a per-series `raw-artifacts.tar.zst`
  next to `raw-artifacts.manifest.json`. The manifest records the archive
  SHA-256, byte sizes and file count. `run.json`, `matrix.json`, `host.json`,
  `summary.md`, `summary.csv` and `PROGRESS.md` stay unpacked because they are
  needed for diffs and analysis.
- Russian documents use the `_RU` suffix (`README_RU.md`). Generated analysis
  is split by language into `analysis/en/` and `analysis/ru/`.
- Per-series analysis is stored under `analysis/en/` and `analysis/ru/` and is
  tracked on this branch.

## Raw artifacts

Each series that originally carried per-run logs, dumps or metrics now ships
one `raw-artifacts.tar.zst` instead of thousands of small files. The archive is
a deterministic tar (sorted paths, zeroed ownership and mtimes) compressed with
zstd level 19. `raw-artifacts.manifest.json` pins the archive hash and size.

At the time of writing, 6,079 raw files (83.0 MiB) compress to 9.4 MiB;
the checked-out result trees drop from 89.4 MiB to 30.7 MiB while every
metadata file stays readable. Git history still contains the pre-archive blobs;
rewriting it is a separate, destructive operation.

```bash
# verify metadata, archive hashes and that raw files were replaced
python3 scripts/results.py check

# restore a single series before inspecting its raw logs or dumps
python3 scripts/results.py restore \
  --series bench-prod/results/20261205-144354
```

To rebuild an archive after a new run, use
`python3 scripts/results.py archive --series <path>`. The archive and manifest
are tracked; unpacked raw files are ignored by git.

## Production-like series (`bench-prod/results`)

| Series | Runs / valid | Matrix | Summary | What it contains |
| :--- | ---: | :--- | :---: | :--- |
| `20261205-050557` | 17 / 17 | series copy only | no | First smoke pass (800 updates per webhook point) |
| `20261205-051446` | 17 / 17 | series copy only | no | Second smoke pass after mock fixes |
| `20261205-142242` | 18 / 18 | series copy only | no | Smoke pass with 10k updates and larger w3 windows |
| `20261205-143000` | 3 / 3 | series copy only | no | w5 smoke retry |
| `20261205-143151` | 18 / 18 | series copy only | no | Smoke pass with the final w3/w4 shapes |
| `20261205-143741` | 18 / 18 | `bench-prod/runner/matrix-prod-smoke.json` | no | Last smoke pass before the final matrix |
| `20261207-005521` | 20 / 20 | `bench-prod/runner/matrix-prod-methodology.json` | analysis | Webhook control with the default Jetty pool |
| `20261207-005901` | 51 / 51 | `bench-prod/runner/matrix-prod-methodology.json` | analysis | Realistic HTTP 429 burst |
| `20261207-012907` | 9 / 9 | `bench-prod/runner/matrix-prod-methodology.json` | analysis | H2 concurrency sweep, initial pass |
| `20261207-015005` | 45 / 45 | `bench-prod/runner/matrix-prod-methodology.json` | analysis | H2 concurrency sweep, final pass |
| `20261207-021458` | 18 / 18 | `bench-prod/runner/matrix-prod-methodology.json` | analysis | H2 `maxRequestsPerHost = N + 1` |
| `20261207-022403` | 12 / 12 | `bench-prod/runner/matrix-prod-methodology.json` | analysis | H2 `CONCURRENCY = N + 1` variants |
| `20261207-005803` | 1 / 1 | series copy only | no | Methodology smoke pass for the realistic 429 model |
| `20261211-164051` | 147 / 132 | `bench-prod/runner/matrix-prod-diag-10of10.json` | yes | HTTP/2 10-of-10 diagnostic: semaphore/host sweep, secret/stream ablation, starvation and virtual-thread checks |
| `20261211-181207` | 30 / 30 | `bench-prod/runner/matrix-prod-netem-10of10.json` | yes | w3 netem diagnostic over a shaped network namespace |

The early smoke series are raw diagnostics without aggregates: they keep only
`matrix.json`, `host.json`, `PROGRESS.md` and the per-run files, and the table
marks them with `Summary: no`. The six `20261207-*` methodology passes keep
their run metadata and per-language analysis under `analysis/en/` and
`analysis/ru/`; see
[`bench-prod/results/20261207-methodology/README_RU.md`](bench-prod/results/20261207-methodology/README_RU.md).
The two `20261211-*` series have `summary.md` and per-language analysis under
`analysis/en/` and `analysis/ru/`, generated by `analysis/analyze.py`. The
published final matrix `20261205-144354` (689 runs, 654 valid) is on `main`;
this branch keeps its per-run logs and dumps.

## Long-polling diagnostic series (`bench/results`)

| Series | Runs / valid | Matrix | Summary | What it contains |
| :--- | ---: | :--- | :---: | :--- |
| `20261204-024952` | 14 / 14 | not preserved | no | Early pilot/acceptance raw runs before the final matrix |
| `20261204-025124` | 12 / 12 | not preserved | no | Early pilot/acceptance raw runs before the final matrix |
| `20261204-025228` | 6 / 6 | not preserved | no | Early pilot/acceptance raw runs before the final matrix |
| `20261204-025303` | 6 / 6 | not preserved | no | Early pilot/acceptance raw runs before the final matrix |
| `20261204-025347` | 6 / 6 | not preserved | no | Early pilot/acceptance raw runs before the final matrix |
| `20261204-025421` | 9 / 7 | not preserved | no | Early pilot/acceptance raw runs before the final matrix |
| `20261204-030122` | 14 / 14 | not preserved | no | Early pilot/acceptance raw runs before the final matrix |
| `20261204-032557` | 154 / 144 | not preserved | no | Early Telebof reliability and s1/s2/s3 sweep raw runs |
| `20261204-1340-pending-jfr` | 6 / 6 | `bench/runner/matrix-pending-jfr.json` | no | JFR for s1b cold/warm and s3 sync d0 |
| `20261204-1350-pending-jfr2` | 3 / 2 | `bench/runner/matrix-pending-jfr2.json` | no | Follow-up JFR runs for TelegramBots and pengrad |
| `20261204-1355-pending-jfr3` | 1 / 1 | `bench/runner/matrix-pending-jfr3.json` | no | Follow-up JFR run |
| `20261204-1400-pending-jfr4` | 2 / 2 | `bench/runner/matrix-pending-jfr4.json` | no | Follow-up JFR runs |
| `20261204-1405-pending-jfr5` | 1 / 1 | `bench/runner/matrix-pending-jfr5.json` | no | Follow-up JFR run |
| `20261204-1445-s3-jfr-50k` | 2 / 2 | series copy only | no | JFR for the 50k s3 runs |
| `20261204-1448-s3-jfr-50k` | 2 / 2 | series copy only | no | JFR for the 50k s3 runs |
| `20261204-1455-s3-direct-dispatcher` | 10 / 10 | series copy only | no | Direct-dispatcher diagnostic |
| `20261204-1505-s3-okhttp5` | 6 / 0 | `bench/runner/matrix-s3-okhttp5.json` | no | OkHttp 5 diagnostic; all runs invalid, superseded by `20261204-1510` on `main` |
| `20261204-1520-s3-direct-jfr` | 1 / 1 | series copy only | no | JFR for the direct s3 run |
| `20261204-1530-s3-naive-direct` | 10 / 10 | series copy only | no | Direct-dispatcher diagnostic for the naive configuration |
| `20261204-1708-s3-okhttp5-check` | 6 / 6 | `bench/runner/matrix-s3-okhttp5.json` | no | OkHttp 5 check after the fix |
| `20261211-163043` | 42 / 42 | `bench/runner/matrix-10of10.json` | yes | 10-of-10 diagnostic: s3 concurrency sweep, ordered/unordered and heap-limit checks |

## Reproduce a series

Restore the raw artifacts first if you need to inspect the original logs or
dumps. The metadata files are already unpacked, so this is only necessary for
the per-run files inside the archive.

```bash
python3 scripts/results.py restore --series bench-prod/results/20261211-164051
```

Production-like series use the `bench-prod` runner. When the runner matrix is
still present, use it; otherwise pass the series copy of `matrix.json`.

```bash
cd bench-prod

# 20261211-164051
python3 runner/runner.py run \
  --matrix runner/matrix-prod-diag-10of10.json \
  --run-dir results/20261211-164051-repro

# 20261211-181207
python3 runner/runner.py run \
  --matrix runner/matrix-prod-netem-10of10.json \
  --run-dir results/20261211-181207-repro

# early smoke series whose runner matrix was not preserved
python3 runner/runner.py run \
  --matrix results/20261205-050557/matrix.json \
  --run-dir results/20261205-050557-repro
```

Long-polling series use the `bench` runner:

```bash
cd bench

# 20261211-163043
python3 runner/runner.py run \
  --matrix runner/matrix-10of10.json \
  --run-dir results/20261211-163043-repro

# JFR series, for example 20261204-1340-pending-jfr
python3 runner/runner.py run \
  --matrix runner/matrix-pending-jfr.json \
  --run-dir results/20261204-1340-pending-jfr-repro
```

To rebuild a summary for a production-like series:

```bash
cd bench-prod
python3 analysis/analyze.py \
  --results results/20261211-164051 \
  --out analysis/en --lang en
```

For long-polling series, use `runner/runner.py summarize` as described in
[`bench/docs/RUNNER.md`](bench/docs/RUNNER.md).
