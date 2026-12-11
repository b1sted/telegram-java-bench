#!/usr/bin/env python3
"""Inspect, archive and validate the published benchmark result series.

The result trees (``bench/results`` and ``bench-prod/results``) contain a mix
of small metadata files and large per-run artifacts.  The metadata files
(``run.json``, ``matrix.json``, ``host.json``, ``summary.md``, ``summary.csv``,
``PROGRESS.md``) stay unpacked so they remain readable and diffable.  Per-run
raw files (``bot.log``, ``mock.log``, ``gc.log``, ``dump.csv``,
``metrics.json``, JFR/heap dumps) are packed into a per-series
``raw-artifacts.tar.zst`` next to a small ``raw-artifacts.manifest.json``.

Commands::

    python3 scripts/results.py check
    python3 scripts/results.py archive --dry-run
    python3 scripts/results.py archive
    python3 scripts/results.py restore --series bench-prod/results/20261205-144354

``check`` is used by CI: it validates every JSON file, verifies the expected
series metadata, and checks that archives exist, match their manifest and have
replaced the raw files.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path
from typing import Iterable, Sequence

REPO_ROOT = Path(__file__).resolve().parents[1]
HARNESSES = ("bench", "bench-prod")
RESULTS_DIR = "results"
ARCHIVE_NAME = "raw-artifacts.tar.zst"
MANIFEST_NAME = "raw-artifacts.manifest.json"
MANIFEST_SCHEMA = 1

RAW_EXACT = {"bot.log", "mock.log", "gc.log", "dump.csv", "metrics.json"}
RAW_PREFIXES = ("gc.log.",)
RAW_SUFFIXES = (".log", ".jfr", ".hprof")

# Directories that are never run directories.  ``jfr`` is not in this set for
# raw-file walking because JFR recordings may live in a series-level ``jfr``
# directory, but it is not a run directory.
SKIP_RUN_DIRS = {"analysis", "plots", "tables", "jfr"}
SKIP_WALK_DIRS = {"analysis", "plots", "tables"}

# Early raw pilot series predate the runner metadata convention and have no
# matrix.json/host.json.  They are documented as such in EVIDENCE.md.
LEGACY_RAW_SERIES = {
    "20261204-024952",
    "20261204-025124",
    "20261204-025228",
    "20261204-025303",
    "20261204-025347",
    "20261204-025421",
    "20261204-030122",
    "20261204-032557",
    # This series has matrix/host on review/full-evidence but not on main.
    "20261204-1615-s3-okhttp5-50k",
}


class ResultError(RuntimeError):
    pass


def is_raw(name: str) -> bool:
    return (
        name in RAW_EXACT
        or name.startswith(RAW_PREFIXES)
        or name.endswith(RAW_SUFFIXES)
    )


def is_series_dir(path: Path) -> bool:
    return (path / "matrix.json").is_file() or (path / "host.json").is_file()


def is_run_dir(path: Path) -> bool:
    if not path.is_dir() or path.name in SKIP_RUN_DIRS:
        return False
    if (path / "run.json").is_file():
        return True
    try:
        return any(child.is_file() and is_raw(child.name) for child in path.iterdir())
    except OSError:
        return False


def run_dirs(series: Path) -> list[Path]:
    return [child for child in sorted(series.iterdir()) if is_run_dir(child)]


def has_run_dirs(path: Path) -> bool:
    try:
        return any(is_run_dir(child) for child in path.iterdir())
    except OSError:
        return False


def series_dirs(harness: Path) -> list[Path]:
    results = harness / RESULTS_DIR
    if not results.is_dir():
        return []

    found: list[Path] = []
    for entry in sorted(results.iterdir()):
        if not entry.is_dir() or entry.name.startswith("."):
            continue
        if entry.name == "webhook-calibration":
            continue
        if is_series_dir(entry):
            found.append(entry)
            continue

        # A container such as results/20261207-methodology/ holds timestamped
        # sub-series.  Prefer those over treating the container as a series.
        nested = [
            child
            for child in sorted(entry.iterdir())
            if child.is_dir() and is_series_dir(child)
        ]
        if nested:
            found.extend(nested)
        elif has_run_dirs(entry):
            # Legacy raw series without matrix.json/host.json.
            found.append(entry)
    return found


def all_series() -> list[Path]:
    found: list[Path] = []
    for harness_name in HARNESSES:
        harness = REPO_ROOT / harness_name
        found.extend(series_dirs(harness))
    return found


def raw_files(series: Path) -> list[str]:
    files: set[str] = set()

    for run_dir in run_dirs(series):
        for base, dirs, names in os.walk(run_dir):
            dirs[:] = [name for name in dirs if name not in SKIP_WALK_DIRS]
            for name in names:
                if is_raw(name):
                    files.add((Path(base) / name).relative_to(series).as_posix())

    # Series-level JFR recordings and logs (for example jfr/*.jfr).
    for child in series.iterdir():
        if child.is_file() and is_raw(child.name):
            files.add(child.relative_to(series).as_posix())
        elif child.is_dir() and child.name in {"jfr"}:
            for path in child.rglob("*"):
                if path.is_file() and is_raw(path.name):
                    files.add(path.relative_to(series).as_posix())

    return sorted(files)


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def write_json_atomic(path: Path, data: dict) -> None:
    tmp = path.with_name(path.name + ".tmp")
    with tmp.open("w", encoding="utf-8") as handle:
        json.dump(data, handle, indent=2, sort_keys=True)
        handle.write("\n")
    os.replace(tmp, path)


def require_tools() -> None:
    missing = [name for name in ("tar", "zstd") if shutil.which(name) is None]
    if missing:
        raise ResultError(
            "missing required tool(s): %s (install tar and zstd)" % ", ".join(missing)
        )


def build_archive(series: Path, files: Sequence[str], level: int) -> Path:
    require_tools()
    archive = series / ARCHIVE_NAME
    tmp_archive = series / (ARCHIVE_NAME + ".tmp")
    if tmp_archive.exists():
        tmp_archive.unlink()

    filelist = tempfile.NamedTemporaryFile(
        mode="w",
        encoding="utf-8",
        prefix=".raw-artifacts-files-",
        suffix=".txt",
        dir=series,
        delete=False,
    )
    try:
        filelist.write("\n".join(files))
        filelist.write("\n")
        filelist.close()

        tar_cmd = [
            "tar",
            "--sort=name",
            "--mtime=@0",
            "--owner=0",
            "--group=0",
            "--numeric-owner",
            "-C",
            str(series),
            "-cf",
            "-",
            "-T",
            filelist.name,
        ]
        zstd_cmd = [
            "zstd",
            f"-{level}",
            "-T0",
            "--no-progress",
            "-q",
            "-f",
            "-o",
            str(tmp_archive),
        ]
        tar = subprocess.Popen(
            tar_cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE
        )
        assert tar.stdout is not None
        zstd = subprocess.Popen(
            zstd_cmd, stdin=tar.stdout, stdout=subprocess.DEVNULL, stderr=subprocess.PIPE
        )
        tar.stdout.close()
        _, zstd_err = zstd.communicate()
        _, tar_err = tar.communicate()
        if tar.returncode != 0:
            raise ResultError(
                "tar failed for %s: %s"
                % (series, tar_err.decode("utf-8", "replace").strip())
            )
        if zstd.returncode != 0:
            raise ResultError(
                "zstd failed for %s: %s"
                % (series, zstd_err.decode("utf-8", "replace").strip())
            )
    finally:
        try:
            os.unlink(filelist.name)
        except FileNotFoundError:
            pass

    try:
        listed = subprocess.run(
            ["tar", "--zstd", "-tf", str(tmp_archive)],
            check=True,
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
        ).stdout.decode("utf-8", "replace").splitlines()
        if sorted(listed) != sorted(files):
            raise ResultError(
                "archive %s does not contain the expected file list" % tmp_archive
            )

        # Extract once and compare every file hash with the original.  This is
        # the strongest check that the archive is a faithful replacement.
        with tempfile.TemporaryDirectory(
            prefix=".raw-artifacts-verify-", dir=series
        ) as verify_dir:
            subprocess.run(
                ["tar", "--zstd", "-xf", str(tmp_archive), "-C", verify_dir],
                check=True,
                stdout=subprocess.DEVNULL,
                stderr=subprocess.PIPE,
            )
            for rel in files:
                original = series / rel
                restored = Path(verify_dir) / rel
                if not restored.is_file():
                    raise ResultError("archive is missing %s" % rel)
                if sha256_file(original) != sha256_file(restored):
                    raise ResultError("archive content mismatch for %s" % rel)
    except Exception:
        tmp_archive.unlink(missing_ok=True)
        raise

    os.replace(tmp_archive, archive)
    return archive


def archive_series(
    series: Path, *, level: int, dry_run: bool, keep_raw: bool, force: bool
) -> tuple[int, int, bool]:
    files = raw_files(series)
    archive = series / ARCHIVE_NAME
    manifest = series / MANIFEST_NAME

    if not files:
        if archive.exists():
            print("  already archived: %s" % archive.relative_to(REPO_ROOT))
        else:
            print("  no raw artifacts")
        return 0, 0, False

    raw_bytes = sum((series / rel).stat().st_size for rel in files)
    rel_series = series.relative_to(REPO_ROOT)
    if dry_run:
        print(
            "  would archive %d files / %.2f MiB -> %s"
            % (len(files), raw_bytes / 1048576, (rel_series / ARCHIVE_NAME).as_posix())
        )
        return len(files), raw_bytes, False

    if archive.exists() and not force:
        raise ResultError(
            "%s already exists; use --force to rebuild it" % archive.relative_to(REPO_ROOT)
        )

    archive = build_archive(series, files, level)
    data = {
        "schema": MANIFEST_SCHEMA,
        "series": rel_series.as_posix(),
        "archive": ARCHIVE_NAME,
        "sha256": sha256_file(archive),
        "bytes": archive.stat().st_size,
        "raw_bytes": raw_bytes,
        "file_count": len(files),
        "compression": "zstd -%d" % level,
    }
    write_json_atomic(manifest, data)

    if not keep_raw:
        for rel in files:
            (series / rel).unlink()
        # Remove now-empty series-level jfr directories, but leave run
        # directories alone because they still contain run.json.
        for child in series.iterdir():
            if child.is_dir() and child.name == "jfr":
                try:
                    child.rmdir()
                except OSError:
                    pass

    print(
        "  archived %d files / %.2f MiB -> %.2f MiB (%s)"
        % (
            len(files),
            raw_bytes / 1048576,
            archive.stat().st_size / 1048576,
            archive.relative_to(REPO_ROOT).as_posix(),
        )
    )
    return len(files), raw_bytes, True


def validate_json_files() -> tuple[int, list[str]]:
    errors: list[str] = []
    count = 0
    for harness_name in HARNESSES:
        root = REPO_ROOT / harness_name / RESULTS_DIR
        if not root.is_dir():
            continue
        for path in sorted(root.rglob("*.json")):
            if any(part in {".git", "__pycache__"} for part in path.parts):
                continue
            count += 1
            try:
                with path.open("r", encoding="utf-8") as handle:
                    json.load(handle)
            except Exception as exc:  # noqa: BLE001 - report the actual parse error
                errors.append("%s: invalid JSON: %s" % (path.relative_to(REPO_ROOT), exc))
    return count, errors


def check_archive(series: Path) -> list[str]:
    errors: list[str] = []
    archive = series / ARCHIVE_NAME
    manifest = series / MANIFEST_NAME
    raw = raw_files(series)

    if manifest.exists() and not archive.exists():
        errors.append(
            "%s exists without %s" % (manifest.relative_to(REPO_ROOT), ARCHIVE_NAME)
        )
    if archive.exists() and not manifest.exists():
        errors.append(
            "%s exists without %s" % (archive.relative_to(REPO_ROOT), MANIFEST_NAME)
        )

    if archive.exists() and manifest.exists():
        try:
            with manifest.open("r", encoding="utf-8") as handle:
                data = json.load(handle)
        except Exception as exc:  # noqa: BLE001
            return ["%s: invalid manifest: %s" % (manifest.relative_to(REPO_ROOT), exc)]

        expected = {
            "schema": MANIFEST_SCHEMA,
            "archive": ARCHIVE_NAME,
        }
        for key, value in expected.items():
            if data.get(key) != value:
                errors.append(
                    "%s: %s must be %r" % (manifest.relative_to(REPO_ROOT), key, value)
                )
        if data.get("sha256") != sha256_file(archive):
            errors.append("%s: archive sha256 does not match manifest" % archive.relative_to(REPO_ROOT))
        if data.get("bytes") != archive.stat().st_size:
            errors.append("%s: archive size does not match manifest" % archive.relative_to(REPO_ROOT))
        if not isinstance(data.get("file_count"), int):
            errors.append("%s: file_count is missing" % manifest.relative_to(REPO_ROOT))

        try:
            listed = subprocess.run(
                ["tar", "--zstd", "-tf", str(archive)],
                check=True,
                stdout=subprocess.PIPE,
                stderr=subprocess.PIPE,
            ).stdout.decode("utf-8", "replace").splitlines()
        except (OSError, subprocess.CalledProcessError) as exc:
            errors.append("%s: cannot list archive: %s" % (archive.relative_to(REPO_ROOT), exc))
        else:
            if isinstance(data.get("file_count"), int) and len(listed) != data["file_count"]:
                errors.append(
                    "%s: manifest file_count=%s but archive has %d entries"
                    % (manifest.relative_to(REPO_ROOT), data["file_count"], len(listed))
                )

        if raw:
            errors.append(
                "%s: %d raw file(s) remain alongside the archive; run scripts/results.py archive --force"
                % (series.relative_to(REPO_ROOT), len(raw))
            )
    elif raw:
        errors.append(
            "%s: %d raw file(s) are not archived; run scripts/results.py archive"
            % (series.relative_to(REPO_ROOT), len(raw))
        )

    return errors


def check_series(series: Path) -> list[str]:
    errors: list[str] = []
    rel = series.relative_to(REPO_ROOT)
    name = series.name
    legacy = name in LEGACY_RAW_SERIES

    matrix = series / "matrix.json"
    host = series / "host.json"
    if not matrix.is_file() and not legacy:
        errors.append("%s: missing matrix.json" % rel)
    if not host.is_file() and not legacy:
        errors.append("%s: missing host.json" % rel)

    runs = run_dirs(series)
    if runs:
        for run_dir in runs:
            if not (run_dir / "run.json").is_file():
                errors.append(
                    "%s: run directory %s has no run.json"
                    % (rel, run_dir.relative_to(series).as_posix())
                )

    errors.extend(check_archive(series))
    return errors


def command_check(args: argparse.Namespace) -> int:
    series = all_series()
    json_count, errors = validate_json_files()
    for item in series:
        errors.extend(check_series(item))

    if errors:
        for error in errors:
            print("ERROR: %s" % error, file=sys.stderr)
        print(
            "checked %d series and %d JSON files; %d error(s)"
            % (len(series), json_count, len(errors)),
            file=sys.stderr,
        )
        return 1

    print("OK: %d series, %d JSON files, all archives valid" % (len(series), json_count))
    return 0


def command_archive(args: argparse.Namespace) -> int:
    series = select_series(args.series)
    total_files = 0
    total_raw = 0
    changed = 0
    for item in series:
        print(item.relative_to(REPO_ROOT).as_posix())
        try:
            files, raw_bytes, did_change = archive_series(
                item,
                level=args.level,
                dry_run=args.dry_run,
                keep_raw=args.keep_raw,
                force=args.force,
            )
        except ResultError as exc:
            print("ERROR: %s" % exc, file=sys.stderr)
            return 1
        total_files += files
        total_raw += raw_bytes
        changed += int(did_change)

    action = "would archive" if args.dry_run else "archived"
    print(
        "%s %d files / %.2f MiB across %d series (%d changed)"
        % (action, total_files, total_raw / 1048576, len(series), changed)
    )
    return 0


def command_restore(args: argparse.Namespace) -> int:
    series = select_series(args.series)
    restored = 0
    for item in series:
        archive = item / ARCHIVE_NAME
        if not archive.is_file():
            print("  no archive: %s" % item.relative_to(REPO_ROOT))
            continue
        if raw_files(item) and not args.force:
            print(
                "  raw files already present: %s (use --force to overwrite)"
                % item.relative_to(REPO_ROOT)
            )
            continue
        print("  restoring %s" % archive.relative_to(REPO_ROOT))
        subprocess.run(
            ["tar", "--zstd", "-xf", str(archive), "-C", str(item)],
            check=True,
        )
        restored += 1
    print("restored %d archive(s)" % restored)
    return 0


def select_series(values: Sequence[str]) -> list[Path]:
    available = all_series()
    if not values:
        return available

    by_rel = {path.relative_to(REPO_ROOT).as_posix(): path for path in available}
    selected: list[Path] = []
    for value in values:
        candidate = Path(value)
        if candidate.is_absolute():
            try:
                rel = candidate.resolve().relative_to(REPO_ROOT).as_posix()
            except ValueError:
                raise ResultError("%s is outside the repository" % value)
        else:
            rel = candidate.as_posix().rstrip("/")
        if rel not in by_rel:
            raise ResultError(
                "%s is not a result series; choose one of: %s"
                % (value, ", ".join(sorted(by_rel)[:5]) + ", ...")
            )
        selected.append(by_rel[rel])
    return selected


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description=__doc__)
    subparsers = parser.add_subparsers(dest="command", required=True)

    check = subparsers.add_parser("check", help="validate metadata and archives (CI)")
    check.set_defaults(func=command_check)

    archive = subparsers.add_parser("archive", help="pack raw per-run artifacts")
    archive.add_argument("--series", action="append", default=[], metavar="PATH")
    archive.add_argument("--dry-run", action="store_true")
    archive.add_argument("--keep-raw", action="store_true")
    archive.add_argument("--force", action="store_true")
    archive.add_argument("--level", type=int, default=19, help="zstd level (default: 19)")
    archive.set_defaults(func=command_archive)

    restore = subparsers.add_parser("restore", help="extract archived raw artifacts")
    restore.add_argument("--series", action="append", default=[], metavar="PATH")
    restore.add_argument("--force", action="store_true")
    restore.set_defaults(func=command_restore)

    return parser


def main(argv: Iterable[str] | None = None) -> int:
    parser = build_parser()
    args = parser.parse_args(list(argv) if argv is not None else None)
    try:
        return int(args.func(args))
    except ResultError as exc:
        print("ERROR: %s" % exc, file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
