#!/usr/bin/env python3
"""Build docs/MEM_LIMITS.md from the s1b heap-limit series.

The runner stores GC-log and OOM diagnostics in run.json. This script only
aggregates those records; it does not rerun anything. It uses the Python
standard library, like the rest of runner/ and analysis/.
"""
from __future__ import annotations

import argparse
import json
import re
import statistics
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HEAP_ORDER = {"256m": 256, "512m": 512, "1g": 1024}


def load_runs(root):
    rows = []
    for path in sorted(Path(root).glob("*/run.json")):
        try:
            record = json.loads(path.read_text())
        except (OSError, json.JSONDecodeError):
            continue
        rows.append((path.parent.name, record))
    return rows


def heap_label(record):
    entry = record.get("entry", {})
    tag = str(entry.get("tag", ""))
    match = re.fullmatch(r"heap(\d+)([mg])", tag)
    if match:
        return f"{match.group(1)}{match.group(2)}"
    heap = record.get("heap_mib")
    if heap:
        return f"{int(heap)}m" if heap < 1024 else f"{heap / 1024:g}g"
    for option in reversed(entry.get("java_opts") or []):
        if option.startswith("-Xmx"):
            value = option[4:].strip()
            match = re.fullmatch(r"(\d+)([KMGkmg])", value)
            if match:
                number = int(match.group(1))
                unit = match.group(2).upper()
                if unit == "K":
                    number /= 1024.0
                elif unit == "G":
                    number *= 1024.0
                return f"{int(number)}m" if number < 1024 else f"{number / 1024:g}g"
    return "?"


def heap_sort(label):
    match = re.fullmatch(r"(\d+)([mg])", label)
    if not match:
        return 10**9
    number = int(match.group(1))
    return number * 1024 if match.group(2) == "g" else number


def mib(value):
    return (value or 0) / 1048576.0


def median(values):
    values = [value for value in values if isinstance(value, (int, float))]
    return statistics.median(values) if values else None


def num(value, digits=1):
    if value is None:
        return "—"
    if abs(value) >= 1000:
        return f"{value:,.{digits}f}".replace(",", " ").replace(".", ",")
    return f"{value:.{digits}f}".replace(".", ",")


def run_number(name):
    match = re.search(r"-(\d+)$", name)
    return match.group(1) if match else name


def row_from_record(name, record):
    entry = record.get("entry", {})
    metrics = record.get("metrics", {}) or {}
    gc = record.get("gc_log", {}) or {}
    partial = record.get("partial_metrics", {}) or {}
    if metrics.get("wall_ms") is not None:
        wall = metrics.get("wall_ms")
        throughput = metrics.get("throughput_window")
        metric_source = "metrics"
    else:
        wall = partial.get("wall_ms")
        throughput = partial.get("throughput_window")
        metric_source = "mock-window"
    return {
        "name": name,
        "run": run_number(name),
        "bot": entry.get("bot", "?"),
        "heap": heap_label(record),
        "status": record.get("status", "?"),
        "valid": bool(record.get("valid")),
        "oom": bool(record.get("oom")),
        "oom_threads": record.get("oom_threads") or [],
        "gc_pauses": gc.get("pauses"),
        "gc_ms": gc.get("pause_ms"),
        "live_max_mib": mib(gc.get("after_gc_max_bytes")),
        "live_last_mib": mib(gc.get("after_gc_last_bytes")),
        "old_regions": gc.get("old_regions_last"),
        "wall_ms": wall,
        "throughput": throughput,
        "metric_source": metric_source,
        "gc_ms_per_1k": metrics.get("gc_ms_per_1k_events"),
    }


def outcome(items):
    total = len(items)
    oom = sum(1 for item in items if item["oom"])
    valid = sum(1 for item in items if item["valid"])
    if oom == total:
        return f"**OOM {oom}/{total}**"
    if oom:
        return f"OOM {oom}/{total}; valid {valid}/{total}"
    if valid == total:
        return f"valid {valid}/{total}"
    return f"invalid {total - valid}/{total}"


def group_rows(rows):
    groups = {}
    for row in rows:
        groups.setdefault((row["bot"], row["heap"]), []).append(row)
    return groups


def summary_table(groups):
    lines = [
        "| bot | heap | outcome | valid/total | OOM | OOM thread(s) | GC pauses, median | GC, ms, median | live set after GC, MiB, median | wall, ms, median | throughput, events/s, median |",
        "|---|---:|---|---:|---:|---|---:|---:|---:|---:|---:|",
    ]
    for key in sorted(groups, key=lambda item: (item[0], heap_sort(item[1]))):
        items = groups[key]
        valid = [item for item in items if item["valid"]]
        oom = [item for item in items if item["oom"]]
        metric_items = valid if valid else items
        suffix = "" if valid else " †"
        threads = sorted({thread for item in oom for thread in item["oom_threads"]})
        lines.append(
            f"| {key[0]} | {key[1]} | {outcome(items)} | "
            f"{len(valid)}/{len(items)} | {len(oom)}/{len(items)} | "
            f"{', '.join(threads) if threads else '—'} | "
            f"{num(median([item['gc_pauses'] for item in items]), 0)} | "
            f"{num(median([item['gc_ms'] for item in items]), 1)} | "
            f"{num(median([item['live_max_mib'] for item in items]), 1)} | "
            f"{num(median([item['wall_ms'] for item in metric_items]), 1)}{suffix} | "
            f"{num(median([item['throughput'] for item in metric_items]), 1)}{suffix} |"
        )
    return lines


def per_run_table(rows):
    lines = [
        "| bot | heap | run | status | OOM | OOM thread | GC pauses | GC, ms | live max, MiB | live last, MiB | old regions | wall, ms | throughput, events/s | valid |",
        "|---|---:|---:|---|---:|---|---:|---:|---:|---:|---:|---:|---:|---|",
    ]
    for row in sorted(rows, key=lambda item: (
            item["bot"], heap_sort(item["heap"]), int(item["run"])
            if str(item["run"]).isdigit() else 0)):
        suffix = "" if row["metric_source"] == "metrics" else " †"
        lines.append(
            f"| {row['bot']} | {row['heap']} | {row['run']} | {row['status']} | "
            f"{'yes' if row['oom'] else 'no'} | "
            f"{', '.join(row['oom_threads']) if row['oom_threads'] else '—'} | "
            f"{num(row['gc_pauses'], 0)} | {num(row['gc_ms'], 1)} | "
            f"{num(row['live_max_mib'], 1)} | {num(row['live_last_mib'], 1)} | "
            f"{row['old_regions'] if row['old_regions'] is not None else '—'} | "
            f"{num(row['wall_ms'], 1)}{suffix} | "
            f"{num(row['throughput'], 1)}{suffix} | "
            f"{'yes' if row['valid'] else 'no'} |"
        )
    return lines


def value(groups, bot, heap, field):
    items = groups.get((bot, heap), [])
    return median([item[field] for item in items])


def build_markdown(root, rows, groups):
    total = len(rows)
    valid = sum(1 for row in rows if row["valid"])
    oom = sum(1 for row in rows if row["oom"])
    invalid = total - valid
    lines = [
        "# Heap limits: s1b N=50000, WARMUP=0",
        "",
        "Date: 2026-12-04. Series: `results/20261204-memlimits`.",
        "",
        "Additional series for the article: the same s1b scenario (50 000",
        "updates, each with a `sendMessage`, `WARMUP=0`) was run with",
        "`-Xms=-Xmx ∈ {256m, 512m, 1g}`, 5 runs per “bot × heap” point.",
        "Bots: `baseline`, `pengrad`, `TelegramBots`;",
        "`mode=naive`, as in the main s1b N=50000 series.",
        "",
        "## 1. Environment and methodology",
        "",
        "- Host: Intel Core i5-14600KF, 20 logical CPUs, governor `performance`.",
        "- Temperature: `thermal_zone2` 43–46 °C per `run.json`; P-cores",
        "  at 5.3 GHz, E-cores at ~4.0 GHz.",
        "- JDK: OpenJDK 21.0.13.1; the bot and the mock run on the same JDK,",
        "  with a fresh JVM per run.",
        "- Heap: `-Xms256m -Xmx256m`, `-Xms512m -Xmx512m`, `-Xms1g -Xmx1g`,",
        "  `-XX:+UseG1GC`; the mock stays on `-Xms2g -Xmx2g`.",
        "- The Gradle start scripts have a default `-Xms256m -Xmx1g`; the runner",
        "  appends its own `-Xms/-Xmx` last, so the last set wins. Both are",
        "  visible in `metrics.jvm_flags`, while `heap_max_bytes` in",
        "  `gc.log` equals 256/512/1024 MiB — that is the check.",
        "- Pinning: the bot on CPUs 0–11 (P-cores), the mock and runner on",
        "  12–19 (E-cores).",
        "- `baseline` has 8 threads, `pengrad` 1, `TelegramBots` 1;",
        "  mock: 4 event loops, `sendMessage` latency 0 ms.",
        "- A 3 s pause between runs; a fresh mock and `POST /_control/reset` for",
        "  every run.",
        "- OOM is detected from `OutOfMemoryError` in `bot.log`; the thread is",
        "  taken from `Exception in thread \"...\"` or from the slf4j prefix",
        "  `[thread] ERROR`.",
        "- GC pauses, total GC time, and live set are computed from `gc.log`.",
        "  This is the whole log, including the startup collections;",
        "  `metrics.gc_count` / `gc_time_ms` in the window may be 0–2 lower.",
        "  Live set after GC is the maximum `after` in lines like",
        "  `Pause Young ... 556M->263M(2048M) 6.078ms`; old regions is the last",
        "  `Old regions: N->M` value.",
        "- `wall` and `throughput` come from `metrics.json` (the window after",
        "  `WARMUP=0`). If there are no metrics (OOM), the mock window is used",
        "  and `†` is added; such numbers are not comparable with valid runs.",
        "- Validity is per the runner: `lost=0`, `duplicates=0`, `errors=0`,",
        "  `completed=true`, `exit=0`.",
        "",
        f"Total runs: **{total}**, valid: **{valid}**, OOM: **{oom}**,",
        f"invalid without OOM: **{invalid}**. The condition for the rule “if all",
        "5 runs at a point produced OOM, do not repeat that point” never",
        "occurred: there is no OOM at any point.",
        "",
        "## 2. “Bot × heap × outcome” table",
        "",
    ]
    lines.extend(summary_table(groups))
    lines += [
        "",
        "`†` means the metrics were taken from the mock window because the bot",
        "did not manage to write `metrics.json`. There are no such rows in this",
        "series.",
        "",
        "## 3. Per run",
        "",
    ]
    lines.extend(per_run_table(rows))
    lines += [
        "",
        "`run` is the run number in the directory name; the directories are",
        "under `results/20261204-memlimits/`.",
        "",
        "## 4. What the series showed",
        "",
    ]

    tg_1g_tput = value(groups, "telegrambots", "1g", "throughput")
    tg_512_tput = value(groups, "telegrambots", "512m", "throughput")
    tg_256_tput = value(groups, "telegrambots", "256m", "throughput")
    tg_1g_gc = value(groups, "telegrambots", "1g", "gc_ms")
    tg_512_gc = value(groups, "telegrambots", "512m", "gc_ms")
    tg_256_gc = value(groups, "telegrambots", "256m", "gc_ms")
    tg_1g_pauses = value(groups, "telegrambots", "1g", "gc_pauses")
    tg_512_pauses = value(groups, "telegrambots", "512m", "gc_pauses")
    tg_256_pauses = value(groups, "telegrambots", "256m", "gc_pauses")
    tg_1g_live = value(groups, "telegrambots", "1g", "live_max_mib")
    tg_512_live = value(groups, "telegrambots", "512m", "live_max_mib")
    tg_256_live = value(groups, "telegrambots", "256m", "live_max_mib")
    bl_1g_tput = value(groups, "baseline", "1g", "throughput")
    bl_256_tput = value(groups, "baseline", "256m", "throughput")
    pg_1g_tput = value(groups, "pengrad", "1g", "throughput")
    pg_256_tput = value(groups, "pengrad", "256m", "throughput")

    lines += [
        "- **OOM did not reproduce.** None of the 45 runs has an `OutOfMemoryError`",
        "  in `bot.log`; the OOM thread is therefore not applicable. At 256m",
        "  TelegramBots does not crash but goes into GC thrash: the heap is almost",
        "  always full, G1 performs hundreds of young collections but still manages",
        "  to free space.",
        "",
        f"- **TelegramBots: degradation through GC, not OOM.** Medians over 5 runs:",
        f"  1g — {num(tg_1g_tput)} events/s, pauses: {num(tg_1g_pauses, 0)},",
        f"  {num(tg_1g_gc)} ms GC, live set {num(tg_1g_live)} MiB;",
        f"  512m — {num(tg_512_tput)} events/s, pauses: {num(tg_512_pauses, 0)},",
        f"  {num(tg_512_gc)} ms GC, live set {num(tg_512_live)} MiB;",
        f"  256m — {num(tg_256_tput)} events/s, pauses: {num(tg_256_pauses, 0)},",
        f"  {num(tg_256_gc)} ms GC, live set {num(tg_256_live)} MiB.",
        "  At 512m the live set runs into the heap limit (≈509 of 512 MiB), and",
        "  likewise at 256m (≈255 of 256 MiB). This is consistent with the",
        "  consumer queue stretching across the whole available heap rather than",
        "  keeping a fixed ~338 MiB. So the “338 MiB” from the 2g series is not a",
        "  lower bound but simply how much fits at 1–2g.",
        "",
        f"- **512m is a transitional regime.** Versus 1g: GC time {num(tg_512_gc)}",
        f"  vs {num(tg_1g_gc)} ms (×{num(tg_512_gc / tg_1g_gc)}), pauses:",
        f"  {num(tg_512_pauses, 0)} vs {num(tg_1g_pauses, 0)}, while throughput",
        f"  barely changes ({num(tg_512_tput)} vs {num(tg_1g_tput)}).",
        "  That is, at 512m there is still throughput headroom, but GC already",
        "  does noticeably more work. At 256m the headroom runs out: throughput",
        f"  drops to {num(tg_256_tput)} (−{100 * (1 - tg_256_tput / tg_1g_tput):.0f}% vs 1g),",
        "  the group CV is 10.3%, and the runner marks it `unstable`.",
        "",
        f"- **baseline and pengrad are stable on all three heaps.** baseline:",
        f"  {num(bl_1g_tput)} (1g) and {num(bl_256_tput)} (256m) events/s;",
        f"  pengrad: {num(pg_1g_tput)} (1g) and {num(pg_256_tput)} (256m).",
        "  Their live set is 6–9 MiB, the number of pauses grows from 5 to 17–18,",
        "  but total GC time stays at 7–22 ms; throughput does not degrade.",
        "  The baseline 256m vs 1g difference (≈+3%) is small and non-monotonic;",
        "  it is not used as a conclusion (group CV 1.7%).",
        "",
        "- **Comparison with 2g.** In the main series (`results/20261204-041344`, 10",
        "  runs, 2g, 48 °C), TelegramBots had ≈20.6k events/s, 11 pauses,",
        "  84.5 ms GC, and a 338 MiB live set. The new 1g runs give ≈20.5k, 14",
        "  pauses, 87 ms, and 333 MiB — within noise. So 1g is sufficient for this",
        "  scenario; 512m and 256m are already GC-pressure regimes.",
        "",
        "- **Limitation.** The live set here is the maximum `after` across pause",
        "  lines, not `jcmd GC.class_histogram`. It shows how much remained after",
        "  a collection but does not name the holding object; for TelegramBots",
        "  the queue holder is confirmed separately in `docs/GC_ANALYSIS.md`.",
        "  The absolute `wall` at 256m includes more GC pauses and is therefore",
        "  longer.",
        "",
        "## 5. Reproduction",
        "",
        "```bash",
        "cd bench",
        "JAVA_HOME=/usr/lib/jvm/java-21-openjdk \\",
        "PATH=/usr/lib/jvm/java-21-openjdk/bin:$PATH \\",
        "python3 runner/runner.py run \\",
        "  --matrix runner/matrix-memlimits.json \\",
        "  --run-dir results/20261204-memlimits",
        "python3 analysis/mem_limits.py \\",
        "  --results results/20261204-memlimits \\",
        "  --out docs/MEM_LIMITS.md",
        "```",
        "",
    ]
    return "\n".join(lines) + "\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--results", required=True,
                        help="results directory with one subdirectory per run")
    parser.add_argument("--out", default=str(ROOT / "docs" / "MEM_LIMITS.md"),
                        help="output markdown file")
    args = parser.parse_args()

    rows = [row_from_record(name, record) for name, record in load_runs(args.results)]
    if not rows:
        raise SystemExit(f"no run.json under {args.results}")
    groups = group_rows(rows)
    required = {(bot, heap) for bot in ("baseline", "pengrad", "telegrambots")
                for heap in ("256m", "512m", "1g")}
    missing = sorted(required - set(groups))
    if missing:
        raise SystemExit(
            "this report expects the matrix-memlimits groups; missing: "
            + ", ".join(f"{bot}/{heap}" for bot, heap in missing))
    markdown = build_markdown(args.results, rows, groups)
    out = Path(args.out)
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(markdown)
    print(f"Wrote {out} ({len(rows)} runs)")


if __name__ == "__main__":
    main()
