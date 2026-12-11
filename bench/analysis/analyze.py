#!/usr/bin/env python3
"""Stage-3 analysis: academic plots, tables and CLAIMS.md for one results directory.

Reads runner run.json files (falling back to a cached runs.csv when raw runs
are absent), uses only valid runs for performance statistics, and writes
PDF/EPS/SVG/PNG(600 DPI) plots plus CSV/Markdown tables, CLAIMS.md and
summary.md under the output directory (``--out``, by default
``analysis/<lang>``).
"""

from __future__ import annotations

import argparse
import json
import math
from pathlib import Path

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.ticker import NullFormatter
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

# High-contrast academic palette (readable both in color and in grayscale)
BOT_STYLES = {
    "baseline":     {"color": "#444444", "hatch": "",    "marker": "o", "label": "baseline"},
    "pengrad":      {"color": "#1f77b4", "hatch": "///", "marker": "s", "label": "pengrad"},
    "telegrambots": {"color": "#2ca02c", "hatch": "...", "marker": "^", "label": "TelegramBots"},
    "telebof":      {"color": "#d62728", "hatch": "xxx", "marker": "D", "label": "Telebof"},
}
COLOR_COLD = "#1f77b4"
COLOR_WARM = "#d62728"
COLOR_UNSTABLE = "#d62728"
COLOR_DEFAULT = "#1f77b4"

TEXTS = {
    "en": {
        "s1a_tput_title": "Receive-only (50 000 updates): cold start vs warmed up",
        "s1a_cpu_title": "Receive-only: CPU time per update",
        "s1b_tput_title": "Receive + reply: throughput for 5 000 vs 50 000 updates",
        "s1b_cpu_title": "Receive + reply: CPU time per update",
        "tput_updates_ylabel": "Throughput, updates / s",
        "tput_msgs_ylabel": "Throughput, messages / s",
        "cpu_ylabel": "CPU time, µs / update",
        "cold_start": "Cold start",
        "warm_up_5k": "After 5 000 warm-up",
        "s1_phase_cold": "cold",
        "s1_phase_warm": "warm {warmup}",
        "n_5k": "5 000 updates",
        "n_50k": "50 000 updates",
        "s2_title": "Slow handler (50 ms delay): scaling with worker threads",
        "s2_xlabel": "Worker pool threads",
        "s2_ideal": "Ideal: threads / 0.05 s",
        "s2_naive_note": "Out of the box (1 thread) ≈ 20/s",
        "s2_virtual_tick": "Virtual\nthreads",
        "s2_pool_title": "Slow handler with DB pool = 20 (median, IQR)",
        "s2_pool_ideal_title": "Slow handler with DB pool = 20 vs pool ceiling",
        "s2_pool_50": "50 threads",
        "s2_pool_virtual": "Virtual threads",
        "s2_pool_ideal_line": "Ceiling: DB pool / 0.05 = 400/s",
        "s3_time_title": "Broadcast time (5 000 messages): default vs 64 connections",
        "s3_time_ylabel": "Broadcast duration, ms",
        "s3_delay_fmt": "{d} ms delay",
        "s3_d30_title": "Async broadcast (30 ms delay): time vs concurrency",
        "s3_d0_title": "Async broadcast (0 ms delay): time vs concurrency",
        "s3_conc_xlabel": "Max concurrent requests",
        "s3_d30_ideal": "Ideal: N / concurrency × 30 ms",
        "s3_conns_title": "TCP connections opened during broadcast",
        "s3_conns_ylabel": "TCP connections opened (median)",
        "s3_steady_title": "Broadcast (50 000 messages): steady state (median)",
        "s3_sync_cold": "Sync\n(cold start)",
        "s3_sync_warm": "Sync\n(5k warm-up)",
        "s3_async_d0": "Async\n(0 ms delay)",
        "s3_unstable_fmt": "* {bot} ({group}): CV {cv:.1f}%, unstable",
        "telebof_valid_title": "Telebof (receive + reply): fraction of lossless runs",
        "telebof_valid_ylabel": "Valid run fraction",
        "cv_note": "* CV > 10%",
    },
    "ru": {
        "s1a_tput_title": "Чистый приём (50 000 апдейтов): холодный старт и после прогрева",
        "s1a_cpu_title": "Чистый приём: время CPU на один апдейт",
        "s1b_tput_title": "Приём и ответ: скорость для 5 000 и 50 000 апдейтов",
        "s1b_cpu_title": "Приём и ответ: время CPU на один апдейт",
        "tput_updates_ylabel": "Скорость, апдейтов / с",
        "tput_msgs_ylabel": "Скорость, сообщений / с",
        "cpu_ylabel": "Время CPU, мкс / апдейт",
        "cold_start": "Холодный старт",
        "warm_up_5k": "После прогрева (5 000)",
        "s1_phase_cold": "холодный старт",
        "s1_phase_warm": "после прогрева {warmup}",
        "n_5k": "5 000 апдейтов",
        "n_50k": "50 000 апдейтов",
        "s2_title": "Медленный обработчик (задержка 50 мс): масштаб по потокам",
        "s2_xlabel": "Число потоков в пуле обработчика",
        "s2_ideal": "Идеал: потоки / 0,05 с",
        "s2_naive_note": "Из коробки (1 поток) ≈ 20/с",
        "s2_virtual_tick": "Вирт.\nпотоки",
        "s2_pool_title": "Медленный обработчик и пул БД на 20 коннектов (медиана, IQR)",
        "s2_pool_ideal_title": "Ограничение пулом БД на 20 коннектов против потолка 400/с",
        "s2_pool_50": "50 потоков",
        "s2_pool_virtual": "Виртуальные потоки",
        "s2_pool_ideal_line": "Потолок: 20 / 0,05 с = 400/с",
        "s3_time_title": "Время рассылки (5 000 сообщений): штатно и 64 соединения",
        "s3_time_ylabel": "Время рассылки, мс",
        "s3_delay_fmt": "задержка {d} мс",
        "s3_d30_title": "Асинхронная рассылка (задержка 30 мс): время от лимита соединений",
        "s3_d0_title": "Асинхронная рассылка (задержка 0 мс): время от лимита соединений",
        "s3_conc_xlabel": "Лимит одновременных запросов",
        "s3_d30_ideal": "Идеал: N / лимит × 30 мс",
        "s3_conns_title": "Открытые TCP-соединения во время рассылки",
        "s3_conns_ylabel": "Открыто TCP-соединений (медиана)",
        "s3_steady_title": "Массовая рассылка (50 000 сообщений): устоявшийся режим (медиана)",
        "s3_sync_cold": "Синхронно\n(с нуля)",
        "s3_sync_warm": "Синхронно\n(прогрев 5 000)",
        "s3_async_d0": "Асинхронно\n(задержка 0 мс)",
        "s3_unstable_fmt": "* {bot} ({group}): разброс CV {cv:.1f}% (нестабильно)",
        "telebof_valid_title": "Telebof (приём + ответ): доля прогонов без потерь",
        "telebof_valid_ylabel": "Доля валидных прогонов",
        "cv_note": "* Разброс CV > 10%",
    },
}

# Localized Markdown headers. CSV files keep the canonical English column
# names so the raw data stays stable across languages.
COLUMN_LABELS = {
    "en": {},
    "ru": {
        "dir": "каталог",
        "bot": "библиотека",
        "mode": "режим",
        "scenario": "сценарий",
        "tag": "тег",
        "tls": "TLS",
        "http_protocol": "HTTP-протокол",
        "transport": "транспорт",
        "webhook_engine": "webhook-движок",
        "webhook_engine_label": "webhook-движок",
        "webhook_ack_mode": "режим ACK",
        "webhook_concurrency": "параллелизм webhook",
        "webhook_target_rps": "целевой RPS webhook",
        "webhook_threads": "потоки webhook",
        "threads": "потоки",
        "concurrency": "параллелизм",
        "max_requests_per_host": "макс. запросов на хост",
        "db_pool": "пул БД",
        "delay_ms": "задержка, мс",
        "mock_send_delay_ms": "задержка мока, мс",
        "updates": "апдейты",
        "warmup": "прогрев",
        "send_mode": "режим отправки",
        "send_count": "сообщений",
        "file_op": "операция с файлом",
        "file_size_bytes": "размер файла, Б",
        "file_mode": "режим файла",
        "xmx_mib": "Xmx, МиБ",
        "rate_limit_mode": "режим rate limit",
        "rate_global": "лимит, общий",
        "rate_per_chat": "лимит на чат",
        "rate_limit_global_mock": "лимит мока, общий",
        "rate_limit_per_chat_mock": "лимит мока на чат",
        "rate_limit_burst": "burst",
        "rate_limit_burst_global": "burst, общий",
        "rate_limit_burst_per_chat": "burst на чат",
        "retry_after_sec": "retry_after, с",
        "telebof_num_threads": "потоки Telebof",
        "runs_total": "прогонов",
        "runs_valid": "валидных",
        "valid_fraction": "доля валидных",
        "oom_runs": "OOM-прогонов",
        "early_exit_runs": "ранних выходов",
        "timed_out_runs": "таймаутов",
        "unstable": "нестабильно",
        "invalid_reasons": "причины невалидности",
        "throughput_window_median": "пропускная способность, медиана",
        "throughput_window_cv": "CV пропускной способности",
        "cpu_us_per_event_median": "CPU, мкс/апдейт",
        "wall_ms_median": "время, медиана, мс",
        "wall_ms_cv": "CV времени",
        "send_duration_ms_median": "длительность отправки, медиана, мс",
        "send_duration_ms_cv": "CV длительности отправки",
        "send_messages_median": "доставлено, медиана",
        "send_attempts_median": "попыток отправки, медиана",
        "rate_limited_429_median": "ответов 429, медиана",
        "retries_total_median": "повторов, медиана",
        "loss_median": "потерь, медиана",
        "errors_median": "ошибок, медиана",
        "ack_p95_ms_median": "ACK p95, медиана, мс",
        "webhook_ack_ok_median": "успешных ACK, медиана",
        "webhook_errors_median": "ошибок webhook, медиана",
        "lost_median": "потеряно, медиана",
        "duplicates_median": "дубликатов, медиана",
        "http_h1_median": "HTTP/1.1, медиана",
        "http_h2_median": "HTTP/2, медиана",
        "tls_handshakes_median": "TLS-рукопожатий, медиана",
        "gc_ms_per_1k_events_median": "GC, мс/1k апдейтов",
        "gc_count_median": "GC-сборок, медиана",
        "gc_time_ms_median": "время GC, медиана, мс",
        "gc_log_pause_ms_median": "паузы GC, медиана, мс",
        "gc_log_pauses_median": "пауз GC, медиана",
        "heap_mib_median": "куча, медиана, МиБ",
        "rss_mib_median": "RSS, медиана, МиБ",
        "alloc_bytes_per_event_median": "аллокации, Б/апдейт",
        "bytes_downloaded_median": "скачано, медиана, Б",
        "bytes_uploaded_median": "отправлено, медиана, Б",
        "max_in_flight_median": "макс. в полёте, медиана",
        "bot_opened_median": "открыто ботов, медиана",
        "ideal_tput": "идеальная пропускная способность",
        "ratio": "отношение",
        "ramp_limited": "ограничено разгоном",
        "claim": "утверждение",
        "value": "значение",
        "valid": "валидных",
        "runs_glob": "runs_glob",
    },
}

DOC_TEXTS = {
    "en": {
        "empty_table": "_(empty)_",
        "claims_title": "# CLAIMS",
        "claims_source": "Source",
        "claims_intro": "Every number below is taken from the listed run "
                        "directories; `runs_glob` is relative to `results/`.",
        "claims_unstable_note": "Groups whose throughput or wall-time CV "
                                "exceeds 10% are marked `unstable` in "
                                "`summary.md`; their medians are still reported "
                                "but should be treated as noisy.",
        "summary_title": "# Summary",
        "summary_runs": "runs",
        "summary_valid": "valid",
        "summary_groups": "groups",
        "summary_stability": "## Stability (CV > 10%)",
        "summary_stability_intro": "The following groups exceed 10% CV in "
                                   "throughput or wall time. Their medians above "
                                   "are still reported, but the spread is large "
                                   "and any comparison involving them should be "
                                   "qualified.",
        "summary_plots": "## Plots",
        "summary_tables_note": "Tables are in `tables/`; every claim is in "
                               "`CLAIMS.md`.",
    },
    "ru": {
        "empty_table": "_(пусто)_",
        "claims_title": "# CLAIMS",
        "claims_source": "Источник",
        "claims_intro": "Все числа ниже взяты из перечисленных каталогов "
                        "прогонов; `runs_glob` указан относительно `results/`.",
        "claims_unstable_note": "Группы, у которых CV пропускной способности "
                                "или времени превышает 10%, помечены как "
                                "`unstable` в `summary.md`; их медианы всё равно "
                                "приведены, но к ним следует относиться как к "
                                "шумным.",
        "summary_title": "# Сводка",
        "summary_runs": "прогонов",
        "summary_valid": "валидных",
        "summary_groups": "групп",
        "summary_stability": "## Стабильность (CV > 10%)",
        "summary_stability_intro": "У перечисленных групп CV пропускной "
                                   "способности или времени превышает 10%. Их "
                                   "медианы выше всё равно приведены, но разброс "
                                   "велик, и любые сравнения с их участием нужно "
                                   "оговаривать.",
        "summary_plots": "## Графики",
        "summary_tables_note": "Таблицы — в `tables/`; все утверждения — в "
                               "`CLAIMS.md`.",
    },
}

CLAIM_TEXTS = {
    "en": {
        "throughput": "{label} throughput_window",
        "cpu": "{label} cpu_us_per_event",
        "valid_fraction": "{label} valid fraction",
        "s2_tuned": "s2 tuned {bot} THREADS={threads}",
        "s3_send": "s3 {label} delay={delay} ms send duration",
        "telebof_s1b": "Telebof s1b {label} valid fraction",
        "telebof_s2": "Telebof s2 naive valid fraction",
        "s3_plateau": "s3 plateau {bot} CONCURRENCY={concurrency} d30",
        "mem_alloc": "mem256 {bot} {scenario} alloc_bytes_per_event",
        "mem_valid": "mem256 {bot} {scenario} valid fraction",
        "overall": "overall valid fraction",
    },
    "ru": {
        "throughput": "{label}: пропускная способность (throughput_window)",
        "cpu": "{label}: время CPU (cpu_us_per_event)",
        "valid_fraction": "{label}: доля валидных прогонов",
        "s2_tuned": "s2 tuned {bot}: THREADS={threads}",
        "s3_send": "s3 {label}, задержка {delay} мс: длительность отправки",
        "telebof_s1b": "Telebof s1b {label}: доля валидных прогонов",
        "telebof_s2": "Telebof s2 naive: доля валидных прогонов",
        "s3_plateau": "s3 plateau {bot}: CONCURRENCY={concurrency}, d30",
        "mem_alloc": "mem256 {bot} {scenario}: alloc_bytes_per_event",
        "mem_valid": "mem256 {bot} {scenario}: доля валидных прогонов",
        "overall": "общая доля валидных прогонов",
    },
}

UNITS = {
    "en": {
        "events_s": "events/s",
        "us": "us",
        "ms": "ms",
        "b_event": "B/event",
        "ratio": "ratio",
        "ramp": " (ramp-limited)",
    },
    "ru": {
        "events_s": "событий/с",
        "us": "мкс",
        "ms": "мс",
        "b_event": "Б/событие",
        "ratio": "коэффициент",
        "ramp": " (ограничено разгоном)",
    },
}


def format_threads_label(tt: str, lang: str, newline: bool = True) -> str:
    sep = "\n" if newline else " "
    if lang == "ru":
        if tt == "1":
            word = "1 поток"
        elif tt in ("2", "1/2"):
            word = f"{tt} потока"
        else:
            word = f"{tt} потоков"
    else:
        word = "1 thread" if tt == "1" else f"{tt} threads"
    return f"({word})" if not newline else f"{sep}({word})"


def setup_academic_style() -> None:
    """Configure styles to match scientific publication standards."""
    plt.rcParams.update(
        {
            "font.family": "serif",
            "font.serif": ["DejaVu Serif", "Liberation Serif", "Times New Roman"],
            "mathtext.fontset": "cm",
            "font.size": 10,
            "axes.labelsize": 11,
            "axes.titlesize": 11,
            "xtick.labelsize": 9.5,
            "ytick.labelsize": 10,
            "legend.fontsize": 9,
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
            "figure.autolayout": True,
        }
    )


def save_academic_figure(fig: plt.Figure, out_base: Path) -> None:
    """Export to every format (PDF, EPS, SVG, PNG at 600 DPI)."""
    out_base.parent.mkdir(parents=True, exist_ok=True)
    for ext in ["pdf", "eps", "svg", "png"]:
        path = out_base.with_suffix(f".{ext}")
        fig.savefig(path, dpi=600 if ext == "png" else None)


def format_val(val: float) -> str:
    if val >= 10_000:
        return f"{val / 1000:.1f}k"
    if val >= 1_000:
        return f"{val:.0f}"
    if val >= 10:
        return f"{val:.1f}"
    return f"{val:.2f}"


def load_runs(root: Path) -> list[dict]:
    records = []
    for path in sorted(root.glob("*/run.json")):
        record = json.loads(path.read_text())
        record["_dir"] = str(path.parent)
        records.append(record)
    return records


def normalize_runs(df: pd.DataFrame) -> pd.DataFrame:
    """Coerce a cached runs.csv back to the shape produced by flatten()."""
    df = df.copy()
    for col in ("valid", "oom", "early_exit"):
        if col in df.columns:
            df[col] = df[col].astype(str).str.lower().isin(("true", "1"))
    for col in ("tag", "send_mode", "jdk", "status", "bot", "mode", "scenario"):
        if col in df.columns:
            df[col] = df[col].fillna("")
    if "threads" in df.columns:
        df["threads"] = df["threads"].map(str)
    if "telebof_num_threads" in df.columns:
        df["telebof_num_threads"] = df["telebof_num_threads"].map(
            lambda v: "" if pd.isna(v)
            else str(int(v)) if float(v).is_integer() else str(v)
        )
    return df


def load_cached_runs(out: Path, root: Path) -> pd.DataFrame:
    """Reuse runs.csv written by an earlier pass when raw run.json files are gone."""
    cached = out / "runs.csv"
    if not cached.exists():
        raise SystemExit(
            f"no run.json under {root} and no cached runs at {cached}"
        )
    df = normalize_runs(pd.read_csv(cached))
    dirs = df.get("dir", pd.Series(dtype=str)).astype(str)
    if not dirs.str.contains(root.name, regex=False).any():
        raise SystemExit(
            f"no run.json under {root}; cached {cached} belongs to another results set"
        )
    print(f"No run.json under {root}; reusing cached {cached}")
    return df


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
               out_base: Path, lang: str, rotate: int = 0) -> None:
    if df.empty:
        return
    df = df.reset_index(drop=True)
    values = df[f"{metric}_median"].to_numpy(dtype=float)
    low = np.maximum(values - df[f"{metric}_q25"].to_numpy(dtype=float), 0.0)
    high = np.maximum(df[f"{metric}_q75"].to_numpy(dtype=float) - values, 0.0)

    fig, ax = plt.subplots(figsize=(max(6.8, 1.05 * len(df)), 4.4))
    x = np.arange(len(df))

    colors = []
    hatches = []
    for _, row in df.iterrows():
        if row["unstable"]:
            colors.append(COLOR_UNSTABLE)
            hatches.append("xxx")
        else:
            style = BOT_STYLES.get(str(row["bot"]), {})
            colors.append(style.get("color", COLOR_DEFAULT))
            hatches.append(style.get("hatch", ""))

    bars = ax.bar(
        x,
        values,
        width=0.56,
        yerr=[low, high],
        capsize=4,
        color=colors,
        edgecolor="#000000",
        linewidth=0.8,
        error_kw={"elinewidth": 1.0, "ecolor": "#000000"},
        zorder=3,
    )
    for bar, hatch in zip(bars, hatches):
        if hatch:
            bar.set_hatch(hatch)

    top_max = float(np.max(values + high)) if len(values) else 1.0
    offset = top_max * 0.025 if top_max > 0 else 0.1
    for bar, val, hi in zip(bars, values, high):
        ax.text(
            bar.get_x() + bar.get_width() / 2,
            val + hi + offset,
            format_val(val),
            ha="center",
            va="bottom",
            fontsize=8.2,
            fontweight="bold",
        )

    labels = []
    for _, row in df.iterrows():
        label = str(row["label"])
        if row["unstable"]:
            label += " *"
        labels.append(label)

    longest_line = max((len(part) for lbl in labels for part in lbl.split("\n")), default=0)
    if not rotate and longest_line > 11:
        rotate = 20

    ax.set_xticks(x)
    ax.set_xticklabels(
        labels,
        rotation=rotate,
        ha="right" if rotate else "center",
        fontweight="bold",
    )
    ax.set_ylim(0, top_max * 1.20 if top_max > 0 else 1.0)
    ax.set_ylabel(ylabel)
    ax.set_title(title)
    ax.grid(True, axis="y", zorder=0)
    if any(df["unstable"]):
        ax.text(0.99, 0.97, TEXTS[lang]["cv_note"], transform=ax.transAxes,
                ha="right", va="top", fontsize=8.5, fontweight="bold")

    save_academic_figure(fig, out_base)
    plt.close(fig)


def plot_grouped_metric(df: pd.DataFrame, metric: str, title: str, ylabel: str,
                        out_base: Path, series_col: str, series_order: list,
                        series_labels: dict, lang: str,
                        group_order: list[str] | None = None,
                        figsize: tuple[float, float] = (7.2, 4.5),
                        legend_loc: str = "upper right",
                        hline: float | None = None,
                        hline_label: str | None = None,
                        ylim_top: float | None = None) -> None:
    """Grouped bar chart: one bar per series value inside each bot group."""
    if df.empty:
        return
    if group_order is None:
        group_order = ["baseline", "telegrambots", "pengrad", "telebof"]
    groups = [b for b in group_order if b in set(df["bot"])]
    groups += sorted(set(df["bot"]) - set(groups))
    series = [s for s in series_order if s in set(df[series_col])]
    if len(series) < 2:
        fallback = df.copy()
        if "label" not in fallback:
            fallback["label"] = fallback["bot"].map(
                lambda b: BOT_STYLES.get(str(b), {}).get("label", str(b)))
        bar_metric(fallback, metric, title, ylabel, out_base, lang)
        return

    colors = [COLOR_COLD, COLOR_WARM]
    hatches = ["", "///"]
    x = np.arange(len(groups))
    width = 0.7 / len(series)
    fig, ax = plt.subplots(figsize=figsize)

    max_top = 0.0
    group_labels = []
    for b in groups:
        part = df[df["bot"] == b]
        if b == "telebof":
            tts = sorted({str(v) for v in part["telebof_num_threads"] if str(v)})
            tt = "/".join(tts)
            group_labels.append(
                "Telebof" + format_threads_label(tt, lang) if tt else "Telebof"
            )
        else:
            group_labels.append(BOT_STYLES.get(b, {}).get("label", b))

    bar_groups = []
    for i, s in enumerate(series):
        positions, vals, lows, highs = [], [], [], []
        for j, b in enumerate(groups):
            sub = df[(df["bot"] == b) & (df[series_col] == s)]
            if sub.empty:
                continue
            row = sub.iloc[0]
            v = float(row[f"{metric}_median"])
            positions.append(x[j] + (i - (len(series) - 1) / 2.0) * width)
            vals.append(v)
            lows.append(max(v - float(row[f"{metric}_q25"]), 0.0))
            highs.append(max(float(row[f"{metric}_q75"]) - v, 0.0))
        if not positions:
            continue
        vals_arr = np.array(vals)
        highs_arr = np.array(highs)
        max_top = max(max_top, float(np.max(vals_arr + highs_arr)))

        bars = ax.bar(
            positions,
            vals_arr,
            width,
            yerr=[np.array(lows), highs_arr],
            capsize=4,
            label=series_labels.get(s, str(s)),
            color=colors[i % len(colors)],
            edgecolor="#000000",
            linewidth=0.8,
            hatch=hatches[i % len(hatches)],
            error_kw={"elinewidth": 1.0, "ecolor": "#000000"},
            zorder=3,
        )
        bar_groups.append((bars, vals_arr, highs_arr))

    offset = max_top * 0.025 if max_top > 0 else 1.0
    for bars, vals_arr, highs_arr in bar_groups:
        for bar, val, hi in zip(bars, vals_arr, highs_arr):
            if val > 0:
                ax.text(
                    bar.get_x() + bar.get_width() / 2,
                    val + hi + offset,
                    format_val(val),
                    ha="center",
                    va="bottom",
                    fontsize=8.2,
                    fontweight="bold",
                )

    if hline is not None:
        ax.axhline(hline, color="#000000", linestyle="--", linewidth=1.1,
                   label=hline_label, zorder=2)
        max_top = max(max_top, hline)

    ax.set_xticks(x)
    ax.set_xticklabels(group_labels, fontweight="bold")
    ax.set_ylim(0, ylim_top if ylim_top is not None
                else (max_top * 1.24 if max_top > 0 else 1.0))
    ax.set_ylabel(ylabel)
    ax.set_title(title)
    ax.grid(True, axis="y", zorder=0)
    ax.legend(loc=legend_loc, ncol=len(series) + (1 if hline_label else 0))

    save_academic_figure(fig, out_base)
    plt.close(fig)


def plot_s3_steady(root: Path, out_base: Path, lang: str) -> None:
    """Plot fig4_s3_steady from the 50k follow-up series if present next to root."""
    t = TEXTS[lang]
    series = [
        ("sync_cold", t["s3_sync_cold"], root.parent / "20261204-1555-s3-sync-d0-50k"),
        ("sync_warm", t["s3_sync_warm"], root.parent / "20261204-1635-s3-sync-d0-50k-w5000"),
        ("async_d0", t["s3_async_d0"], root.parent / "20261204-1625-s3-async-d0-50k"),
    ]
    if not all(d.exists() for _, _, d in series):
        return

    rows = []
    for key, group_label, sdir in series:
        recs = load_runs(sdir)
        if recs:
            sdf = pd.DataFrame([flatten(r) for r in recs])
            for bot, g in sdf.groupby("bot"):
                s = summarize_group(g)
                if s["runs_valid"] > 0:
                    rows.append({
                        "key": key,
                        "group": group_label,
                        "bot": bot,
                        "median": float(s["throughput_window_median"]),
                        "q25": float(s["throughput_window_q25"]),
                        "q75": float(s["throughput_window_q75"]),
                        "cv": float(s["throughput_window_cv"]),
                        "unstable": bool(s["unstable"]),
                    })
            continue

        summary = sdir / "summary.csv"
        if not summary.exists():
            continue
        sdf = pd.read_csv(summary)
        for _, r in sdf.iterrows():
            valid = r.get("runs_valid", 0)
            if pd.isna(valid) or int(valid) <= 0:
                continue
            median = float(r["throughput_median"])
            iqr = float(r.get("throughput_iqr", 0.0) or 0.0)
            rows.append({
                "key": key,
                "group": group_label,
                "bot": r["bot"],
                "median": median,
                "q25": median - iqr / 2.0,
                "q75": median + iqr / 2.0,
                "cv": float(r.get("throughput_cv_pct", 0.0) or 0.0),
                "unstable": bool(r.get("unstable", False)),
            })
    if not rows:
        return

    df = pd.DataFrame(rows)
    bots = [b for b in ["baseline", "telegrambots", "pengrad", "telebof"] if b in set(df["bot"])]
    groups = [(key, lbl) for key, lbl, _ in series]
    x = np.arange(len(groups))
    width = 0.20

    fig, ax = plt.subplots(figsize=(7.8, 4.7))
    max_val = float(df["median"].max())
    has_unstable = bool(df["unstable"].any())

    for i, bot in enumerate(bots):
        style = BOT_STYLES[bot]
        shift = (i - (len(bots) - 1) / 2.0) * width
        vals, unstables = [], []
        for key, _ in groups:
            sub = df[(df["key"] == key) & (df["bot"] == bot)]
            if sub.empty:
                vals.append(0.0)
                unstables.append(False)
            else:
                vals.append(float(sub.iloc[0]["median"]))
                unstables.append(bool(sub.iloc[0]["unstable"]))

        bars = ax.bar(
            x + shift,
            vals,
            width,
            label=style["label"],
            color=style["color"],
            edgecolor="#000000",
            linewidth=0.8,
            hatch=style["hatch"],
            zorder=3,
        )
        for bar, val, u in zip(bars, vals, unstables):
            if val > 0:
                lbl = format_val(val) + ("*" if u else "")
                ax.text(
                    bar.get_x() + bar.get_width() / 2,
                    val + max_val * 0.02,
                    lbl,
                    ha="center",
                    va="bottom",
                    fontsize=7.8,
                    fontweight="bold",
                )

    ax.set_xticks(x)
    ax.set_xticklabels([lbl for _, lbl in groups], fontweight="bold")
    ax.set_ylim(0, max_val * 1.34)
    ax.set_ylabel(t["tput_msgs_ylabel"])
    ax.set_title(t["s3_steady_title"])
    ax.grid(True, axis="y", zorder=0)
    ax.legend(loc="upper left", ncol=2)
    if has_unstable:
        u_rows = df[df["unstable"]]
        u_lines = []
        for _, r in u_rows.iterrows():
            s = t["s3_unstable_fmt"].format(
                bot=BOT_STYLES[r["bot"]]["label"],
                group=r["group"].replace("\n", " "),
                cv=r["cv"],
            )
            u_lines.append(s.replace(": ", ":\n", 1))
        ax.text(0.99, 0.97, "\n".join(u_lines), transform=ax.transAxes,
                ha="right", va="top", fontsize=7.8, fontweight="bold")

    save_academic_figure(fig, out_base)
    plt.close(fig)


def to_markdown(df: pd.DataFrame, lang: str = "en") -> str:
    if df.empty:
        return DOC_TEXTS[lang]["empty_table"] + "\n"
    labels = COLUMN_LABELS.get(lang, {})
    cols = list(df.columns)
    headers = [labels.get(col, col) for col in cols]
    lines = ["| " + " | ".join(headers) + " |",
             "|" + "|".join(["---"] * len(cols)) + "|"]
    for _, row in df.iterrows():
        cells = []
        for col in cols:
            val = row[col]
            if isinstance(val, (bool, np.bool_)):
                if lang == "ru":
                    cells.append("да" if val else "нет")
                else:
                    cells.append("True" if val else "False")
            elif isinstance(val, float):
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


def save_table(df: pd.DataFrame, base: Path, lang: str = "en") -> None:
    base.parent.mkdir(parents=True, exist_ok=True)
    df.to_csv(base.with_suffix(".csv"), index=False)
    base.with_suffix(".md").write_text(to_markdown(df, lang))


def label_s1(df: pd.DataFrame, scenario: str, lang: str = "en") -> pd.DataFrame:
    df = df.copy()
    t = TEXTS[lang]
    labels = []
    for _, row in df.iterrows():
        bot = BOT_STYLES.get(str(row["bot"]), {}).get("label", str(row["bot"]))
        if row["bot"] == "telebof":
            bot = f"Telebof tt{row['telebof_num_threads']}"
        if scenario == "s1a":
            phase = (t["s1_phase_cold"] if row["warmup"] == 0
                     else t["s1_phase_warm"].format(warmup=row["warmup"]))
        else:
            phase = f"N={row['updates']}"
        labels.append(f"{bot}\n{phase}")
    df["label"] = labels
    return df


def main() -> None:
    setup_academic_style()

    parser = argparse.ArgumentParser()
    parser.add_argument("--results", required=True)
    parser.add_argument("--out", default=None,
                        help="Output directory (default: analysis/<lang>)")
    parser.add_argument("--lang", choices=["en", "ru"], default="en",
                        help="Language for plot titles, axes, legends, "
                             "Markdown tables, CLAIMS.md and summary.md")
    args = parser.parse_args()

    lang = args.lang
    t_lbl = TEXTS[lang]

    root = Path(args.results)
    out = Path(args.out) if args.out else Path("analysis") / lang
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
    rel_cols = ["dir", "bot", "mode", "scenario", "threads", "updates", "warmup",
                "send_mode", "mock_send_delay_ms", "send_count", "tag",
                "telebof_num_threads", "runs_total", "runs_valid",
                "valid_fraction", "oom_runs", "early_exit_runs", "unstable"]
    reliability = grouped[rel_cols].sort_values(
        ["scenario", "bot", "mode", "updates", "warmup", "tag"])
    save_table(reliability, tables / "reliability", lang)
    telebof_rel = reliability[reliability["bot"] == "telebof"]
    save_table(telebof_rel, tables / "telebof_reliability", lang)

    # ---------------- s1a / s1b ---------------------------------------
    s1a = grouped[(grouped["scenario"] == "s1a")
                  & (grouped["mode"] == "naive")
                  & (grouped["tag"] == "")].copy()
    s1a = label_s1(s1a, "s1a", lang)
    s1a = s1a[s1a["runs_valid"] > 0].sort_values(["bot", "warmup"])
    plot_grouped_metric(
        s1a, "throughput_window",
        t_lbl["s1a_tput_title"],
        t_lbl["tput_updates_ylabel"], plots / "s1a_throughput",
        series_col="warmup", series_order=[0, 5000],
        series_labels={0: t_lbl["cold_start"], 5000: t_lbl["warm_up_5k"]},
        lang=lang,
    )
    plot_grouped_metric(
        s1a, "cpu_us_per_event",
        t_lbl["s1a_cpu_title"],
        t_lbl["cpu_ylabel"], plots / "s1a_cpu",
        series_col="warmup", series_order=[0, 5000],
        series_labels={0: t_lbl["cold_start"], 5000: t_lbl["warm_up_5k"]},
        lang=lang,
    )

    s1b = grouped[(grouped["scenario"] == "s1b")
                  & (grouped["mode"] == "naive")
                  & (grouped["tag"] == "")].copy()
    s1b = label_s1(s1b, "s1b", lang)
    s1b = s1b[s1b["runs_valid"] > 0].sort_values(
        ["bot", "updates", "telebof_num_threads"])
    plot_grouped_metric(
        s1b, "throughput_window",
        t_lbl["s1b_tput_title"],
        t_lbl["tput_updates_ylabel"], plots / "s1b_throughput",
        series_col="updates", series_order=[5000, 50000],
        series_labels={5000: t_lbl["n_5k"], 50000: t_lbl["n_50k"]},
        lang=lang,
    )
    plot_grouped_metric(
        s1b, "cpu_us_per_event",
        t_lbl["s1b_cpu_title"],
        t_lbl["cpu_ylabel"], plots / "s1b_cpu",
        series_col="updates", series_order=[5000, 50000],
        series_labels={5000: t_lbl["n_5k"], 50000: t_lbl["n_50k"]},
        lang=lang,
    )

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
    save_table(memory, tables / "s1_memory", lang)

    mem256_cols = ["bot", "mode", "scenario", "updates", "send_mode",
                   "mock_send_delay_ms", "send_count", "runs_valid",
                   "runs_total", "oom_runs", "early_exit_runs",
                   "heap_mib_median", "rss_mib_median", "gc_count_median",
                   "gc_time_ms_median", "alloc_bytes_per_event_median"]
    mem256 = grouped[grouped["tag"] == "mem256"][mem256_cols]
    save_table(mem256.sort_values(["scenario", "bot"]), tables / "mem256", lang)

    # ---------------- s2 ------------------------------------------------
    s2 = grouped[(grouped["scenario"] == "s2") & (grouped["tag"] == "")].copy()
    s2_tuned = s2[(s2["mode"] == "tuned") & (s2["db_pool"] != 20)
                  & (s2["runs_valid"] > 0)].copy()
    # Place virtual threads cleanly past 200 (at 450) with a visual separator
    virt_x = 450.0
    s2_tuned["x"] = s2_tuned["threads"].map(
        lambda th: virt_x if th == "virtual" else float(th))
    fig, ax = plt.subplots(figsize=(7.6, 4.7))
    for bot in ["baseline", "pengrad", "telegrambots"]:
        part = s2_tuned[s2_tuned["bot"] == bot].sort_values("x")
        if part.empty:
            continue
        style = BOT_STYLES[bot]
        ax.plot(
            part["x"],
            part["throughput_window_median"],
            marker=style["marker"],
            markersize=6,
            linewidth=1.5,
            color=style["color"],
            label=style["label"],
            zorder=3,
        )
    xs = np.array([1, 10, 50, 200], dtype=float)
    ax.plot(xs, xs / 0.05, "k--", linewidth=1.2, label=t_lbl["s2_ideal"], zorder=2)
    ax.axhline(20, color="#666666", linestyle=":", linewidth=1.1, zorder=1)
    # Place note in open lower-right area so it never overlaps x=1 markers
    ax.text(55, 24, t_lbl["s2_naive_note"], fontsize=8.5, color="#444444", ha="left")

    virt = s2_tuned[s2_tuned["threads"] == "virtual"]
    if not virt.empty:
        ax.axvline(300, color="#aaaaaa", linestyle="--", linewidth=0.9, zorder=1)

    ax.set_xscale("log")
    ax.set_yscale("log")
    ax.set_xlim(0.75, 720)
    ax.set_ylim(10, 45000)
    ax.set_xticks([1, 10, 50, 200, virt_x])
    ax.set_xticklabels(["1", "10", "50", "200", t_lbl["s2_virtual_tick"]], fontweight="bold")
    ax.xaxis.set_minor_formatter(NullFormatter())
    ax.set_xlabel(t_lbl["s2_xlabel"])
    ax.set_ylabel(t_lbl["tput_updates_ylabel"])
    ax.set_title(t_lbl["s2_title"])
    ax.grid(True, which="both", zorder=0)
    ax.legend(loc="upper left")
    save_academic_figure(fig, plots / "s2_throughput_vs_threads")
    plt.close(fig)

    s2_pool = s2[(s2["db_pool"] == 20) & (s2["runs_valid"] > 0)].copy()
    if not s2_pool.empty:
        pool_labels = {"50": t_lbl["s2_pool_50"], "virtual": t_lbl["s2_pool_virtual"]}
        plot_grouped_metric(
            s2_pool, "throughput_window",
            t_lbl["s2_pool_title"],
            t_lbl["tput_updates_ylabel"], plots / "s2_db_pool20",
            series_col="threads", series_order=["50", "virtual"],
            series_labels=pool_labels,
            lang=lang,
        )
        plot_grouped_metric(
            s2_pool, "throughput_window",
            t_lbl["s2_pool_ideal_title"],
            t_lbl["tput_updates_ylabel"], plots / "s2_db_pool20_ideal",
            series_col="threads", series_order=["50", "virtual"],
            series_labels=pool_labels,
            lang=lang,
            hline=20 / 0.05,
            hline_label=t_lbl["s2_pool_ideal_line"],
            ylim_top=500,
        )

    s2_cols = ["bot", "mode", "threads", "concurrency", "db_pool", "updates",
               "warmup", "runs_valid", "runs_total", "throughput_window_median",
               "throughput_window_cv", "cpu_us_per_event_median",
               "alloc_bytes_per_event_median", "unstable"]
    save_table(s2[s2_cols].sort_values(["mode", "bot", "threads", "db_pool"]),
               tables / "s2", lang)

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
               tables / "s3", lang)

    s3_time = s3_perf[(s3_perf["mode"] == "naive")
                      | ((s3_perf["mode"] == "tuned")
                         & (s3_perf["concurrency"] == 64))].copy()
    if not s3_time.empty:
        fig, ax = plt.subplots(figsize=(max(7.6, 0.75 * len(s3_time)), 4.6))
        delays = sorted(s3_time["mock_send_delay_ms"].unique())
        width = 0.76 / max(1, len(delays))
        labels = sorted(s3_time["label"].unique())
        x = np.arange(len(labels))
        delay_colors = [COLOR_COLD, COLOR_WARM]
        delay_hatches = ["", "///"]
        max_y = 0.0
        for i, delay in enumerate(delays):
            part = s3_time[s3_time["mock_send_delay_ms"] == delay].set_index("label")
            vals = [float(part.loc[l, "send_duration_ms_median"]) if l in part.index else 0.0
                    for l in labels]
            if vals:
                max_y = max(max_y, max(vals))
            ax.bar(
                x + i * width,
                vals,
                width=width,
                color=delay_colors[i % len(delay_colors)],
                edgecolor="#000000",
                linewidth=0.8,
                hatch=delay_hatches[i % len(delay_hatches)],
                label=t_lbl["s3_delay_fmt"].format(d=delay),
                zorder=3,
            )
        ax.set_xticks(x + width * (len(delays) - 1) / 2)
        ax.set_xticklabels(labels, rotation=35, ha="right", fontweight="bold")
        ax.set_ylim(0, max_y * 1.22 if max_y > 0 else 1.0)
        ax.set_ylabel(t_lbl["s3_time_ylabel"])
        ax.set_title(t_lbl["s3_time_title"])
        ax.grid(True, axis="y", zorder=0)
        ax.legend(loc="upper center", ncol=len(delays))
        save_academic_figure(fig, plots / "s3_time_by_delay")
        plt.close(fig)

    s3_tuned30 = s3_perf[(s3_perf["mode"] == "tuned")
                         & (s3_perf["mock_send_delay_ms"] == 30)].copy()
    if not s3_tuned30.empty:
        fig, ax = plt.subplots(figsize=(7.2, 4.4))
        for bot in ["baseline", "pengrad", "telegrambots"]:
            part = s3_tuned30[s3_tuned30["bot"] == bot].sort_values("concurrency")
            if part.empty:
                continue
            style = BOT_STYLES[bot]
            ax.plot(part["concurrency"], part["send_duration_ms_median"],
                    marker=style["marker"], markersize=6, linewidth=1.5,
                    color=style["color"], label=style["label"], zorder=3)
        conc = np.array([5, 64, 200], dtype=float)
        ideal = 5000.0 / conc * 0.03 * 1000.0
        ax.plot(conc, ideal, "k--", linewidth=1.2, label=t_lbl["s3_d30_ideal"], zorder=2)
        ax.set_xscale("log")
        ax.set_yscale("log")
        ax.set_xlabel(t_lbl["s3_conc_xlabel"])
        ax.set_ylabel(t_lbl["s3_time_ylabel"])
        ax.set_title(t_lbl["s3_d30_title"])
        ax.grid(True, which="both", zorder=0)
        ax.legend(loc="upper right")
        save_academic_figure(fig, plots / "s3_time_vs_concurrency_d30")
        plt.close(fig)

    s3_tuned0 = s3_perf[(s3_perf["mode"] == "tuned")
                        & (s3_perf["mock_send_delay_ms"] == 0)].copy()
    if not s3_tuned0.empty:
        fig, ax = plt.subplots(figsize=(7.2, 4.4))
        for bot in ["baseline", "pengrad", "telegrambots"]:
            part = s3_tuned0[s3_tuned0["bot"] == bot].sort_values("concurrency")
            if part.empty:
                continue
            style = BOT_STYLES[bot]
            ax.plot(part["concurrency"], part["send_duration_ms_median"],
                    marker=style["marker"], markersize=6, linewidth=1.5,
                    color=style["color"], label=style["label"], zorder=3)
        ax.set_xscale("log")
        ax.set_yscale("log")
        ax.set_xlabel(t_lbl["s3_conc_xlabel"])
        ax.set_ylabel(t_lbl["s3_time_ylabel"])
        ax.set_title(t_lbl["s3_d0_title"])
        ax.grid(True, which="both", zorder=0)
        ax.legend(loc="upper right")
        save_academic_figure(fig, plots / "s3_time_vs_concurrency_d0")
        plt.close(fig)

    if not s3_time.empty:
        fig, ax = plt.subplots(figsize=(max(7.6, 0.75 * len(s3_time)), 4.6))
        delays = sorted(s3_time["mock_send_delay_ms"].unique())
        labels = sorted(s3_time["label"].unique())
        x = np.arange(len(labels))
        width = 0.76 / max(1, len(delays))
        delay_colors = [COLOR_COLD, COLOR_WARM]
        delay_hatches = ["", "///"]
        max_y = 0.0
        for i, delay in enumerate(delays):
            part = s3_time[s3_time["mock_send_delay_ms"] == delay].set_index("label")
            vals = [float(part.loc[l, "bot_opened_median"]) if l in part.index else 0.0
                    for l in labels]
            if vals:
                max_y = max(max_y, max(vals))
            ax.bar(
                x + i * width,
                vals,
                width=width,
                color=delay_colors[i % len(delay_colors)],
                edgecolor="#000000",
                linewidth=0.8,
                hatch=delay_hatches[i % len(delay_hatches)],
                label=t_lbl["s3_delay_fmt"].format(d=delay),
                zorder=3,
            )
        ax.set_xticks(x + width * (len(delays) - 1) / 2)
        ax.set_xticklabels(labels, rotation=35, ha="right", fontweight="bold")
        ax.set_ylim(0, max_y * 1.22 if max_y > 0 else 1.0)
        ax.set_ylabel(t_lbl["s3_conns_ylabel"])
        ax.set_title(t_lbl["s3_conns_title"])
        ax.grid(True, axis="y", zorder=0)
        ax.legend(loc="upper center", ncol=len(delays))
        save_academic_figure(fig, plots / "s3_connections_by_delay")
        plt.close(fig)

    plot_s3_steady(root, plots / "s3_steady", lang)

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
                   tables / "s3_plateau", lang)

    # ---------------- Telebof valid fraction vs N -----------------------
    t = reliability[(reliability["bot"] == "telebof")
                    & (reliability["scenario"] == "s1b")
                    & (reliability["tag"] == "")].copy()
    if not t.empty:
        t["label"] = ("N=" + t["updates"].astype(str) +
                      "\ntt" + t["telebof_num_threads"].astype(str))
        t["plot_label"] = t.apply(
            lambda r: (
                f"{int(r['updates']):,}".replace(",", " ")
                + format_threads_label(str(r["telebof_num_threads"]), lang)
            ),
            axis=1,
        )
        t = t.sort_values(["updates", "telebof_num_threads"])
        fig, ax = plt.subplots(figsize=(6.8, 4.3))
        x = np.arange(len(t))
        ax.bar(
            x,
            t["valid_fraction"],
            width=0.52,
            color=BOT_STYLES["telebof"]["color"],
            edgecolor="#000000",
            linewidth=0.8,
            hatch=BOT_STYLES["telebof"]["hatch"],
            zorder=3,
        )
        for i, row in t.reset_index(drop=True).iterrows():
            frac = float(row["valid_fraction"])
            pct = f"\n({frac:.0%})" if frac > 0 else ""
            ax.text(
                i,
                frac + 0.03,
                f"{row['runs_valid']}/{row['runs_total']}{pct}",
                ha="center",
                va="bottom",
                fontsize=8.5,
                fontweight="bold",
            )
        ax.set_xticks(x)
        ax.set_xticklabels(t["plot_label"], fontweight="bold")
        ax.set_ylim(0, 1.18)
        ax.set_ylabel(t_lbl["telebof_valid_ylabel"])
        ax.set_title(t_lbl["telebof_valid_title"])
        ax.grid(True, axis="y", zorder=0)
        save_academic_figure(fig, plots / "telebof_valid_vs_n")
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

    ct = CLAIM_TEXTS[lang]
    u = UNITS[lang]
    for _, row in s1a.iterrows():
        label = row['label'].replace(chr(10), ' ')
        add_claim(ct["throughput"].format(label=label),
                  f"{row['throughput_window_median']:.1f} {u['events_s']}",
                  s1a[s1a["label"] == row["label"]])
        add_claim(ct["cpu"].format(label=label),
                  f"{row['cpu_us_per_event_median']:.2f} {u['us']}",
                  s1a[s1a["label"] == row["label"]])
    for _, row in s1b.iterrows():
        label = row['label'].replace(chr(10), ' ')
        add_claim(ct["throughput"].format(label=label),
                  f"{row['throughput_window_median']:.1f} {u['events_s']}",
                  s1b[s1b["label"] == row["label"]])
        add_claim(ct["valid_fraction"].format(label=label),
                  f"{row['valid_fraction']:.0%}",
                  s1b[s1b["label"] == row["label"]])
    for _, row in s2_tuned.iterrows():
        add_claim(ct["s2_tuned"].format(bot=row['bot'], threads=row['threads']),
                  f"{row['throughput_window_median']:.1f} {u['events_s']}",
                  s2_tuned[(s2_tuned["bot"] == row["bot"])
                           & (s2_tuned["threads"] == row["threads"])])
    for _, row in s3_perf.iterrows():
        add_claim(ct["s3_send"].format(label=row['label'],
                                       delay=row['mock_send_delay_ms']),
                  f"{row['send_duration_ms_median']:.1f} {u['ms']}",
                  s3_perf[(s3_perf["label"] == row["label"])
                          & (s3_perf["mock_send_delay_ms"] == row["mock_send_delay_ms"])])
    for _, row in t.iterrows():
        label = row['label'].replace(chr(10), ' ')
        add_claim(ct["telebof_s1b"].format(label=label),
                  f"{row['valid_fraction']:.0%}",
                  t[t["label"] == row["label"]])
    telebof_s2 = reliability[(reliability["bot"] == "telebof")
                             & (reliability["scenario"] == "s2")]
    if not telebof_s2.empty:
        add_claim(ct["telebof_s2"],
                  f"{telebof_s2.iloc[0]['valid_fraction']:.0%}", telebof_s2)
    for _, row in plateau.iterrows():
        add_claim(ct["s3_plateau"].format(bot=row['bot'],
                                          concurrency=row['concurrency']),
                  f"{u['ratio']} {row['ratio']:.2f}"
                  + (u["ramp"] if row["ramp_limited"] else ""),
                  plateau[(plateau["bot"] == row["bot"])
                          & (plateau["concurrency"] == row["concurrency"])])
    mem256_groups = grouped[grouped["tag"] == "mem256"]
    for _, row in mem256_groups.iterrows():
        part = mem256_groups[(mem256_groups["bot"] == row["bot"])
                             & (mem256_groups["scenario"] == row["scenario"])]
        if row["runs_valid"] > 0:
            add_claim(ct["mem_alloc"].format(bot=row['bot'],
                                             scenario=row['scenario']),
                      f"{row['alloc_bytes_per_event_median']:.0f} {u['b_event']}", part)
        add_claim(ct["mem_valid"].format(bot=row['bot'],
                                         scenario=row['scenario']),
                  f"{row['valid_fraction']:.0%}", part)
    total_runs = int(reliability["runs_total"].sum())
    total_valid = int(reliability["runs_valid"].sum())
    claims.append({
        "claim": ct["overall"],
        "value": f"{total_valid}/{total_runs} ({total_valid / total_runs:.1%})",
        "valid": f"{total_valid}/{total_runs}",
        "runs_glob": f"{root.name}/*",
    })

    claims_df = pd.DataFrame(claims).drop_duplicates()
    save_table(claims_df, tables / "claims", lang)
    doc = DOC_TEXTS[lang]
    lines = [doc["claims_title"], "",
             f"{doc['claims_source']}: `{root}`", "",
             doc["claims_intro"], "",
             to_markdown(claims_df, lang), ""]
    (out / "CLAIMS.md").write_text("\n".join(lines))
    print(f"Wrote analysis ({lang}) to {out} ({len(df)} runs, {len(grouped)} groups)")


if __name__ == "__main__":
    main()
