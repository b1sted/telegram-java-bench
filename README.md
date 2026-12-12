<h3 align="center">Telegram Java bots: long polling and production under load</h3>

<p align="center">
    <strong>
    Throughput, CPU, GC, correctness, webhook, TLS/HTTP/2, files and HTTP 429
    for three Java Telegram Bot API libraries.
    </strong>
</p>

<p align="center">
    <a href="https://github.com/b1sted/telegram-java-bench/actions/workflows/ci.yml">
        <img src="https://img.shields.io/github/actions/workflow/status/b1sted/telegram-java-bench/ci.yml?style=flat-square&label=CI" alt="CI">
    </a>
    <a href="#licenses">
        <img src="https://img.shields.io/badge/Code-PolyForm--Noncommercial--1.0.0-yellow?style=flat-square" alt="Code license">
    </a>
    <a href="LICENSE-CONTENT">
        <img src="https://img.shields.io/badge/Content-CC%20BY--NC%204.0-lightgrey?style=flat-square" alt="Content license">
    </a>
    <a href="https://basted.dev/blog/java-telegram-bot-api-benchmark/">
        <img src="https://img.shields.io/badge/basted.dev-Part%201%3A%20long%20polling-2f81f7?style=flat-square" alt="Article: long polling benchmark">
    </a>
    <a href="https://basted.dev/blog/java-telegram-bot-webhook-production/">
        <img src="https://img.shields.io/badge/basted.dev-Part%202%3A%20production-2f81f7?style=flat-square" alt="Article: webhooks and production">
    </a>
</p>

<p align="center">
    <a href="#articles">Articles</a> •
    <a href="#about-the-benchmarks">About</a> •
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

This repository contains two reproducible benchmark harnesses and the published
evidence for Java Telegram Bot API libraries:

- **Long polling** (`bench/`) — parsing, dispatch, handler concurrency and
  outbound `sendMessage` against a local Netty mock. Final matrix: 553 runs,
  492 valid.
- **Production-like** (`bench-prod/`) — webhook servers, TLS, HTTP/2, file
  transfer, heap pressure and Telegram `HTTP 429` limits. Final matrix: 689
  runs, 654 valid.

The contestants are [TelegramBots](https://github.com/rubenlagus/TelegramBots)
`10.4.0`, [pengrad/java-telegram-bot-api](https://github.com/pengrad/java-telegram-bot-api)
`10.4.0` and [Telebof](https://github.com/natanimn/telebof) `2.3.0`. A baseline
built directly on `java.net.http.HttpClient` + Jackson is measured alongside
them to show the ceiling of the bare JDK. The `research/` directory also reviews
[TeleightBots](https://github.com/Teleight/TeleightBots) `1.3.0`. It is not part
of the main matrix primarily because it has not been updated since May 2026 and
looks abandoned; it also requires JDK 25.

<p align="center">
  <img src="bench-prod/analysis/en/plots/w3_tls_h2_throughput.png" alt="Outbound throughput over HTTP/1.1, HTTPS/1.1 and HTTPS/2" width="760">
  <br>
  <em>Outbound <code>sendMessage</code> throughput: HTTP/1.1, HTTPS/1.1 and HTTPS/2
  with 5 and 64 concurrent requests. Median with IQR whiskers.</em>
</p>

> A Russian translation of this README is available in
> [`README_RU.md`](README_RU.md).

## Articles

The results are written up as a two-part series:

- **[Telegram Bots in Java: Benchmarking TelegramBots, pengrad, and Telebof](https://basted.dev/blog/java-telegram-bot-api-benchmark/)**
  — long polling: JSON parsing, handler queues, thread pools, heap limits and
  the Telebof data race.
- **[Telegram Bots in Java: Webhooks, TLS, HTTP/2, File Streaming, and 429 Rate Limits](https://basted.dev/blog/java-telegram-bot-webhook-production/)**
  — the production harness: webhook ACK strategies, TLS and HTTP/2, 20 MB file
  streaming and HTTP 429 rate limiting.

## About the benchmarks

The questions are deliberately narrow.

**Long polling** asks which library is faster when the network is local and TLS
and Telegram rate limits are out of the picture. A Netty mock serves a
deterministic corpus of 50,000 Bot API updates; each library runs in its own JVM
against a fresh mock process.

**Production-like** asks what changes when the bot accepts webhooks through
Javalin, Tomcat or Netty, sends over TLS and HTTP/2, downloads and uploads files
up to 20 MB, runs under a constrained heap and has to survive an `HTTP 429`
storm.

Both harnesses measure speed **and correctness**. Every `sendMessage` is
correlated with its `update_id`, so a run that reports zero errors but loses or
duplicates updates is marked invalid. That decision changed the conclusion:
Telebof 2.3.0 is fast on the runs that survive, but it is not a stable
configuration under concurrent load.

Everything is reproducible from this repository: the corpus generator, the mock
servers, the bot adapters, the run matrices, the Python runners and the analysis
scripts. The `main` branch contains everything needed to rebuild the published
tables and plots, including the raw `run.json` files for the final series. Raw
logs and dumps — diagnostic series plus full per-run artifacts for the
published production matrix — live in
[`review/full-evidence`](https://github.com/b1sted/telegram-java-bench/tree/review/full-evidence).
Its [`EVIDENCE.md`](https://github.com/b1sted/telegram-java-bench/blob/review/full-evidence/EVIDENCE.md)
maps each diagnostic series to its matrix, valid-run count and reproduction
command. The branch keeps `run.json`, matrices, host metadata and summaries
unpacked, and packs each series' per-run logs, dumps and metrics into
`raw-artifacts.tar.zst` with a SHA-256 manifest. Paths inside `run.json` are
relative to the harness directory (`bench/` or `bench-prod/`), so the evidence
stays portable between machines.

## Key results

### Long polling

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

### Production-like

- **In webhook mode, the acknowledgement strategy matters more than the
  library.** Replying directly in the `200 OK` body reaches 15.7–19.9k events/s
  at 2.5–4.3 ms p95. Handing the update to a background pool drops this to
  7.8–8.5k events/s; only the built-in TelegramBots server climbs back to
  16.4k events/s.
- **HTTP/2 does not accelerate bulk sending on a fast local link; it halves
  it.** Plain HTTP reaches 64–66k messages/s, HTTPS/1.1 drops the ceiling to
  34–35k/s, and HTTPS/2 halves it again to 16.5–17.4k/s because every request
  is multiplexed over one TCP connection.
- **Streaming files saves up to 18× memory and adds 40–47% throughput.** On a
  512 MiB heap, TelegramBots completes none of the 20 MB upload runs (`0/5`),
  while streamed downloads stay below 1 MiB of buffers.
- **A strict proactive 429 limiter delivers 100% of messages with zero
  rejections, but is about twice as slow as a simple `retry_after` retry**
  (23.1 s versus 11.9 s). Without protection the broadcast loses 89% of
  messages.
- **Webhooks do not fix the Telebof race.** Any multithreaded API use, including
  parallel file downloads, still loses or duplicates requests.

The baseline is a reference, not a contestant: it shows what the JDK HTTP
client and Jackson can do without a bot framework in the way.

## What is measured

### Long polling (`bench/`)

| Scenario | Bot behaviour | Updates | Handler delay | What it isolates |
| :--- | :--- | ---: | ---: | :--- |
| `s1a` | Reads `UpdateView`, sends nothing | 50,000 | 0 | Parsing and dispatch ceiling |
| `s1b` | Same, plus one `sendMessage` per update | 5,000 / 50,000 | 0 | Cost of sending inside the handler |
| `s2` | `Thread.sleep(50)` in the handler | 1,000 naive / 500–5,000 tuned | 50 ms | Concurrency model ceiling |
| `s3` | Broadcast without incoming updates | 5,000 (1,000 for sync 30 ms); 50,000 with warm-up for d0 | 0 / 30 ms | Sync vs async, dispatcher, cold vs steady state |

Validity gates: `s1a` requires `handled == updates` and `errors == 0`;
`s1b`/`s2` require `lost == 0`, `duplicates == 0`, `errors == 0` and
`unique_replied == updates`; `s3` requires `send_messages == send_count` and
`errors == 0`.

### Production-like (`bench-prod/`)

| Scenario | Path | What is measured |
| :--- | :--- | :--- |
| `w1` | webhook | Webhook throughput and ACK health with a background pool |
| `w2` | webhook | ACK latency, loss and duplicates with an inline reply |
| `w3` | outbound | HTTP/1.1 vs HTTPS/1.1 vs HTTPS/2, concurrency 5 and 64 |
| `w4` | webhook + files | `getFile` download and `sendDocument` upload, `bytes` vs `stream` |
| `w5` | outbound | `none` / `reactive` / `proactive` strategies against `HTTP 429` |

Every run is rejected if it loses data, returns a non-200 webhook response,
uses an unexpected HTTP version or transfers the wrong number of file bytes.
For Telebof the published numbers are **survivor-only**: they describe the runs
that did not lose data, not a stable configuration.

## Repository structure

```text
.
├── bench/                     # long-polling Gradle harness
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
│   ├── analysis/              # shared scripts + en/ru plots, tables and claims
│   └── results/               # summaries + raw run.json for published series
├── bench-prod/                # production-like Gradle harness
│   ├── prod-mock/             # Netty mock: webhook pusher, TLS/H2, files, 429
│   ├── prod-calibrate/        # webhook load generator calibration target
│   ├── prod-common/           # webhook servers, rate limiting, file and metrics code
│   ├── webhook-*/             # webhook bots for w1/w2/w4
│   ├── prod-*/                # outbound bots for w3/w5
│   ├── runner/                # Python runner and smoke/final matrices
│   ├── scripts/gen-certs.sh   # local CA and TLS material
│   ├── analysis/              # shared scripts + en/ru plots, tables, claims, summary
│   └── results/               # final summary + raw run.json for published series
├── smoke/                     # protocol-level smoke tests against a JDK stub
├── research/                  # source review of four libraries
├── scripts/
│   └── fetch-libs.sh          # pinned library checkouts for research/
├── .github/
│   ├── workflows/ci.yml       # build and unit tests for all three builds
│   └── dependabot.yml         # Gradle and Actions updates
├── README.md
├── README_RU.md
├── LICENSE                    # PolyForm Noncommercial 1.0.0 (code)
└── LICENSE-CONTENT            # CC BY-NC 4.0 (texts, plots, results)
```

`bench/`, `bench-prod/` and `smoke/` are separate Gradle builds on purpose:
each has its own dependencies and lifecycle. `bench-prod/` reuses the corpus
generator from `bench/`.

### Language conventions

Russian documents use the `_RU` suffix (for example, `README_RU.md`).
Generated analysis is split by language into `analysis/en/` and `analysis/ru/`;
the language is encoded by the directory, not by the file name.

## Requirements

- **JDK 21** (see `.java-version`). Both Gradle builds target `options.release = 21`.
  Gradle 8.13 must itself run on JDK 21; if your default `java` is newer, set
  `JAVA_HOME` to a JDK 21 installation before running `./gradlew`.
- **Linux** with native epoll. The mocks fall back to NIO when epoll is
  unavailable, but the reference numbers were taken on Linux.
- **Gradle 8.13** via the wrappers in `bench/`, `bench-prod/` and `smoke/`.
- **Python 3.11+** for the runners and analysis. The runners use only the
  standard library; the plotting scripts need `matplotlib`, `numpy` and `pandas`
  (see `bench/analysis/requirements.txt` or
  `bench-prod/analysis/requirements.txt`).
- A machine with a fixed CPU governor for meaningful measurements. Both runners
  check for the `performance` governor and stray `java` processes.
- For `bench-prod/`, the generated TLS material is not stored in git; create it
  with `bench-prod/scripts/gen-certs.sh`.

## Build and tests

```bash
./bench/gradlew -p bench build
./bench-prod/gradlew -p bench-prod build
./smoke/gradlew -p smoke build
```

`bench` builds every module and runs the unit tests in `corpus-gen` and
`mock-server`. `bench-prod` builds the mock, the webhook servers, the bot
adapters and runs the `prod-mock` unit tests. `smoke` is a separate protocol
probe against a JDK stub.

CI builds all three projects. It deliberately **does not** reproduce the
article numbers: shared runners have different CPUs, neighbours and clock
behaviour. Absolute numbers require your own machine, a fixed governor and
minimal background load.

## Reproducing a run

### Long polling

Generate the corpus and build the harness:

```bash
cd bench
./gradlew :corpus-gen:installDist
corpus-gen/build/install/corpus-gen/bin/corpus-gen \
  --seed 42 --count 50000 --out corpus/corpus-50000.jsonl

./gradlew :mock-server:installDist \
          :bot-baseline:installDist \
          :bot-telegrambots:installDist \
          :bot-pengrad:installDist \
          :bot-telebof:installDist \
          :repro-telebof-race:installDist
```

Run the full matrix:

```bash
python3 runner/runner.py run --matrix runner/matrix-final.json
python3 runner/runner.py summarize --results results/<timestamp>
```

See [`bench/docs/RUNNER.md`](bench/docs/RUNNER.md) for the matrix format,
preflight checks, resume support and aggregation rules.

### Production-like

Generate TLS material and the corpus, then build the harness:

```bash
cd bench-prod
scripts/gen-certs.sh

cd ../bench
./gradlew :corpus-gen:installDist -q
mkdir -p ../bench-prod/corpus
corpus-gen/build/install/corpus-gen/bin/corpus-gen \
  --seed 42 --count 50000 --out ../bench-prod/corpus/corpus-50000.jsonl

cd ../bench-prod
./gradlew build installDist
```

Calibrate the webhook pusher, then run the smoke or final matrix:

```bash
python3 runner/runner.py calibrate-webhook \
  --corpus corpus/corpus-50000.jsonl \
  --connections 128 --duration 10 --scenario-updates 50000

python3 runner/runner.py run \
  --matrix runner/matrix-prod-smoke.json \
  --allow-powersave

python3 runner/runner.py run \
  --matrix runner/matrix-prod-final.json \
  --results results
```

Resume an interrupted series with `--resume`; filter scenarios with `--only w3`.
See [`bench-prod/README.md`](bench-prod/README.md) for matrix fields, validity
rules, CPU isolation and preflight notes.

## Results and analysis

- [`bench/results/`](bench/results/) — aggregated summaries and raw `run.json`
  files for every published long-polling series.
- [`bench/analysis/`](bench/analysis/) — shared `analyze.py`/`mem_limits.py`
  plus per-language output in `en/` and `ru/` (plots in PDF/EPS/SVG/PNG and
  `CLAIMS.md`).
- [`bench/docs/`](bench/docs/) — the long-polling report, mock report, runner
  guide, tuning rules and deep dives into GC, heap limits, s3 and the Telebof
  race.
- [`bench-prod/results/`](bench-prod/results/) — the final production summary,
  matrix, host metadata and raw `run.json` files for all 689 runs.
- [`bench-prod/analysis/`](bench-prod/analysis/) — shared scripts plus
  per-language output in `en/` and `ru/`: `CLAIMS.md`, `summary.md`, generated
  tables and the publication plots in four formats.
- [`bench-prod/README.md`](bench-prod/README.md) — the production harness guide.

In the `review/full-evidence` branch, heavy per-run logs and dumps are stored
per series in `raw-artifacts.tar.zst`; `python3 scripts/results.py restore
--series <path>` unpacks them when needed.

### Reproducibility

`main` stores the analysis pipeline, the run matrices, the raw `run.json` files
for the final series and the generated tables/plots. The public results can be
rebuilt from source data. `analyze.py` can also rebuild from a cached `runs.csv`
in `--out`; `bench-prod` ships one, and `bench` writes it on the first pass.

Rebuild the long-polling analysis:

```bash
python3 -m venv .venv
. .venv/bin/activate
python3 -m pip install -r bench/analysis/requirements.txt
cd bench
python3 analysis/analyze.py --results results/<timestamp> --out analysis/en --lang en
python3 analysis/analyze.py --results results/<timestamp> --out analysis/ru --lang ru
```

Rebuild the production analysis:

```bash
python3 -m pip install -r bench-prod/analysis/requirements.txt
cd bench-prod
python3 analysis/analyze.py --results results/<timestamp> --out analysis/en --lang en
python3 analysis/analyze.py --results results/<timestamp> --out analysis/ru --lang ru
```

If the raw `run.json` files are unavailable, pass the language directory that
contains the cached `runs.csv` as `--out` (`analysis/en` or `analysis/ru`).
`--lang` localizes plots, Markdown tables and `CLAIMS.md`; CSV files keep
canonical English column names. `summary.md` is produced by
`runner/runner.py summarize` for long-polling series and by `analyze.py` for
production-like series.

Derived working material — generated tables, flattened run data, internal
matrices, additional Telebof experiments and archived diagnostic raw logs — is
kept in the
[`review/full-evidence`](https://github.com/b1sted/telegram-java-bench/tree/review/full-evidence)
branch for audit and further analysis. That branch is intentionally not merged
into `main`.

The upstream Telebof issue is not duplicated here; it is
[#21](https://github.com/natanimn/telebof/issues/21). The article drafts and
internal status notes are intentionally excluded: the repository is for
evidence and reproducible measurements, not for prose.

## Reference testbed

| Parameter | Value |
| :--- | :--- |
| CPU | Intel Core i5-14600KF, 14 cores / 20 threads |
| Cores | P-cores `0–11` up to 5.3 GHz, E-cores `12–19` around 4.0 GHz |
| Memory | 32 GiB installed (31 GiB visible to the OS) |
| Memory modules | 2 × 16 GiB Kingston FURY Beast DDR4-3600 CL18, dual-channel, overclocked to 3800 MT/s (CL18) |
| OS | Arch Linux, kernel `7.3.5-arch1-1` |
| JDK | OpenJDK `21.0.13.1` LTS, G1, fresh JVM per run |
| Heap | `-Xms2g -Xmx2g` unless a scenario explicitly varies `-Xmx` |
| Mock | Netty `4.1.115.Final` with native epoll, 4 event loops, `-Xmx2g` |
| Network | `localhost`, HTTP/1.1, no TLS |
| Isolation | Bot on P-cores `0–11`, mock and runner on E-cores `12–19` (`taskset`) |
| Governor | `performance` |

Detailed methodology, calibration and validity rules are in
[`bench/docs/RUNNER.md`](bench/docs/RUNNER.md) and
[`bench/docs/MOCK_REPORT.md`](bench/docs/MOCK_REPORT.md).

Absolute numbers depend on the hardware, JDK build and background load; the
value lies in relative comparisons within a single series.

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

- **Code** (`bench/`, `bench-prod/`, `smoke/`, `scripts/`, `.github/`) —
  [PolyForm Noncommercial 1.0.0](LICENSE).
  SPDX: `PolyForm-Noncommercial-1.0.0`.
- **Content** (README, research notes, reports, plots, result tables) —
  [CC BY-NC 4.0](LICENSE-CONTENT). SPDX: `CC-BY-NC-4.0`.

Commercial use without a separate permission from the author is not allowed.

Author: **Nikita Mandrykin** · [basted.dev](https://basted.dev)
