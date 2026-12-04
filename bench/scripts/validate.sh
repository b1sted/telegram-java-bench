#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

CORPUS="${1:-corpus/corpus-50000.jsonl}"
./gradlew validateAll -Pcorpus="$CORPUS" --no-daemon
