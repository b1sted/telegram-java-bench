#!/usr/bin/env python3
"""Reproducible production-like benchmark runner for w1..w5.

Only the Python standard library is used. The runner orchestrates prod-mock,
webhook-* / prod-* bot processes, CPU pinning, TLS material, metrics collection
and validity checks. Analysis is a separate module (``bench-prod/analysis``).

Examples:
    python3 runner/runner.py run --matrix runner/matrix-prod-smoke.json
    python3 runner/runner.py run --matrix runner/matrix-prod-final.json --resume
    python3 runner/runner.py calibrate-webhook --corpus corpus/corpus-50000.jsonl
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
import shutil
import socket
import statistics
import ssl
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


WEBHOOK_INSTALL = {
    "baseline": ROOT / "webhook-baseline/build/install/webhook-baseline/bin/webhook-baseline",
    "telegrambots": ROOT / "webhook-telegrambots/build/install/webhook-telegrambots/bin/webhook-telegrambots",
    "pengrad": ROOT / "webhook-pengrad/build/install/webhook-pengrad/bin/webhook-pengrad",
    "telebof": ROOT / "webhook-telebof/build/install/webhook-telebof/bin/webhook-telebof",
}
PROD_INSTALL = {
    "baseline": ROOT / "prod-baseline/build/install/prod-baseline/bin/prod-baseline",
    "telegrambots": ROOT / "prod-telegrambots/build/install/prod-telegrambots/bin/prod-telegrambots",
    "pengrad": ROOT / "prod-pengrad/build/install/prod-pengrad/bin/prod-pengrad",
    "pengrad-fixed": ROOT / "prod-pengrad/build/install/prod-pengrad-fixed/bin/prod-pengrad",
    "telebof": ROOT / "prod-telebof/build/install/prod-telebof/bin/prod-telebof",
}
MOCK_BIN = ROOT / "prod-mock/build/install/prod-mock/bin/prod-mock"
CALIBRATE_BIN = ROOT / "prod-calibrate/build/install/prod-calibrate/bin/prod-calibrate"
TOKEN = "123456:TESTTOKEN"

WEBHOOK_SCENARIOS = {"w1", "w2", "w4"}
OUTBOUND_SCENARIOS = {"w3", "w5"}
ALL_SCENARIOS = WEBHOOK_SCENARIOS | OUTBOUND_SCENARIOS


# --------------------------------------------------------------------------
# small helpers
# --------------------------------------------------------------------------

def run(cmd, *, timeout=None, env=None, check=False):
    return subprocess.run(cmd, cwd=ROOT, text=True, capture_output=True,
                          timeout=timeout, env=env, check=check)


def _ssl_context(url):
    if not str(url).startswith("https://"):
        return None
    # The runner talks to its own mock. The benchmark bot still verifies the
    # certificate through the generated truststore; only the control plane is
    # allowed to skip verification.
    return ssl._create_unverified_context()


def _curl_json(url, payload=None, timeout=10.0):
    """HTTP/2 control-plane fallback.

    prod-mock with ``--alpn=h2`` advertises HTTP/2 only, while urllib speaks
    HTTP/1.1. curl with nghttp2 handles the control plane without changing the
    benchmark path. The mock certificate is local and self-signed, so only the
    runner's control requests use ``-k``.
    """
    cmd = ["curl", "-sS", "-k", "--http2", "--max-time", str(timeout)]
    if payload is not None:
        cmd.extend(["-H", "Content-Type: application/json",
                    "--data", json.dumps(payload)])
    cmd.append(url)
    result = subprocess.run(cmd, text=True, capture_output=True,
                            timeout=timeout + 5)
    if result.returncode != 0:
        raise RuntimeError(
            f"curl control request failed ({result.returncode}): "
            f"{result.stderr.strip() or result.stdout.strip()}")
    return json.loads(result.stdout)


def http_json(url, payload=None, timeout=10.0, http2=False):
    if http2:
        return _curl_json(url, payload=payload, timeout=timeout)
    data = None
    headers = {}
    if payload is not None:
        data = json.dumps(payload).encode()
        headers["Content-Type"] = "application/json"
    request = urllib.request.Request(url, data=data, headers=headers,
                                     method="POST" if data is not None else "GET")
    with urllib.request.urlopen(request, timeout=timeout,
                                context=_ssl_context(url)) as response:
        return json.loads(response.read().decode())


def _port_probe_hosts(host):
    host = str(host or "127.0.0.1")
    if host in ("127.0.0.1", "localhost"):
        return ["127.0.0.1"]
    if host in ("0.0.0.0", ""):
        return ["0.0.0.0"]
    # Prefer binding the exact address (e.g. 10.200.1.2) so the probe mirrors
    # what prod-mock will bind; fall back to the wildcard for other setups.
    return [host, "0.0.0.0"]


def free_port(host="127.0.0.1", netns=None):
    """Return a free TCP port, optionally probing inside a network namespace."""
    probe_hosts = _port_probe_hosts(host)
    if netns:
        code = (
            "import socket, sys\n"
            "hosts = sys.argv[1:]\n"
            "last = None\n"
            "for h in hosts:\n"
            "    try:\n"
            "        s = socket.socket(socket.AF_INET, socket.SOCK_STREAM)\n"
            "        s.bind((h, 0))\n"
            "        print(s.getsockname()[1])\n"
            "        s.close()\n"
            "        break\n"
            "    except OSError as exc:\n"
            "        last = exc\n"
            "else:\n"
            "    raise SystemExit(f'no free port in netns: {last}')\n"
        )
        result = subprocess.run(
            ["ip", "netns", "exec", netns, sys.executable, "-c", code]
            + probe_hosts,
            text=True, capture_output=True, timeout=30)
        if result.returncode != 0:
            raise RuntimeError(
                f"cannot allocate a free port inside netns {netns}: "
                f"{result.stderr.strip() or result.stdout.strip()}")
        return int(result.stdout.strip().splitlines()[-1])

    last = None
    for probe_host in probe_hosts:
        try:
            with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
                sock.bind((probe_host, 0))
                return sock.getsockname()[1]
        except OSError as exc:
            last = exc
    raise RuntimeError(f"cannot allocate a free port on {host}: {last}")


def wait_http(url, timeout=30.0, http2=False):
    deadline = time.time() + timeout
    last = None
    while time.time() < deadline:
        try:
            http_json(url, timeout=2.0, http2=http2)
            return True
        except Exception as exc:  # noqa: BLE001 - startup probe
            last = exc
            time.sleep(0.1)
    raise RuntimeError(f"service did not start: {url}: {last}")


def wait_tcp(host, port, timeout=30.0):
    deadline = time.time() + timeout
    last = None
    while time.time() < deadline:
        try:
            with socket.create_connection((host, port), timeout=1.0):
                return True
        except OSError as exc:  # noqa: PERF203 - startup probe
            last = exc
            time.sleep(0.05)
    raise RuntimeError(f"tcp port did not open: {host}:{port}: {last}")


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
    for prefix, installs in (("webhook", WEBHOOK_INSTALL), ("prod", PROD_INSTALL)):
        for bot, binary in installs.items():
            name = f"{prefix}-{bot}"
            libdir = binary.parent.parent / "lib"
            jars = []
            if libdir.is_dir():
                for jar in sorted(libdir.glob("*.jar")):
                    jar_name = jar.name
                    if (jar_name.startswith("telegrambots-")
                            or jar_name.startswith("java-telegram-bot-api-")
                            or jar_name.startswith("telebof-")):
                        jars.append(jar_name)
            versions[name] = jars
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
    pattern = (r"prod-mock|prod-calibrate|prod-(baseline|telegrambots|pengrad|telebof)|"
               r"webhook-(baseline|telegrambots|pengrad|telebof)")
    try:
        result = run(["pgrep", "-af", pattern])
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

def resolve_path(value, *, base=None):
    """Resolve a matrix path relative to bench-prod, then the repository root."""
    if value is None:
        return None
    path = Path(value)
    if path.is_absolute():
        return path
    bases = [base or ROOT, ROOT, ROOT.parent]
    for candidate_base in bases:
        candidate = (candidate_base / path).resolve()
        if candidate.exists():
            return candidate
    return (ROOT / path).resolve()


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
    data.setdefault("certs", {})
    data["certs"].setdefault("dir", "certs")
    data["certs"].setdefault("cert", "certs/server.crt")
    data["certs"].setdefault("key", "certs/server.key")
    data["certs"].setdefault("truststore", "certs/truststore.p12")
    data["certs"].setdefault("truststore_password", "changeit")
    # Optional explicit JDK for the bot and mock. A matrix entry may override it.
    if not data.get("jdk") and os.environ.get("PROD_JAVA_HOME"):
        data["jdk"] = os.environ["PROD_JAVA_HOME"]
    return data


def cert_paths(matrix):
    certs = matrix.get("certs", {})
    return {
        "cert": resolve_path(certs.get("cert", "certs/server.crt")),
        "key": resolve_path(certs.get("key", "certs/server.key")),
        "truststore": resolve_path(certs.get("truststore", "certs/truststore.p12")),
        "truststore_password": str(certs.get("truststore_password", "changeit")),
    }


def derive(entry, matrix):
    e = dict(entry)
    scenario = str(e.get("scenario", "w1")).lower()
    if scenario not in ALL_SCENARIOS:
        raise ValueError(f"unknown scenario {scenario}")
    bot = str(e.get("bot", "baseline")).lower()
    if bot.startswith("webhook-"):
        bot = bot[len("webhook-"):]
    if bot.startswith("prod-"):
        bot = bot[len("prod-"):]
    if bot not in WEBHOOK_INSTALL and bot not in PROD_INSTALL:
        raise ValueError(f"unknown bot {bot}")

    webhook = scenario in WEBHOOK_SCENARIOS
    if scenario in ("w1", "w2"):
        if bot not in WEBHOOK_INSTALL:
            raise ValueError(f"bot {bot} has no webhook adapter for {scenario}")
    elif bot not in PROD_INSTALL:
        raise ValueError(f"bot {bot} has no prod adapter for {scenario}")
    tls = bool(e.get("tls", False))
    http_protocol = str(e.get("http_protocol", "h1")).lower()
    if http_protocol == "http2":
        http_protocol = "h2"
    if http_protocol not in ("h1", "h2"):
        raise ValueError(f"unknown http_protocol {http_protocol}")
    if http_protocol == "h2" and not tls:
        raise ValueError("http_protocol=h2 requires tls=true")

    okhttp_event_listener = bool(e.get("okhttp_event_listener", False))
    webhook_stream_parse = bool(e.get("webhook_stream_parse", False))
    webhook_skip_secret_header = bool(e.get("webhook_skip_secret_header", False))

    engine = str(e.get("webhook_engine", "javalin")).lower()
    if engine not in ("javalin", "tomcat", "tomcat-vt", "netty"):
        raise ValueError(f"unknown webhook_engine {engine}")
    engine_label = engine
    if scenario in ("w1", "w2"):
        if bot == "telegrambots":
            # The webhook TelegramBots adapter owns its own Javalin/Jetty
            # server; WEBHOOK_ENGINE is ignored there.
            engine = "javalin"
            engine_label = "telegrambots"
        if bot == "telebof":
            engine = "javalin"
            engine_label = "javalin"

    ack_mode = str(e.get("webhook_ack_mode", "")).lower()
    if not ack_mode:
        ack_mode = "reply" if scenario == "w2" else "async"
    if ack_mode not in ("sync", "async", "reply"):
        raise ValueError(f"unknown webhook_ack_mode {ack_mode}")

    updates = int(e.get("updates", 0) or 0)
    send_count = int(e.get("send_count", 0) or 0)
    warmup = int(e.get("warmup", 0) or 0)
    if webhook:
        updates = updates or (200 if scenario == "w4" else 1000)
        expected = updates
        send_count = 0
        mock_mode = "webhook"
    else:
        updates = 0
        expected = 0
        send_count = send_count or 1000
        mock_mode = "polling"

    file_op = str(e.get("file_op", "download" if scenario == "w4" else "none")).lower()
    if file_op not in ("none", "download", "upload"):
        raise ValueError(f"unknown file_op {file_op}")
    file_size_bytes = int(e.get("file_size_bytes", 0) or 0)
    if scenario == "w4" and file_size_bytes <= 0:
        file_size_bytes = 5 * 1024 * 1024
    file_mode = str(e.get("file_mode", "stream")).lower()
    if file_mode not in ("stream", "bytes", "stream-api"):
        raise ValueError(f"unknown file_mode {file_mode}")

    rate_limit_mode = str(e.get("rate_limit_mode", "none")).lower()
    if rate_limit_mode not in ("none", "reactive", "proactive"):
        raise ValueError(f"unknown rate_limit_mode {rate_limit_mode}")
    rate_global = int(e.get("rate_global", 0) or 0)
    rate_per_chat = int(e.get("rate_per_chat", 0) or 0)
    rate_chats = int(e.get("rate_chats", 50) or 50)
    if rate_chats <= 0:
        raise ValueError("rate_chats must be > 0")
    rate_limit_global_mock = int(e.get("rate_limit_global_mock", 0) or 0)
    rate_limit_per_chat_mock = int(e.get("rate_limit_per_chat_mock", 0) or 0)
    rate_limit_burst = int(e.get("rate_limit_burst", 0) or 0)
    rate_limit_burst_global = int(e.get("rate_limit_burst_global", 0) or 0)
    rate_limit_burst_per_chat = int(e.get("rate_limit_burst_per_chat", 0) or 0)
    retry_after_sec = int(e.get("retry_after_sec", 1) or 1)

    threads = e.get("threads", 8 if webhook else 1)
    if str(threads).lower() == "virtual":
        executor = "virtual"
        threads = "virtual"
    else:
        threads = int(threads)
        executor = str(e.get("executor", "platform")).lower()
        if executor not in ("platform", "virtual"):
            raise ValueError(f"unknown executor {executor}")

    webhook_threads = e.get("webhook_threads", "")
    if webhook_threads is None:
        webhook_threads = ""
    webhook_threads = str(webhook_threads).lower()
    if webhook_threads not in ("", "same", "default"):
        try:
            webhook_threads = str(int(webhook_threads))
        except ValueError as exc:
            raise ValueError(
                f"unknown webhook_threads {webhook_threads}") from exc

    expected_sends = send_count if not webhook else updates
    mock = {
        "name": scenario,
        "updates": updates,
        "expectedSends": expected_sends,
        "sendMessageDelayMs": int(e.get("mock_send_delay_ms", 0) or 0),
        "retryAfterRatio": float(e.get("retry_after_ratio", 0.0) or 0.0),
        "holdMaxSeconds": int(e.get("hold_max_seconds",
                                  matrix["mock"]["hold_max_seconds"]) or 0),
        "warmupUpdates": warmup,
        "mode": mock_mode,
        "webhookUrl": "",
        "secretToken": str(e.get("secret_token", "") or ""),
        "webhookConcurrency": int(e.get("webhook_concurrency", 64) or 64),
        "webhookTargetRps": int(e.get("webhook_target_rps", 0) or 0),
        "fileSizeBytes": file_size_bytes,
        "rateLimitGlobalPerSec": rate_limit_global_mock,
        "rateLimitPerChatPerSec": rate_limit_per_chat_mock,
        "rateLimitBurst": rate_limit_burst,
        "rateLimitBurstGlobal": rate_limit_burst_global,
        "rateLimitBurstPerChat": rate_limit_burst_per_chat,
        "retryAfterSec": retry_after_sec,
    }

    e.update({
        "bot": bot,
        "scenario": scenario,
        "mode": str(e.get("mode", "prod")),
        "webhook": webhook,
        "updates": updates,
        "expected": expected,
        "send_count": send_count,
        "send_mode": str(e.get("send_mode", "async" if not webhook else "sync")),
        "mock_send_delay_ms": mock["sendMessageDelayMs"],
        "db_delay": int(e.get("delay_ms", 0) or 0),
        "threads": threads,
        "webhook_threads": webhook_threads,
        "executor": executor,
        "concurrency": int(e.get("concurrency", 0) or 0),
        "max_requests_per_host": int(e.get("max_requests_per_host", 0) or 0),
        "db_pool": int(e.get("db_pool", 0) or 0),
        "warmup": warmup,
        "runs": int(e.get("runs", 1) or 1),
        "tag": str(e.get("tag", "") or ""),
        "tls": tls,
        "mock_host": str(e.get("mock_host") or "127.0.0.1"),
        "mock_netns": str(e["mock_netns"]) if e.get("mock_netns") else None,
        "http_protocol": http_protocol,
        "okhttp_event_listener": okhttp_event_listener,
        "webhook_stream_parse": webhook_stream_parse,
        "webhook_skip_secret_header": webhook_skip_secret_header,
        "webhook_engine": engine,
        "webhook_engine_label": engine_label,
        "webhook_ack_mode": ack_mode,
        "webhook_concurrency": mock["webhookConcurrency"],
        "webhook_target_rps": mock["webhookTargetRps"],
        "webhook_path": str(e.get("webhook_path", "/webhook")),
        "secret_token": mock["secretToken"],
        "file_op": file_op,
        "file_size_bytes": file_size_bytes,
        "file_mode": file_mode,
        "rate_limit_mode": rate_limit_mode,
        "rate_global": rate_global,
        "rate_per_chat": rate_per_chat,
        "rate_chats": rate_chats,
        "rate_limit_global_mock": rate_limit_global_mock,
        "rate_limit_per_chat_mock": rate_limit_per_chat_mock,
        "rate_limit_burst": rate_limit_burst,
        "rate_limit_burst_global": rate_limit_burst_global,
        "rate_limit_burst_per_chat": rate_limit_burst_per_chat,
        "retry_after_sec": retry_after_sec,
        "mock": mock,
        "jdk": e.get("jdk") or matrix.get("jdk"),
        "timeout_sec": e.get("timeout_sec"),
        "timeout_factor": float(e.get("timeout_factor", 3.0) or 3.0),
    })
    return e


def expected_seconds(entry):
    scenario = entry["scenario"]

    if entry.get("timeout_sec"):
        return float(entry["timeout_sec"])

    if scenario in WEBHOOK_SCENARIOS:
        per_update_ms = max(0.05, entry["mock_send_delay_ms"] + entry["db_delay"])
        parallel = max(1, entry["webhook_concurrency"])
        # The keep-alive pusher is much faster than any bot, but JVM startup,
        # JIT and the 250 ms halt delay still need a floor. Keep the estimate
        # generous enough that a slow-but-correct bot is not killed early.
        return 20.0 + entry["updates"] * per_update_ms / 1000.0 / parallel * 3.0

    parallel = max(
        1,
        entry["concurrency"]
        or (entry["threads"] if isinstance(entry["threads"], int) else 1),
    )
    base = 10.0 + entry["send_count"] * (entry["mock_send_delay_ms"] + 1.0) / 1000.0 / parallel

    if scenario == "w5":
        if entry["rate_limit_mode"] == "proactive":
            global_rate = entry["rate_global"]
            chat_rate = entry["rate_per_chat"]
        else:
            global_rate = entry["rate_limit_global_mock"]
            chat_rate = entry["rate_limit_per_chat_mock"]

        global_rate = global_rate or 0
        chat_rate = chat_rate or 0
        rates = []

        if global_rate > 0:
            rates.append(float(global_rate))

        if chat_rate > 0:
            # RateLimitWorkload spreads messages over ``rate_chats`` chats.
            rates.append(float(chat_rate) * float(entry.get("rate_chats", 50)))

        effective = min(rates) if rates else 100.0
        base += entry["send_count"] / max(1.0, effective) * max(1, entry["retry_after_sec"])

    return base


def binary_for(entry):
    override = entry.get("binary")
    if override:
        path = Path(override)
        if not path.is_absolute():
            path = ROOT / path
        return path
    # w1/w2 use the dedicated webhook adapters. w4 uses the prod adapters:
    # they also start a webhook server but additionally implement file
    # download/upload against the mock.
    installs = WEBHOOK_INSTALL if entry["scenario"] in ("w1", "w2") else PROD_INSTALL
    return installs[entry["bot"]]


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
            for previous in range(index - 1, max(-1, index - 10), -1):
                if OOM_LINE in lines[previous]:
                    break
                found = re.search(r'Exception in thread "([^"]+)"', lines[previous])
                if found:
                    thread = found.group(1)
                    break
                logged = re.match(r"\[([^\]]+)\]\s+(?:ERROR|WARN|FATAL)\b",
                                  lines[previous])
                if logged:
                    thread = logged.group(1)
                    break
        if thread is not None and thread not in threads:
            threads.append(thread)
    return {"threads": threads, "messages": messages}


def heap_mib_from_opts(java_opts):
    heap = None
    for option in java_opts or []:
        if option.startswith("-Xmx"):
            value = option[4:].strip()
            match = re.fullmatch(r"(\d+)([KMGkmg])", value)
            if match:
                heap = size_bytes(match.group(1), match.group(2).upper())
    return round(heap / 1048576.0, 1) if heap else None


def partial_metrics(stats):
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

def build_bot_env(entry, matrix, out_dir, mock_url, webhook_port):
    jdk = entry.get("jdk") or matrix.get("jdk")
    env = dict(os.environ)
    if jdk:
        env["JAVA_HOME"] = str(jdk)
        env["PATH"] = f"{Path(jdk) / 'bin'}:{env.get('PATH', '')}"
    metrics_path = out_dir / "metrics.json"
    gc_log = out_dir / "gc.log"
    env.update({
        "MOCK_URL": mock_url,
        "TOKEN": TOKEN,
        "SCENARIO": entry["scenario"],
        "EXPECTED": str(entry["expected"]),
        "SEND_COUNT": str(entry["send_count"]),
        "SEND_MODE": entry["send_mode"],
        "MODE": entry["mode"],
        "METRICS_OUT": display_path(metrics_path),
        "THREADS": str(entry["threads"]),
        "WEBHOOK_THREADS": str(entry.get("webhook_threads", "")),
        "EXECUTOR": entry["executor"],
        "CONCURRENCY": str(entry["concurrency"]),
        "MAX_REQUESTS_PER_HOST": str(entry.get("max_requests_per_host", 0)),
        "DB_POOL": str(entry["db_pool"]),
        "DB_DELAY_MS": str(entry["db_delay"]),
        "WARMUP": str(entry["warmup"]),
        "GC_LOG": display_path(gc_log),
        "WEBHOOK_ENGINE": entry["webhook_engine"],
        "WEBHOOK_ACK_MODE": entry["webhook_ack_mode"],
        "WEBHOOK_PATH": entry["webhook_path"],
        "WEBHOOK_SECRET": entry["secret_token"],
        "HTTP_PROTOCOL": entry["http_protocol"],
        "OKHTTP_EVENT_LISTENER": (
            "true" if entry.get("okhttp_event_listener") else "false"),
        "WEBHOOK_STREAM_PARSE": (
            "true" if entry.get("webhook_stream_parse") else "false"),
        "WEBHOOK_SKIP_SECRET_HEADER": (
            "true" if entry.get("webhook_skip_secret_header") else "false"),
        "FILE_OP": entry["file_op"],
        "FILE_SIZE_BYTES": str(entry["file_size_bytes"]),
        "FILE_MODE": entry["file_mode"],
        "RATE_LIMIT_MODE": entry["rate_limit_mode"],
        "RATE_GLOBAL": str(entry["rate_global"]),
        "RATE_PER_CHAT": str(entry["rate_per_chat"]),
        "RATE_CHATS": str(entry["rate_chats"]),
    })
    if webhook_port is not None:
        env["WEBHOOK_PORT"] = str(webhook_port)
    java_opts = list(entry.get("java_opts") or matrix["java_opts"])
    java_opts.append(f"-Xlog:gc*:file={display_path(gc_log)}")
    if entry["tls"]:
        certs = cert_paths(matrix)
        java_opts.extend([
            f"-Djavax.net.ssl.trustStore={display_path(certs['truststore'])}",
            f"-Djavax.net.ssl.trustStorePassword={certs['truststore_password']}",
            "-Djavax.net.ssl.trustStoreType=PKCS12",
        ])
    env["JAVA_OPTS"] = " ".join(java_opts)
    return env


def launch_bot(entry, matrix, out_dir, mock_url, webhook_port, *,
               use_taskset, bot_cpus):
    bot_bin = binary_for(entry)
    if not bot_bin.exists():
        raise RuntimeError(f"missing installDist binary for {entry['bot']}: {bot_bin}")
    env = build_bot_env(entry, matrix, out_dir, mock_url, webhook_port)
    bot_cmd = [str(bot_bin)]
    if use_taskset:
        bot_cmd = ["taskset", "-c", bot_cpus] + bot_cmd
    bot_log = out_dir / "bot.log"
    with open(bot_log, "wb") as bot_out:
        return subprocess.Popen(bot_cmd, cwd=ROOT, stdout=bot_out,
                                stderr=subprocess.STDOUT, env=env)


def run_one(entry, matrix, out_dir, *, pin=True, cpu_map=None,
            host=None, versions=None):
    out_dir.mkdir(parents=True, exist_ok=True)
    mock_host = entry.get("mock_host") or "127.0.0.1"
    mock_netns = entry.get("mock_netns") or None
    if entry["webhook"] and mock_netns and not entry.get("webhook_host"):
        # prod-mock would run inside the namespace; 127.0.0.1 there is not the
        # host's webhook listener. Require an explicit reachable host before
        # starting anything, instead of silently hanging on the webhook push.
        raise RuntimeError(
            f"scenario {entry['scenario']} runs prod-mock in netns "
            f"{mock_netns!r}, but webhook_host is not set; the mock cannot "
            f"reach the bot at 127.0.0.1 from inside the namespace")
    mock_port = free_port(mock_host, mock_netns)
    webhook_port = None
    if entry["webhook"]:
        webhook_port = free_port()
        while webhook_port == mock_port:
            webhook_port = free_port()

    cpu_map = cpu_map or {}
    bot_cpus = cpu_map.get("bot", "")
    system_cpus = cpu_map.get("system", "")
    use_taskset = bool(pin and shutil.which("taskset") and bot_cpus and system_cpus)

    corpus = resolve_path(matrix["corpus"])
    if not corpus.exists():
        raise RuntimeError(
            f"corpus not found: {corpus}; generate it with "
            f"bench/scripts/generate-corpora.sh or pass --corpus")
    certs = cert_paths(matrix)
    if entry["tls"]:
        for key in ("cert", "key", "truststore"):
            if not certs[key] or not certs[key].exists():
                raise RuntimeError(f"missing TLS {key}: {certs[key]}")

    mock_log = out_dir / "mock.log"
    mock_cmd = [str(MOCK_BIN), f"--port={mock_port}", f"--corpus={display_path(corpus)}",
                f"--event-loops={matrix['mock']['event_loops']}",
                f"--hold-max-seconds={matrix['mock']['hold_max_seconds']}",
                f"--host={mock_host}"]
    if entry["tls"]:
        mock_cmd.extend([
            "--tls",
            f"--cert={display_path(certs['cert'])}",
            f"--key={display_path(certs['key'])}",
            f"--alpn={entry['http_protocol']}",
        ])
    if mock_netns:
        mock_cmd = ["ip", "netns", "exec", mock_netns] + mock_cmd
    if use_taskset:
        mock_cmd = ["taskset", "-c", system_cpus] + mock_cmd
    mock_env = dict(os.environ)
    mock_env["JAVA_OPTS"] = " ".join(matrix["mock"]["java_opts"])
    mock_proc = None
    bot_proc = None
    started = time.time()
    jdk = entry.get("jdk") or matrix.get("jdk")
    timed_out = False
    early_exit = False
    oom_abort = False
    telebof_race = False
    setup_error = None
    exit_code = None
    stats = {}
    metrics = {}
    scenario_response = {}
    mock_url = ("https" if entry["tls"] else "http") + f"://{mock_host}:{mock_port}"
    control_http2 = entry["tls"] and entry["http_protocol"] == "h2"
    gc_log = out_dir / "gc.log"

    with open(mock_log, "wb") as mock_out:
        mock_proc = subprocess.Popen(mock_cmd, cwd=ROOT, stdout=mock_out,
                                     stderr=subprocess.STDOUT, env=mock_env)
    try:
        wait_http(f"{mock_url}/_control/stats", timeout=30,
                  http2=control_http2)
        http_json(f"{mock_url}/_control/reset", payload={},
                  http2=control_http2)

        if entry["webhook"]:
            bot_proc = launch_bot(entry, matrix, out_dir, mock_url, webhook_port,
                                  use_taskset=use_taskset, bot_cpus=bot_cpus)
            wait_tcp("127.0.0.1", webhook_port, timeout=30)
            scenario = dict(entry["mock"])
            scenario["webhookUrl"] = (
                f"http://127.0.0.1:{webhook_port}{entry['webhook_path']}")
            scenario_response = http_json(
                f"{mock_url}/_control/scenario", payload=scenario,
                http2=control_http2)
        else:
            scenario_response = http_json(
                f"{mock_url}/_control/scenario", payload=entry["mock"],
                http2=control_http2)
            bot_proc = launch_bot(entry, matrix, out_dir, mock_url, webhook_port,
                                  use_taskset=use_taskset, bot_cpus=bot_cpus)

        bot_log = out_dir / "bot.log"
        timeout_sec = expected_seconds(entry) * entry["timeout_factor"]
        # Telebof 2.3.0 has a shared mutable Request.Builder race (#21). Under a
        # multithreaded webhook it can lose or duplicate updates and then never
        # reach the expected count. Do not let such an expected-invalid point
        # sit on the full timeout; bound it so the matrix keeps moving.
        telebof_race = (entry["bot"] == "telebof"
                        and entry["scenario"] in ("w1", "w2", "w4"))
        if telebof_race:
            # w1/w2 should fail fast on lost updates; w4 may legitimately need
            # more time for 20 MB files, but still must not sit on a 5-minute
            # generic timeout.
            cap = 90.0 if entry["scenario"] in ("w1", "w2") else 120.0
            timeout_sec = min(timeout_sec, cap)
        deadline = time.time() + timeout_sec
        bot_exited_at = None
        oom_seen_at = None
        while True:
            remaining = deadline - time.time()
            if remaining <= 0:
                stats = {"completed": False, "await_error": "timeout"}
                timed_out = True
                break

            if oom_seen_at is None and bot_log.exists():
                try:
                    if OOM_LINE in bot_log.read_text(errors="ignore"):
                        oom_seen_at = time.time()
                except OSError:
                    pass
            if oom_seen_at is not None and time.time() - oom_seen_at >= 5.0:
                oom_abort = True
                stats = {"completed": False,
                         "await_error": "OutOfMemoryError; scenario not completed within 5s"}
                break

            if entry["webhook"]:
                poll_sec = min(1.0, max(0.1, remaining))
                poll_url = (f"{mock_url}/_control/await"
                            f"?timeoutSec={poll_sec:.2f}")
                try:
                    stats = http_json(poll_url, timeout=poll_sec + 3.0,
                                      http2=control_http2)
                except Exception as exc:  # noqa: BLE001 - timeout is a run outcome
                    stats = {"completed": False, "await_error": str(exc)}
                if stats.get("completed"):
                    break
                # Early exit: the bot is gone but the mock has not completed.
                if bot_proc.poll() is not None:
                    if bot_exited_at is None:
                        bot_exited_at = time.time()
                    elif time.time() - bot_exited_at >= 5.0:
                        early_exit = True
                        stats = {"completed": False,
                                 "await_error": "bot exited; scenario not completed within 5s"}
                        break
                else:
                    bot_exited_at = None
            else:
                # Outbound workloads finish when the bot halts. For w3 the
                # mock normally completes too; w5 none may legitimately leave
                # undelivered messages, so bot exit is the authoritative end.
                if bot_proc.poll() is not None:
                    settle_deadline = time.time() + 2.0
                    while time.time() < settle_deadline:
                        try:
                            stats = http_json(
                                f"{mock_url}/_control/stats", timeout=2.0,
                                http2=control_http2)
                        except Exception:  # noqa: BLE001
                            pass
                        if stats.get("completed"):
                            break
                        time.sleep(0.1)
                    break
                try:
                    stats = http_json(f"{mock_url}/_control/stats",
                                      timeout=2.0, http2=control_http2)
                except Exception:  # noqa: BLE001
                    pass
                time.sleep(0.1)
    except Exception as exc:  # noqa: BLE001 - save the failed run for diagnosis
        setup_error = str(exc)
        stats.setdefault("completed", False)
        stats.setdefault("await_error", setup_error)
    finally:
        if ((oom_abort or setup_error) and bot_proc is not None
                and bot_proc.poll() is None):
            bot_proc.kill()
        if bot_proc is not None:
            try:
                exit_code = bot_proc.wait(timeout=15)
            except subprocess.TimeoutExpired:
                timed_out = True
                bot_proc.kill()
                exit_code = bot_proc.wait(timeout=10)
        if mock_proc is not None:
            try:
                stats = http_json(f"{mock_url}/_control/stats", timeout=10,
                                  http2=control_http2)
            except Exception as exc:  # noqa: BLE001
                stats.setdefault("errors", []).append(f"stats: {exc}")
            dump_path = out_dir / "dump.csv"
            try:
                http_json(f"{mock_url}/_control/dump?path={dump_path}",
                          timeout=30, http2=control_http2)
            except Exception as exc:  # noqa: BLE001
                stats.setdefault("errors", []).append(f"dump: {exc}")
            metrics_path = out_dir / "metrics.json"
            if metrics_path.exists():
                try:
                    metrics = json.loads(metrics_path.read_text())
                except Exception as exc:  # noqa: BLE001
                    metrics = {"metrics_error": str(exc)}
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
    counts = stats.get("counts", {}) if isinstance(stats, dict) else {}
    requests = stats.get("requests", {}) if isinstance(stats, dict) else {}
    http_versions = requests.get("http_versions", {}) or {}
    reasons = []
    if setup_error:
        reasons.append(f"setup: {setup_error}")
    if timed_out:
        reasons.append("timeout")
        if telebof_race:
            reasons.append("telebof_race_expected")
    if early_exit:
        reasons.append("bot_exited_scenario_incomplete")
    if exit_code is not None and exit_code != 0:
        reasons.append(f"exit={exit_code}")

    scenario = entry["scenario"]
    updates = int(entry["updates"] or counts.get("updates", 0) or 0)
    send_count = int(entry["send_count"] or 0)
    ack_ok = int(stats.get("webhook_ack_ok", 0) or 0)
    ack_errors = int(stats.get("webhook_errors", 0) or 0)
    non_200 = int(stats.get("webhook_non_200", 0) or 0)
    errors = int(metrics.get("errors", 0) or 0)
    send_messages = int(counts.get("send_messages", 0) or 0)
    lost = int(counts.get("lost", 0) or 0)
    duplicates = int(counts.get("duplicates", 0) or 0)
    unique_replied = int(counts.get("unique_replied", 0) or 0)
    completed = bool(stats.get("completed"))
    expected_protocol = "HTTP/2" if entry["http_protocol"] == "h2" else "HTTP/1.1"
    expected_protocol_count = int(http_versions.get(expected_protocol, 0) or 0)
    other_protocol_max = max(
        [int(v) for k, v in http_versions.items() if k != expected_protocol] or [0])
    protocol_dominant = (expected_protocol_count > 0
                         and expected_protocol_count > other_protocol_max)

    if scenario == "w1":
        if ack_errors != 0:
            reasons.append(f"ack_errors={ack_errors}")
        if non_200 != 0:
            reasons.append(f"non_200={non_200}")
        if ack_ok != updates:
            reasons.append(f"webhook_ack_ok={ack_ok}/{updates}")
        if errors != 0:
            reasons.append(f"errors={errors}")
        if not completed:
            reasons.append("not_completed")
    elif scenario == "w2":
        if ack_errors != 0:
            reasons.append(f"ack_errors={ack_errors}")
        if non_200 != 0:
            reasons.append(f"non_200={non_200}")
        if ack_ok != updates:
            reasons.append(f"webhook_ack_ok={ack_ok}/{updates}")
        if errors != 0:
            reasons.append(f"errors={errors}")
        if lost != 0:
            reasons.append(f"lost={lost}")
        if duplicates != 0:
            reasons.append(f"duplicates={duplicates}")
        if unique_replied != updates:
            reasons.append(f"unique_replied={unique_replied}/{updates}")
        if not completed:
            reasons.append("not_completed")
    elif scenario == "w3":
        if send_messages != send_count:
            reasons.append(f"send_messages={send_messages}/{send_count}")
        if errors != 0:
            reasons.append(f"errors={errors}")
        if not completed:
            reasons.append("not_completed")
        if not protocol_dominant:
            reasons.append(f"http_versions={http_versions}")
    elif scenario == "w4":
        if errors != 0:
            reasons.append(f"errors={errors}")
        if not completed:
            reasons.append("not_completed")
        expected_bytes = int(entry["file_size_bytes"]) * updates
        if entry["file_op"] == "download":
            downloaded = int(metrics.get("bytes_downloaded", 0) or 0)
            if downloaded != expected_bytes:
                reasons.append(f"bytes_downloaded={downloaded}/{expected_bytes}")
        elif entry["file_op"] == "upload":
            uploaded = int(metrics.get("bytes_uploaded", 0) or 0)
            if uploaded != expected_bytes:
                reasons.append(f"bytes_uploaded={uploaded}/{expected_bytes}")
    elif scenario == "w5":
        if entry["rate_limit_mode"] in ("reactive", "proactive"):
            if send_messages != send_count:
                reasons.append(f"send_messages={send_messages}/{send_count}")
            if errors != 0:
                reasons.append(f"errors={errors}")
        # none is a diagnostic of the loss level: keep it valid unless the
        # process itself failed or timed out.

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
    if status == "ok" and scenario == "w5" and entry["rate_limit_mode"] == "none":
        status = "diagnostic"
    gc_stats = parse_gc_log(gc_log)
    partial = partial_metrics(stats)

    validation = {
        "expected": updates if entry["webhook"] else send_count,
        "webhook_ack_ok": ack_ok,
        "webhook_ack_errors": ack_errors,
        "webhook_non_200": non_200,
        "unique_replied": unique_replied,
        "lost": lost,
        "duplicates": duplicates,
        "send_messages": send_messages,
        "send_count": send_count,
        "errors": errors,
        "completed": completed,
        "http_versions": http_versions,
        "expected_protocol": expected_protocol,
        "expected_protocol_count": expected_protocol_count,
        "protocol_dominant": protocol_dominant,
        "max_send_in_flight": int(
            (stats.get("connections", {}) or {}).get("max_send_in_flight", 0) or 0),
        "bytes_downloaded": int(metrics.get("bytes_downloaded", 0) or 0),
        "bytes_uploaded": int(metrics.get("bytes_uploaded", 0) or 0),
        "rate_limited_429": int(requests.get("rate_limited_429",
                                             metrics.get("rate_limited_429", 0)) or 0),
        "retries_total": int(metrics.get("retries_total", 0) or 0),
        "loss": max(0, send_count - send_messages) if scenario == "w5" else 0,
    }

    record = {
        "entry": entry,
        "started_at": dt.datetime.fromtimestamp(started).isoformat(timespec="seconds"),
        "duration_sec": round(duration, 3),
        "ports": {"mock": mock_port, "webhook": webhook_port},
        "mock_url": mock_url,
        "tls": entry["tls"],
        "timed_out": timed_out,
        "early_exit": early_exit,
        "oom_abort": oom_abort,
        "setup_error": setup_error,
        "exit_code": exit_code,
        "oom": oom,
        "oom_threads": oom_info["threads"],
        "oom_messages": oom_info["messages"],
        "status": status,
        "valid": not reasons,
        "diagnostic": scenario == "w5" and entry["rate_limit_mode"] == "none",
        "invalid_reasons": reasons,
        "scenario_response": scenario_response,
        "stats": stats,
        "metrics": metrics,
        "validation": validation,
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
            "gc_log": display_path(gc_log),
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
    parts = [
        derived["bot"], derived["scenario"], derived["mode"],
        derived["webhook_engine_label"], derived["webhook_ack_mode"],
        derived["http_protocol"], f"tls{int(derived['tls'])}",
        f"f{derived['file_op']}", f"fs{derived['file_size_bytes']}",
        f"fm{derived['file_mode']}", f"r{derived['rate_limit_mode']}",
        f"sc{derived['send_count']}", f"n{derived['updates']}",
        f"w{derived['warmup']}",
    ]
    if derived.get("tag"):
        parts.append(derived["tag"])
    parts.append(str(index))
    return "-".join(parts)


def progress_write(path, line):
    with open(path, "a") as handle:
        handle.write(line + "\n")


def cmd_run(args):
    matrix = load_matrix(args.matrix)
    if args.corpus:
        matrix["corpus"] = args.corpus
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
    results_base = Path(args.results)
    if not results_base.is_absolute():
        results_base = ROOT / results_base
    run_dir = Path(args.run_dir) if args.run_dir else None
    if run_dir is not None and not run_dir.is_absolute():
        run_dir = ROOT / run_dir
    results_root = run_dir if run_dir else results_base / stamp
    if args.resume and run_dir is None:
        candidates = [p for p in results_base.glob("*")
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
        {"host": host, "versions": versions, "cpu_map": cpu_map, "jdk": jdk}),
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

    bot_cpu_count = len(parse_cpu_list(cpu_map["bot"])) if cpu_map["bot"] else 0
    mock_cpu_count = len(parse_cpu_list(cpu_map["system"])) if cpu_map["system"] else 0
    progress_write(progress_path, "")
    progress_write(progress_path, f"## Preflight {stamp}")
    progress_write(progress_path,
                   f"- governor: {', '.join(host.get('governors', [])) or 'unknown'}")
    progress_write(progress_path,
                   f"- jdk: {versions.get('java', 'unknown')} (`{jdk or 'default'}`)")
    progress_write(progress_path,
                   f"- bot CPUs: `{cpu_map['bot']}` ({bot_cpu_count} logical)")
    progress_write(progress_path,
                   f"- mock CPUs: `{cpu_map['system']}` ({mock_cpu_count} logical)")
    progress_write(progress_path,
                   f"- foreign java: {len(foreign_java)}"
                   + (" (allowed by --allow-java)" if foreign_java and args.allow_java else ""))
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
                    if any(n in f"{e.get('bot')}-{e.get('scenario')}-{e.get('tag', '')}".lower()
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
                validation = record.get("validation", {})
                print(f"  valid: {record['status']} "
                      f"send_messages={counts.get('send_messages')} "
                      f"lost={counts.get('lost')} "
                      f"ack_ok={validation.get('webhook_ack_ok')} "
                      f"wall={record['metrics'].get('wall_ms')}ms", flush=True)
                progress_write(progress_path,
                               f"- [{done}/{total}] `{name}`: {record['status']} "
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


def cmd_calibrate_webhook(args):
    """Measure WebhookPusher throughput against the prod-calibrate dummy target."""
    matrix = load_matrix(args.matrix) if args.matrix else load_matrix_from_defaults()
    if args.corpus:
        matrix["corpus"] = args.corpus
    topo = topology()
    system_cpus = args.cpus_system or compact_cpu_list(topo["e_cpus"])
    load_cpus = args.cpus_load or compact_cpu_list(topo["p_cpus"])
    port = free_port()
    corpus = resolve_path(matrix["corpus"])
    if not corpus.exists():
        raise SystemExit(f"corpus not found: {corpus}")
    certs = cert_paths(matrix)
    results = Path(args.results)
    if not results.is_absolute():
        results = ROOT / results
    results.mkdir(parents=True, exist_ok=True)
    use_taskset = shutil.which("taskset") is not None
    mock_cmd = [str(MOCK_BIN), f"--port={port}", f"--corpus={display_path(corpus)}",
                "--event-loops=4", "--hold-max-seconds=1", "--host=127.0.0.1"]
    if args.tls:
        for key in ("cert", "key", "truststore"):
            if not certs[key] or not certs[key].exists():
                raise SystemExit(f"missing TLS {key}: {certs[key]}")
        mock_cmd.extend(["--tls", f"--cert={display_path(certs['cert'])}",
                         f"--key={display_path(certs['key'])}", "--alpn=h1"])
    if use_taskset:
        mock_cmd = ["taskset", "-c", system_cpus] + mock_cmd
    env = dict(os.environ)
    env["JAVA_OPTS"] = " ".join(matrix["mock"]["java_opts"])
    scheme = "https" if args.tls else "http"
    url = f"{scheme}://127.0.0.1:{port}"
    with open(results / "mock-calibrate.log", "wb") as out:
        proc = subprocess.Popen(mock_cmd, cwd=ROOT, stdout=out,
                                stderr=subprocess.STDOUT, env=env)
    try:
        wait_http(f"{url}/_control/stats", timeout=30)
        calibrate_cmd = [str(CALIBRATE_BIN), f"--url={url}", "--mode=webhook",
                         f"--connections={args.connections}",
                         f"--duration={args.duration}",
                         f"--scenario-updates={args.scenario_updates}",
                         f"--webhook-target-rps={args.webhook_target_rps}",
                         f"--token={TOKEN}"]
        if use_taskset:
            calibrate_cmd = ["taskset", "-c", load_cpus] + calibrate_cmd
        result = run(calibrate_cmd, timeout=args.duration + 180)
        text = result.stdout + result.stderr
        print(text)
        (results / "calibration.md").write_text(
            f"# WebhookPusher calibration\n\n"
            f"mock CPUs: `{system_cpus}`; load CPUs: `{load_cpus}`\n\n"
            f"```\n{text.strip()}\n```\n")
        output = Path(args.output)
        if not output.is_absolute():
            output = ROOT / output
        output.parent.mkdir(parents=True, exist_ok=True)
        output.write_text(text)
        return 0 if result.returncode == 0 else result.returncode
    finally:
        proc.terminate()
        try:
            proc.wait(timeout=10)
        except subprocess.TimeoutExpired:
            proc.kill()
            proc.wait(timeout=10)
        scrub_file(results / "mock-calibrate.log")


def load_matrix_from_defaults():
    return {
        "corpus": "corpus/corpus-50000.jsonl",
        "mock": {"event_loops": 4, "hold_max_seconds": 1,
                 "java_opts": ["-Xms2g", "-Xmx2g", "-XX:+UseG1GC"]},
        "certs": {"dir": "certs", "cert": "certs/server.crt",
                  "key": "certs/server.key",
                  "truststore": "certs/truststore.p12",
                  "truststore_password": "changeit"},
        "runs": [],
    }


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)

    run_parser = sub.add_parser("run", help="run a matrix")
    run_parser.add_argument("--matrix", required=True)
    run_parser.add_argument("--results", default="results")
    run_parser.add_argument("--corpus", default=None,
                            help="override the matrix corpus path")
    run_parser.add_argument("--only", default=None,
                            help="comma-separated substring filter over bot-scenario-tag")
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

    cal_parser = sub.add_parser("calibrate-webhook",
                                help="calibrate WebhookPusher against prod-calibrate")
    cal_parser.add_argument("--matrix", default=None)
    cal_parser.add_argument("--corpus", default=None)
    cal_parser.add_argument("--cpus-system", default=None)
    cal_parser.add_argument("--cpus-load", default=None)
    cal_parser.add_argument("--connections", type=int, default=128)
    cal_parser.add_argument("--duration", type=int, default=10)
    cal_parser.add_argument("--scenario-updates", type=int, default=50000)
    cal_parser.add_argument("--webhook-target-rps", type=int, default=0)
    cal_parser.add_argument("--tls", action="store_true")
    cal_parser.add_argument("--results", default="results/webhook-calibration")
    cal_parser.add_argument("--output", default="results/calibration-webhook.txt",
                            help="also write the calibration output to this file")
    cal_parser.set_defaults(func=cmd_calibrate_webhook)

    args = parser.parse_args(argv)
    if args.command == "run":
        args.pin = not args.no_pin
    return args.func(args)


if __name__ == "__main__":
    sys.exit(main())
