#!/usr/bin/env python3
"""Reproducible benchmark runner for the Telegram Java bots benchmark.

Only the Python standard library is used. Python was chosen over Java because
the runner is process orchestration plus JSON/CSV post-processing; stdlib
subprocess/json/statistics keeps it dependency-free and easy to inspect.

Examples:
    python3 runner/runner.py run --matrix runner/matrix-acceptance.json
    python3 runner/runner.py summarize --results results/20261204-030000
    python3 runner/runner.py calibrate --cpus-system 12-19 --cpus-load 0-11
"""

from __future__ import annotations

import argparse
import csv
import datetime as dt
import json
import math
import os
import platform
import re
import shlex
import shutil
import socket
import statistics
import subprocess
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def display_path(value):
    """Return a path relative to the harness root when possible."""
    path = Path(value)
    if path.is_absolute():
        try:
            return str(path.relative_to(ROOT))
        except ValueError:
            return str(path)
    if path.parts[:1] == (ROOT.name,):
        return str(Path(*path.parts[1:]))
    return str(path)


def scrub_text(text):
    """Remove machine-specific repository prefixes from generated artifacts."""
    root = str(ROOT)
    repo = str(ROOT.parent)
    home = str(Path.home())
    text = text.replace(root + os.sep, "")
    text = text.replace(repo + os.sep, "")
    text = text.replace(root, "")
    text = text.replace(repo, "")
    text = text.replace(home + os.sep, "~/")
    text = text.replace(home, "~")
    return text


def scrub_obj(value):
    if isinstance(value, str):
        return scrub_text(value)
    if isinstance(value, dict):
        return {key: scrub_obj(item) for key, item in value.items()}
    if isinstance(value, list):
        return [scrub_obj(item) for item in value]
    return value


def scrub_file(path):
    try:
        text = Path(path).read_text(errors="ignore")
    except OSError:
        return
    cleaned = scrub_text(text)
    if cleaned != text:
        Path(path).write_text(cleaned)


INSTALL = {
    "baseline": ROOT / "bot-baseline/build/install/bot-baseline/bin/bot-baseline",
    "telegrambots": ROOT / "bot-telegrambots/build/install/bot-telegrambots/bin/bot-telegrambots",
    # Diagnostic: TelegramBots 10.4.0 with OkHttp 5.3.2 instead of 4.12.0.
    # Build it with scripts/make-telegrambots-okhttp5.sh.
    "telegrambots5": ROOT / "build/telegrambots-okhttp5/bin/bot-telegrambots",
    "pengrad": ROOT / "bot-pengrad/build/install/bot-pengrad/bin/bot-pengrad",
    "telebof": ROOT / "bot-telebof/build/install/bot-telebof/bin/bot-telebof",
}
MOCK_BIN = ROOT / "mock-server/build/install/mock-server/bin/mock-server"
CALIBRATE_BIN = ROOT / "mock-calibrate/build/install/mock-calibrate/bin/mock-calibrate"
TOKEN = "123456:TESTTOKEN"


# --------------------------------------------------------------------------
# small helpers
# --------------------------------------------------------------------------

def run(cmd, *, timeout=None, env=None, check=False):
    return subprocess.run(cmd, cwd=ROOT, text=True, capture_output=True,
                          timeout=timeout, env=env, check=check)


def http_json(url, payload=None, timeout=10.0):
    data = None
    headers = {}
    if payload is not None:
        data = json.dumps(payload).encode()
        headers["Content-Type"] = "application/json"
    request = urllib.request.Request(url, data=data, headers=headers,
                                     method="POST" if data is not None else "GET")
    with urllib.request.urlopen(request, timeout=timeout) as response:
        return json.loads(response.read().decode())


def free_port():
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
        sock.bind(("127.0.0.1", 0))
        return sock.getsockname()[1]


def wait_http(url, timeout=30.0):
    deadline = time.time() + timeout
    last = None
    while time.time() < deadline:
        try:
            http_json(url, timeout=2.0)
            return True
        except Exception as exc:  # noqa: BLE001 - startup probe
            last = exc
            time.sleep(0.1)
    raise RuntimeError(f"service did not start: {url}: {last}")


def parse_cpu_list(value):
    cpus = []
    for part in str(value).split(","):
        part = part.strip()
        if not part:
            continue
        if "-" in part:
            lo, hi = part.split("-", 1)
            cpus.extend(range(int(lo), int(hi) + 1))
        else:
            cpus.append(int(part))
    return cpus


def compact_cpu_list(cpus):
    cpus = sorted(set(cpus))
    if not cpus:
        return ""
    ranges = []
    start = prev = cpus[0]
    for cpu in cpus[1:]:
        if cpu == prev + 1:
            prev = cpu
            continue
        ranges.append(str(start) if start == prev else f"{start}-{prev}")
        start = prev = cpu
    ranges.append(str(start) if start == prev else f"{start}-{prev}")
    return ",".join(ranges)


def topology():
    """Read lscpu --extended and split P-cores (high max MHz) from E-cores."""
    out = run(["lscpu", "--extended"]).stdout.splitlines()
    rows = []
    header = None
    for line in out:
        if line.strip().startswith("CPU "):
            header = line.split()
            continue
        if header is None:
            continue
        parts = line.split()
        if len(parts) < len(header):
            continue
        row = dict(zip(header, parts))
        try:
            rows.append({
                "cpu": int(row["CPU"]),
                "core": int(row["CORE"]),
                "max_mhz": float(row["MAXMHZ"]),
                "mhz": float(row["MHZ"]),
            })
        except (KeyError, ValueError):
            continue
    if not rows:
        n = os.cpu_count() or 1
        return {"p_cpus": list(range(n // 2)), "e_cpus": list(range(n // 2, n)),
                "source": "fallback", "rows": []}
    max_mhz = max(row["max_mhz"] for row in rows)
    # Hybrid Intel parts expose a clear max-frequency gap. Anything within 10%
    # of the highest bin is treated as a P-core.
    p_cpus = [row["cpu"] for row in rows if row["max_mhz"] >= max_mhz * 0.9]
    e_cpus = [row["cpu"] for row in rows if row["cpu"] not in set(p_cpus)]
    if not e_cpus:
        half = len(rows) // 2
        p_cpus = [row["cpu"] for row in rows[:half]]
        e_cpus = [row["cpu"] for row in rows[half:]]
    return {"p_cpus": sorted(p_cpus), "e_cpus": sorted(e_cpus),
            "source": "lscpu --extended", "rows": rows}


def governors():
    values = {}
    base = Path("/sys/devices/system/cpu")
    for cpu in base.glob("cpu[0-9]*"):
        path = cpu / "cpufreq/scaling_governor"
        try:
            values[cpu.name] = path.read_text().strip()
        except OSError:
            continue
    return values


def sensors():
    """Temperature and current frequency snapshot, for the run metadata."""
    temperatures = {}
    for zone in sorted(Path("/sys/class/thermal").glob("thermal_zone*")):
        try:
            temperatures[zone.name] = round(
                int((zone / "temp").read_text().strip()) / 1000.0, 2)
        except (OSError, ValueError):
            continue
    frequencies = {}
    base = Path("/sys/devices/system/cpu")
    for cpu in sorted(base.glob("cpu[0-9]*")):
        path = cpu / "cpufreq/scaling_cur_freq"
        try:
            frequencies[cpu.name] = round(int(path.read_text().strip()) / 1000.0, 1)
        except (OSError, ValueError):
            continue
    values = list(frequencies.values())
    return {
        "temperatures_c": temperatures,
        "frequencies_mhz": frequencies,
        "frequency_min_mhz": min(values) if values else None,
        "frequency_max_mhz": max(values) if values else None,
        "frequency_avg_mhz": round(statistics.fmean(values), 1) if values else None,
    }


def host_metadata(cpu_map):
    gov = governors()
    non_perf = sorted({name for name in gov.values() if name != "performance"})
    meminfo = {}
    try:
        for line in Path("/proc/meminfo").read_text().splitlines():
            key, _, rest = line.partition(":")
            meminfo[key] = rest.strip()
    except OSError:
        pass
    model = ""
    try:
        for line in Path("/proc/cpuinfo").read_text().splitlines():
            if line.startswith("model name"):
                model = line.split(":", 1)[1].strip()
                break
    except OSError:
        pass
    return {
        "hostname": socket.gethostname(),
        "kernel": platform.release(),
        "cpu_model": model,
        "logical_cpus": os.cpu_count(),
        "memory": meminfo.get("MemTotal", ""),
        "governors": sorted(set(gov.values())),
        "governor_warning": (f"governors not performance: {', '.join(non_perf)}"
                             if non_perf else None),
        "sensors": sensors(),
        "cpu_map": cpu_map,
    }


def java_processes():
    """Java processes other than this runner's own children (preflight check)."""
    try:
        result = run(["ps", "-eo", "pid=,args="])
    except Exception:  # noqa: BLE001
        return []
    rows = []
    for line in result.stdout.splitlines():
        pid, _, args = line.strip().partition(" ")
        if not args:
            continue
        executable = args.split()[0]
        if os.path.basename(executable) != "java":
            continue
        if "runner.py" in args:
            continue
        rows.append(f"{pid} {args}")
    return rows


def java_version(jdk=None):
    if jdk:
        cmd = [str(Path(jdk) / "bin" / "java"), "-version"]
    else:
        cmd = ["java", "-version"]
    try:
        result = run(cmd)
        lines = result.stderr.splitlines()
        return lines[0] if lines else "unknown"
    except Exception:  # noqa: BLE001
        return "unknown"


def library_versions(jdk=None):
    versions = {}
    for bot in ("telegrambots", "pengrad", "telebof"):
        libdir = ROOT / f"bot-{bot}/build/install/bot-{bot}/lib"
        jars = []
        if libdir.is_dir():
            for jar in sorted(libdir.glob("*.jar")):
                name = jar.name
                if (name.startswith("telegrambots-") or
                        name.startswith("java-telegram-bot-api-") or
                        name.startswith("telebof-")):
                    jars.append(name)
        versions[bot] = jars
    commits = {}
    for name in ("TelegramBots", "java-telegram-bot-api", "telebof"):
        path = ROOT.parent / "libs" / name
        try:
            result = run(["git", "-C", str(path), "rev-parse", "HEAD"], timeout=5)
            commits[name] = result.stdout.strip() if result.returncode == 0 else "n/a"
        except Exception:  # noqa: BLE001
            commits[name] = "n/a"
    try:
        result = run(["git", "-C", str(ROOT), "rev-parse", "HEAD"], timeout=5)
        main_commit = result.stdout.strip() if result.returncode == 0 else "n/a"
    except Exception:  # noqa: BLE001
        main_commit = "n/a"
    return {
        "java": java_version(jdk),
        "jdk_path": jdk,
        "main_commit": main_commit,
        "library_commits": commits,
        "library_jars": versions,
    }


def pgrep_leftovers():
    try:
        result = run(["pgrep", "-af", "mock-server|bot-(baseline|telegrambots|pengrad|telebof)"])
    except Exception:  # noqa: BLE001
        return []
    rows = []
    for line in result.stdout.splitlines():
        if "runner.py" in line:
            continue
        rows.append(line)
    return rows


# --------------------------------------------------------------------------
# matrix / scenario derivation
# --------------------------------------------------------------------------

def load_matrix(path):
    data = json.loads(Path(path).read_text())
    data.setdefault("corpus", "corpus/corpus-50000.jsonl")
    data.setdefault("pause_sec", 3)
    data.setdefault("java_opts", ["-Xms2g", "-Xmx2g", "-XX:+UseG1GC"])
    data.setdefault("mock", {})
    data["mock"].setdefault("event_loops", 4)
    data["mock"].setdefault("hold_max_seconds", 1)
    data["mock"].setdefault("java_opts", ["-Xms2g", "-Xmx2g", "-XX:+UseG1GC"])
    data.setdefault("cpu", {})
    data.setdefault("runs", [])
    # JAVA_HOME_25 is the opt-in switch for the JDK 25 experiment. The path is
    # copied into the saved matrix and into every run record.
    if not data.get("jdk") and os.environ.get("JAVA_HOME_25"):
        data["jdk"] = os.environ["JAVA_HOME_25"]
    return data


def derive(entry, matrix):
    e = dict(entry)
    scenario = e.get("scenario", "s1b")
    updates = int(e.get("updates", 0))
    if scenario == "s1a":
        updates = updates or 50000
        expected = updates
        send_count = 0
        mock = {"name": "s1", "updates": updates, "expectedSends": 0}
        db_delay = 0
        send_mode = "sync"
    elif scenario == "s1b":
        updates = updates or 5000
        expected = updates
        send_count = 0
        mock = {"name": "s1", "updates": updates, "expectedSends": updates}
        db_delay = 0
        send_mode = "sync"
    elif scenario == "s2":
        updates = updates or 1000
        expected = updates
        send_count = 0
        mock = {"name": "s2", "updates": updates, "expectedSends": updates}
        db_delay = int(e.get("delay_ms", 50))
        send_mode = "sync"
    elif scenario == "s3":
        updates = 0
        expected = 0
        send_count = int(e.get("send_count", 5000))
        mock = {"name": "s3", "updates": 0, "expectedSends": send_count,
                "sendMessageDelayMs": int(e.get("mock_send_delay_ms", 0))}
        db_delay = 0
        send_mode = e.get("send_mode", "sync")
    else:
        raise ValueError(f"unknown scenario {scenario}")

    mock["warmupUpdates"] = int(e.get("warmup", 0))
    mock["holdMaxSeconds"] = int(e.get("hold_max_seconds",
                                       matrix["mock"]["hold_max_seconds"]))
    e.update({
        "scenario": scenario,
        "updates": updates,
        "expected": expected,
        "send_count": send_count,
        "send_mode": send_mode,
        "mock_send_delay_ms": int(e.get("mock_send_delay_ms", 0)),
        "db_delay": db_delay,
        "mock": mock,
        "threads": e.get("threads", 8),
        "concurrency": int(e.get("concurrency", 0)),
        "db_pool": int(e.get("db_pool", 0)),
        "warmup": int(e.get("warmup", 0)),
        "runs": int(e.get("runs", 1)),
        "tag": str(e.get("tag", "")),
        "queue_capacity": int(e.get("queue_capacity", 0)),
        "queue_policy": str(e.get("queue_policy", "unbounded")).lower(),
        "order_by_chat": bool(e.get("order_by_chat", False)),
        "db_stall_at": int(e.get("db_stall_at", 0)),
        "db_stall_ms": int(e.get("db_stall_ms", 0)),
        "db_stall_count": int(e.get("db_stall_count", 0)),
        "require_in_order": bool(e.get("require_in_order", False)),
        "telebof_virtual": bool(e.get("telebof_virtual", False)),
        "telegrambots_direct_dispatcher": bool(
            e.get("telegrambots_direct_dispatcher", False)),
        "jdk": e.get("jdk") or matrix.get("jdk"),
    })
    return e


def expected_seconds(entry):
    if entry.get("timeout_sec"):
        return float(entry["timeout_sec"])
    scenario = entry["scenario"]
    if scenario == "s3":
        parallel = entry["threads"]
        parallel = entry["send_count"] if parallel == "virtual" else int(parallel)
        parallel = max(1, parallel)
        if entry.get("concurrency"):
            parallel = min(parallel, int(entry["concurrency"]))
        return 5.0 + entry["send_count"] * (entry["mock"].get("sendMessageDelayMs", 0) + 1) \
            / parallel / 1000.0
    parallel = entry["threads"]
    parallel = entry["updates"] if parallel == "virtual" else int(parallel)
    parallel = max(1, parallel)
    if scenario == "s2":
        if entry.get("db_pool"):
            parallel = min(parallel, int(entry["db_pool"]))
        if entry.get("concurrency"):
            parallel = min(parallel, int(entry["concurrency"]))
    per_update = entry["db_delay"] / 1000.0 if scenario == "s2" else 0.0005
    return 3.0 + entry["updates"] * per_update / parallel


# --------------------------------------------------------------------------
# GC log / OOM diagnostics
# --------------------------------------------------------------------------

GC_PAUSE = re.compile(
    r"Pause\s+(.+?)\s+(\d+)([KMG])->(\d+)([KMG])\((\d+)([KMG])\)\s+([0-9.]+)ms")
GC_OLD_REGIONS = re.compile(r"Old regions:\s*(\d+)->(\d+)")
OOM_LINE = "OutOfMemoryError"


def size_bytes(value, unit):
    value = int(value)
    if unit == "K":
        return value * 1024
    if unit == "M":
        return value * 1024 * 1024
    if unit == "G":
        return value * 1024 * 1024 * 1024
    return value


def parse_gc_log(path):
    """Summarize the pause lines of a -Xlog:gc* file.

    A pause summary looks like
    ``GC(11) Pause Young (Prepare Mixed) ... 556M->263M(2048M) 6.078ms``.
    ``after`` is the heap used after the collection, i.e. the live set that
    survived that GC. The per-run live set used in the report is the maximum
    ``after`` value, which is the same quantity used in docs/GC_ANALYSIS.md.
    """
    result = {
        "pauses": 0,
        "pause_ms": 0.0,
        "after_gc_max_bytes": 0,
        "after_gc_last_bytes": 0,
        "after_gc_median_bytes": 0,
        "before_gc_max_bytes": 0,
        "heap_max_bytes": 0,
        "old_regions_last": None,
        "mixed_or_full": 0,
    }
    try:
        text = Path(path).read_text(errors="ignore")
    except OSError:
        return result
    afters = []
    for match in GC_PAUSE.finditer(text):
        kind = match.group(1)
        before = size_bytes(match.group(2), match.group(3))
        after = size_bytes(match.group(4), match.group(5))
        heap = size_bytes(match.group(6), match.group(7))
        result["pauses"] += 1
        result["pause_ms"] += float(match.group(8))
        result["before_gc_max_bytes"] = max(result["before_gc_max_bytes"], before)
        result["heap_max_bytes"] = max(result["heap_max_bytes"], heap)
        afters.append(after)
        if "Pause Full" in kind or "Pause Young (Mixed)" in kind:
            result["mixed_or_full"] += 1
    if afters:
        result["after_gc_max_bytes"] = max(afters)
        result["after_gc_last_bytes"] = afters[-1]
        result["after_gc_median_bytes"] = statistics.median(afters)
    old = GC_OLD_REGIONS.findall(text)
    if old:
        result["old_regions_last"] = int(old[-1][1])
    result["pause_ms"] = round(result["pause_ms"], 3)
    return result


def oom_details(text):
    """Return the thread names and messages of OutOfMemoryError occurrences."""
    if OOM_LINE not in text:
        return {"threads": [], "messages": []}
    lines = text.splitlines()
    threads = []
    messages = []
    for index, line in enumerate(lines):
        if OOM_LINE not in line:
            continue
        message = line.strip()
        messages.append(message)
        thread = None
        same_line = re.search(r'Exception in thread "([^"]+)"', line)
        if same_line:
            thread = same_line.group(1)
        if thread is None:
            logged = re.match(r"\[([^\]]+)\]\s+(?:ERROR|WARN|FATAL)\b", line)
            if logged:
                thread = logged.group(1)
        if thread is None:
            # A stack trace prints the "Exception in thread ..." line first.
            # Do not cross an earlier OOM line: it may belong to another thread.
            for previous in range(index - 1, max(-1, index - 10), -1):
                if OOM_LINE in lines[previous]:
                    break
                found = re.search(r'Exception in thread "([^"]+)"', lines[previous])
                if found:
                    thread = found.group(1)
                    break
                # slf4j/logback style: "[pool-1-thread-1] ERROR ..."
                logged = re.match(r"\[([^\]]+)\]\s+(?:ERROR|WARN|FATAL)\b",
                                  lines[previous])
                if logged:
                    thread = logged.group(1)
                    break
        if thread is not None and thread not in threads:
            threads.append(thread)
    return {"threads": threads, "messages": messages}


def heap_mib_from_opts(java_opts):
    """Effective -Xmx from an option list (the last -Xmx wins)."""
    heap = None
    for option in java_opts or []:
        if option.startswith("-Xmx"):
            value = option[4:].strip()
            match = re.fullmatch(r"(\d+)([KMGkmg])", value)
            if match:
                heap = size_bytes(match.group(1), match.group(2).upper())
    return round(heap / 1048576.0, 1) if heap else None


def partial_metrics(stats):
    """Window numbers from the mock for a run that could not write metrics.

    For WARMUP=0 the mock window is the whole run. It is used only for OOM
    runs, where the bot dies before Metrics.stopAndJson can write metrics.json.
    """
    time_block = stats.get("time", {}) if isinstance(stats, dict) else {}
    counts = stats.get("counts", {}) if isinstance(stats, dict) else {}
    wall_ms = time_block.get("window_duration_ms")
    throughput = time_block.get("window_throughput_updates_per_sec")
    if not wall_ms:
        wall_ms = time_block.get("duration_first_to_last_reply_ms")
    if not throughput and wall_ms:
        throughput = (counts.get("unique_replied", 0) * 1000.0 / wall_ms)
    return {
        "wall_ms": wall_ms or 0.0,
        "throughput_window": throughput or 0.0,
        "events_in_window": counts.get("unique_replied", 0),
        "source": "mock-window",
    }


# --------------------------------------------------------------------------
# one run
# --------------------------------------------------------------------------

def run_one(entry, matrix, out_dir, *, pin=True, cpu_map=None,
            host=None, versions=None):
    out_dir.mkdir(parents=True, exist_ok=True)
    port = free_port()
    bot_name = entry["bot"]
    bot_bin = INSTALL.get(bot_name)
    if bot_bin is None or not bot_bin.exists():
        raise RuntimeError(f"missing installDist binary for {bot_name}: {bot_bin}")
    if not MOCK_BIN.exists():
        raise RuntimeError(f"missing mock binary: {MOCK_BIN}")

    cpu_map = cpu_map or {}
    bot_cpus = cpu_map.get("bot", "")
    system_cpus = cpu_map.get("system", "")
    use_taskset = pin and shutil.which("taskset") and bot_cpus and system_cpus

    mock_log = out_dir / "mock.log"
    mock_cmd = [str(MOCK_BIN), f"--port={port}",
                f"--corpus={display_path(matrix['corpus'])}",
                f"--event-loops={matrix['mock']['event_loops']}",
                f"--hold-max-seconds={matrix['mock']['hold_max_seconds']}"]
    if use_taskset:
        mock_cmd = ["taskset", "-c", system_cpus] + mock_cmd
    mock_env = dict(os.environ)
    mock_env["JAVA_OPTS"] = " ".join(matrix["mock"]["java_opts"])
    mock_proc = None
    with open(mock_log, "wb") as mock_out:
        mock_proc = subprocess.Popen(mock_cmd, cwd=ROOT, stdout=mock_out,
                                     stderr=subprocess.STDOUT, env=mock_env)
    started = time.time()
    jdk = entry.get("jdk") or matrix.get("jdk")
    timed_out = False
    early_exit = False
    oom_abort = False
    bot_proc = None
    exit_code = None
    stats = {}
    metrics = {}
    scenario_response = {}
    gc_log = out_dir / "gc.log"
    try:
        wait_http(f"http://127.0.0.1:{port}/_control/stats", timeout=30)
        http_json(f"http://127.0.0.1:{port}/_control/reset", payload={})
        scenario_response = http_json(f"http://127.0.0.1:{port}/_control/scenario",
                                      payload=entry["mock"])

        bot_log = out_dir / "bot.log"
        metrics_path = out_dir / "metrics.json"
        gc_log = out_dir / "gc.log"
        dump_path = out_dir / "dump.csv"
        env = dict(os.environ)
        if jdk:
            env["JAVA_HOME"] = str(jdk)
            env["PATH"] = f"{Path(jdk) / 'bin'}:{env.get('PATH', '')}"
        env.update({
            "MOCK_URL": f"http://127.0.0.1:{port}",
            "TOKEN": TOKEN,
            "SCENARIO": entry["scenario"],
            "EXPECTED": str(entry["expected"]),
            "SEND_COUNT": str(entry["send_count"]),
            "SEND_MODE": entry["send_mode"],
            "MODE": entry["mode"],
            "METRICS_OUT": display_path(metrics_path),
            "THREADS": str(entry["threads"]),
            "EXECUTOR": "virtual" if entry["threads"] == "virtual" else "platform",
            "CONCURRENCY": str(entry["concurrency"]),
            "DB_POOL": str(entry["db_pool"]),
            "DB_DELAY_MS": str(entry["db_delay"]),
            "WARMUP": str(entry["warmup"]),
            "QUEUE_CAPACITY": str(entry["queue_capacity"]),
            "QUEUE_POLICY": entry["queue_policy"],
            "ORDER_BY_CHAT": "true" if entry["order_by_chat"] else "false",
            "DB_STALL_AT": str(entry["db_stall_at"]),
            "DB_STALL_MS": str(entry["db_stall_ms"]),
            "DB_STALL_COUNT": str(entry["db_stall_count"]),
            "TELEBOF_NUM_THREADS": "1" if (bot_name == "telebof" and entry["mode"] == "tuned")
            else str(entry.get("telebof_num_threads", 2)),
            "TELEBOF_VIRTUAL": "true" if entry.get("telebof_virtual") else "false",
            "TELEGRAMBOTS_DIRECT_DISPATCHER": "true"
            if entry.get("telegrambots_direct_dispatcher") else "false",
            "GC_LOG": display_path(gc_log),
        })
        if entry.get("telebof_filter"):
            env["TELEBOF_FILTER"] = str(entry["telebof_filter"])
        java_opts = list(entry.get("java_opts") or matrix["java_opts"])
        java_opts.append(f"-Xlog:gc*:file={display_path(gc_log)}")
        env["JAVA_OPTS"] = " ".join(java_opts)

        bot_cmd = [str(bot_bin)]
        if use_taskset:
            bot_cmd = ["taskset", "-c", bot_cpus] + bot_cmd
        with open(bot_log, "wb") as bot_out:
            bot_proc = subprocess.Popen(bot_cmd, cwd=ROOT, stdout=bot_out,
                                        stderr=subprocess.STDOUT, env=env)

        timeout_sec = expected_seconds(entry) * float(entry.get("timeout_factor", 3.0))
        deadline = time.time() + timeout_sec
        bot_exited_at = None
        oom_seen_at = None
        stats = {}
        while True:
            remaining = deadline - time.time()
            if remaining <= 0:
                stats = {"completed": False, "await_error": "timeout"}
                timed_out = True
                break
            poll_sec = min(1.0, max(0.1, remaining))
            poll_url = (f"http://127.0.0.1:{port}/_control/await"
                        f"?timeoutSec={poll_sec:.2f}")
            try:
                stats = http_json(poll_url, timeout=poll_sec + 3.0)
            except Exception as exc:  # noqa: BLE001 - timeout is a run outcome
                stats = {"completed": False, "await_error": str(exc)}
            if stats.get("completed"):
                break
            # OOM abort: once the log contains OutOfMemoryError, give the bot
            # a short grace period to finish a last in-flight send, then stop.
            # Without this an OOM in a library thread leaves the JVM alive and
            # burns the full scenario timeout on every run.
            if oom_seen_at is None and bot_log.exists():
                try:
                    if OOM_LINE in bot_log.read_text(errors="ignore"):
                        oom_seen_at = time.time()
                except OSError:
                    pass
            if oom_seen_at is not None and time.time() - oom_seen_at >= 5.0:
                oom_abort = True
                stats = {"completed": False,
                         "await_error": "OutOfMemoryError; mock not completed within 5s"}
                break
            # Early exit: the bot is gone, but the mock has not completed.
            # Wait 5 s for in-flight sends/stats to settle, then close the run
            # as invalid instead of burning the full scenario timeout.
            if bot_proc.poll() is not None:
                if bot_exited_at is None:
                    bot_exited_at = time.time()
                elif time.time() - bot_exited_at >= 5.0:
                    early_exit = True
                    stats = {"completed": False,
                             "await_error": "bot exited; mock not completed within 5s"}
                    break
            else:
                bot_exited_at = None
        # Give the bot a short grace period to write metrics and halt.
        if oom_abort and bot_proc.poll() is None:
            bot_proc.kill()
        try:
            exit_code = bot_proc.wait(timeout=10)
        except subprocess.TimeoutExpired:
            timed_out = True
            bot_proc.kill()
            exit_code = bot_proc.wait(timeout=10)
        try:
            stats = http_json(f"http://127.0.0.1:{port}/_control/stats", timeout=10)
        except Exception as exc:  # noqa: BLE001
            stats.setdefault("errors", []).append(f"stats: {exc}")
        try:
            http_json(f"http://127.0.0.1:{port}/_control/dump?path={dump_path}",
                      timeout=30)
        except Exception as exc:  # noqa: BLE001
            stats.setdefault("errors", []).append(f"dump: {exc}")
        if metrics_path.exists():
            try:
                metrics = json.loads(metrics_path.read_text())
            except Exception as exc:  # noqa: BLE001
                metrics = {"metrics_error": str(exc)}
    finally:
        if bot_proc is not None and bot_proc.poll() is None:
            bot_proc.kill()
            try:
                bot_proc.wait(timeout=10)
            except subprocess.TimeoutExpired:
                pass
        if mock_proc is not None:
            mock_proc.terminate()
            try:
                mock_proc.wait(timeout=10)
            except subprocess.TimeoutExpired:
                mock_proc.kill()
                mock_proc.wait(timeout=10)

    scenario_response = scrub_obj(scenario_response)
    stats = scrub_obj(stats)
    metrics = scrub_obj(metrics)
    for artifact in ("bot.log", "mock.log", "metrics.json", "gc.log"):
        scrub_file(out_dir / artifact)

    duration = time.time() - started
    reasons = []
    if timed_out:
        reasons.append("timeout")
    if early_exit:
        reasons.append("bot_exited_mock_incomplete")
    if exit_code != 0:
        reasons.append(f"exit={exit_code}")
    counts = stats.get("counts", {}) if isinstance(stats, dict) else {}
    if entry.get("require_in_order") and counts.get("out_of_order_replies", 0) != 0:
        reasons.append(f"out_of_order={counts.get('out_of_order_replies')}")
    if entry["scenario"] == "s1a":
        handled = metrics.get("handled")
        if handled != entry["expected"]:
            reasons.append(f"handled={handled}")
        if metrics.get("errors", 0) != 0:
            reasons.append(f"errors={metrics.get('errors')}")
        if not stats.get("completed"):
            reasons.append("not_completed")
    elif entry["scenario"] == "s3":
        if counts.get("send_messages", 0) < entry["send_count"]:
            reasons.append(f"send_messages={counts.get('send_messages')}")
        if metrics.get("errors", 0) != 0:
            reasons.append(f"errors={metrics.get('errors')}")
        if not stats.get("completed"):
            reasons.append("not_completed")
    else:
        if counts.get("lost", 0) != 0:
            reasons.append(f"lost={counts.get('lost')}")
        if counts.get("duplicates", 0) != 0:
            reasons.append(f"duplicates={counts.get('duplicates')}")
        if metrics.get("errors", 0) != 0:
            reasons.append(f"errors={metrics.get('errors')}")
        if not stats.get("completed"):
            reasons.append("not_completed")

    bot_log_text = ""
    try:
        bot_log_text = (out_dir / "bot.log").read_text(errors="ignore")
    except OSError:
        pass
    oom_info = oom_details(bot_log_text)
    oom = bool(oom_info["messages"]) or OOM_LINE in bot_log_text
    if oom:
        reasons.append("oom")
    if oom_abort:
        reasons.append("oom_abort")
    status = "oom" if oom else ("invalid" if reasons else "ok")
    gc_stats = parse_gc_log(gc_log)
    partial = partial_metrics(stats)

    record = {
        "entry": entry,
        "started_at": dt.datetime.fromtimestamp(started).isoformat(timespec="seconds"),
        "duration_sec": round(duration, 3),
        "port": port,
        "timed_out": timed_out,
        "early_exit": early_exit,
        "oom_abort": oom_abort,
        "exit_code": exit_code,
        "oom": oom,
        "oom_threads": oom_info["threads"],
        "oom_messages": oom_info["messages"],
        "status": status,
        "valid": not reasons,
        "invalid_reasons": reasons,
        "scenario_response": scenario_response,
        "stats": stats,
        "metrics": metrics,
        "gc_log": gc_stats,
        "partial_metrics": partial,
        "heap_mib": heap_mib_from_opts(entry.get("java_opts") or matrix["java_opts"]),
        "host": host,
        "versions": versions,
        "jdk": {"path": jdk, "version": java_version(jdk)},
        "sensors": sensors(),
        "cpu": {"bot": bot_cpus, "system": system_cpus, "taskset": use_taskset},
        "files": {
            "mock_log": display_path(mock_log),
            "bot_log": display_path(out_dir / "bot.log"),
            "gc_log": display_path(out_dir / "gc.log"),
            "dump": display_path(out_dir / "dump.csv"),
            "metrics": display_path(out_dir / "metrics.json"),
        },
    }
    record = scrub_obj(record)
    (out_dir / "run.json").write_text(json.dumps(record, indent=2, sort_keys=True))
    return record


# --------------------------------------------------------------------------
# commands
# --------------------------------------------------------------------------

def run_name(derived, index):
    name = (f"{derived['bot']}-{derived['mode']}-{derived['scenario']}-"
            f"t{derived['threads']}-c{derived['concurrency']}-"
            f"p{derived['db_pool']}-w{derived['warmup']}-n{derived['updates']}")
    if derived["scenario"] == "s3":
        name += (f"-sc{derived['send_count']}-sm{derived['send_mode']}"
                 f"-sd{derived['mock_send_delay_ms']}")
    if derived.get("telebof_num_threads") is not None:
        name += f"-tt{derived['telebof_num_threads']}"
    if derived.get("telebof_virtual"):
        name += "-tv1"
    if derived.get("telegrambots_direct_dispatcher"):
        name += "-tdd1"
    if derived.get("telebof_filter"):
        name += f"-f{derived['telebof_filter']}"
    if derived.get("queue_capacity"):
        name += f"-qc{derived['queue_capacity']}"
    if derived.get("queue_policy") not in (None, "", "unbounded"):
        name += f"-qp{derived['queue_policy']}"
    if derived.get("order_by_chat"):
        name += "-obc1"
    if derived.get("db_stall_at"):
        name += f"-dsa{derived['db_stall_at']}"
    if derived.get("db_stall_ms"):
        name += f"-dsm{derived['db_stall_ms']}"
    if derived.get("db_stall_count"):
        name += f"-dsc{derived['db_stall_count']}"
    if derived.get("tag"):
        name += f"-{derived['tag']}"
    return f"{name}-{index}"


def progress_write(path, line):
    with open(path, "a") as handle:
        handle.write(line + "\n")


def cmd_run(args):
    matrix = load_matrix(args.matrix)
    topo = topology()
    p_cpus = compact_cpu_list(topo["p_cpus"])
    e_cpus = compact_cpu_list(topo["e_cpus"])
    cpu_map = {
        "bot": matrix["cpu"].get("bot", p_cpus),
        "system": matrix["cpu"].get("system", e_cpus),
        "p_cpus": p_cpus,
        "e_cpus": e_cpus,
        "source": topo["source"],
    }
    host = host_metadata(cpu_map)
    jdk = matrix.get("jdk")
    versions = library_versions(jdk)

    # ---- preflight: governor, foreign Java processes, sensors -------------
    problems = []
    if host.get("governor_warning") and not args.allow_powersave:
        problems.append(host["governor_warning"])
    foreign_java = java_processes()
    if foreign_java and not args.allow_java:
        problems.append(f"{len(foreign_java)} foreign java process(es)")
    if problems:
        print("ERROR: preflight failed:", file=sys.stderr)
        for problem in problems:
            print(f"  - {problem}", file=sys.stderr)
        if host.get("governor_warning"):
            print("  fix: set all CPUs to the 'performance' governor, or pass "
                  "--allow-powersave", file=sys.stderr)
        if foreign_java:
            print("  fix: stop them (e.g. ./gradlew --stop), or pass --allow-java",
                  file=sys.stderr)
            for line in foreign_java[:10]:
                print(f"    {line}", file=sys.stderr)
        return 1
    sensor = host.get("sensors", {})
    print("sensors: temp={} C, freq min/avg/max={}/{}/{} MHz".format(
        sorted(sensor.get("temperatures_c", {}).values()),
        sensor.get("frequency_min_mhz"), sensor.get("frequency_avg_mhz"),
        sensor.get("frequency_max_mhz")), flush=True)

    stamp = dt.datetime.now().strftime("%Y%m%d-%H%M%S")
    results_root = Path(args.run_dir) if args.run_dir else Path(args.results) / stamp
    if args.resume and not args.run_dir:
        candidates = [p for p in Path(args.results).glob("*")
                      if (p / "matrix.json").exists()]
        if candidates:
            results_root = sorted(candidates)[-1]
    results_root.mkdir(parents=True, exist_ok=True)
    matrix_display = display_path(args.matrix)
    results_display = display_path(results_root)
    (results_root / "matrix.json").write_text(
        json.dumps(scrub_obj(matrix), indent=2))
    host_path = results_root / "host.json"
    if host_path.exists():
        host_path = results_root / f"host-resume-{stamp}.json"
    host_path.write_text(json.dumps(scrub_obj(
        {"host": host, "versions": versions, "cpu_map": cpu_map, "jdk": jdk,
         "jdk25": os.environ.get("JAVA_HOME_25")}),
        indent=2))
    progress_path = results_root / "PROGRESS.md"
    if not progress_path.exists():
        progress_write(progress_path, "# Progress")
        progress_write(progress_path, "")
        progress_write(progress_path, f"- matrix: `{matrix_display}`")
        progress_write(progress_path, f"- started: {stamp}")
        progress_write(progress_path, f"- jdk: `{jdk or 'default'}`")
        progress_write(progress_path, f"- resume: `python3 runner/runner.py run "
                                      f"--matrix {matrix_display} --resume "
                                      f"--run-dir {results_display}`")
        progress_write(progress_path, "")
    elif args.resume:
        progress_write(progress_path, "")
        progress_write(progress_path, f"## Resume {stamp}")
        progress_write(progress_path, "")

    # Preflight facts are part of PROGRESS.md, not just host.json.
    bot_cpu_count = len(parse_cpu_list(cpu_map["bot"])) if cpu_map["bot"] else 0
    mock_cpu_count = len(parse_cpu_list(cpu_map["system"])) if cpu_map["system"] else 0
    jdk25 = os.environ.get("JAVA_HOME_25")
    progress_write(progress_path, "")
    progress_write(progress_path, f"## Preflight {stamp}")
    progress_write(progress_path,
                   f"- governor: {', '.join(host.get('governors', [])) or 'unknown'}")
    progress_write(progress_path,
                   f"- jdk: {versions.get('java', 'unknown')} "
                   f"(`{jdk or 'default'}`)")
    progress_write(progress_path,
                   f"- bot CPUs: `{cpu_map['bot']}` ({bot_cpu_count} logical)")
    progress_write(progress_path,
                   f"- mock CPUs: `{cpu_map['system']}` ({mock_cpu_count} logical)")
    progress_write(progress_path,
                   f"- foreign java: {len(foreign_java)}"
                   + (" (allowed by --allow-java)" if foreign_java and args.allow_java else ""))
    progress_write(progress_path,
                   f"- jdk25: {jdk25 if jdk25 else 'not found (JDK 25 experiment skipped)'}")
    progress_write(progress_path,
                   f"- sensors: temp={sorted(sensor.get('temperatures_c', {}).values())} C, "
                   f"freq={sensor.get('frequency_min_mhz')}/"
                   f"{sensor.get('frequency_avg_mhz')}/"
                   f"{sensor.get('frequency_max_mhz')} MHz (min/avg/max)")
    progress_write(progress_path, "")

    # Pin the runner itself to the system CPUs so it does not steal bot time.
    if args.pin and shutil.which("taskset"):
        try:
            os.sched_setaffinity(0, set(parse_cpu_list(cpu_map["system"])))
        except OSError as exc:
            print(f"WARNING: cannot pin runner: {exc}", file=sys.stderr)

    selected = matrix["runs"]
    if args.only:
        needles = [part.strip().lower() for part in args.only.split(",")]
        selected = [e for e in selected
                    if any(n in f"{e.get('bot')}-{e.get('mode')}-{e.get('scenario')}".lower()
                           for n in needles)]
    pause_sec = args.pause if args.pause is not None else float(matrix["pause_sec"])
    total = sum(int(e.get("runs", 1)) for e in selected)
    done = 0
    failures = 0
    skipped = 0
    for entry in selected:
        derived = derive(entry, matrix)
        for index in range(1, derived["runs"] + 1):
            done += 1
            name = run_name(derived, index)
            out_dir = results_root / name
            existing = out_dir / "run.json"
            if args.resume and existing.exists():
                if not args.redo_invalid:
                    skipped += 1
                    print(f"[{done}/{total}] {name}: skip (already done)", flush=True)
                    progress_write(progress_path,
                                   f"- [{done}/{total}] `{name}`: skipped (already done)")
                    continue
                try:
                    old = json.loads(existing.read_text())
                except Exception:  # noqa: BLE001
                    old = {}
                if old.get("valid"):
                    skipped += 1
                    print(f"[{done}/{total}] {name}: skip (valid)", flush=True)
                    progress_write(progress_path,
                                   f"- [{done}/{total}] `{name}`: skipped (valid)")
                    continue
            print(f"[{done}/{total}] {name}", flush=True)
            record = run_one(derived, matrix, out_dir, pin=args.pin,
                             cpu_map=cpu_map, host=host, versions=versions)
            if not record["valid"]:
                failures += 1
                detail = ", ".join(record["invalid_reasons"])
                print(f"  invalid: {detail}", flush=True)
                progress_write(progress_path,
                               f"- [{done}/{total}] `{name}`: **INVALID** {detail} "
                               f"({record['duration_sec']:.1f}s)")
            else:
                counts = record["stats"].get("counts", {})
                print(f"  valid: lost={counts.get('lost')} "
                      f"dups={counts.get('duplicates')} "
                      f"wall={record['metrics'].get('wall_ms')}ms", flush=True)
                progress_write(progress_path,
                               f"- [{done}/{total}] `{name}`: valid "
                               f"({record['duration_sec']:.1f}s)")
            time.sleep(pause_sec)
            leftovers = pgrep_leftovers()
            if leftovers:
                print("WARNING: leftover processes:", file=sys.stderr)
                for line in leftovers:
                    print("  " + line, file=sys.stderr)
    progress_write(progress_path, "")
    progress_write(progress_path,
                   f"Finished {dt.datetime.now().isoformat(timespec='seconds')}: "
                   f"{total} runs, {failures} invalid this session, {skipped} skipped.")
    print(f"Results: {display_path(results_root)}")
    print(f"Invalid runs: {failures}/{done - skipped} ({skipped} skipped)")
    return 0 if failures == 0 else 2


def quantile(values, q):
    if not values:
        return 0.0
    ordered = sorted(values)
    if len(ordered) == 1:
        return float(ordered[0])
    pos = (len(ordered) - 1) * q
    lo = math.floor(pos)
    hi = math.ceil(pos)
    if lo == hi:
        return float(ordered[lo])
    return float(ordered[lo] + (ordered[hi] - ordered[lo]) * (pos - lo))


def stats_block(values):
    values = [float(v) for v in values if v is not None and math.isfinite(float(v))]
    if not values:
        return {"n": 0, "median": 0.0, "p95": 0.0, "min": 0.0, "max": 0.0,
                "iqr": 0.0, "cv_pct": 0.0}
    mean = statistics.fmean(values)
    stdev = statistics.stdev(values) if len(values) > 1 else 0.0
    return {
        "n": len(values),
        "median": statistics.median(values),
        "p95": quantile(values, 0.95),
        "min": min(values),
        "max": max(values),
        "iqr": quantile(values, 0.75) - quantile(values, 0.25),
        "cv_pct": (stdev / mean * 100.0) if mean else 0.0,
    }


def group_key(record):
    e = record["entry"]
    return (e["bot"], e["mode"], e["scenario"], str(e["threads"]),
            e["concurrency"], e["db_pool"], e["db_delay"], e["updates"], e["warmup"],
            str(e.get("telebof_filter", "")), str(e.get("send_mode", "")),
            int(e.get("mock_send_delay_ms", 0)), int(e.get("send_count", 0)),
            str(e.get("tag", "")), str(e.get("jdk") or ""),
            str(e.get("telebof_num_threads", "")),
            int(e.get("queue_capacity", 0)), str(e.get("queue_policy", "unbounded")),
            bool(e.get("order_by_chat", False)), int(e.get("db_stall_at", 0)),
            int(e.get("db_stall_ms", 0)), int(e.get("db_stall_count", 0)))


def normalized(record):
    """Window-normalized metrics, with a fallback for pre-window records."""
    e = record["entry"]
    m = record.get("metrics", {})
    stats = record.get("stats", {})
    scenario = e["scenario"]
    total_events = int(e.get("updates", 0) or e.get("send_count", 0) or 0)
    events_in_window = m.get("events_in_window")
    if events_in_window is None:
        events_in_window = max(0, total_events - int(e.get("warmup", 0)))
    sends_in_window = m.get("sends_in_window")
    if sends_in_window is None:
        handled = m.get("handled")
        if handled is None:
            handled = total_events
        sends_in_window = 0 if scenario == "s1a" else min(
            events_in_window, max(0, int(handled) - int(e.get("warmup", 0))))
    wall_ms = m.get("wall_ms") or stats.get("time", {}).get("window_duration_ms", 0) or 0
    throughput = m.get("throughput_window")
    if throughput is None:
        if scenario == "s3":
            send_ms = stats.get("time", {}).get("send_duration_ms", 0) or 0
            sends = stats.get("counts", {}).get("send_messages", 0) or 0
            throughput = sends * 1000.0 / send_ms if send_ms > 0 else 0.0
        else:
            throughput = events_in_window * 1000.0 / wall_ms if wall_ms > 0 else 0.0
    cpu_us = m.get("cpu_us_per_event")
    if cpu_us is None:
        cpu_ms = m.get("cpu_ms", 0) or 0
        cpu_us = cpu_ms * 1000.0 / events_in_window if events_in_window > 0 else 0.0
    gc_per_1k = m.get("gc_ms_per_1k_events")
    if gc_per_1k is None:
        gc_ms = m.get("gc_time_ms", 0) or 0
        gc_per_1k = gc_ms * 1000.0 / events_in_window if events_in_window > 0 else 0.0
    return {
        "updates_in_window": events_in_window,
        "sends_in_window": sends_in_window,
        "throughput_window": float(throughput or 0.0),
        "cpu_us_per_event": float(cpu_us or 0.0),
        "gc_ms_per_1k_events": float(gc_per_1k or 0.0),
    }


def primary_metric(record):
    return normalized(record)["throughput_window"]


def cmd_summarize(args):
    root = Path(args.results)
    records = []
    for path in sorted(root.glob("*/run.json")):
        try:
            records.append(json.loads(path.read_text()))
        except Exception as exc:  # noqa: BLE001
            print(f"WARNING: cannot read {path}: {exc}", file=sys.stderr)
    if not records:
        print(f"no run.json under {root}", file=sys.stderr)
        return 1

    groups = {}
    for record in records:
        groups.setdefault(group_key(record), []).append(record)

    rows = []
    for key, items in sorted(groups.items()):
        valid = [r for r in items if r.get("valid")]
        invalid = len(items) - len(valid)
        norm = [normalized(r) for r in valid]
        throughputs = [n["throughput_window"] for n in norm]
        walls = [r.get("metrics", {}).get("wall_ms", 0) for r in valid]
        cpus = [r.get("metrics", {}).get("cpu_ms", 0) for r in valid]
        latencies = [r.get("stats", {}).get("latency_ms", {}).get("p95", 0)
                     for r in valid]
        heaps = [r.get("metrics", {}).get("heap_peak_bytes", 0) for r in valid]
        rss = [r.get("metrics", {}).get("rss_peak_bytes", 0) for r in valid]
        tput = stats_block(throughputs)
        wall = stats_block(walls)
        cpu = stats_block(cpus)
        lat = stats_block(latencies)
        heap = stats_block(heaps)
        rssb = stats_block(rss)
        cpu_ev = stats_block([n["cpu_us_per_event"] for n in norm])
        gc_1k = stats_block([n["gc_ms_per_1k_events"] for n in norm])
        alloc_ev = stats_block([r.get("metrics", {}).get("alloc_bytes_per_event", 0)
                                for r in valid])
        updates_win = stats_block([n["updates_in_window"] for n in norm])
        sends_win = stats_block([n["sends_in_window"] for n in norm])
        out_of_order = stats_block(
            [r.get("stats", {}).get("counts", {}).get("out_of_order_replies", 0)
             for r in valid])
        oom_runs = sum(1 for r in items if r.get("oom"))
        ideal_tput = 0.0
        plateau_ratio = 0.0
        ramp_limited = False
        if key[2] == "s3" and key[11] == 30 and int(key[4]) > 0:
            ideal_tput = int(key[4]) / (key[11] / 1000.0)
            plateau_ratio = tput["median"] / ideal_tput if ideal_tput else 0.0
            ramp_limited = plateau_ratio < 0.8
        invalid_fraction = invalid / len(items) if items else 0.0
        unstable = (not valid or tput["cv_pct"] > 10.0 or wall["cv_pct"] > 10.0)
        scope = ("survivor-only (invalid {:.0%})".format(invalid_fraction)
                 if key[0] == "telebof" else "all-valid")
        rows.append({
            "bot": key[0], "mode": key[1], "scenario": key[2],
            "threads": key[3], "concurrency": key[4], "db_pool": key[5],
            "delay_ms": key[6], "updates": key[7], "warmup": key[8],
            "telebof_filter": key[9], "send_mode": key[10],
            "send_delay_ms": key[11], "send_count": key[12],
            "tag": key[13], "jdk": key[14],
            "telebof_num_threads": key[15],
            "queue_capacity": key[16], "queue_policy": key[17],
            "order_by_chat": key[18], "db_stall_at": key[19],
            "db_stall_ms": key[20], "db_stall_count": key[21],
            "runs_total": len(items), "runs_valid": len(valid),
            "invalid_fraction": invalid_fraction,
            "scope": scope,
            "updates_in_window_median": updates_win["median"],
            "sends_in_window_median": sends_win["median"],
            "throughput_median": tput["median"], "throughput_p95": tput["p95"],
            "throughput_min": tput["min"], "throughput_max": tput["max"],
            "throughput_iqr": tput["iqr"], "throughput_cv_pct": tput["cv_pct"],
            "cpu_us_per_event_median": cpu_ev["median"],
            "gc_ms_per_1k_events_median": gc_1k["median"],
            "alloc_bytes_per_event_median": alloc_ev["median"],
            "oom_runs": oom_runs,
            "ideal_tput": ideal_tput,
            "plateau_ratio": plateau_ratio,
            "ramp_limited": ramp_limited,
            "wall_median_ms": wall["median"], "wall_p95_ms": wall["p95"],
            "wall_cv_pct": wall["cv_pct"],
            "cpu_median_ms": cpu["median"], "cpu_cv_pct": cpu["cv_pct"],
            "latency_p95_median_ms": lat["median"],
            "out_of_order_replies_median": out_of_order["median"],
            "out_of_order_replies_max": out_of_order["max"],
            "heap_median_mib": heap["median"] / 1048576.0,
            "rss_median_mib": rssb["median"] / 1048576.0,
            "unstable": unstable,
        })

    csv_path = root / "summary.csv"
    with open(csv_path, "w", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=list(rows[0].keys()))
        writer.writeheader()
        writer.writerows(rows)

    md_path = root / "summary.md"
    with open(md_path, "w") as handle:
        handle.write("# Runner summary\n\n")
        handle.write(f"Source: `{root}`\n\n")
        handle.write("All throughput/CPU/GC columns are window-normalized: "
                     "events in the measured window (after WARMUP) divided by the "
                     "window wall time. `scope` marks Telebof rows as "
                     "`survivor-only`: statistics use valid runs only.\n\n")
        handle.write("| bot | mode | scenario | tag | threads | conc | db_pool | delay | "
                     "warmup | tt | filter | queue | stall | send | "
                     "runs (valid/total) | invalid | scope | "
                     "events win | sends win | tput win median | tput win p95 | tput win CV | "
                     "cpu us/event | gc ms/1k | alloc B/event | wall median ms | wall CV | "
                     "p95 latency ms | ooo median | OOM | unstable |\n")
        handle.write("|" + "|".join(["---"] * 31) + "|\n")
        for row in rows:
            send = (f"{row['send_mode']} {row['send_delay_ms']}ms n{row['send_count']}"
                    if row['scenario'] == "s3" else "")
            scope_md = (f"**{row['scope']}**" if row['bot'] == "telebof"
                        else row['scope'])
            queue_md = (f"{row['queue_capacity']}/{row['queue_policy']}"
                        + ("/order" if row['order_by_chat'] else ""))
            stall_md = (f"{row['db_stall_at']}/{row['db_stall_ms']}/{row['db_stall_count']}"
                        if row['db_stall_at'] or row['db_stall_ms'] else "-")
            handle.write(
                f"| {row['bot']} | {row['mode']} | {row['scenario']} | {row['tag']} | "
                f"{row['threads']} | {row['concurrency']} | {row['db_pool']} | "
                f"{row['delay_ms']} | {row['warmup']} | {row['telebof_num_threads']} | "
                f"{row['telebof_filter']} | {queue_md} | {stall_md} | {send} | "
                f"{row['runs_valid']}/{row['runs_total']} | "
                f"{row['invalid_fraction']:.0%} | {scope_md} | "
                f"{row['updates_in_window_median']:.0f} | "
                f"{row['sends_in_window_median']:.0f} | "
                f"{row['throughput_median']:.1f} | {row['throughput_p95']:.1f} | "
                f"{row['throughput_cv_pct']:.1f}% | "
                f"{row['cpu_us_per_event_median']:.2f} | "
                f"{row['gc_ms_per_1k_events_median']:.2f} | "
                f"{row['alloc_bytes_per_event_median']:.0f} | "
                f"{row['wall_median_ms']:.1f} | {row['wall_cv_pct']:.1f}% | "
                f"{row['latency_p95_median_ms']:.1f} | "
                f"{row['out_of_order_replies_median']:.1f} | {row['oom_runs']} | "
                f"{'**no valid**' if row['runs_valid'] == 0 else ('**unstable**' if row['unstable'] else 'stable')} |\n")

        plateau = [r for r in rows
                   if r["scenario"] == "s3" and r["send_delay_ms"] == 30
                   and r["concurrency"] > 0 and r["tag"] == ""]
        if plateau:
            handle.write("\n## s3 plateau check (mock delay 30 ms)\n\n")
            handle.write("Ratio = actual `throughput_window` / ideal "
                         "`CONCURRENCY / delay`; below 0.8 is `ramp-limited`.\n\n")
            handle.write("| bot | mode | conc | actual tput | ideal tput | ratio | verdict |\n")
            handle.write("|---|---|---:|---:|---:|---:|---|\n")
            for row in plateau:
                verdict = "**ramp-limited**" if row["ramp_limited"] else "plateau"
                handle.write(
                    f"| {row['bot']} | {row['mode']} | {row['concurrency']} | "
                    f"{row['throughput_median']:.1f} | {row['ideal_tput']:.1f} | "
                    f"{row['plateau_ratio']:.2f} | {verdict} |\n")
    print(f"Wrote {csv_path} and {md_path}")
    return 0


def cmd_calibrate(args):
    """Run mock calibration with the same CPU split as the runner."""
    topo = topology()
    system_cpus = args.cpus_system or compact_cpu_list(topo["e_cpus"])
    load_cpus = args.cpus_load or compact_cpu_list(topo["p_cpus"])
    port = free_port()
    results = Path(args.results)
    results.mkdir(parents=True, exist_ok=True)
    mock_cmd = ["taskset", "-c", system_cpus, str(MOCK_BIN),
                f"--port={port}", f"--corpus={display_path(args.corpus)}",
                "--event-loops=4", "--hold-max-seconds=1"]
    env = dict(os.environ)
    env["JAVA_OPTS"] = "-Xms2g -Xmx2g -XX:+UseG1GC"
    with open(results / "mock-calibrate.log", "wb") as out:
        proc = subprocess.Popen(mock_cmd, cwd=ROOT, stdout=out,
                                stderr=subprocess.STDOUT, env=env)
    try:
        wait_http(f"http://127.0.0.1:{port}/_control/stats", timeout=30)
        lines = []
        for mode in ("sendMessage", "getUpdates"):
            cmd = ["taskset", "-c", load_cpus, str(CALIBRATE_BIN),
                   f"--url=http://127.0.0.1:{port}", f"--mode={mode}",
                   f"--connections={args.connections}", f"--duration={args.duration}",
                   "--warmup=2", f"--mock-pid={proc.pid}"]
            result = run(cmd, timeout=args.duration + 120)
            text = result.stdout + result.stderr
            lines.append(f"### {mode}\n\n```\n{text.strip()}\n```\n")
            print(text)
        (results / "calibration.md").write_text(
            f"# Pinned mock calibration\n\n"
            f"mock CPUs: `{system_cpus}`; load CPUs: `{load_cpus}`\n\n"
            + "\n".join(lines))
    finally:
        proc.terminate()
        try:
            proc.wait(timeout=10)
        except subprocess.TimeoutExpired:
            proc.kill()
            proc.wait(timeout=10)
        scrub_file(results / "mock-calibrate.log")
    return 0


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)

    run_parser = sub.add_parser("run", help="run a matrix")
    run_parser.add_argument("--matrix", required=True)
    run_parser.add_argument("--results", default="results")
    run_parser.add_argument("--only", default=None,
                            help="comma-separated substring filter over bot-mode-scenario")
    run_parser.add_argument("--pause", type=float, default=None,
                            help="override pause between runs, seconds")
    run_parser.add_argument("--no-pin", action="store_true")
    run_parser.add_argument("--allow-powersave", action="store_true",
                            help="do not stop when the governor is not performance")
    run_parser.add_argument("--allow-java", action="store_true",
                            help="do not stop when foreign java processes are running")
    run_parser.add_argument("--resume", action="store_true",
                            help="continue the latest (or --run-dir) results directory")
    run_parser.add_argument("--run-dir", default=None,
                            help="explicit results directory (useful with --resume)")
    run_parser.add_argument("--redo-invalid", action="store_true",
                            help="with --resume, rerun entries whose run.json is invalid")
    run_parser.set_defaults(func=cmd_run)

    sum_parser = sub.add_parser("summarize", help="aggregate one results directory")
    sum_parser.add_argument("--results", required=True)
    sum_parser.set_defaults(func=cmd_summarize)

    cal_parser = sub.add_parser("calibrate", help="calibrate mock with CPU pinning")
    cal_parser.add_argument("--cpus-system", default=None)
    cal_parser.add_argument("--cpus-load", default=None)
    cal_parser.add_argument("--corpus", default="corpus/corpus-50000.jsonl")
    cal_parser.add_argument("--connections", type=int, default=128)
    cal_parser.add_argument("--duration", type=int, default=10)
    cal_parser.add_argument("--results", default="results/pinned-calibration")
    cal_parser.set_defaults(func=cmd_calibrate)

    args = parser.parse_args(argv)
    if args.command == "run":
        args.pin = not args.no_pin
    return args.func(args)


if __name__ == "__main__":
    sys.exit(main())
