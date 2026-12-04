#!/usr/bin/env bash
# Reproduce the Telebof 2.3.0 shared Request.Builder race.
#
# Usage:
#   scripts/repro-telebof-race.sh [output-dir]
#
# Default output: results/repro-telebof-race/<timestamp>/
# Each scenario writes its own .log; results.txt is a compact summary.
set -euo pipefail

cd "$(dirname "$0")/.."

BIN="${BIN:-repro-telebof-race/build/install/repro-telebof-race/bin/repro-telebof-race}"
if [[ ! -x "$BIN" ]]; then
  ./gradlew :repro-telebof-race:installDist
fi

OUT="${1:-results/repro-telebof-race/$(date +%Y%m%d-%H%M%S)}"
mkdir -p "$OUT"

run() {
  local name="$1"
  shift

  echo "== $name"
  "$BIN" "$@" 2>&1 | tee "$OUT/$name.log"
}

# 1. sendMessage only, no polling.
for threads in 2 4 16; do
  for library in telebof pengrad telegrambots; do
    run "sendonly-${library}-t${threads}" \
      --library="$library" --threads="$threads" --calls=20000 --polling=false
  done
done

# 2. sendMessage + dense polling (getUpdates answers immediately).
for threads in 2 4 16; do
  for library in telebof pengrad telegrambots; do
    run "dense-${library}-t${threads}" \
      --library="$library" --threads="$threads" --calls=20000 \
      --polling=true --poll-hold-ms=0
  done
done

# 3. sendMessage + realistic long poll (getUpdates holds for 2 s).
for threads in 1 2 4; do
  run "longpoll-telebof-t${threads}" \
    --library=telebof --threads="$threads" --calls=20000 \
    --polling=true --poll-hold-ms=2000
done

grep -h '^RESULT ' "$OUT"/*.log | sed 's/^RESULT //' > "$OUT/results.txt"
echo "Artifacts: $OUT"
