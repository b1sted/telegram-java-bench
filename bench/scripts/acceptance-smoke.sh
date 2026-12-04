#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SMOKE="$ROOT/../smoke"
MOCK_URL="http://127.0.0.1:8080"
APPS=(telegrambots pengrad telebof)

cd "$ROOT"

mkdir -p results

if [[ ! -d "$SMOKE" ]]; then
  echo "smoke/ not found next to bench/" >&2
  exit 1
fi

if [[ ! -f corpus/corpus-200-messages.jsonl ]] ||
  [[ ! -f corpus/corpus-50000-messages.jsonl ]]; then
  scripts/generate-corpora.sh
fi

# Build the mock and the three smoke bots.
./gradlew :mock-server:installDist -q
./gradlew -p "$SMOKE" installDist -q

MOCK_PID=""
cleanup() {
  if [[ -n "$MOCK_PID" ]]; then
    kill "$MOCK_PID" 2>/dev/null || true
    wait "$MOCK_PID" 2>/dev/null || true
    MOCK_PID=""
  fi
}
trap cleanup EXIT

start_mock() {
  local corpus="$1"
  cleanup
  JAVA_OPTS="-Xmx2g" \
    mock-server/build/install/mock-server/bin/mock-server \
    --port=8080 --corpus="$corpus" --event-loops=4 --hold-max-seconds=1 \
    > results/mock-acceptance.log 2>&1 &
  MOCK_PID=$!

  for _ in $(seq 1 200); do
    if curl -sf "$MOCK_URL/_control/stats" > /dev/null 2>&1; then
      return 0
    fi
    sleep 0.2
  done

  echo "mock did not start" >&2
  exit 1
}

scenario() {
  curl -sf -X POST "$MOCK_URL/_control/scenario" \
    -H 'Content-Type: application/json' -d "$1" > /dev/null
}

stats() {
  curl -sf "$MOCK_URL/_control/stats"
}

run_app() {
  local app="$1"
  local opts="$2"
  local log="$3"

  JAVA_OPTS="$opts" timeout 400 \
    "$SMOKE/smoke-$app/build/install/smoke-$app/bin/smoke-$app" \
    > "results/$log.log" 2>&1 || true
}

print_counts() {
  python3 -c '
import json
import sys

d = json.load(sys.stdin)
c = d["counts"]
keys = ("updates", "unique_replied", "lost", "duplicates", "send_messages")
print("  counts:", {k: c[k] for k in keys})
'
}

echo "=== startup ==="
start_mock corpus/corpus-200-messages.jsonl
for app in "${APPS[@]}"; do
  curl -sf -X POST "$MOCK_URL/_control/reset" > /dev/null

  extra=""
  if [[ "$app" == "telebof" ]]; then
    extra="-DskipOldUpdates=true"
  fi

  run_app "$app" "-Dscenario=startup -DdurationMs=2000 -DlingerMs=100 $extra" "startup-$app"
  stats > "results/startup-$app.json"
  echo "$app:"
  python3 -c '
import json
import sys

d = json.load(sys.stdin)
print("  methods:", d["requests"]["by_method"],
      "protocol_errors:", d["requests"]["protocol_errors"])
' < "results/startup-$app.json"
done

echo "=== handler200 ==="
for app in "${APPS[@]}"; do
  scenario '{"name":"s1","updates":200,"expectedSends":200,"holdMaxSeconds":1}'

  run_app "$app" "-Dscenario=handler200 -Dupdates=200 -DdurationMs=60000 -DlingerMs=100" "handler200-$app"
  stats > "results/handler200-$app.json"
  echo "$app:"
  print_counts < "results/handler200-$app.json"
done

echo "=== async2000 (sendMessageDelayMs=20) ==="
for app in "${APPS[@]}"; do
  scenario '{"name":"s3","updates":0,"expectedSends":2000,"sendMessageDelayMs":20,"holdMaxSeconds":1}'

  run_app "$app" "-Dscenario=async2000 -DdurationMs=60000 -DlingerMs=100" "async2000-$app"
  stats > "results/async2000-$app.json"
  echo "$app:"
  python3 -c '
import json
import sys

d = json.load(sys.stdin)
c = d["connections"]
print("  bot_opened:", c["bot_opened"],
      "max_in_flight:", c["max_in_flight"],
      "bot_dist:", c["bot_requests_per_connection"])
' < "results/async2000-$app.json"
done

echo "=== s1 50000 (TelegramBots custom, 128 threads) ==="
start_mock corpus/corpus-50000-messages.jsonl

scenario '{"name":"s1","updates":50000,"expectedSends":50000,"holdMaxSeconds":1}'

run_app telegrambots "-Dscenario=handler200 -Dupdates=50000 -Dmode=custom -Dthreads=128 -DdurationMs=300000 -DlingerMs=100" "s1-50000-telegrambots"

curl -sf "$MOCK_URL/_control/await?timeoutSec=10" > results/s1-50000-telegrambots.json
echo "telegrambots:"
print_counts < results/s1-50000-telegrambots.json

echo
echo "Artifacts in $ROOT/results/"
