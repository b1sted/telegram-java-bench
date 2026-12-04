#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

PORT="${PORT:-18080}"
CORPUS="${1:-corpus/corpus-50000.jsonl}"
CONNECTIONS="${CONNECTIONS:-128}"
DURATION="${DURATION:-10}"
# Optional CPU isolation used by the runner: mock on the system/E cores and
# the calibration load on the bot/P cores (or the other way round).
MOCK_CPUS="${MOCK_CPUS:-}"
LOAD_CPUS="${LOAD_CPUS:-}"
PIN_MOCK=()
PIN_LOAD=()
if [[ -n "$MOCK_CPUS" ]]; then PIN_MOCK=(taskset -c "$MOCK_CPUS"); fi
if [[ -n "$LOAD_CPUS" ]]; then PIN_LOAD=(taskset -c "$LOAD_CPUS"); fi

mkdir -p results

./gradlew :mock-server:installDist :mock-calibrate:installDist -q

JAVA_OPTS="-Xmx2g" \
  "${PIN_MOCK[@]}" \
  mock-server/build/install/mock-server/bin/mock-server \
  --port="$PORT" --corpus="$CORPUS" --event-loops=4 --hold-max-seconds=1 \
  > results/mock-calibrate.log 2>&1 &
MOCK_PID=$!
trap 'kill "$MOCK_PID" 2>/dev/null || true' EXIT

for _ in $(seq 1 100); do
  if curl -sf "http://127.0.0.1:$PORT/_control/stats" > /dev/null 2>&1; then
    break
  fi
  sleep 0.2
done

CAL="mock-calibrate/build/install/mock-calibrate/bin/mock-calibrate"

{
  "${PIN_LOAD[@]}" "$CAL" --url="http://127.0.0.1:$PORT" --mode=sendMessage \
    --connections="$CONNECTIONS" --duration="$DURATION" --warmup=2 \
    --mock-pid="$MOCK_PID" || true
  "${PIN_LOAD[@]}" "$CAL" --url="http://127.0.0.1:$PORT" --mode=getUpdates \
    --connections="$CONNECTIONS" --duration="$DURATION" --warmup=2 \
    --mock-pid="$MOCK_PID" || true
} | tee results/calibration.txt
