# Benchmark documentation

> Русская версия: [README_RU.md](README_RU.md)

| Document | Contents |
| :--- | :--- |
| [`BOTS_REPORT.md`](BOTS_REPORT.md) | Main report: testbed, architecture, scenarios, final matrix, per-bot results, limitations |
| [`MOCK_REPORT.md`](MOCK_REPORT.md) | Mock server, corpus generation, deserialization validation, calibration, acceptance |
| [`RUNNER.md`](RUNNER.md) | Python runner: matrix format, preflight, resume, aggregation |
| [`TELEBOF_RACE.md`](TELEBOF_RACE.md) | The shared `Request.Builder` race in Telebof 2.3.0: symptoms, reproduction, root cause, mitigations |
| [`TELEBOF_EXPERIMENTS.md`](TELEBOF_EXPERIMENTS.md) | Telebof 2.3.0 experiments outside the main matrix: JDK 25 virtual threads and 30 runs with one handler thread |
| [`GC_ANALYSIS.md`](GC_ANALYSIS.md) | GC and live-set analysis of TelegramBots in s1b |
| [`MEM_LIMITS.md`](MEM_LIMITS.md) | Heap-limit series: `-Xmx256m`, OOM behaviour, live set |
| [`S3_D0_ANALYSIS.md`](S3_D0_ANALYSIS.md) | Why TelegramBots is slower in s3 sync with zero mock delay |
| [`TUNING_RULES.md`](TUNING_RULES.md) | The tuning points applied uniformly to every library |
| [`TUNING_SNIPPETS.md`](TUNING_SNIPPETS.md) | Minimal tuning snippets used for the article's size comparison |

The aggregated numbers live in [`../results/`](../results/); plots and the
claim table live in [`../analysis/en/`](../analysis/en/) and
[`../analysis/ru/`](../analysis/ru/). The review-only diagnostic series and
their matrices are indexed in [`../../EVIDENCE.md`](../../EVIDENCE.md).
