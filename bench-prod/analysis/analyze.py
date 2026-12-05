#!/usr/bin/env python3
"""Academic analysis for the production-like w1..w5 benchmark.

Reads runner ``run.json`` files (or a cached ``runs.csv``), uses only valid runs
for performance statistics, and writes CSV/Markdown tables plus PDF/EPS/SVG/PNG
(600 DPI) figures in the same publication style as ``bench/analysis``.
"""

from __future__ import annotations

import argparse
import json
import math
from pathlib import Path

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import numpy as np
import pandas as pd

GROUP_COLS = [
    "bot", "mode", "scenario", "tag", "tls", "http_protocol",
    "webhook_engine_label", "webhook_ack_mode", "webhook_concurrency",
    "webhook_target_rps", "file_op", "file_size_bytes", "file_mode",
    "xmx_mib", "rate_limit_mode", "rate_global", "rate_per_chat",
    "rate_limit_global_mock", "rate_limit_per_chat_mock",
    "rate_limit_burst", "retry_after_sec", "threads", "concurrency",
    "db_pool", "delay_ms", "mock_send_delay_ms", "updates", "send_count",
    "warmup", "jdk",
]
PERF_COLS = [
    "throughput_window", "wall_ms", "cpu_us_per_event", "gc_ms_per_1k_events",
    "gc_count", "gc_time_ms", "alloc_bytes_per_event", "heap_mib", "rss_mib",
    "send_duration_ms", "events_in_window", "sends_in_window",
    "webhook_sent", "webhook_ack_ok", "webhook_non_200", "webhook_errors",
    "ack_p50_ms", "ack_p95_ms", "ack_p99_ms", "latency_p95_ms",
    "http_h1", "http_h2", "tls_handshakes", "bytes_downloaded",
    "bytes_uploaded", "send_messages", "send_attempts", "rate_limited_429",
    "retries_total", "errors", "handled", "loss", "lost", "duplicates",
    "unique_replied", "gc_log_pause_ms", "gc_log_pauses",
    "gc_log_after_max_mib",
]

# High-contrast academic palette (readable in color and in grayscale).
SERIES_STYLES = [
    {"color": "#1f77b4", "hatch": ""},
    {"color": "#d62728", "hatch": "///"},
    {"color": "#2ca02c", "hatch": "..."},
    {"color": "#ff7f0e", "hatch": "xxx"},
    {"color": "#9467bd", "hatch": "\\\\\\"},
    {"color": "#8c564b", "hatch": "---"},
]


def setup_academic_style() -> None:
    """Configure styles to match scientific publication standards."""
    plt.rcParams.update(
        {
            "font.family": "serif",
            "font.serif": ["Times New Roman", "DejaVu Serif", "Liberation Serif"],
            "mathtext.fontset": "cm",
            "font.size": 10,
            "axes.labelsize": 11,
            "axes.titlesize": 11,
            "xtick.labelsize": 9.5,
            "ytick.labelsize": 10,
            "legend.fontsize": 8.5,
            "legend.edgecolor": "#888888",
            "legend.framealpha": 1.0,
            "xtick.direction": "in",
            "ytick.direction": "in",
            "xtick.top": True,
            "ytick.right": True,
            "axes.edgecolor": "#000000",
            "axes.linewidth": 1.0,
            "grid.color": "#e0e0e0",
            "grid.linestyle": ":",
            "grid.linewidth": 0.8,
            "figure.autolayout": False,
        }
    )


def save_academic_figure(fig: plt.Figure, out_base: Path) -> None:
    """Export to every format (PDF, EPS, SVG, PNG at 600 DPI)."""
    out_base.parent.mkdir(parents=True, exist_ok=True)
    for ext in ["pdf", "eps", "svg", "png"]:
        path = out_base.with_suffix(f".{ext}")
        fig.savefig(path, dpi=600 if ext == "png" else None,
                    bbox_inches="tight", pad_inches=0.05)


def format_val(val: float) -> str:
    if not math.isfinite(float(val)):
        return "n/a"
    if val >= 10_000:
        return f"{val / 1000:.1f}k"
    if val >= 1_000:
        return f"{val:.0f}"
    if val >= 10:
        return f"{val:.1f}"
    return f"{val:.2f}"


def heap_mib_from_opts(java_opts) -> float:
    heap = None
    for option in java_opts or []:
        if isinstance(option, str) and option.startswith("-Xmx"):
            value = option[4:].strip()
            match = __import__("re").fullmatch(r"(\d+)([KMGkmg])", value)
            if match:
                number = int(match.group(1))
                unit = match.group(2).upper()
                factor = {"K": 1 / 1024, "M": 1, "G": 1024}[unit]
                heap = number * factor
    return round(heap, 1) if heap else 0.0


def size_label(value) -> str:
    try:
        value = int(value)
    except (TypeError, ValueError):
        return str(value)
    if value >= 1024 * 1024:
        return f"{value / (1024 * 1024):g} MB"
    if value >= 1024:
        return f"{value / 1024:g} KB"
    return f"{value} B"


def transport_label(row) -> str:
    if str(row.get("http_protocol")) == "h2" and bool(row.get("tls")):
        return "HTTPS/H2"
    if bool(row.get("tls")):
        return "HTTPS/1.1"
    return "HTTP/1.1"


def w3_series(row) -> str:
    return f"delay {int(row['mock_send_delay_ms'])} ms, conc {int(row['concurrency'])}"


def load_runs(root: Path) -> list[dict]:
    records = []
    for path in sorted(root.glob("*/run.json")):
        record = json.loads(path.read_text())
        record["_dir"] = str(path.parent)
        records.append(record)
    return records


def load_cached_runs(out: Path, root: Path) -> pd.DataFrame:
    cached = out / "runs.csv"
    if not cached.exists():
        raise SystemExit(f"no run.json under {root} and no cached runs at {cached}")
    df = pd.read_csv(cached)
    for col in ("valid", "oom", "early_exit", "timed_out", "completed",
                "diagnostic", "tls"):
        if col in df.columns:
            df[col] = df[col].astype(str).str.lower().isin(("true", "1"))
    return df


def flatten(record: dict) -> dict:
    e = record.get("entry", {}) or {}
    m = record.get("metrics", {}) or {}
    s = record.get("stats", {}) or {}
    counts = s.get("counts", {}) or {}
    requests = s.get("requests", {}) or {}
    times = s.get("time", {}) or {}
    versions = requests.get("http_versions", {}) or {}
    ack = s.get("ack_latency_ms", {}) or {}
    latency = s.get("latency_ms", {}) or {}
    v = record.get("validation", {}) or {}
    gc_log = record.get("gc_log", {}) or {}
    scenario = str(e.get("scenario", ""))
    send_count = int(e.get("send_count", 0) or 0)
    send_messages = int(counts.get("send_messages", 0) or 0)
    xmx = record.get("heap_mib")
    if xmx is None:
        xmx = heap_mib_from_opts(e.get("java_opts"))
    return {
        "dir": record.get("_dir", ""),
        "valid": bool(record.get("valid")),
        "status": record.get("status", ""),
        "oom": bool(record.get("oom")),
        "early_exit": bool(record.get("early_exit")),
        "timed_out": bool(record.get("timed_out")),
        "diagnostic": bool(record.get("diagnostic")),
        "completed": bool(v.get("completed", s.get("completed"))),
        "invalid_reasons": "; ".join(record.get("invalid_reasons", []) or []),
        "bot": e.get("bot", ""),
        "mode": e.get("mode", ""),
        "scenario": scenario,
        "tag": e.get("tag", "") or "",
        "tls": bool(e.get("tls")),
        "http_protocol": e.get("http_protocol", ""),
        "webhook_engine": e.get("webhook_engine", ""),
        "webhook_engine_label": e.get("webhook_engine_label", e.get("webhook_engine", "")),
        "webhook_ack_mode": e.get("webhook_ack_mode", ""),
        "webhook_concurrency": int(e.get("webhook_concurrency", 0) or 0),
        "webhook_target_rps": int(e.get("webhook_target_rps", 0) or 0),
        "file_op": e.get("file_op", "none") or "none",
        "file_size_bytes": int(e.get("file_size_bytes", 0) or 0),
        "file_mode": e.get("file_mode", "") or "",
        "xmx_mib": float(xmx or 0.0),
        "rate_limit_mode": e.get("rate_limit_mode", "none") or "none",
        "rate_global": int(e.get("rate_global", 0) or 0),
        "rate_per_chat": int(e.get("rate_per_chat", 0) or 0),
        "rate_limit_global_mock": int(e.get("rate_limit_global_mock", 0) or 0),
        "rate_limit_per_chat_mock": int(e.get("rate_limit_per_chat_mock", 0) or 0),
        "rate_limit_burst": int(e.get("rate_limit_burst", 0) or 0),
        "retry_after_sec": int(e.get("retry_after_sec", 1) or 1),
        "threads": str(e.get("threads", "")),
        "concurrency": int(e.get("concurrency", 0) or 0),
        "db_pool": int(e.get("db_pool", 0) or 0),
        "delay_ms": int(e.get("db_delay", 0) or 0),
        "mock_send_delay_ms": int(e.get("mock_send_delay_ms", 0) or 0),
        "updates": int(e.get("updates", 0) or 0),
        "send_count": send_count,
        "warmup": int(e.get("warmup", 0) or 0),
        "jdk": e.get("jdk") or "",
        "throughput_window": m.get("throughput_window"),
        "wall_ms": m.get("wall_ms"),
        "cpu_us_per_event": m.get("cpu_us_per_event"),
        "gc_ms_per_1k_events": m.get("gc_ms_per_1k_events"),
        "gc_count": m.get("gc_count"),
        "gc_time_ms": m.get("gc_time_ms"),
        "gc_log_pause_ms": float(gc_log.get("pause_ms", 0.0) or 0.0),
        "gc_log_pauses": float(gc_log.get("pauses", 0.0) or 0.0),
        "gc_log_after_max_mib": float(
            gc_log.get("after_gc_max_bytes", 0) or 0) / 1048576.0,
        "alloc_bytes_per_event": m.get("alloc_bytes_per_event"),
        "heap_mib": (m.get("heap_peak_bytes") or 0) / 1048576.0,
        "rss_mib": (m.get("rss_peak_bytes") or 0) / 1048576.0,
        "send_duration_ms": times.get("send_duration_ms"),
        "events_in_window": m.get("events_in_window"),
        "sends_in_window": m.get("sends_in_window"),
        "webhook_sent": int(s.get("webhook_sent", 0) or 0),
        "webhook_ack_ok": int(s.get("webhook_ack_ok", 0) or 0),
        "webhook_non_200": int(s.get("webhook_non_200", 0) or 0),
        "webhook_errors": int(s.get("webhook_errors", 0) or 0),
        "ack_p50_ms": ack.get("p50"),
        "ack_p95_ms": ack.get("p95"),
        "ack_p99_ms": ack.get("p99"),
        "latency_p95_ms": latency.get("p95"),
        "http_h1": int(versions.get("HTTP/1.1", 0) or 0),
        "http_h2": int(versions.get("HTTP/2", 0) or 0),
        "tls_handshakes": int(requests.get("tls_handshakes", 0) or 0),
        "bytes_downloaded": int(m.get("bytes_downloaded", 0) or 0),
        "bytes_uploaded": int(m.get("bytes_uploaded", 0) or 0),
        "send_messages": send_messages,
        "lost": int(counts.get("lost", 0) or 0),
        "duplicates": int(counts.get("duplicates", 0) or 0),
        "unique_replied": int(counts.get("unique_replied", 0) or 0),
        "send_attempts": int(counts.get("send_attempts", 0) or 0),
        "rate_limited_429": int(requests.get(
            "rate_limited_429", m.get("rate_limited_429", 0)) or 0),
        "retries_total": int(m.get("retries_total", 0) or 0),
        "errors": int(m.get("errors", 0) or 0),
        "handled": int(m.get("handled", 0) or 0),
        "loss": max(0, send_count - send_messages) if scenario == "w5" else 0,
    }


def summarize_group(g: pd.DataFrame) -> pd.Series:
    v = g[g["valid"]]
    out = {
        "dir": g["dir"].iloc[0],
        "runs_total": len(g),
        "runs_valid": len(v),
        "valid_fraction": len(v) / len(g) if len(g) else 0.0,
        "oom_runs": int(g["oom"].sum()),
        "early_exit_runs": int(g["early_exit"].sum()),
        "timed_out_runs": int(g["timed_out"].sum()),
    }
    for col in PERF_COLS:
        vals = pd.to_numeric(v[col], errors="coerce").dropna()
        if len(vals):
            out[f"{col}_median"] = float(vals.median())
            out[f"{col}_q25"] = float(vals.quantile(0.25))
            out[f"{col}_q75"] = float(vals.quantile(0.75))
            mean = float(vals.mean())
            out[f"{col}_cv"] = (float(vals.std(ddof=1)) / mean * 100.0
                                if len(vals) > 1 and mean else 0.0)
        else:
            out[f"{col}_median"] = 0.0
            out[f"{col}_q25"] = 0.0
            out[f"{col}_q75"] = 0.0
            out[f"{col}_cv"] = 0.0
    out["unstable"] = (out["throughput_window_cv"] > 10.0
                       or out["wall_ms_cv"] > 10.0)
    reasons = g.get("invalid_reasons", pd.Series(dtype=str))
    out["invalid_reasons"] = "; ".join(
        sorted({reason for reason in reasons.astype(str) if reason}))
    return pd.Series(out)


def to_markdown(df: pd.DataFrame) -> str:
    if df.empty:
        return "_(empty)_\n"
    cols = list(df.columns)
    lines = ["| " + " | ".join(cols) + " |",
             "|" + "|".join(["---"] * len(cols)) + "|"]
    for _, row in df.iterrows():
        cells = []
        for col in cols:
            val = row[col]
            if isinstance(val, (float, np.floating)):
                if math.isnan(float(val)):
                    cells.append("")
                elif col.endswith("_fraction"):
                    cells.append(f"{val:.0%}")
                elif col.endswith("_cv"):
                    cells.append(f"{val:.1f}%")
                else:
                    cells.append(f"{val:.3g}")
            else:
                cells.append(str(val))
        lines.append("| " + " | ".join(cells) + " |")
    return "\n".join(lines) + "\n"


def save_table(df: pd.DataFrame, base: Path) -> None:
    base.parent.mkdir(parents=True, exist_ok=True)
    df.to_csv(base.with_suffix(".csv"), index=False)
    base.with_suffix(".md").write_text(to_markdown(df))


def rows_or_empty(df: pd.DataFrame):
    return df.iterrows() if not df.empty else []


def collapse_for_plot(df: pd.DataFrame, group_col: str, series_col: str,
                      metrics: list[str]) -> pd.DataFrame:
    rows = []
    if df.empty:
        return pd.DataFrame(rows)
    for (group, series), sub in df.groupby([group_col, series_col], dropna=False):
        row = {group_col: group, series_col: series,
               "runs_total": int(sub["runs_total"].sum()),
               "runs_valid": int(sub["runs_valid"].sum()),
               "send_count": int(sub["send_count"].iloc[0]) if "send_count" in sub else 0,
               "updates": int(sub["updates"].iloc[0]) if "updates" in sub else 0}
        for metric in metrics:
            row[f"{metric}_median"] = float(
                pd.to_numeric(sub[f"{metric}_median"], errors="coerce").median())
            row[f"{metric}_q25"] = float(
                pd.to_numeric(sub[f"{metric}_q25"], errors="coerce").min())
            row[f"{metric}_q75"] = float(
                pd.to_numeric(sub[f"{metric}_q75"], errors="coerce").max())
        rows.append(row)
    return pd.DataFrame(rows)


def _draw_grouped(ax, df, metrics, group_col, series_col, group_order,
                  series_order, series_labels, value_labels=None):
    groups = [g for g in group_order if g in set(df[group_col])]
    groups += [g for g in sorted(set(df[group_col])) if g not in groups]
    series = [s for s in series_order if s in set(df[series_col])]
    series += [s for s in sorted(set(df[series_col]), key=str) if s not in series]
    x = np.arange(len(groups))
    width = 0.8 / max(1, len(series))
    max_top = 0.0
    for i, s in enumerate(series):
        style = SERIES_STYLES[i % len(SERIES_STYLES)]
        positions, vals, lows, highs = [], [], [], []
        for j, group in enumerate(groups):
            sub = df[(df[group_col] == group) & (df[series_col] == s)]
            if sub.empty:
                continue
            row = sub.iloc[0]
            value = float(row[f"{metrics[0]}_median"])
            positions.append(x[j] + (i - (len(series) - 1) / 2.0) * width)
            vals.append(value)
            lows.append(max(value - float(row[f"{metrics[0]}_q25"]), 0.0))
            highs.append(max(float(row[f"{metrics[0]}_q75"]) - value, 0.0))
        if not positions:
            continue
        vals_arr = np.array(vals)
        highs_arr = np.array(highs)
        max_top = max(max_top, float(np.max(vals_arr + highs_arr)))
        ax.bar(
            positions, vals_arr, width,
            yerr=[np.array(lows), highs_arr], capsize=4,
            label=series_labels.get(s, str(s)),
            color=style["color"], edgecolor="#000000", linewidth=0.8,
            hatch=style["hatch"], zorder=3,
            error_kw={"elinewidth": 1.0, "ecolor": "#000000"},
        )
    offset = max_top * 0.025 if max_top > 0 else 0.1
    for i, s in enumerate(series):
        for j, group in enumerate(groups):
            sub = df[(df[group_col] == group) & (df[series_col] == s)]
            if sub.empty:
                continue
            row = sub.iloc[0]
            value = float(row[f"{metrics[0]}_median"])
            hi = max(float(row[f"{metrics[0]}_q75"]) - value, 0.0)
            if value <= 0:
                continue
            label = format_val(value)
            if value_labels is not None:
                extra = value_labels(group, s, row)
                if extra:
                    label += extra
            ax.text(
                x[j] + (i - (len(series) - 1) / 2.0) * width,
                value + hi + offset, label,
                ha="center", va="bottom", fontsize=7.8, fontweight="bold",
            )
    ax.set_xticks(x)
    labels = [str(g) for g in groups]
    rotate = 0
    if any(len(part) > 13 for label in labels for part in label.split("\n")):
        rotate = 20
    ax.set_xticklabels(labels, rotation=rotate,
                       ha="right" if rotate else "center", fontweight="bold")
    ax.set_ylim(0, max_top * 1.30 if max_top > 0 else 1.0)
    ax.grid(True, axis="y", zorder=0)
    return series, groups


def plot_grouped_bars(df: pd.DataFrame, metrics: list[dict], title: str,
                      out_base: Path, group_col: str, series_col: str,
                      group_order: list | None = None,
                      series_order: list | None = None,
                      series_labels: dict | None = None,
                      figsize: tuple[float, float] | None = None,
                      value_labels=None) -> None:
    if df.empty:
        return
    metric_names = [m["metric"] for m in metrics]
    plot_df = collapse_for_plot(df, group_col, series_col, metric_names)
    if plot_df.empty:
        return
    group_order = group_order or []
    series_order = series_order or []
    series_labels = series_labels or {}
    n = len(metrics)
    width = figsize[0] if figsize else max(7.2, 1.05 * len(set(plot_df[group_col])))
    height = (figsize[1] if figsize else 4.6) * n
    fig, axes = plt.subplots(n, 1, figsize=(width, height), squeeze=False)
    for ax, spec in zip(axes[:, 0], metrics):
        series, groups = _draw_grouped(
            ax, plot_df, [spec["metric"]], group_col, series_col,
            group_order, series_order, series_labels, value_labels)
        ax.set_ylabel(spec["ylabel"])
        ax.set_title(spec["title"], pad=20)
        ax.legend(loc="lower left", bbox_to_anchor=(0.0, 1.01),
                  ncol=min(max(1, len(series)), 4), frameon=False)
    if n > 1:
        fig.suptitle(title, y=1.01, fontsize=11)
    else:
        axes[0, 0].set_title(title, pad=20)
    fig.tight_layout()
    save_academic_figure(fig, out_base)
    plt.close(fig)


def plot_w5(df: pd.DataFrame, out_base: Path) -> None:
    if df.empty:
        return
    metrics = ["send_duration_ms", "rate_limited_429"]
    plot_df = collapse_for_plot(
        df, "rate_limit_mode", "bot", metrics + ["send_messages"])
    if plot_df.empty:
        return
    groups = ["none", "reactive", "proactive"]
    groups = [g for g in groups if g in set(plot_df["rate_limit_mode"])]
    groups += [g for g in sorted(set(plot_df["rate_limit_mode"])) if g not in groups]
    series = [s for s in ["baseline", "telegrambots", "pengrad", "telebof"]
              if s in set(plot_df["bot"])]
    series += [s for s in sorted(set(plot_df["bot"])) if s not in series]

    fig, axes = plt.subplots(2, 1, figsize=(7.6, 8.6), squeeze=False)
    x = np.arange(len(groups))
    width = 0.8 / max(1, len(series))

    for panel, metric in enumerate(metrics):
        ax = axes[panel, 0]
        max_top = 0.0
        for i, bot in enumerate(series):
            style = SERIES_STYLES[i % len(SERIES_STYLES)]
            positions, vals, lows, highs = [], [], [], []
            for j, group in enumerate(groups):
                sub = plot_df[(plot_df["rate_limit_mode"] == group)
                              & (plot_df["bot"] == bot)]
                if sub.empty:
                    continue
                row = sub.iloc[0]
                value = float(row[f"{metric}_median"])
                positions.append(x[j] + (i - (len(series) - 1) / 2.0) * width)
                vals.append(value)
                lows.append(max(value - float(row[f"{metric}_q25"]), 0.0))
                highs.append(max(float(row[f"{metric}_q75"]) - value, 0.0))
            if not positions:
                continue
            vals_arr = np.array(vals)
            highs_arr = np.array(highs)
            max_top = max(max_top, float(np.max(vals_arr + highs_arr)))
            ax.bar(positions, vals_arr, width,
                   yerr=[np.array(lows), highs_arr], capsize=4,
                   label=bot, color=style["color"], edgecolor="#000000",
                   linewidth=0.8, hatch=style["hatch"], zorder=3,
                   error_kw={"elinewidth": 1.0, "ecolor": "#000000"})
        offset = max_top * 0.025 if max_top > 0 else 0.1
        for i, bot in enumerate(series):
            for j, group in enumerate(groups):
                sub = plot_df[(plot_df["rate_limit_mode"] == group)
                              & (plot_df["bot"] == bot)]
                if sub.empty:
                    continue
                row = sub.iloc[0]
                value = float(row[f"{metric}_median"])
                hi = max(float(row[f"{metric}_q75"]) - value, 0.0)
                if value <= 0:
                    continue
                label = format_val(value)
                if metric == "send_duration_ms" and group == "none":
                    # The none strategy deliberately loses messages; show the
                    # delivered fraction instead of pretending it is 100%.
                    delivered = float(row.get("send_messages_median", 0.0))
                    total = float(row.get("send_count", 0.0))
                    if total > 0:
                        label += f"\n{delivered:.0f}/{total:.0f}"
                ax.text(x[j] + (i - (len(series) - 1) / 2.0) * width,
                        value + hi + offset, label, ha="center", va="bottom",
                        fontsize=7.8, fontweight="bold")
        ax.set_xticks(x)
        ax.set_xticklabels(groups, fontweight="bold")
        ax.set_ylim(0, max_top * 1.30 if max_top > 0 else 1.0)
        ax.set_ylabel("Delivery time, ms" if metric == "send_duration_ms"
                      else "HTTP 429 responses")
        ax.set_title("w5: time to deliver all messages"
                     if metric == "send_duration_ms"
                     else "w5: mock 429 responses", pad=20)
        ax.grid(True, axis="y", zorder=0)
        ax.legend(loc="lower left", bbox_to_anchor=(0.0, 1.01),
                  ncol=min(max(1, len(series)), 4), frameon=False)
    fig.suptitle("w5: 429 strategies (none / reactive / proactive)", y=1.01)
    fig.tight_layout()
    save_academic_figure(fig, out_base)
    plt.close(fig)


def main() -> None:
    setup_academic_style()

    parser = argparse.ArgumentParser()
    parser.add_argument("--results", required=True)
    parser.add_argument("--out", default="analysis")
    args = parser.parse_args()

    root = Path(args.results)
    out = Path(args.out)
    plots = out / "plots"
    tables = out / "tables"
    plots.mkdir(parents=True, exist_ok=True)
    tables.mkdir(parents=True, exist_ok=True)

    records = load_runs(root)
    if records:
        df = pd.DataFrame([flatten(r) for r in records])
    else:
        df = load_cached_runs(out, root)
    df.to_csv(out / "runs.csv", index=False)

    grouped = (df.groupby(GROUP_COLS, dropna=False)
               .apply(summarize_group, include_groups=False)
               .reset_index())
    grouped.to_csv(out / "groups.csv", index=False)

    # ---------------- reliability --------------------------------------
    rel_cols = ["dir", "bot", "mode", "scenario", "tag", "tls",
                "http_protocol", "webhook_engine_label", "webhook_ack_mode",
                "file_op", "file_size_bytes", "file_mode", "rate_limit_mode",
                "updates", "send_count", "warmup", "runs_total", "runs_valid",
                "valid_fraction", "oom_runs", "early_exit_runs",
                "timed_out_runs", "unstable", "invalid_reasons"]
    reliability = grouped[rel_cols].sort_values(
        ["scenario", "bot", "webhook_engine_label", "file_op",
         "file_size_bytes", "file_mode", "rate_limit_mode"])
    save_table(reliability, tables / "reliability")

    # ---------------- w1 / w2 -----------------------------------------
    w12 = grouped[(grouped["scenario"].isin(["w1", "w2"]))
                  & (grouped["runs_valid"] > 0)].copy()
    if not w12.empty:
        w12["group_label"] = (w12["bot"].astype(str) + "\n"
                              + w12["webhook_engine_label"].astype(str))
        w12["series"] = w12["scenario"]
        plot_grouped_bars(
            w12,
            [{"metric": "throughput_window",
              "ylabel": "Throughput, events / s",
              "title": "Webhook throughput (median, IQR)"}],
            "w1/w2 webhook throughput: libraries and web engines",
            plots / "w1_w2_webhook_throughput",
            group_col="group_label", series_col="series",
            series_order=["w1", "w2"],
            series_labels={"w1": "w1 async ack", "w2": "w2 reply ack"},
            figsize=(max(8.0, 1.1 * w12["group_label"].nunique()), 5.0),
        )
        w2 = w12[w12["scenario"] == "w2"].copy()
        if not w2.empty:
            w2["series"] = w2["webhook_ack_mode"]
            plot_grouped_bars(
                w2,
                [{"metric": "ack_p95_ms",
                  "ylabel": "Webhook ACK p95, ms",
                  "title": "w2 webhook ACK latency p95 (median, IQR)"}],
                "w2 webhook ACK latency: libraries and web engines",
                plots / "w2_ack_latency_p95",
                group_col="group_label", series_col="series",
                series_order=sorted(w2["series"].unique()),
                figsize=(max(8.0, 1.1 * w2["group_label"].nunique()), 5.0),
            )
        w12_cols = ["bot", "webhook_engine_label", "webhook_ack_mode",
                    "scenario", "webhook_concurrency", "updates", "warmup",
                    "runs_valid", "runs_total", "throughput_window_median",
                    "throughput_window_cv", "ack_p95_ms_median",
                    "webhook_ack_ok_median", "webhook_errors_median",
                    "lost_median", "duplicates_median", "unstable"]
        save_table(w12[w12_cols].sort_values(
            ["scenario", "bot", "webhook_engine_label"]), tables / "w1_w2")

    # ---------------- w3 ------------------------------------------------
    w3 = grouped[(grouped["scenario"] == "w3")
                 & (grouped["runs_valid"] > 0)].copy()
    if not w3.empty:
        w3["transport"] = w3.apply(transport_label, axis=1)
        w3["group_label"] = w3["bot"].astype(str) + "\n" + w3["transport"]
        w3["series"] = w3.apply(w3_series, axis=1)
        w3_series_order = [
            "delay 0 ms, conc 64",
            "delay 0 ms, conc 5",
            "delay 30 ms, conc 64",
            "delay 30 ms, conc 5",
        ]
        plot_grouped_bars(
            w3,
            [{"metric": "throughput_window",
              "ylabel": "Throughput, messages / s",
              "title": "w3 throughput (median, IQR)"}],
            "w3 TLS/H2 throughput: HTTP/1.1 vs HTTPS/1.1 vs HTTPS/H2, "
            "concurrency 5 vs 64",
            plots / "w3_tls_h2_throughput",
            group_col="group_label", series_col="series",
            series_order=w3_series_order,
            series_labels={name: name for name in w3_series_order},
            figsize=(max(8.0, 1.1 * w3["group_label"].nunique()), 5.2),
        )
        w3_cols = ["bot", "http_protocol", "tls", "transport",
                   "mock_send_delay_ms", "send_count", "concurrency",
                   "runs_valid", "runs_total", "throughput_window_median",
                   "throughput_window_cv", "http_h1_median", "http_h2_median",
                   "tls_handshakes_median", "unstable"]
        save_table(w3[w3_cols].sort_values(
            ["bot", "transport", "mock_send_delay_ms", "concurrency"]),
            tables / "w3")

    # ---------------- w4 ------------------------------------------------
    w4 = grouped[(grouped["scenario"] == "w4")
                 & (grouped["runs_valid"] > 0)].copy()
    if not w4.empty:
        w4["size_label"] = w4["file_size_bytes"].map(size_label)
        w4["xmx_label"] = w4["xmx_mib"].map(
            lambda v: f"Xmx{int(v)}m" if v else "Xmx?")
        w4["group_label"] = (w4["size_label"].astype(str) + "\n"
                             + w4["file_op"].astype(str) + " "
                             + w4["xmx_label"].astype(str))
        w4["series"] = w4["file_mode"]
        plot_grouped_bars(
            w4,
            [{"metric": "throughput_window",
              "ylabel": "Throughput, events / s",
              "title": "w4 file throughput (median, IQR)"}],
            "w4 files: 100 KB / 5 MB / 20 MB, stream vs bytes",
            plots / "w4_files_throughput",
            group_col="group_label", series_col="series",
            series_order=["stream", "bytes"],
            series_labels={"stream": "stream", "bytes": "bytes"},
            figsize=(max(8.4, 1.15 * w4["group_label"].nunique()), 5.4),
        )
        plot_grouped_bars(
            w4,
            [{"metric": "gc_log_pause_ms",
              "ylabel": "GC pause time, ms (total)",
              "title": "GC pause time (median, IQR)"},
             {"metric": "heap_mib",
              "ylabel": "Peak heap, MiB",
              "title": "Peak heap (median, IQR)"}],
            "w4 files: GC and memory, stream vs bytes",
            plots / "w4_files_gc_memory",
            group_col="group_label", series_col="series",
            series_order=["stream", "bytes"],
            series_labels={"stream": "stream", "bytes": "bytes"},
            figsize=(max(8.4, 1.15 * w4["group_label"].nunique()), 4.8),
        )
        w4_cols = ["bot", "file_op", "file_size_bytes", "file_mode",
                   "xmx_mib", "updates", "runs_valid", "runs_total",
                   "throughput_window_median", "throughput_window_cv",
                   "gc_ms_per_1k_events_median", "gc_log_pause_ms_median",
                   "gc_log_pauses_median", "heap_mib_median",
                   "rss_mib_median", "bytes_downloaded_median",
                   "bytes_uploaded_median", "unstable"]
        save_table(w4[w4_cols].sort_values(
            ["file_op", "file_size_bytes", "file_mode", "bot", "xmx_mib"]),
            tables / "w4")

    # ---------------- w5 ------------------------------------------------
    w5 = grouped[(grouped["scenario"] == "w5")
                 & (grouped["runs_valid"] > 0)].copy()
    if not w5.empty:
        plot_w5(w5, plots / "w5_429_strategies")
        w5_cols = ["bot", "rate_limit_mode", "rate_global", "rate_per_chat",
                   "rate_limit_global_mock", "rate_limit_per_chat_mock",
                   "rate_limit_burst", "retry_after_sec", "send_count",
                   "runs_valid", "runs_total",
                   "wall_ms_median", "send_duration_ms_median",
                   "send_messages_median", "send_attempts_median",
                   "rate_limited_429_median", "retries_total_median",
                   "loss_median", "errors_median", "unstable"]
        save_table(w5[w5_cols].sort_values(
            ["rate_limit_mode", "bot"]), tables / "w5")

    # ---------------- CLAIMS.md -----------------------------------------
    claims = []

    def add_claim(claim, value, part):
        if part.empty:
            return
        row = part.iloc[0]
        prefix = Path(row["dir"]).name.rsplit("-", 1)[0]
        claims.append({
            "claim": claim,
            "value": value,
            "valid": f"{int(row['runs_valid'])}/{int(row['runs_total'])}",
            "runs_glob": f"{root.name}/{prefix}-*",
        })

    for _, row in rows_or_empty(w12):
        add_claim(
            f"{row['scenario']} {row['bot']}/{row['webhook_engine_label']} "
            f"ack={row['webhook_ack_mode']} throughput",
            f"{row['throughput_window_median']:.1f} events/s",
            w12[(w12["scenario"] == row["scenario"])
                & (w12["bot"] == row["bot"])
                & (w12["webhook_engine_label"] == row["webhook_engine_label"])
                & (w12["webhook_ack_mode"] == row["webhook_ack_mode"])])
        if row["scenario"] == "w2":
            add_claim(
                f"w2 {row['bot']}/{row['webhook_engine_label']} ack p95",
                f"{row['ack_p95_ms_median']:.3f} ms",
                w12[(w12["scenario"] == "w2")
                    & (w12["bot"] == row["bot"])
                    & (w12["webhook_engine_label"] == row["webhook_engine_label"])
                    & (w12["webhook_ack_mode"] == row["webhook_ack_mode"])])
    for _, row in rows_or_empty(w3):
        add_claim(
            f"w3 {row['bot']} {row['transport']} "
            f"delay={row['mock_send_delay_ms']} ms conc={int(row['concurrency'])} throughput",
            f"{row['throughput_window_median']:.1f} messages/s",
            w3[(w3["bot"] == row["bot"])
               & (w3["transport"] == row["transport"])
               & (w3["mock_send_delay_ms"] == row["mock_send_delay_ms"])
               & (w3["concurrency"] == row["concurrency"])])
        add_claim(
            f"w3 {row['bot']} {row['transport']} "
            f"delay={row['mock_send_delay_ms']} ms conc={int(row['concurrency'])} HTTP versions",
            f"h1={int(row['http_h1_median'])} h2={int(row['http_h2_median'])}",
            w3[(w3["bot"] == row["bot"])
               & (w3["transport"] == row["transport"])
               & (w3["mock_send_delay_ms"] == row["mock_send_delay_ms"])
               & (w3["concurrency"] == row["concurrency"])])
    for _, row in rows_or_empty(w4):
        add_claim(
            f"w4 {row['bot']} {row['file_op']} {size_label(row['file_size_bytes'])} "
            f"{row['file_mode']} Xmx{int(row['xmx_mib'])}m throughput",
            f"{row['throughput_window_median']:.1f} events/s",
            w4[(w4["bot"] == row["bot"])
               & (w4["file_op"] == row["file_op"])
               & (w4["file_size_bytes"] == row["file_size_bytes"])
               & (w4["file_mode"] == row["file_mode"])
               & (w4["xmx_mib"] == row["xmx_mib"])])
        add_claim(
            f"w4 {row['bot']} {row['file_op']} {size_label(row['file_size_bytes'])} "
            f"{row['file_mode']} Xmx{int(row['xmx_mib'])}m GC",
            f"GC pause {row['gc_log_pause_ms_median']:.1f} ms total, "
            f"heap {row['heap_mib_median']:.0f} MiB",
            w4[(w4["bot"] == row["bot"])
               & (w4["file_op"] == row["file_op"])
               & (w4["file_size_bytes"] == row["file_size_bytes"])
               & (w4["file_mode"] == row["file_mode"])
               & (w4["xmx_mib"] == row["xmx_mib"])])
    for _, row in rows_or_empty(w5):
        add_claim(
            f"w5 {row['bot']} {row['rate_limit_mode']} delivery time",
            f"{row['send_duration_ms_median']:.0f} ms, "
            f"delivered {row['send_messages_median']:.0f}/{row['send_count']:.0f}",
            w5[(w5["bot"] == row["bot"])
               & (w5["rate_limit_mode"] == row["rate_limit_mode"])])
        add_claim(
            f"w5 {row['bot']} {row['rate_limit_mode']} 429 responses",
            f"{row['rate_limited_429_median']:.0f}",
            w5[(w5["bot"] == row["bot"])
               & (w5["rate_limit_mode"] == row["rate_limit_mode"])])

    total_runs = int(reliability["runs_total"].sum())
    total_valid = int(reliability["runs_valid"].sum())
    claims.append({
        "claim": "overall valid fraction",
        "value": f"{total_valid}/{total_runs} ({total_valid / total_runs:.1%})",
        "valid": f"{total_valid}/{total_runs}",
        "runs_glob": f"{root.name}/*",
    })

    claims_df = pd.DataFrame(claims).drop_duplicates()
    save_table(claims_df, tables / "claims")
    lines = ["# CLAIMS", "",
             f"Source: `{root}`", "",
             "Every number below is taken from the listed run directories; "
             "`runs_glob` is relative to the results root.", "",
             "Groups whose throughput or wall-time CV exceeds 10% are marked "
             "`unstable` in `summary.md`; their medians are still reported "
             "but should be treated as noisy.", "",
             to_markdown(claims_df), ""]
    (out / "CLAIMS.md").write_text("\n".join(lines))

    # ---------------- summary.md ----------------------------------------
    summary = ["# Summary", "", f"Source: `{root}`", "",
               f"- runs: {total_runs}",
               f"- valid: {total_valid} ({total_valid / total_runs:.1%})",
               f"- groups: {len(grouped)}", ""]
    for scenario in ["w1", "w2", "w3", "w4", "w5"]:
        part = grouped[(grouped["scenario"] == scenario)]
        if part.empty:
            continue
        summary.append(f"## {scenario}")
        summary.append("")
        summary.append(f"- groups: {len(part)}")
        summary.append(f"- runs: {int(part['runs_total'].sum())}")
        summary.append(f"- valid: {int(part['runs_valid'].sum())}")
        summary.append("")
        if scenario in ("w1", "w2"):
            cols = ["scenario", "bot", "webhook_engine_label",
                    "webhook_ack_mode", "updates", "runs_valid", "runs_total",
                    "throughput_window_median", "throughput_window_cv",
                    "ack_p95_ms_median", "webhook_ack_ok_median",
                    "lost_median", "duplicates_median", "unstable"]
            summary.append(to_markdown(part[cols].sort_values(
                ["scenario", "bot", "webhook_engine_label"])))
        elif scenario == "w3":
            part = part.copy()
            part["transport"] = part.apply(transport_label, axis=1)
            cols = ["bot", "transport", "mock_send_delay_ms", "concurrency",
                    "send_count", "runs_valid", "runs_total",
                    "throughput_window_median", "throughput_window_cv",
                    "http_h1_median", "http_h2_median", "unstable"]
            summary.append(to_markdown(part[cols].sort_values(
                ["bot", "transport", "mock_send_delay_ms", "concurrency"])))
        elif scenario == "w4":
            cols = ["bot", "file_op", "file_size_bytes", "file_mode",
                    "xmx_mib", "updates", "runs_valid", "runs_total",
                    "throughput_window_median", "throughput_window_cv",
                    "gc_log_pause_ms_median", "heap_mib_median", "unstable"]
            summary.append(to_markdown(part[cols].sort_values(
                ["file_op", "file_size_bytes", "file_mode", "bot", "xmx_mib"])))
        elif scenario == "w5":
            cols = ["bot", "rate_limit_mode", "send_count", "runs_valid",
                    "runs_total", "send_duration_ms_median",
                    "send_duration_ms_cv", "send_messages_median",
                    "rate_limited_429_median", "loss_median", "unstable"]
            summary.append(to_markdown(part[cols].sort_values(
                ["rate_limit_mode", "bot"])))
    unstable = grouped[grouped["unstable"]].copy()
    if not unstable.empty:
        unstable["tag"] = unstable["tag"].fillna("")
        summary.extend([
            "## Stability (CV > 10%)",
            "",
            "The following groups exceed 10% CV in throughput or wall time. "
            "Their medians above are still reported, but the spread is large "
            "and any comparison involving them should be qualified.",
            "",
            to_markdown(unstable[[
                "scenario", "bot", "tag", "webhook_engine_label",
                "runs_valid", "runs_total", "throughput_window_cv",
                "wall_ms_cv"]].sort_values(["scenario", "bot"])),
        ])
    summary.extend([
        "## Plots",
        "",
        "- `plots/w1_w2_webhook_throughput.{pdf,eps,svg,png}`",
        "- `plots/w2_ack_latency_p95.{pdf,eps,svg,png}`",
        "- `plots/w3_tls_h2_throughput.{pdf,eps,svg,png}`",
        "- `plots/w4_files_throughput.{pdf,eps,svg,png}`",
        "- `plots/w4_files_gc_memory.{pdf,eps,svg,png}`",
        "- `plots/w5_429_strategies.{pdf,eps,svg,png}`",
        "",
        "Tables are in `tables/`; every claim is in `CLAIMS.md`.",
        "",
    ])
    (out / "summary.md").write_text("\n".join(summary))

    print(f"Wrote analysis to {out} ({len(df)} runs, {len(grouped)} groups)")


if __name__ == "__main__":
    main()
