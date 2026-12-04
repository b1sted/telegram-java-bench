#!/usr/bin/env python3
"""Stage-3 analysis: plots, tables and CLAIMS.md for one results directory.

Reads runner run.json files, uses only valid runs for performance statistics,
and writes PNG/SVG plots plus CSV/Markdown tables under analysis/.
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
    "bot", "mode", "scenario", "threads", "concurrency", "db_pool",
    "delay_ms", "updates", "warmup", "send_mode", "mock_send_delay_ms",
    "send_count", "tag", "telebof_num_threads",
]
PERF_COLS = [
    "throughput_window", "cpu_us_per_event", "gc_ms_per_1k_events",
    "gc_count", "gc_time_ms", "alloc_bytes_per_event", "wall_ms",
    "heap_mib", "rss_mib", "send_duration_ms", "bot_opened", "max_in_flight",
]


def load_runs(root: Path) -> list[dict]:
    records = []
    for path in sorted(root.glob("*/run.json")):
        record = json.loads(path.read_text())
        record["_dir"] = str(path.parent)
        records.append(record)
    return records


def flatten(record: dict) -> dict:
    e = record["entry"]
    m = record.get("metrics", {})
    s = record.get("stats", {})
    counts = s.get("counts", {})
    conns = s.get("connections", {})
    times = s.get("time", {})
    return {
        "dir": record["_dir"],
        "valid": bool(record.get("valid")),
        "oom": bool(record.get("oom")),
        "status": record.get("status", ""),
        "early_exit": bool(record.get("early_exit")),
        "bot": e.get("bot"),
        "mode": e.get("mode"),
        "scenario": e.get("scenario"),
        "threads": str(e.get("threads")),
        "concurrency": int(e.get("concurrency", 0) or 0),
        "db_pool": int(e.get("db_pool", 0) or 0),
        "delay_ms": int(e.get("db_delay", 0) or 0),
        "updates": int(e.get("updates", 0) or 0),
        "warmup": int(e.get("warmup", 0) or 0),
        "send_mode": e.get("send_mode", ""),
        "mock_send_delay_ms": int(e.get("mock_send_delay_ms", 0) or 0),
        "send_count": int(e.get("send_count", 0) or 0),
        "tag": e.get("tag", "") or "",
        "telebof_num_threads": ("" if e.get("telebof_num_threads") is None
                                else str(e.get("telebof_num_threads"))),
        "jdk": e.get("jdk") or "",
        "throughput_window": m.get("throughput_window"),
        "cpu_us_per_event": m.get("cpu_us_per_event"),
        "gc_ms_per_1k_events": m.get("gc_ms_per_1k_events"),
        "alloc_bytes_per_event": m.get("alloc_bytes_per_event"),
        "events_in_window": m.get("events_in_window"),
        "sends_in_window": m.get("sends_in_window"),
        "wall_ms": m.get("wall_ms"),
        "heap_mib": (m.get("heap_peak_bytes") or 0) / 1048576.0,
        "rss_mib": (m.get("rss_peak_bytes") or 0) / 1048576.0,
        "gc_count": m.get("gc_count"),
        "gc_time_ms": m.get("gc_time_ms"),
        "send_duration_ms": times.get("send_duration_ms"),
        "bot_opened": conns.get("bot_opened"),
        "max_in_flight": conns.get("max_in_flight"),
        "lost": counts.get("lost"),
        "duplicates": counts.get("duplicates"),
        "send_messages": counts.get("send_messages"),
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
    return pd.Series(out)


def bar_metric(df: pd.DataFrame, metric: str, title: str, ylabel: str,
               out_base: Path, rotate: int = 0) -> None:
    if df.empty:
        return
    df = df.reset_index(drop=True)
    values = df[f"{metric}_median"].to_numpy(dtype=float)
    low = values - df[f"{metric}_q25"].to_numpy(dtype=float)
    high = df[f"{metric}_q75"].to_numpy(dtype=float) - values
    low = np.maximum(low, 0)
    high = np.maximum(high, 0)
    fig, ax = plt.subplots(figsize=(max(9, 1.0 * len(df)), 5.4))
    x = np.arange(len(df))
    colors = ["#c0392b" if u else "#2e86c1" for u in df["unstable"]]
    ax.bar(x, values, yerr=[low, high], capsize=3, color=colors, alpha=0.85)
    labels = []
    for _, row in df.iterrows():
        label = str(row["label"])
        if row["unstable"]:
            label += " *"
        labels.append(label)
    if not rotate and labels and max(len(label) for label in labels) > 12:
        rotate = 20
    ax.set_xticks(x)
    ax.set_xticklabels(labels, rotation=rotate, ha="right" if rotate else "center")
    ax.set_ylabel(ylabel)
    ax.set_title(title)
    ax.grid(axis="y", alpha=0.3)
    if any(df["unstable"]):
        ax.text(0.99, 0.99, "* CV > 10%", transform=ax.transAxes,
                ha="right", va="top", fontsize=8)
    fig.tight_layout()
    out_base.parent.mkdir(parents=True, exist_ok=True)
    fig.savefig(out_base.with_suffix(".png"), dpi=160)
    fig.savefig(out_base.with_suffix(".svg"))
    plt.close(fig)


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
            if isinstance(val, float):
                if math.isnan(val):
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


def label_s1(df: pd.DataFrame, scenario: str) -> pd.DataFrame:
    df = df.copy()
    labels = []
    for _, row in df.iterrows():
        bot = row["bot"]
        if bot == "telebof":
            bot = f"telebof tt{row['telebof_num_threads']}"
        if scenario == "s1a":
            phase = "cold" if row["warmup"] == 0 else f"warm {row['warmup']}"
        else:
            phase = f"N={row['updates']}"
        labels.append(f"{bot}\n{phase}")
    df["label"] = labels
    return df


def main() -> None:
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
    if not records:
        raise SystemExit(f"no run.json under {root}")
    df = pd.DataFrame([flatten(r) for r in records])
    df.to_csv(out / "runs.csv", index=False)

    grouped = (df.groupby(GROUP_COLS, dropna=False)
               .apply(summarize_group, include_groups=False)
               .reset_index())
    grouped.to_csv(out / "groups.csv", index=False)

    # ---------------- reliability --------------------------------------
    rel_cols = ["dir", "bot", "mode", "scenario", "threads", "updates", "warmup",
                "send_mode", "mock_send_delay_ms", "send_count", "tag",
                "telebof_num_threads", "runs_total", "runs_valid",
                "valid_fraction", "oom_runs", "early_exit_runs", "unstable"]
    reliability = grouped[rel_cols].sort_values(
        ["scenario", "bot", "mode", "updates", "warmup", "tag"])
    save_table(reliability, tables / "reliability")
    telebof_rel = reliability[reliability["bot"] == "telebof"]
    save_table(telebof_rel, tables / "telebof_reliability")

    # ---------------- s1a / s1b ---------------------------------------
    s1a = grouped[(grouped["scenario"] == "s1a")
                  & (grouped["mode"] == "naive")
                  & (grouped["tag"] == "")].copy()
    s1a = label_s1(s1a, "s1a")
    s1a = s1a[s1a["runs_valid"] > 0].sort_values(["bot", "warmup"])
    bar_metric(s1a, "throughput_window",
               "s1a: throughput_window, cold vs warm (median, IQR)",
               "events / s", plots / "s1a_throughput")
    bar_metric(s1a, "cpu_us_per_event",
               "s1a: cpu_us_per_event, cold vs warm (median, IQR)",
               "CPU us / event", plots / "s1a_cpu")

    s1b = grouped[(grouped["scenario"] == "s1b")
                  & (grouped["mode"] == "naive")
                  & (grouped["tag"] == "")].copy()
    s1b = label_s1(s1b, "s1b")
    s1b = s1b[s1b["runs_valid"] > 0].sort_values(
        ["bot", "updates", "telebof_num_threads"])
    bar_metric(s1b, "throughput_window",
               "s1b: throughput_window by N (median, IQR)",
               "events / s", plots / "s1b_throughput")
    bar_metric(s1b, "cpu_us_per_event",
               "s1b: cpu_us_per_event by N (median, IQR)",
               "CPU us / event", plots / "s1b_cpu")

    memory_cols = ["bot", "mode", "scenario", "updates", "warmup", "tag",
                   "telebof_num_threads", "runs_valid", "runs_total",
                   "oom_runs", "early_exit_runs", "heap_mib_median",
                   "rss_mib_median", "gc_count_median", "gc_time_ms_median",
                   "gc_ms_per_1k_events_median", "alloc_bytes_per_event_median"]
    memory = grouped[(grouped["scenario"].isin(["s1a", "s1b"]))
                     & (grouped["tag"] == "")
                     & (grouped["runs_valid"] > 0)][memory_cols]
    memory = memory.sort_values(["scenario", "bot", "updates", "warmup",
                                 "telebof_num_threads"])
    save_table(memory, tables / "s1_memory")

    mem256_cols = ["bot", "mode", "scenario", "updates", "send_mode",
                   "mock_send_delay_ms", "send_count", "runs_valid",
                   "runs_total", "oom_runs", "early_exit_runs",
                   "heap_mib_median", "rss_mib_median", "gc_count_median",
                   "gc_time_ms_median", "alloc_bytes_per_event_median"]
    mem256 = grouped[grouped["tag"] == "mem256"][mem256_cols]
    save_table(mem256.sort_values(["scenario", "bot"]), tables / "mem256")

    # ---------------- s2 ------------------------------------------------
    s2 = grouped[(grouped["scenario"] == "s2") & (grouped["tag"] == "")].copy()
    s2_tuned = s2[(s2["mode"] == "tuned") & (s2["db_pool"] != 20)
                  & (s2["runs_valid"] > 0)].copy()
    s2_tuned["x"] = s2_tuned["threads"].map(
        lambda t: 220.0 if t == "virtual" else float(t))
    fig, ax = plt.subplots(figsize=(8.5, 5.4))
    for bot, part in s2_tuned.groupby("bot"):
        part = part.sort_values("x")
        ax.plot(part["x"], part["throughput_window_median"], marker="o",
                label=bot)
        for _, row in part.iterrows():
            if row["threads"] == "virtual":
                ax.annotate("virtual", (row["x"], row["throughput_window_median"]),
                            textcoords="offset points", xytext=(4, 6), fontsize=8)
    xs = np.array([1, 10, 50, 200], dtype=float)
    ax.plot(xs, xs / 0.05, "k--", linewidth=1.2, label="ideal THREADS/0.05")
    ax.axhline(20, color="gray", linestyle=":", linewidth=1)
    ax.text(1.05, 21, "naive 1 thread ≈20/s", fontsize=8, color="gray")
    ax.set_xscale("log")
    ax.set_yscale("log")
    ax.set_xlabel("THREADS (virtual shown at 220)")
    ax.set_ylabel("throughput_window, events / s")
    ax.set_title("s2 tuned: throughput vs THREADS (DB_DELAY_MS=50)")
    ax.grid(True, which="both", alpha=0.3)
    ax.legend(fontsize=8)
    fig.tight_layout()
    fig.savefig(plots / "s2_throughput_vs_threads.png", dpi=160)
    fig.savefig(plots / "s2_throughput_vs_threads.svg")
    plt.close(fig)

    s2_pool = s2[(s2["db_pool"] == 20) & (s2["runs_valid"] > 0)].copy()
    if not s2_pool.empty:
        s2_pool["label"] = s2_pool["bot"] + "\n" + s2_pool["threads"]
        s2_pool = s2_pool.sort_values(["bot", "threads"])
        bar_metric(s2_pool, "throughput_window",
                   "s2 tuned, DB_POOL=20 (median, IQR)",
                   "events / s", plots / "s2_db_pool20", rotate=30)
        # ideal line for DB_POOL=20 / 50 ms
        fig, ax = plt.subplots(figsize=(8, 4.8))
        x = np.arange(len(s2_pool))
        ax.bar(x, s2_pool["throughput_window_median"], color="#2e86c1", alpha=0.85)
        ax.axhline(20 / 0.05, color="k", linestyle="--",
                   label="ideal DB_POOL/0.05 = 400/s")
        ax.set_xticks(x)
        ax.set_xticklabels(s2_pool["label"], rotation=30, ha="right")
        ax.set_ylabel("events / s")
        ax.set_title("s2 tuned, DB_POOL=20")
        ax.grid(axis="y", alpha=0.3)
        ax.legend(fontsize=8)
        fig.tight_layout()
        fig.savefig(plots / "s2_db_pool20_ideal.png", dpi=160)
        fig.savefig(plots / "s2_db_pool20_ideal.svg")
        plt.close(fig)
    s2_cols = ["bot", "mode", "threads", "concurrency", "db_pool", "updates",
               "warmup", "runs_valid", "runs_total", "throughput_window_median",
               "throughput_window_cv", "cpu_us_per_event_median",
               "alloc_bytes_per_event_median", "unstable"]
    save_table(s2[s2_cols].sort_values(["mode", "bot", "threads", "db_pool"]),
               tables / "s2")

    # ---------------- s3 ------------------------------------------------
    s3 = grouped[(grouped["scenario"] == "s3") & (grouped["tag"] == "")].copy()
    s3["label"] = (s3["bot"] + "/" + s3["mode"] + "/" +
                   np.where(s3["mode"] == "tuned",
                            "c" + s3["concurrency"].astype(str),
                            s3["send_mode"].astype(str)))
    s3_perf = s3[s3["runs_valid"] > 0].copy()
    s3_cols = ["bot", "mode", "threads", "concurrency", "send_mode",
               "mock_send_delay_ms", "send_count", "runs_valid", "runs_total",
               "send_duration_ms_median", "throughput_window_median",
               "bot_opened_median", "max_in_flight_median", "unstable"]
    save_table(s3[s3_cols].sort_values(["bot", "mode", "concurrency",
                                        "mock_send_delay_ms"]),
               tables / "s3")

    # time at delay 0/30 for sync, async naive, tuned c64
    s3_time = s3_perf[(s3_perf["mode"] == "naive")
                      | ((s3_perf["mode"] == "tuned")
                         & (s3_perf["concurrency"] == 64))].copy()
    if not s3_time.empty:
        fig, ax = plt.subplots(figsize=(max(8, 1.1 * len(s3_time)), 5.4))
        delays = sorted(s3_time["mock_send_delay_ms"].unique())
        width = 0.8 / max(1, len(delays))
        labels = sorted(s3_time["label"].unique())
        x = np.arange(len(labels))
        for i, delay in enumerate(delays):
            part = s3_time[s3_time["mock_send_delay_ms"] == delay].set_index("label")
            vals = [part.loc[l, "send_duration_ms_median"] if l in part.index else 0
                    for l in labels]
            ax.bar(x + i * width, vals, width=width, label=f"delay {delay} ms")
        ax.set_xticks(x + width * (len(delays) - 1) / 2)
        ax.set_xticklabels(labels, rotation=35, ha="right")
        ax.set_ylabel("send duration, ms (mock)")
        ax.set_title("s3: broadcast time, sync/async naive and tuned c64")
        ax.grid(axis="y", alpha=0.3)
        ax.legend(fontsize=8)
        fig.tight_layout()
        fig.savefig(plots / "s3_time_by_delay.png", dpi=160)
        fig.savefig(plots / "s3_time_by_delay.svg")
        plt.close(fig)

    # tuned d30: time vs concurrency + ideal N/conc*delay
    s3_tuned30 = s3_perf[(s3_perf["mode"] == "tuned")
                         & (s3_perf["mock_send_delay_ms"] == 30)].copy()
    if not s3_tuned30.empty:
        fig, ax = plt.subplots(figsize=(8.5, 5.2))
        for bot, part in s3_tuned30.groupby("bot"):
            part = part.sort_values("concurrency")
            ax.plot(part["concurrency"], part["send_duration_ms_median"],
                    marker="o", label=bot)
        conc = np.array([5, 64, 200], dtype=float)
        ideal = 5000.0 / conc * 0.03 * 1000.0  # ms
        ax.plot(conc, ideal, "k--", label="ideal N/CONCURRENCY × 30 ms")
        ax.set_xscale("log")
        ax.set_yscale("log")
        ax.set_xlabel("CONCURRENCY")
        ax.set_ylabel("send duration, ms (mock)")
        ax.set_title("s3 tuned async, delay 30 ms: time vs concurrency")
        ax.grid(True, which="both", alpha=0.3)
        ax.legend(fontsize=8)
        fig.tight_layout()
        fig.savefig(plots / "s3_time_vs_concurrency_d30.png", dpi=160)
        fig.savefig(plots / "s3_time_vs_concurrency_d30.svg")
        plt.close(fig)

    s3_tuned0 = s3_perf[(s3_perf["mode"] == "tuned")
                        & (s3_perf["mock_send_delay_ms"] == 0)].copy()
    if not s3_tuned0.empty:
        fig, ax = plt.subplots(figsize=(8.5, 5.2))
        for bot, part in s3_tuned0.groupby("bot"):
            part = part.sort_values("concurrency")
            ax.plot(part["concurrency"], part["send_duration_ms_median"],
                    marker="o", label=bot)
        ax.set_xscale("log")
        ax.set_yscale("log")
        ax.set_xlabel("CONCURRENCY")
        ax.set_ylabel("send duration, ms (mock)")
        ax.set_title("s3 tuned async, delay 0 ms: time vs concurrency")
        ax.grid(True, which="both", alpha=0.3)
        ax.legend(fontsize=8)
        fig.tight_layout()
        fig.savefig(plots / "s3_time_vs_concurrency_d0.png", dpi=160)
        fig.savefig(plots / "s3_time_vs_concurrency_d0.svg")
        plt.close(fig)

    # connections at delay 0/30
    if not s3_time.empty:
        fig, ax = plt.subplots(figsize=(max(8, 1.1 * len(s3_time)), 5.4))
        labels = sorted(s3_time["label"].unique())
        x = np.arange(len(labels))
        width = 0.8 / max(1, len(delays))
        for i, delay in enumerate(delays):
            part = s3_time[s3_time["mock_send_delay_ms"] == delay].set_index("label")
            vals = [part.loc[l, "bot_opened_median"] if l in part.index else 0
                    for l in labels]
            ax.bar(x + i * width, vals, width=width, label=f"delay {delay} ms")
        ax.set_xticks(x + width * (len(delays) - 1) / 2)
        ax.set_xticklabels(labels, rotation=35, ha="right")
        ax.set_ylabel("bot TCP connections opened (median)")
        ax.set_title("s3: TCP connections, sync/async naive and tuned c64")
        ax.grid(axis="y", alpha=0.3)
        ax.legend(fontsize=8)
        fig.tight_layout()
        fig.savefig(plots / "s3_connections_by_delay.png", dpi=160)
        fig.savefig(plots / "s3_connections_by_delay.svg")
        plt.close(fig)

    # plateau table
    plateau = s3_perf[(s3_perf["mock_send_delay_ms"] == 30)
                      & (s3_perf["concurrency"] > 0)
                      & (s3_perf["tag"] == "")].copy()
    if not plateau.empty:
        plateau["ideal_tput"] = plateau["concurrency"] / 0.03
        plateau["ratio"] = plateau["throughput_window_median"] / plateau["ideal_tput"]
        plateau["ramp_limited"] = plateau["ratio"] < 0.8
        pcols = ["bot", "mode", "concurrency", "throughput_window_median",
                 "ideal_tput", "ratio", "ramp_limited", "runs_valid", "runs_total"]
        save_table(plateau[pcols].sort_values(["bot", "concurrency"]),
                   tables / "s3_plateau")

    # ---------------- Telebof valid fraction vs N -----------------------
    t = reliability[(reliability["bot"] == "telebof")
                    & (reliability["scenario"] == "s1b")
                    & (reliability["tag"] == "")].copy()
    if not t.empty:
        t["label"] = ("N=" + t["updates"].astype(str) +
                      " tt" + t["telebof_num_threads"].astype(str))
        t = t.sort_values(["updates", "telebof_num_threads"])
        fig, ax = plt.subplots(figsize=(7.5, 4.8))
        x = np.arange(len(t))
        ax.bar(x, t["valid_fraction"], color="#2e86c1", alpha=0.85)
        for i, row in t.reset_index(drop=True).iterrows():
            ax.text(i, row["valid_fraction"] + 0.02,
                    f"{row['runs_valid']}/{row['runs_total']}",
                    ha="center", fontsize=8)
        ax.set_xticks(x)
        ax.set_xticklabels(t["label"])
        ax.set_ylim(0, 1.1)
        ax.set_ylabel("valid fraction")
        ax.set_title("Telebof s1b: valid fraction vs N")
        ax.grid(axis="y", alpha=0.3)
        fig.tight_layout()
        fig.savefig(plots / "telebof_valid_vs_n.png", dpi=160)
        fig.savefig(plots / "telebof_valid_vs_n.svg")
        plt.close(fig)

    # ---------------- CLAIMS.md -----------------------------------------
    claims = []
    def add_claim(claim, value, part, metric=""):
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

    for _, row in s1a.iterrows():
        add_claim(f"{row['label'].replace(chr(10), ' ')} throughput_window",
                  f"{row['throughput_window_median']:.1f} events/s", s1a[s1a["label"] == row["label"]])
        add_claim(f"{row['label'].replace(chr(10), ' ')} cpu_us_per_event",
                  f"{row['cpu_us_per_event_median']:.2f} us", s1a[s1a["label"] == row["label"]])
    for _, row in s1b.iterrows():
        add_claim(f"{row['label'].replace(chr(10), ' ')} throughput_window",
                  f"{row['throughput_window_median']:.1f} events/s", s1b[s1b["label"] == row["label"]])
        add_claim(f"{row['label'].replace(chr(10), ' ')} valid fraction",
                  f"{row['valid_fraction']:.0%}", s1b[s1b["label"] == row["label"]])
    for _, row in s2_tuned.iterrows():
        add_claim(f"s2 tuned {row['bot']} THREADS={row['threads']}",
                  f"{row['throughput_window_median']:.1f} events/s",
                  s2_tuned[(s2_tuned["bot"] == row["bot"])
                           & (s2_tuned["threads"] == row["threads"])])
    for _, row in s3_perf.iterrows():
        add_claim(f"s3 {row['label']} delay={row['mock_send_delay_ms']} ms send duration",
                  f"{row['send_duration_ms_median']:.1f} ms",
                  s3_perf[(s3_perf["label"] == row["label"])
                          & (s3_perf["mock_send_delay_ms"] == row["mock_send_delay_ms"])])
    for _, row in t.iterrows():
        add_claim(f"Telebof s1b {row['label']} valid fraction",
                  f"{row['valid_fraction']:.0%}",
                  t[t["label"] == row["label"]])
    telebof_s2 = reliability[(reliability["bot"] == "telebof")
                             & (reliability["scenario"] == "s2")]
    if not telebof_s2.empty:
        add_claim("Telebof s2 naive valid fraction",
                  f"{telebof_s2.iloc[0]['valid_fraction']:.0%}", telebof_s2)
    for _, row in plateau.iterrows():
        add_claim(f"s3 plateau {row['bot']} CONCURRENCY={row['concurrency']} d30",
                  f"ratio {row['ratio']:.2f}"
                  + (" (ramp-limited)" if row["ramp_limited"] else ""),
                  plateau[(plateau["bot"] == row["bot"])
                          & (plateau["concurrency"] == row["concurrency"])])
    mem256_groups = grouped[grouped["tag"] == "mem256"]
    for _, row in mem256_groups.iterrows():
        part = mem256_groups[(mem256_groups["bot"] == row["bot"])
                             & (mem256_groups["scenario"] == row["scenario"])]
        if row["runs_valid"] > 0:
            add_claim(f"mem256 {row['bot']} {row['scenario']} alloc_bytes_per_event",
                      f"{row['alloc_bytes_per_event_median']:.0f} B/event", part)
        add_claim(f"mem256 {row['bot']} {row['scenario']} valid fraction",
                  f"{row['valid_fraction']:.0%}", part)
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
             "`runs_glob` is relative to `results/`.", "",
             to_markdown(claims_df), ""]
    (out / "CLAIMS.md").write_text("\n".join(lines))
    print(f"Wrote analysis to {out} ({len(df)} runs, {len(grouped)} groups)")


if __name__ == "__main__":
    main()
