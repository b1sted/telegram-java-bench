#!/usr/bin/env python3
"""Academic analysis for the production-like w1..w5 benchmark.

Reads runner ``run.json`` files (or a cached ``runs.csv``), uses only valid runs
for performance statistics, and writes CSV/Markdown tables, CLAIMS.md,
summary.md and PDF/EPS/SVG/PNG (600 DPI) figures in English or Russian
(``--lang en|ru``; ``both`` splits only the plots).
"""

from __future__ import annotations

import argparse
import json
import math
import re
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
    "rate_limit_burst", "rate_limit_burst_global", "rate_limit_burst_per_chat",
    "retry_after_sec", "threads", "webhook_threads", "concurrency",
    "max_requests_per_host", "db_pool", "delay_ms", "mock_send_delay_ms", "updates", "send_count",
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

BOT_DISPLAY = {
    "baseline": "baseline",
    "pengrad": "pengrad",
    "telegrambots": "TelegramBots",
    "telebof": "Telebof",
}

TEXTS = {
    "en": {
        "unit_kb": "KB",
        "unit_mb": "MB",
        "unit_b": "B",
        "op_download": "download",
        "op_upload": "upload",
        "built_in_javalin": "built-in Javalin",
        "w12_ylabel": "Throughput, updates / s",
        "w12_subtitle": "Median across runs, whiskers show IQR",
        "w12_title": "Webhook throughput: background pool vs inline 200 OK reply",
        "w1_series": "Async 200 OK + pool",
        "w2_series": "Inline reply in 200 OK",
        "w2_ack_ylabel": "Webhook ACK p95, ms",
        "w2_ack_subtitle": "95th percentile response latency (median, IQR)",
        "w2_ack_title": "Webhook response latency (p95) for inline 200 OK reply",
        "w2_ack_series": "Inline reply",
        "w3_title": "Outbound broadcast: HTTP/1.1 vs HTTPS/1.1 vs HTTPS/H2",
        "w3_sub_d0": "Local link (0 ms server delay)",
        "w3_sub_d30": "Network latency (30 ms server delay)",
        "w3_ylabel": "Throughput, messages / s",
        "w3_c64": "64 concurrent requests",
        "w3_c5": "5 concurrent requests",
        "w4_tput_ylabel": "Throughput, files / s",
        "w4_tput_subtitle": "Median across valid runs, whiskers — IQR within one library",
        "w4_tput_title": "File transfer (100 KB / 5 MB / 20 MB) by library: InputStream vs byte[]\n(per-library median, whiskers — IQR across that library's runs)",
        "w4_gc_title": "File transfer GC pauses and peak heap by library: InputStream vs byte[]\n(per-library median, whiskers — IQR across that library's runs)",
        "w4_20mb_tput_title": "5 MB / 20 MB file transfer by library and heap limit: throughput\n(per-library median, whiskers — IQR across that library's runs)",
        "w4_20mb_mem_title": "5 MB / 20 MB file transfer by library and heap limit: peak heap\n(per-library median, whiskers — IQR across that library's runs)",
        "w4_gc_pause_ylabel": "Total GC pause time, ms",
        "w4_gc_pause_subtitle": "GC pause time (median, IQR)",
        "w4_heap_ylabel": "Peak heap, MiB",
        "w4_heap_subtitle": "Peak heap usage (median, IQR)",
        "w4_stream": "InputStream (64 KiB buffer)",
        "w4_bytes": "Full byte[] array",
        "w4_stream_api": "getFileStream() API",
        "w4_note_512m": "* TelegramBots 20 MB upload at -Xmx512m: 0/5 valid runs (all failed); absent series are marked n/a",
        "w5_title": "Rate-limit strategies under HTTP 429 (1 200 messages across 50 chats)",
        "w5_sub_time": "Time to deliver all messages",
        "w5_sub_429": "HTTP 429 rejections from server",
        "w5_ylabel_time": "Delivery time, ms",
        "w5_ylabel_429": "HTTP 429 responses",
        "w5_none": "No protection",
        "w5_reactive": "Sleep on retry_after",
        "w5_proactive": "Strict Token Bucket",
    },
    "ru": {
        "unit_kb": "КБ",
        "unit_mb": "МБ",
        "unit_b": "Б",
        "op_download": "скачивание",
        "op_upload": "отправка",
        "built_in_javalin": "встр. Javalin",
        "w12_ylabel": "Скорость, апдейтов / с",
        "w12_subtitle": "Медиана по запускам, усы — межквартильный размах (IQR)",
        "w12_title": "Webhook: выгрузка в фоновый пул против ответа в 200 OK",
        "w1_series": "Пустой 200 OK + пул",
        "w2_series": "Ответ прямо в 200 OK",
        "w2_ack_ylabel": "Задержка ответа (p95), мс",
        "w2_ack_subtitle": "95-й перцентиль задержки подтверждения (медиана, IQR)",
        "w2_ack_title": "Задержка подтверждения webhook (p95) при ответе в 200 OK",
        "w2_ack_series": "Ответ в 200 OK",
        "w3_title": "Рассылка: HTTP/1.1 против HTTPS/1.1 и HTTPS/H2",
        "w3_sub_d0": "Локальный канал (задержка сервера 0 мс)",
        "w3_sub_d30": "С задержкой сети (30 мс)",
        "w3_ylabel": "Скорость, сообщений / с",
        "w3_c64": "Лимит 64 запроса",
        "w3_c5": "Лимит 5 запросов",
        "w4_tput_ylabel": "Скорость, файлов / с",
        "w4_tput_subtitle": "Медиана по валидным запускам, усы — IQR внутри одной библиотеки",
        "w4_tput_title": "Передача файлов (100 КБ / 5 МБ / 20 МБ) по библиотекам: поток против массива\n(медиана по каждой библиотеке, усы — IQR её запусков)",
        "w4_gc_title": "Паузы GC и пик кучи по библиотекам: поток против массива\n(медиана по каждой библиотеке, усы — IQR её запусков)",
        "w4_20mb_tput_title": "Передача 5 МБ / 20 МБ по библиотекам и лимиту кучи: скорость\n(медиана по каждой библиотеке, усы — IQR её запусков)",
        "w4_20mb_mem_title": "Передача 5 МБ / 20 МБ по библиотекам и лимиту кучи: пик кучи\n(медиана по каждой библиотеке, усы — IQR её запусков)",
        "w4_gc_pause_ylabel": "Суммарные паузы GC, мс",
        "w4_gc_pause_subtitle": "Время пауз сборщика мусора (медиана, IQR)",
        "w4_heap_ylabel": "Пик кучи, МиБ",
        "w4_heap_subtitle": "Пиковое занятие кучи JVM (медиана, IQR)",
        "w4_stream": "Поток InputStream (буфер 64 КиБ)",
        "w4_bytes": "Весь файл в byte[]",
        "w4_stream_api": "Поток через getFileStream()",
        "w4_note_512m": "* TelegramBots, отправка 20 МБ при -Xmx512m: 0/5 валидных запусков (все упали); отсутствующие серии помечены n/a",
        "w5_title": "Стратегии защиты от HTTP 429 (1 200 сообщений на 50 чатов)",
        "w5_sub_time": "Время доставки всех сообщений",
        "w5_sub_429": "Отказы HTTP 429 от сервера",
        "w5_ylabel_time": "Время доставки, мс",
        "w5_ylabel_429": "Число отказов HTTP 429",
        "w5_none": "Без защиты",
        "w5_reactive": "Сон по retry_after",
        "w5_proactive": "Строгий Token Bucket",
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
                        "directories; `runs_glob` is relative to the results "
                        "root.",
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
                        "прогонов; `runs_glob` указан относительно корня "
                        "results.",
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
        "w12_throughput": "{scenario} {bot}/{engine} ack={mode} throughput",
        "w2_ack": "w2 {bot}/{engine} ack p95",
        "w3_throughput": "w3 {bot} {transport} delay={delay} ms conc={concurrency} throughput",
        "w3_http": "w3 {bot} {transport} delay={delay} ms conc={concurrency} HTTP versions",
        "w4_throughput": "w4 {bot} {op} {size} {mode} Xmx{xmx}m throughput",
        "w4_gc": "w4 {bot} {op} {size} {mode} Xmx{xmx}m GC",
        "w5_delivery": "w5 {bot} {mode} delivery time",
        "w5_429": "w5 {bot} {mode} 429 responses",
        "overall": "overall valid fraction",
    },
    "ru": {
        "w12_throughput": "{scenario} {bot}/{engine}, ack={mode}: пропускная способность",
        "w2_ack": "w2 {bot}/{engine}: задержка ack p95",
        "w3_throughput": "w3 {bot} {transport}, задержка {delay} мс, conc={concurrency}: пропускная способность",
        "w3_http": "w3 {bot} {transport}, задержка {delay} мс, conc={concurrency}: версии HTTP",
        "w4_throughput": "w4 {bot}, {op} {size} {mode}, Xmx{xmx}m: пропускная способность",
        "w4_gc": "w4 {bot}, {op} {size} {mode}, Xmx{xmx}m: GC",
        "w5_delivery": "w5 {bot}, {mode}: время доставки",
        "w5_429": "w5 {bot}, {mode}: ответы 429",
        "overall": "общая доля валидных прогонов",
    },
}

UNITS = {
    "en": {
        "events_s": "events/s",
        "ms": "ms",
        "msgs_s": "messages/s",
        "gc": "GC pause {pause:.1f} ms total, heap {heap:.0f} MiB",
        "delivered": "{ms:.0f} ms, delivered {delivered:.0f}/{total:.0f}",
    },
    "ru": {
        "events_s": "событий/с",
        "ms": "мс",
        "msgs_s": "сообщений/с",
        "gc": "паузы GC {pause:.1f} мс суммарно, куча {heap:.0f} МиБ",
        "delivered": "{ms:.0f} мс, доставлено {delivered:.0f}/{total:.0f}",
    },
}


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
                    bbox_inches="tight", pad_inches=0.06)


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
            match = re.fullmatch(r"(\d+)([KMGkmg])", value)
            if match:
                number = int(match.group(1))
                unit = match.group(2).upper()
                factor = {"K": 1 / 1024, "M": 1, "G": 1024}[unit]
                heap = number * factor
    return round(heap, 1) if heap else 0.0


def size_label(value, lang: str = "en") -> str:
    t = TEXTS[lang]
    try:
        value = int(value)
    except (TypeError, ValueError):
        return str(value)
    if value >= 1024 * 1024:
        return f"{value / (1024 * 1024):g} {t['unit_mb']}"
    if value >= 1024:
        return f"{value / 1024:g} {t['unit_kb']}"
    return f"{value} {t['unit_b']}"


def transport_label(row) -> str:
    if str(row.get("http_protocol")) == "h2" and bool(row.get("tls")):
        return "HTTPS/H2"
    if bool(row.get("tls")):
        return "HTTPS/1.1"
    return "HTTP/1.1"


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
        "rate_limit_burst_global": int(e.get("rate_limit_burst_global", 0) or 0),
        "rate_limit_burst_per_chat": int(e.get("rate_limit_burst_per_chat", 0) or 0),
        "retry_after_sec": int(e.get("retry_after_sec", 1) or 1),
        "threads": str(e.get("threads", "")),
        "webhook_threads": str(e.get("webhook_threads", "")),
        "concurrency": int(e.get("concurrency", 0) or 0),
        "max_requests_per_host": int(e.get("max_requests_per_host", 0) or 0),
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
            elif isinstance(val, (float, np.floating)):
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


def save_table(df: pd.DataFrame, base: Path, lang: str = "en") -> None:
    base.parent.mkdir(parents=True, exist_ok=True)
    df.to_csv(base.with_suffix(".csv"), index=False)
    base.with_suffix(".md").write_text(to_markdown(df, lang))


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
                  series_order, series_labels, value_labels=None,
                  text_fontsize=None, rotate=None):
    groups = [g for g in group_order if g in set(df[group_col])]
    groups += [g for g in sorted(set(df[group_col])) if g not in groups]
    series = [s for s in series_order if s in set(df[series_col])]
    series += [s for s in sorted(set(df[series_col]), key=str) if s not in series]
    x = np.arange(len(groups))
    width = 0.82 / max(1, len(series))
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
    fontsize = text_fontsize if text_fontsize is not None else (
        6.8 if len(groups) >= 10 else 7.8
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
                ha="center", va="bottom", fontsize=fontsize,
                fontweight="bold",
            )
    ax.set_xticks(x)
    labels = [str(g) for g in groups]
    if rotate is None:
        rotate = 20 if (
            len(labels) >= 10
            or any(len(part) > 13 for label in labels for part in label.split("\n"))
        ) else 0
    ax.set_xticklabels(labels, rotation=rotate,
                       ha="right" if rotate else "center", fontweight="bold")
    ax.set_ylim(0, max_top * 1.28 if max_top > 0 else 1.0)
    ax.grid(True, axis="y", zorder=0)
    return series, groups


def plot_grouped_bars(df: pd.DataFrame, metrics: list[dict], title: str,
                      out_base: Path, group_col: str, series_col: str,
                      group_order: list | None = None,
                      series_order: list | None = None,
                      series_labels: dict | None = None,
                      figsize: tuple[float, float] | None = None,
                      value_labels=None, footer_note: str | None = None) -> None:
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
        series, _ = _draw_grouped(
            ax, plot_df, [spec["metric"]], group_col, series_col,
            group_order, series_order, series_labels, value_labels)
        ax.set_ylabel(spec["ylabel"])
        if n > 1:
            ax.set_title(spec["title"], pad=24)
        ax.legend(loc="lower left", bbox_to_anchor=(0.0, 1.01),
                  ncol=min(max(1, len(series)), 4), frameon=False)
    if n > 1:
        fig.suptitle(title, y=1.02, fontsize=11.5, fontweight="bold")
    else:
        axes[0, 0].set_title(title, pad=26, fontsize=11.5, fontweight="bold")
    if footer_note:
        fig.text(0.01, -0.02, footer_note, ha="left", va="top",
                 fontsize=8.2, style="italic", color="#333333")
    fig.tight_layout()
    save_academic_figure(fig, out_base)
    plt.close(fig)


def _bot_style(bot: str) -> dict:
    """Fixed colour/hatch per library, independent of which series are present."""
    order = ["baseline", "pengrad", "telegrambots", "telebof"]
    index = order.index(bot) if bot in order else len(order)
    return SERIES_STYLES[index % len(SERIES_STYLES)]


def _cell_metrics(sub: pd.DataFrame, metric: str) -> tuple[float, float, float]:
    """Median/IQR for one (library, configuration) cell.

    Each cell is normally a single grouped row, so the whiskers are the IQR of
    that library's own runs.  Duplicate rows (if any) are collapsed defensively
    without ever mixing different libraries.
    """
    median = float(pd.to_numeric(sub[f"{metric}_median"], errors="coerce").median())
    q25 = float(pd.to_numeric(sub[f"{metric}_q25"], errors="coerce").min())
    q75 = float(pd.to_numeric(sub[f"{metric}_q75"], errors="coerce").max())
    return median, q25, q75


def draw_per_bot_panel(ax, sub: pd.DataFrame, metric: str, group_col: str,
                       group_order: list, series_order: list,
                       text_fontsize: float = 7.0, rotate: int = 0,
                       fail_label: str = "0/5 (fail)",
                       missing_label: str = "n/a"):
    """Bars per library; explicit markers for failed and absent series."""
    groups = [g for g in group_order if g in set(sub[group_col])]
    groups += [g for g in sorted(set(sub[group_col]), key=str) if g not in groups]
    series = [s for s in series_order if s in set(sub["bot"])]
    series += [s for s in sorted(set(sub["bot"])) if s not in series]
    x = np.arange(len(groups))
    width = 0.82 / max(1, len(series))
    cells = {}
    max_top = 0.0
    for i, bot in enumerate(series):
        for j, group in enumerate(groups):
            pos = x[j] + (i - (len(series) - 1) / 2.0) * width
            cell = sub[(sub[group_col] == group) & (sub["bot"] == bot)]
            if cell.empty:
                cells[(i, j)] = ("missing", pos, None, None, None)
                continue
            total = int(pd.to_numeric(cell["runs_total"], errors="coerce").sum())
            valid = int(pd.to_numeric(cell["runs_valid"], errors="coerce").sum())
            if valid <= 0:
                cells[(i, j)] = ("fail", pos, total, None, None)
                continue
            median, q25, q75 = _cell_metrics(cell, metric)
            low = max(median - q25, 0.0)
            high = max(q75 - median, 0.0)
            max_top = max(max_top, median + high)
            cells[(i, j)] = ("value", pos, median, low, high)
    if max_top <= 0:
        max_top = 1.0

    for i, bot in enumerate(series):
        style = _bot_style(bot)
        positions, values, lows, highs = [], [], [], []
        for j in range(len(groups)):
            kind, pos, a, b, c = cells[(i, j)]
            if kind == "value":
                positions.append(pos)
                values.append(a)
                lows.append(b)
                highs.append(c)
        if positions:
            ax.bar(
                positions, values, width,
                yerr=[np.array(lows), np.array(highs)], capsize=4,
                label=BOT_DISPLAY.get(bot, bot),
                color=style["color"], edgecolor="#000000", linewidth=0.8,
                hatch=style["hatch"], zorder=3,
                error_kw={"elinewidth": 1.0, "ecolor": "#000000"},
            )

    offset = max_top * 0.025
    marker_h = max_top * 0.045
    for i, bot in enumerate(series):
        for j in range(len(groups)):
            kind, pos, a, b, c = cells[(i, j)]
            if kind == "value":
                ax.text(pos, a + c + offset, format_val(a), ha="center",
                        va="bottom", fontsize=text_fontsize,
                        fontweight="bold", zorder=6)
            elif kind == "fail":
                total = int(a or 0)
                ax.bar([pos], [marker_h], width, color="#ffffff",
                       edgecolor="#000000", linewidth=0.8, hatch="xx",
                       zorder=3)
                label = fail_label if total <= 0 else f"0/{total} (fail)"
                ax.text(pos, marker_h + offset * 0.4, label, ha="center",
                        va="bottom", rotation=90,
                        fontsize=max(6.0, text_fontsize - 0.8),
                        fontweight="bold", zorder=6)
            else:
                ax.text(pos, marker_h * 0.5, missing_label, ha="center",
                        va="bottom", rotation=90,
                        fontsize=max(6.0, text_fontsize - 0.8),
                        fontweight="bold", color="#555555", zorder=6)

    ax.set_xticks(x)
    labels = [str(g) for g in groups]
    ax.set_xticklabels(labels, rotation=rotate,
                       ha="right" if rotate else "center", fontweight="bold")
    ax.set_ylim(0, max_top * 1.30)
    ax.grid(True, axis="y", zorder=0)
    return series, groups


def plot_per_bot_grid(panels: list, nrows: int, ncols: int, title: str,
                      out_base: Path, group_col: str, group_order: list,
                      series_order: list, figsize: tuple[float, float],
                      rotate: int = 0, footer_note: str | None = None,
                      text_fontsize: float = 7.0) -> None:
    """Grid of per-library panels sharing one legend.

    ``panels`` items: ``(row, col, dataframe, metric, panel_title, ylabel)``.
    """
    if not panels:
        return
    fig, axes = plt.subplots(nrows, ncols, figsize=figsize, squeeze=False)
    used = set()
    shared = None
    for row, col, sub, metric, panel_title, ylabel in panels:
        if sub.empty:
            continue
        ax = axes[row][col]
        series, _ = draw_per_bot_panel(
            ax, sub, metric, group_col,
            group_order, series_order, text_fontsize=text_fontsize,
            rotate=rotate)
        ax.set_ylabel(ylabel)
        ax.set_title(panel_title, pad=8)
        used.add((row, col))
        if shared is None:
            shared = ax.get_legend_handles_labels()
    for row in range(nrows):
        for col in range(ncols):
            if (row, col) not in used:
                axes[row][col].axis("off")
    if shared and shared[1]:
        fig.legend(*shared, loc="upper center", bbox_to_anchor=(0.5, 1.015),
                   ncol=min(max(1, len(shared[1])), 4), frameon=False)
    fig.suptitle(title, y=1.055, fontsize=11.5, fontweight="bold")
    if footer_note:
        fig.text(0.01, -0.01, footer_note, ha="left", va="top",
                 fontsize=8.2, style="italic", color="#333333")
    fig.tight_layout()
    save_academic_figure(fig, out_base)
    plt.close(fig)


def plot_w3_split(w3_df: pd.DataFrame, out_base: Path, lang: str) -> None:
    """Plot HTTP/1.1 vs HTTPS/1.1 vs HTTPS/H2 split into two delay subplots."""
    if w3_df.empty:
        return
    t = TEXTS[lang]
    df = w3_df.copy()
    df["bot_disp"] = df["bot"].map(lambda b: BOT_DISPLAY.get(str(b), str(b)))
    df["transport"] = df.apply(transport_label, axis=1)
    df["group_label"] = df["bot_disp"] + "\n" + df["transport"]

    group_order = [
        f"{BOT_DISPLAY[b]}\n{tr}"
        for b in ["baseline", "pengrad", "telebof", "telegrambots"]
        for tr in ["HTTP/1.1", "HTTPS/1.1", "HTTPS/H2"]
    ]
    panels = [
        (0, t["w3_sub_d0"]),
        (30, t["w3_sub_d30"]),
    ]

    fig, axes = plt.subplots(2, 1, figsize=(13.2, 8.6), squeeze=False)
    for ax, (delay, subtitle) in zip(axes[:, 0], panels):
        sub = df[df["mock_send_delay_ms"] == delay].copy()
        if sub.empty:
            continue
        plot_df = collapse_for_plot(
            sub, "group_label", "concurrency", ["throughput_window"])
        series, _ = _draw_grouped(
            ax, plot_df, ["throughput_window"],
            group_col="group_label", series_col="concurrency",
            group_order=group_order, series_order=[64, 5],
            series_labels={64: t["w3_c64"], 5: t["w3_c5"]},
            text_fontsize=7.0,
            rotate=20,
        )
        ax.set_ylabel(t["w3_ylabel"])
        ax.set_title(subtitle, pad=24)
        ax.legend(loc="lower left", bbox_to_anchor=(0.0, 1.01),
                  ncol=len(series), frameon=False)
    fig.suptitle(t["w3_title"], y=1.015, fontsize=11.5, fontweight="bold")
    fig.tight_layout()
    save_academic_figure(fig, out_base)
    plt.close(fig)


def plot_w5(df: pd.DataFrame, out_base: Path, lang: str) -> None:
    if df.empty:
        return
    t = TEXTS[lang]
    metrics = ["send_duration_ms", "rate_limited_429"]
    plot_df = collapse_for_plot(
        df, "rate_limit_mode", "bot", metrics + ["send_messages"])
    if plot_df.empty:
        return
    groups = ["none", "reactive", "proactive"]
    groups = [g for g in groups if g in set(plot_df["rate_limit_mode"])]
    groups += [g for g in sorted(set(plot_df["rate_limit_mode"])) if g not in groups]
    group_labels = {
        "none": t["w5_none"],
        "reactive": t["w5_reactive"],
        "proactive": t["w5_proactive"],
    }
    series = [s for s in ["baseline", "telegrambots", "pengrad", "telebof"]
              if s in set(plot_df["bot"])]
    series += [s for s in sorted(set(plot_df["bot"])) if s not in series]

    fig, axes = plt.subplots(2, 1, figsize=(9.2, 8.6), squeeze=False)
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
                   label=BOT_DISPLAY.get(bot, bot),
                   color=style["color"], edgecolor="#000000",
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
                bar_x = x[j] + (i - (len(series) - 1) / 2.0) * width
                if value <= 0:
                    if metric == "rate_limited_429":
                        ax.text(bar_x, offset * 0.4, "0",
                                ha="center", va="bottom",
                                fontsize=7.2, fontweight="bold")
                    continue
                label = format_val(value)
                base_y = value + hi + offset
                if metric == "send_duration_ms" and group == "none":
                    delivered = float(row.get("send_messages_median", 0.0))
                    total = float(row.get("send_count", 0.0))
                    if total > 0:
                        label += f"\n{delivered:.0f}/{total:.0f}"
                    if i % 2 == 1:
                        ax.annotate(
                            label,
                            xy=(bar_x, value + hi + offset * 0.25),
                            xytext=(bar_x, base_y + max_top * 0.12),
                            ha="center", va="bottom",
                            fontsize=7.2, fontweight="bold",
                            arrowprops={"arrowstyle": "-", "color": "#555555", "lw": 0.8},
                        )
                        continue
                ax.text(bar_x, base_y, label, ha="center", va="bottom",
                        fontsize=7.2, fontweight="bold")
        ax.set_xticks(x)
        ax.set_xticklabels([group_labels.get(g, g) for g in groups],
                           fontweight="bold")
        ax.set_ylim(0, max_top * 1.30 if max_top > 0 else 1.0)
        ax.set_ylabel(t["w5_ylabel_time"] if metric == "send_duration_ms"
                      else t["w5_ylabel_429"])
        ax.set_title(t["w5_sub_time"] if metric == "send_duration_ms"
                     else t["w5_sub_429"], pad=24)
        ax.grid(True, axis="y", zorder=0)
        ax.legend(loc="lower left", bbox_to_anchor=(0.0, 1.01),
                  ncol=min(max(1, len(series)), 4), frameon=False)
    fig.suptitle(t["w5_title"], y=1.015, fontsize=11.5, fontweight="bold")
    fig.tight_layout()
    save_academic_figure(fig, out_base)
    plt.close(fig)


def generate_plots_for_lang(grouped: pd.DataFrame, plots_dir: Path,
                            lang: str, include_telebof_webhook: bool = False) -> None:
    t = TEXTS[lang]

    # ---------------- w1 / w2 -----------------------------------------
    w12 = grouped[(grouped["scenario"].isin(["w1", "w2"]))
                  & (grouped["runs_valid"] > 0)].copy()
    if not include_telebof_webhook:
        # Telebof 2.3.0 has a Request.Builder data race under concurrent API
        # calls (#21); keep it in tables/CLAIMS, omit from webhook charts.
        w12 = w12[w12["bot"] != "telebof"].copy()

    if not w12.empty:
        def w12_label(row) -> str:
            bot = BOT_DISPLAY.get(str(row["bot"]), str(row["bot"]))
            eng = str(row["webhook_engine_label"])
            if str(row["bot"]) == "telegrambots" and eng == "telegrambots":
                eng = t["built_in_javalin"]
            elif eng == "tomcat-vt":
                eng = "Tomcat VT"
            elif eng in ("javalin", "netty", "tomcat"):
                eng = eng.capitalize()
            return f"{bot}\n({eng})"

        w12["group_label"] = w12.apply(w12_label, axis=1)
        w12_order = [
            f"{BOT_DISPLAY['baseline']}\n(Javalin)",
            f"{BOT_DISPLAY['baseline']}\n(Netty)",
            f"{BOT_DISPLAY['pengrad']}\n(Javalin)",
            f"{BOT_DISPLAY['pengrad']}\n(Netty)",
            f"{BOT_DISPLAY['pengrad']}\n(Tomcat)",
            f"{BOT_DISPLAY['pengrad']}\n(Tomcat VT)",
            f"{BOT_DISPLAY['telegrambots']}\n({t['built_in_javalin']})",
        ]
        w12["series"] = w12["scenario"]
        plot_grouped_bars(
            w12,
            [{"metric": "throughput_window",
              "ylabel": t["w12_ylabel"],
              "title": t["w12_subtitle"]}],
            t["w12_title"],
            plots_dir / "w1_w2_webhook_throughput",
            group_col="group_label", series_col="series",
            group_order=w12_order,
            series_order=["w1", "w2"],
            series_labels={"w1": t["w1_series"], "w2": t["w2_series"]},
            figsize=(max(8.2, 1.15 * w12["group_label"].nunique()), 5.0),
        )
        w2 = w12[w12["scenario"] == "w2"].copy()
        if not w2.empty:
            w2["series"] = w2["webhook_ack_mode"]
            plot_grouped_bars(
                w2,
                [{"metric": "ack_p95_ms",
                  "ylabel": t["w2_ack_ylabel"],
                  "title": t["w2_ack_subtitle"]}],
                t["w2_ack_title"],
                plots_dir / "w2_ack_latency_p95",
                group_col="group_label", series_col="series",
                group_order=w12_order,
                series_order=sorted(w2["series"].unique()),
                series_labels={m: t["w2_ack_series"]
                               for m in w2["series"].unique()},
                figsize=(max(8.2, 1.15 * w2["group_label"].nunique()), 5.0),
            )

    # ---------------- w3 ------------------------------------------------
    w3 = grouped[(grouped["scenario"] == "w3")
                 & (grouped["runs_valid"] > 0)].copy()
    if not w3.empty:
        plot_w3_split(w3, plots_dir / "w3_tls_h2_throughput", lang)

    # ---------------- w4 ------------------------------------------------
    # Keep invalid groups: they become explicit "0/N (fail)" markers instead
    # of disappearing from the plot or being folded into a cross-library median.
    w4_all = grouped[(grouped["scenario"] == "w4")
                     & (grouped["bot"] != "telebof")].copy()
    if not w4_all.empty:
        w4_all["size_label"] = w4_all["file_size_bytes"].map(
            lambda v: size_label(v, lang))
        w4_all["op_label"] = w4_all["file_op"].map(
            lambda op: t["op_download"] if op == "download" else t["op_upload"])

        def xmx_disp(v: float) -> str:
            if not v:
                return "?"
            if int(round(v)) >= 1024 and int(round(v)) % 1024 == 0:
                return f"{int(round(v)) // 1024} {'GiB' if lang == 'en' else 'ГиБ'}"
            return f"{int(round(v))} {'MiB' if lang == 'en' else 'МиБ'}"

        w4_all["xmx_label"] = w4_all["xmx_mib"].map(xmx_disp)
        failed_groups = w4_all[
            (w4_all["runs_valid"] == 0) & (w4_all["runs_total"] > 0)]
        note = t["w4_note_512m"] if not failed_groups.empty else None

        def w4_group(row) -> str:
            star = "*" if (
                row["file_size_bytes"] == 20 * 1024 * 1024
                and row["file_op"] == "upload"
                and row["xmx_mib"] <= 512
            ) else ""
            return f"{row['size_label']}\n{row['op_label']} ({row['xmx_label']}){star}"

        w4_all["group_label"] = w4_all.apply(w4_group, axis=1)
        # Explicit numeric order: 100 KB -> 5 MB -> 20 MB, download -> upload, 2 GiB -> 512 MiB
        w4_sorted = w4_all.sort_values(
            ["file_size_bytes", "file_op", "xmx_mib"],
            ascending=[True, True, False],
        )
        w4_order = list(dict.fromkeys(w4_sorted["group_label"].tolist()))
        bot_order = ["baseline", "pengrad", "telegrambots"]
        modes = [("bytes", t["w4_bytes"]), ("stream", t["w4_stream"])]
        extra_mode_labels = {"stream-api": t["w4_stream_api"]}
        for extra_mode in sorted(set(w4_all["file_mode"].dropna())
                                 - {mode for mode, _ in modes}):
            modes.append((extra_mode,
                          extra_mode_labels.get(extra_mode, str(extra_mode))))

        # Overview: one panel per transfer mode, separate bar per library.
        panels = [
            (row, 0, w4_all[w4_all["file_mode"] == mode], "throughput_window",
             mode_label, t["w4_tput_ylabel"])
            for row, (mode, mode_label) in enumerate(modes)
        ]
        plot_per_bot_grid(
            panels, len(modes), 1, t["w4_tput_title"],
            plots_dir / "w4_files_throughput", "group_label",
            w4_order, bot_order,
            figsize=(max(12.0, 1.35 * len(w4_order)), 9.6),
            rotate=20, footer_note=note, text_fontsize=6.4,
        )

        # Overview: GC pause and peak heap, split by transfer mode and library.
        panels = []
        for metric, ylabel, subtitle in [
            ("gc_log_pause_ms", t["w4_gc_pause_ylabel"],
             t["w4_gc_pause_subtitle"]),
            ("heap_mib", t["w4_heap_ylabel"], t["w4_heap_subtitle"]),
        ]:
            for mode, mode_label in modes:
                panels.append((
                    len(panels), 0,
                    w4_all[w4_all["file_mode"] == mode],
                    metric, f"{mode_label}: {subtitle}", ylabel,
                ))
        plot_per_bot_grid(
            panels, 2 * len(modes), 1, t["w4_gc_title"],
            plots_dir / "w4_files_gc_memory", "group_label",
            w4_order, bot_order,
            figsize=(max(12.0, 1.35 * len(w4_order)),
                     3.9 * 2 * len(modes)),
            rotate=20, footer_note=note, text_fontsize=6.4,
        )

        # Focused 5 MB / 20 MB figures: rows = heap limit, columns = mode.
        w4_20 = w4_all[w4_all["file_size_bytes"].isin(
            [5 * 1024 * 1024, 20 * 1024 * 1024])].copy()
        w4_20["size_op_label"] = (w4_20["size_label"] + "\n"
                                  + w4_20["op_label"])
        size_op_order = [
            f"{size_label(size, lang)}\n"
            f"{t['op_download'] if op == 'download' else t['op_upload']}"
            for size in [5 * 1024 * 1024, 20 * 1024 * 1024]
            for op in ["download", "upload"]
        ]
        heap_limits = [512.0, 2048.0]

        panels = []
        for row, xmx in enumerate(heap_limits):
            for col, (mode, mode_label) in enumerate(modes):
                sub = w4_20[(w4_20["xmx_mib"] == xmx)
                            & (w4_20["file_mode"] == mode)]
                panels.append((row, col, sub, "throughput_window",
                               f"{xmx_disp(xmx)}: {mode_label}",
                               t["w4_tput_ylabel"]))
        plot_per_bot_grid(
            panels, 2, len(modes), t["w4_20mb_tput_title"],
            plots_dir / "w4_files_20mb_by_bot_throughput", "size_op_label",
            size_op_order, bot_order,
            figsize=(max(12.4, 5.6 * len(modes)), 9.4), footer_note=note,
            text_fontsize=7.4,
        )

        panels = []
        for row, xmx in enumerate(heap_limits):
            for col, (mode, mode_label) in enumerate(modes):
                sub = w4_20[(w4_20["xmx_mib"] == xmx)
                            & (w4_20["file_mode"] == mode)]
                panels.append((row, col, sub, "heap_mib",
                               f"{xmx_disp(xmx)}: {mode_label}",
                               t["w4_heap_ylabel"]))
        plot_per_bot_grid(
            panels, 2, len(modes), t["w4_20mb_mem_title"],
            plots_dir / "w4_files_20mb_by_bot_memory", "size_op_label",
            size_op_order, bot_order,
            figsize=(max(12.4, 5.6 * len(modes)), 9.4), footer_note=note,
            text_fontsize=7.4,
        )

    # ---------------- w5 ------------------------------------------------
    w5 = grouped[(grouped["scenario"] == "w5")
                 & (grouped["runs_valid"] > 0)].copy()
    if not w5.empty:
        plot_w5(w5, plots_dir / "w5_429_strategies", lang)


def main() -> None:
    setup_academic_style()

    parser = argparse.ArgumentParser()
    parser.add_argument("--results", required=True)
    parser.add_argument("--out", default=None,
                        help="Output directory (default: analysis/<lang>)")
    parser.add_argument(
        "--lang", choices=["en", "ru", "both"], default="en",
        help="Plot/document language: en, ru, or both (both splits plots "
             "into plots/{en,ru}; documents use English)",
    )
    parser.add_argument(
        "--include-telebof-webhook", action="store_true",
        help="Include Telebof in w1/w2 webhook plots despite its Request.Builder data race",
    )
    args = parser.parse_args()

    root = Path(args.results)
    if args.out:
        out = Path(args.out)
    else:
        out = Path("analysis") if args.lang == "both" else Path("analysis") / args.lang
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

    # ---------------- plots (en / ru / both) ---------------------------
    # Tables, CLAIMS.md and summary.md are written in one language; with
    # ``--lang both`` the documents use English and only the plots are split.
    lang = args.lang if args.lang != "both" else "en"
    if args.lang == "both":
        for plot_lang in ("en", "ru"):
            generate_plots_for_lang(
                grouped, plots / plot_lang, plot_lang,
                include_telebof_webhook=args.include_telebof_webhook,
            )
    else:
        generate_plots_for_lang(
            grouped, plots, lang,
            include_telebof_webhook=args.include_telebof_webhook,
        )

    # ---------------- reliability & tables (kept intact) ---------------
    rel_cols = ["dir", "bot", "mode", "scenario", "tag", "tls",
                "http_protocol", "webhook_engine_label", "webhook_ack_mode",
                "file_op", "file_size_bytes", "file_mode", "rate_limit_mode",
                "updates", "send_count", "warmup", "runs_total", "runs_valid",
                "valid_fraction", "oom_runs", "early_exit_runs",
                "timed_out_runs", "unstable", "invalid_reasons"]
    reliability = grouped[rel_cols].sort_values(
        ["scenario", "bot", "webhook_engine_label", "file_op",
         "file_size_bytes", "file_mode", "rate_limit_mode"])
    save_table(reliability, tables / "reliability", lang)

    w12 = grouped[(grouped["scenario"].isin(["w1", "w2"]))
                  & (grouped["runs_valid"] > 0)].copy()
    if not w12.empty:
        w12_cols = ["bot", "webhook_engine_label", "webhook_ack_mode",
                    "scenario", "webhook_concurrency", "threads",
                    "webhook_threads", "updates", "warmup",
                    "runs_valid", "runs_total", "throughput_window_median",
                    "throughput_window_cv", "ack_p95_ms_median",
                    "webhook_ack_ok_median", "webhook_errors_median",
                    "lost_median", "duplicates_median", "unstable"]
        save_table(w12[w12_cols].sort_values(
            ["scenario", "bot", "webhook_engine_label"]), tables / "w1_w2", lang)

    w3 = grouped[(grouped["scenario"] == "w3")
                 & (grouped["runs_valid"] > 0)].copy()
    if not w3.empty:
        w3["transport"] = w3.apply(transport_label, axis=1)
        w3_cols = ["bot", "http_protocol", "tls", "transport",
                   "mock_send_delay_ms", "send_count", "concurrency",
                   "max_requests_per_host",
                   "runs_valid", "runs_total", "throughput_window_median",
                   "throughput_window_cv", "http_h1_median", "http_h2_median",
                   "tls_handshakes_median", "unstable"]
        save_table(w3[w3_cols].sort_values(
            ["bot", "transport", "mock_send_delay_ms", "concurrency"]),
            tables / "w3", lang)

    w4 = grouped[(grouped["scenario"] == "w4")
                 & (grouped["runs_valid"] > 0)].copy()
    if not w4.empty:
        w4_cols = ["bot", "file_op", "file_size_bytes", "file_mode",
                   "xmx_mib", "updates", "runs_valid", "runs_total",
                   "throughput_window_median", "throughput_window_cv",
                   "gc_ms_per_1k_events_median", "gc_log_pause_ms_median",
                   "gc_log_pauses_median", "heap_mib_median",
                   "rss_mib_median", "bytes_downloaded_median",
                   "bytes_uploaded_median", "unstable"]
        save_table(w4[w4_cols].sort_values(
            ["file_op", "file_size_bytes", "file_mode", "bot", "xmx_mib"]),
            tables / "w4", lang)

    w5 = grouped[(grouped["scenario"] == "w5")
                 & (grouped["runs_valid"] > 0)].copy()
    if not w5.empty:
        w5_cols = ["bot", "rate_limit_mode", "rate_global", "rate_per_chat",
                   "rate_limit_global_mock", "rate_limit_per_chat_mock",
                   "rate_limit_burst", "rate_limit_burst_global",
                   "rate_limit_burst_per_chat", "retry_after_sec", "send_count",
                   "runs_valid", "runs_total",
                   "wall_ms_median", "send_duration_ms_median",
                   "send_messages_median", "send_attempts_median",
                   "rate_limited_429_median", "retries_total_median",
                   "loss_median", "errors_median", "unstable"]
        save_table(w5[w5_cols].sort_values(
            ["rate_limit_mode", "bot"]), tables / "w5", lang)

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

    ct = CLAIM_TEXTS[lang]
    u = UNITS[lang]
    for _, row in rows_or_empty(w12):
        add_claim(
            ct["w12_throughput"].format(
                scenario=row['scenario'], bot=row['bot'],
                engine=row['webhook_engine_label'],
                mode=row['webhook_ack_mode']),
            f"{row['throughput_window_median']:.1f} {u['events_s']}",
            w12[(w12["scenario"] == row["scenario"])
                & (w12["bot"] == row["bot"])
                & (w12["webhook_engine_label"] == row["webhook_engine_label"])
                & (w12["webhook_ack_mode"] == row["webhook_ack_mode"])])
        if row["scenario"] == "w2":
            add_claim(
                ct["w2_ack"].format(bot=row['bot'],
                                    engine=row['webhook_engine_label']),
                f"{row['ack_p95_ms_median']:.3f} {u['ms']}",
                w12[(w12["scenario"] == "w2")
                    & (w12["bot"] == row["bot"])
                    & (w12["webhook_engine_label"] == row["webhook_engine_label"])
                    & (w12["webhook_ack_mode"] == row["webhook_ack_mode"])])
    for _, row in rows_or_empty(w3):
        add_claim(
            ct["w3_throughput"].format(
                bot=row['bot'], transport=row['transport'],
                delay=row['mock_send_delay_ms'],
                concurrency=int(row['concurrency'])),
            f"{row['throughput_window_median']:.1f} {u['msgs_s']}",
            w3[(w3["bot"] == row["bot"])
               & (w3["transport"] == row["transport"])
               & (w3["mock_send_delay_ms"] == row["mock_send_delay_ms"])
               & (w3["concurrency"] == row["concurrency"])])
        add_claim(
            ct["w3_http"].format(
                bot=row['bot'], transport=row['transport'],
                delay=row['mock_send_delay_ms'],
                concurrency=int(row['concurrency'])),
            f"h1={int(row['http_h1_median'])} h2={int(row['http_h2_median'])}",
            w3[(w3["bot"] == row["bot"])
               & (w3["transport"] == row["transport"])
               & (w3["mock_send_delay_ms"] == row["mock_send_delay_ms"])
               & (w3["concurrency"] == row["concurrency"])])
    for _, row in rows_or_empty(w4):
        size = size_label(row['file_size_bytes'], lang)
        add_claim(
            ct["w4_throughput"].format(
                bot=row['bot'], op=row['file_op'], size=size,
                mode=row['file_mode'], xmx=int(row['xmx_mib'])),
            f"{row['throughput_window_median']:.1f} {u['events_s']}",
            w4[(w4["bot"] == row["bot"])
               & (w4["file_op"] == row["file_op"])
               & (w4["file_size_bytes"] == row["file_size_bytes"])
               & (w4["file_mode"] == row["file_mode"])
               & (w4["xmx_mib"] == row["xmx_mib"])])
        add_claim(
            ct["w4_gc"].format(
                bot=row['bot'], op=row['file_op'], size=size,
                mode=row['file_mode'], xmx=int(row['xmx_mib'])),
            u["gc"].format(pause=row['gc_log_pause_ms_median'],
                           heap=row['heap_mib_median']),
            w4[(w4["bot"] == row["bot"])
               & (w4["file_op"] == row["file_op"])
               & (w4["file_size_bytes"] == row["file_size_bytes"])
               & (w4["file_mode"] == row["file_mode"])
               & (w4["xmx_mib"] == row["xmx_mib"])])
    for _, row in rows_or_empty(w5):
        add_claim(
            ct["w5_delivery"].format(bot=row['bot'],
                                     mode=row['rate_limit_mode']),
            u["delivered"].format(ms=row['send_duration_ms_median'],
                                  delivered=row['send_messages_median'],
                                  total=row['send_count']),
            w5[(w5["bot"] == row["bot"])
               & (w5["rate_limit_mode"] == row["rate_limit_mode"])])
        add_claim(
            ct["w5_429"].format(bot=row['bot'],
                                mode=row['rate_limit_mode']),
            f"{row['rate_limited_429_median']:.0f}",
            w5[(w5["bot"] == row["bot"])
               & (w5["rate_limit_mode"] == row["rate_limit_mode"])])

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
             doc["claims_unstable_note"], "",
             to_markdown(claims_df, lang), ""]
    (out / "CLAIMS.md").write_text("\n".join(lines))

    # ---------------- summary.md ----------------------------------------
    summary = [doc["summary_title"], "", f"{doc['claims_source']}: `{root}`", "",
               f"- {doc['summary_runs']}: {total_runs}",
               f"- {doc['summary_valid']}: {total_valid} "
               f"({total_valid / total_runs:.1%})",
               f"- {doc['summary_groups']}: {len(grouped)}", ""]
    for scenario in ["w1", "w2", "w3", "w4", "w5"]:
        part = grouped[(grouped["scenario"] == scenario)]
        if part.empty:
            continue
        summary.append(f"## {scenario}")
        summary.append("")
        summary.append(f"- {doc['summary_groups']}: {len(part)}")
        summary.append(f"- {doc['summary_runs']}: {int(part['runs_total'].sum())}")
        summary.append(f"- {doc['summary_valid']}: {int(part['runs_valid'].sum())}")
        summary.append("")
        if scenario in ("w1", "w2"):
            cols = ["scenario", "bot", "webhook_engine_label",
                    "webhook_ack_mode", "updates", "runs_valid", "runs_total",
                    "throughput_window_median", "throughput_window_cv",
                    "ack_p95_ms_median", "webhook_ack_ok_median",
                    "lost_median", "duplicates_median", "unstable"]
            summary.append(to_markdown(part[cols].sort_values(
                ["scenario", "bot", "webhook_engine_label"]), lang))
        elif scenario == "w3":
            part = part.copy()
            part["transport"] = part.apply(transport_label, axis=1)
            cols = ["bot", "transport", "mock_send_delay_ms", "concurrency",
                    "send_count", "runs_valid", "runs_total",
                    "throughput_window_median", "throughput_window_cv",
                    "http_h1_median", "http_h2_median", "unstable"]
            summary.append(to_markdown(part[cols].sort_values(
                ["bot", "transport", "mock_send_delay_ms", "concurrency"]), lang))
        elif scenario == "w4":
            cols = ["bot", "file_op", "file_size_bytes", "file_mode",
                    "xmx_mib", "updates", "runs_valid", "runs_total",
                    "throughput_window_median", "throughput_window_cv",
                    "gc_log_pause_ms_median", "heap_mib_median", "unstable"]
            summary.append(to_markdown(part[cols].sort_values(
                ["file_op", "file_size_bytes", "file_mode", "bot", "xmx_mib"]),
                lang))
        elif scenario == "w5":
            cols = ["bot", "rate_limit_mode", "send_count", "runs_valid",
                    "runs_total", "send_duration_ms_median",
                    "send_duration_ms_cv", "send_messages_median",
                    "rate_limited_429_median", "loss_median", "unstable"]
            summary.append(to_markdown(part[cols].sort_values(
                ["rate_limit_mode", "bot"]), lang))
    unstable = grouped[grouped["unstable"]].copy()
    if not unstable.empty:
        unstable["tag"] = unstable["tag"].fillna("")
        summary.extend([
            doc["summary_stability"],
            "",
            doc["summary_stability_intro"],
            "",
            to_markdown(unstable[[
                "scenario", "bot", "tag", "webhook_engine_label",
                "runs_valid", "runs_total", "throughput_window_cv",
                "wall_ms_cv"]].sort_values(["scenario", "bot"]), lang),
        ])
    summary.extend([
        doc["summary_plots"],
        "",
        "- `plots/w1_w2_webhook_throughput.{pdf,eps,svg,png}`",
        "- `plots/w2_ack_latency_p95.{pdf,eps,svg,png}`",
        "- `plots/w3_tls_h2_throughput.{pdf,eps,svg,png}`",
        "- `plots/w4_files_throughput.{pdf,eps,svg,png}`",
        "- `plots/w4_files_gc_memory.{pdf,eps,svg,png}`",
        "- `plots/w4_files_20mb_by_bot_throughput.{pdf,eps,svg,png}`",
        "- `plots/w4_files_20mb_by_bot_memory.{pdf,eps,svg,png}`",
        "- `plots/w5_429_strategies.{pdf,eps,svg,png}`",
        "",
        doc["summary_tables_note"],
        "",
    ])
    (out / "summary.md").write_text("\n".join(summary))

    print(f"Wrote analysis to {out} ({len(df)} runs, {len(grouped)} groups, lang={args.lang})")


if __name__ == "__main__":
    main()
