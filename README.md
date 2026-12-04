<h3 align="center">Telegram Java bots: long polling under load</h3>

<p align="center">
    <strong>
    Throughput, CPU, GC, and correctness of three Java Telegram Bot API
    libraries against a local Netty mock.
    </strong>
</p>

<p align="center">
    <a href="https://github.com/b1sted/telegram-java-bots/actions/workflows/ci.yml">
        <img src="https://img.shields.io/github/actions/workflow/status/b1sted/telegram-java-bots/ci.yml?style=flat-square&label=CI" alt="CI">
    </a>
    <a href="#licenses">
        <img src="https://img.shields.io/badge/Code-PolyForm--Noncommercial--1.0.0-yellow?style=flat-square" alt="Code license">
    </a>
    <a href="LICENSE-CONTENT">
        <img src="https://img.shields.io/badge/Content-CC%20BY--NC%204.0-lightgrey?style=flat-square" alt="Content license">
    </a>
</p>

<p align="center">
    <a href="#about-the-benchmark">About</a> •
    <a href="#key-results">Key results</a> •
    <a href="#what-is-measured">Scenarios</a> •
    <a href="#repository-structure">Structure</a> •
    <a href="#requirements">Requirements</a> •
    <a href="#build-and-tests">Build</a> •
    <a href="#reproducing-a-run">Running</a> •
    <a href="#results-and-analysis">Results</a> •
    <a href="#licenses">Licenses</a>
</p>

<hr>

This repository contains the harness, reports, and aggregated results for a
long-polling benchmark of Java Telegram Bot API libraries:

- [TelegramBots](https://github.com/rubenlagus/TelegramBots) `10.4.0`;
- [pengrad/java-telegram-bot-api](https://github.com/pengrad/java-telegram-bot-api) `10.4.0`;
- [Telebof](https://github.com/natanimn/telebof) `2.3.0`.

A baseline built directly on `java.net.http.HttpClient` + Jackson is measured
alongside them to show the ceiling of the bare JDK. The `research/` directory
also reviews [TeleightBots](https://github.com/Teleight/TeleightBots) `1.3.0`,
which is not part of the main matrix because it requires JDK 25.

> A Russian translation of this README is available in
> [`README_RU.md`](README_RU.md).

## About the benchmark

The question is narrow on purpose: which library is faster when a bot uses
long polling, the network is local, and TLS and Telegram rate limits are out of
the picture? A Netty mock serves a deterministic corpus of 50,000 Bot API
updates; each library runs in its own JVM against a fresh mock process.

The benchmark measures both speed and correctness. Every `sendMessage` is
correlated with its `update_id`, so a run that reports zero errors but loses or
duplicates updates is marked invalid. That decision changed the conclusion:
Telebof 2.3.0 is fast on the runs that survive, but it is not a stable
configuration under concurrent load.

Everything is reproducible from this repository: the corpus generator, the mock
server, the bots, the run matrices, the Python runner, and the analysis scripts.

## Key results

- **Without `sendMessage`, all three libraries parse and dispatch 45–49k
  updates/s.** Warm-up adds 4–6%. TelegramBots spends more CPU per event but
  allocates less than pengrad.
- **With a 50 ms handler, the concurrency model dominates.** Throughput is
  capped by `THREADS / 0.05`: TelegramBots and pengrad default to one handler
  thread, Telebof to two. The tuned variants converge on the same line.
- **With `sendMessage`, the default async path hits OkHttp's
  `maxRequestsPerHost = 5`.** In steady state at 50k sends, TelegramBots reaches
  24.3k messages/s versus 28.8k for pengrad — a 15.6% gap. Roughly 5 µs per send
  is sync-over-async, and about 1.4 µs is Jackson and other overhead.
- **Telebof 2.3.0 loses and duplicates updates under load.** In the final
  matrix, 61 of 61 invalid runs are Telebof: 492 of 553 runs are valid. The root
  cause is one shared mutable `Request.Builder` in `Api`, used by handler
  threads and the polling thread at the same time.
- **JDK 25 fixes the virtual-thread hang, not the race.** Telebof s1b and s2
  runs remain invalid on JDK 25 because of lost and duplicated updates.
- **The baseline is a reference, not a contestant.** It shows what the JDK HTTP
  client and Jackson can do without a bot framework in the way.

The full numbers, per-group medians, confidence intervals, and caveats are in
[`bench/docs/BOTS_REPORT.md`](bench/docs/BOTS_REPORT.md). The Telebof failure is
analysed in [`bench/docs/TELEBOF_RACE.md`](bench/docs/TELEBOF_RACE.md); the
upstream issue is
[#21](https://github.com/natanimn/telebof/issues/21).

## What is measured

| Scenario | Bot behaviour | Updates | Handler delay | What it isolates |
| :--- | :--- | ---: | ---: | :--- |
| `s1a` | Reads `UpdateView`, sends nothing | 50,000 | 0 | Parsing and dispatch ceiling |
| `s1b` | Same, plus one `sendMessage` per update | 5,000 / 50,000 | 0 | Cost of sending inside the handler |
| `s2` | `Thread.sleep(50)` in the handler | 1,000 naive / 500–5,000 tuned | 50 ms | Concurrency model ceiling |
| `s3` | Broadcast without incoming updates | 5,000 (1,000 for sync 30 ms); 50,000 with warm-up for d0 | 0 / 30 ms | Sync vs async, dispatcher, cold vs steady state |

Every run is validated before it enters the statistics:

- `s1a`: `handled == updates`, `errors == 0`;
- `s1b` / `s2`: `lost == 0`, `duplicates == 0`, `errors == 0`,
  `unique_replied == updates`;
- `s3`: `send_messages == send_count`, `errors == 0`.

Invalid runs are excluded from throughput statistics. For Telebof this means
the published numbers are **survivor-only**: they describe the runs that did not
lose data, not a stable configuration.

## Repository structure

```text
.
├── bench/                     # Gradle benchmark harness
│   ├── corpus-gen/            # deterministic Update corpus generator
│   ├── corpus-validate-*/     # per-library corpus deserialization checks
│   ├── mock-server/           # Netty Bot API + control API + metrics
│   ├── mock-calibrate/        # external load generator for mock calibration
│   ├── bot-common/            # shared UpdateView, handler, metrics, lifecycle
│   ├── bot-baseline/          # java.net.http.HttpClient + Jackson
│   ├── bot-telegrambots/      # TelegramBots 10.4.0
│   ├── bot-pengrad/           # pengrad 10.4.0
│   ├── bot-telebof/           # Telebof 2.3.0
│   ├── repro-telebof-race/    # minimal Request.Builder race reproduction
│   ├── runner/                # Python runner and run matrices
│   ├── scripts/               # corpus, validation, calibration, acceptance
│   ├── docs/                  # benchmark reports and methodology
│   ├── analysis/              # plots, tables, and claim tables
│   └── results/               # aggregated summaries (raw artifacts not in git)
├── smoke/                     # protocol-level smoke tests against a JDK stub
├── research/                  # source review of four libraries
├── scripts/
│   └── fetch-libs.sh          # pinned library checkouts for research/
├── .github/
│   ├── workflows/ci.yml       # build and unit tests
│   └── dependabot.yml         # Gradle and Actions updates
├── README.md
├── README_RU.md
├── LICENSE                    # PolyForm Noncommercial 1.0.0 (code)
└── LICENSE-CONTENT            # CC BY-NC 4.0 (texts, plots, results)
```

The `bench/` and `smoke/` directories are separate Gradle builds on purpose:
the benchmark has its own dependencies and lifecycle, while the smoke suite is a
small protocol probe that also builds against the same library versions.

## Requirements

- **JDK 21** (see `.java-version`). The benchmark targets `options.release = 21`.
  Gradle 8.13 must itself run on JDK 21; if your default `java` is newer, set
  `JAVA_HOME` to a JDK 21 installation before running `./gradlew`.
- **Linux** with native epoll. The mock falls back to NIO when epoll is
  unavailable, but the reference numbers were taken on Linux.
- **Gradle 8.13** via the wrapper. Both `bench/` and `smoke/` include it.
- **Python 3.11+** for the runner and analysis. The runner uses only the
  standard library; the plotting scripts need `matplotlib`, `numpy`, and
  `pandas` (see `bench/analysis/requirements.txt`).
- A machine with a fixed CPU governor for meaningful measurements. The runner
  preflight checks for the `performance` governor and stray `java` processes.

## Build and tests

```bash
cd bench
./gradlew build
```

This builds every module and runs the unit tests in `corpus-gen` and
`mock-server`. The smoke suite is a separate build:

```bash
cd smoke
./gradlew build
```

## Reproducing a run

Generate the corpus:

```bash
cd bench
./gradlew :corpus-gen:installDist
corpus-gen/build/install/corpus-gen/bin/corpus-gen \
  --seed 42 --count 50000 --out corpus/corpus-50000.jsonl
```

Build the bots and the mock:

```bash
./gradlew :mock-server:installDist \
          :bot-baseline:installDist \
          :bot-telegrambots:installDist \
          :bot-pengrad:installDist \
          :bot-telebof:installDist \
          :repro-telebof-race:installDist
```

Run one scenario by hand:

```bash
mock-server/build/install/mock-server/bin/mock-server \
  --port=18100 --corpus=corpus/corpus-50000.jsonl \
  --event-loops=4 --hold-max-seconds=1 &

curl -X POST http://127.0.0.1:18100/_control/scenario \
  -H 'Content-Type: application/json' \
  -d '{"name":"s1","updates":5000,"expectedSends":5000,"holdMaxSeconds":1}'

MOCK_URL=http://127.0.0.1:18100 TOKEN=123456:TESTTOKEN \
SCENARIO=s1b EXPECTED=5000 DB_DELAY_MS=0 \
METRICS_OUT=/tmp/metrics.json \
bot-telegrambots/build/install/bot-telegrambots/bin/bot-telegrambots
```

For the full matrix, use the Python runner:

```bash
python3 runner/runner.py run --matrix runner/matrix-final.json
python3 runner/runner.py summarize --results results/<timestamp>
```

See [`bench/docs/RUNNER.md`](bench/docs/RUNNER.md) for the matrix format,
preflight checks, resume support, and aggregation rules.

## Results and analysis

- [`bench/results/`](bench/results/) — aggregated summaries for every published
  series, plus the raw `run.json` files for all of them, so the published
  analysis can be rebuilt from source data. Other raw logs, dumps, and JFR
  recordings are not stored in `main`; they are kept in
  `review/full-evidence` or can be regenerated from the matrices.
- [`bench/analysis/`](bench/analysis/) — plots (PDF/EPS/SVG/PNG) and
  `CLAIMS.md`. The generated CSV/Markdown tables, flattened `runs.csv` /
  `groups.csv`, and `CLAIMS_EXTRA.md` are stored in `review/full-evidence`.
- [`bench/docs/`](bench/docs/) — the benchmark report, mock report, runner
  guide, tuning rules, and deep dives into GC, heap limits and s3, plus the
  Telebof race.

### Reproducibility

`main` stores the raw `run.json` files for every published series and the
analysis pipeline, so the public plots and claims can be rebuilt from source
data. Derived working material — generated tables, flattened runs, internal
matrices, additional Telebof experiments, and diagnostic raw logs/JFR — is kept
in the `review/full-evidence` branch for audit and further analysis.

The upstream Telebof issue is not duplicated here; it is
[#21](https://github.com/natanimn/telebof/issues/21). The article draft and
internal status notes are intentionally excluded: the repository is for
evidence and reproducible measurements, not for prose.

To rebuild the analysis for a results directory:

```bash
python3 -m venv .venv
. .venv/bin/activate
python3 -m pip install -r bench/analysis/requirements.txt
cd bench
python3 analysis/analyze.py --results results/<timestamp> --out analysis
```

If the raw `run.json` files are unavailable, `analyze.py` reuses the
`runs.csv` written by an earlier pass from the `--out` directory.

## Research notes

[`research/`](research/) contains a source-level review of the four libraries:
concurrency models, URL override support, HTTP clients, JSON parsers, retry
behaviour, startup requests, and the risks each one creates for a benchmark.
The notes reference `libs/<library>/...`; run

```bash
./scripts/fetch-libs.sh
```

to check out the exact tags and commits into the git-ignored `libs/` directory.

## Licenses

- **Code** (`bench/`, `smoke/`, `scripts/`, `.github/`) —
  [PolyForm Noncommercial 1.0.0](LICENSE).
  SPDX: `PolyForm-Noncommercial-1.0.0`.
- **Content** (README, research notes, reports, plots, result tables) —
  [CC BY-NC 4.0](LICENSE-CONTENT). SPDX: `CC-BY-NC-4.0`.

Commercial use without a separate permission from the author is not allowed.

Author: **Nikita Mandrykin** · [basted.dev](https://basted.dev)
