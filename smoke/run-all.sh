#!/usr/bin/env bash
# Minimal smoke runner. Builds the four modules, then executes every scenario
# against the JDK HttpServer stub and stores logs/dumps under results/<case>/.
set -u

ROOT="$(cd "$(dirname "$0")" && pwd)"
GRADLE="${GRADLE:-$ROOT/gradlew}"
RESULTS="$ROOT/results"
STUB="$ROOT/stub-server/build/install/stub-server/bin/stub-server"
TB="$ROOT/smoke-telegrambots/build/install/smoke-telegrambots/bin/smoke-telegrambots"
PG="$ROOT/smoke-pengrad/build/install/smoke-pengrad/bin/smoke-pengrad"
TF="$ROOT/smoke-telebof/build/install/smoke-telebof/bin/smoke-telebof"

mkdir -p "$RESULTS"

if [ "${SKIP_BUILD:-0}" != "1" ]; then
  echo "== building =="
  (cd "$ROOT" && GRADLE_USER_HOME="$HOME/.gradle" "$GRADLE" --no-daemon -q \
    :stub-server:installDist :smoke-telegrambots:installDist \
    :smoke-pengrad:installDist :smoke-telebof:installDist) || exit 1
fi

run_case() {
  local name="$1" stub_args="$2" app="$3" app_opts="$4" dumps="${5:-no}" limit="${6:-90}"
  local dir="$RESULTS/$name"
  rm -rf "$dir"
  mkdir -p "$dir"
  printf '%s\n' "$stub_args" > "$dir/stub.args"
  printf '%s\n' "$app_opts" > "$dir/app.args"
  local started
  started=$(date +%s)

  # shellcheck disable=SC2086
  "$STUB" $stub_args > "$dir/stub.log" 2>&1 &
  local stub_pid=$!
  sleep 1

  # shellcheck disable=SC2086
  JAVA_OPTS="$app_opts" "$app" > "$dir/app.log" 2>&1 &
  local app_pid=$!

  local i
  for i in $(seq 1 150); do
    if grep -qE 'READY|ASYNC_SUBMITTED' "$dir/app.log" 2>/dev/null; then break; fi
    if ! kill -0 "$app_pid" 2>/dev/null; then break; fi
    sleep 0.1
  done

  if [ "$dumps" = "yes" ] && kill -0 "$app_pid" 2>/dev/null; then
    sleep 1
    for i in 1 2 3; do
      jcmd "$app_pid" Thread.print > "$dir/dump-$i.txt" 2>&1 || true
      sleep 1
    done
  fi

  local deadline=$((started + limit))

  while kill -0 "$app_pid" 2>/dev/null; do
    if [ "$(date +%s)" -ge "$deadline" ]; then
      kill "$app_pid" 2>/dev/null || true
      sleep 0.3
      kill -9 "$app_pid" 2>/dev/null || true
      break
    fi
    sleep 0.2
  done
  wait "$app_pid" 2>/dev/null
  local app_exit=$?

  kill "$stub_pid" 2>/dev/null || true
  wait "$stub_pid" 2>/dev/null
  sleep 0.3

  local elapsed=$(( $(date +%s) - started ))

  {
    echo "case=$name"
    echo "app_exit=$app_exit"
    echo "elapsed_s=$elapsed"
    echo "stub_args=$stub_args"
    echo "app_opts=$app_opts"
  } > "$dir/meta.txt"

  echo "== $name exit=$app_exit elapsed=${elapsed}s =="
}

# 1. startup request order / URL format
run_case startup-telegrambots \
  "--port=8080 --updates=0 --hold-max-seconds=2 --label=startup-tb" \
  "$TB" "-Dscenario=startup -DdurationMs=6000" no 30

run_case startup-pengrad \
  "--port=8080 --updates=0 --hold-max-seconds=2 --label=startup-pg" \
  "$PG" "-Dscenario=startup -DdurationMs=6000" no 30

run_case startup-telebof \
  "--port=8080 --updates=0 --hold-max-seconds=2 --label=startup-tf" \
  "$TF" "-Dscenario=startup -DdurationMs=6000 -DskipOldUpdates=false" no 30

run_case startup-telebof-skipold \
  "--port=8080 --updates=0 --hold-max-seconds=2 --label=startup-tf-old" \
  "$TF" "-Dscenario=startup -DdurationMs=6000 -DskipOldUpdates=true" no 30

run_case startup-telebof-docsurl \
  "--port=8080 --updates=0 --hold-max-seconds=2 --label=startup-tf-docs" \
  "$TF" "-Dscenario=startup -DdurationMs=5000 -DurlFormat=docs" no 30

run_case startup-telebof-getme-bool \
  "--port=8080 --updates=0 --hold-max-seconds=2 --getme-bool=true --label=getme-bool" \
  "$TF" "-Dscenario=startup -DdurationMs=5000" no 30

# 2. handler with sleep(50) + sendMessage, 200 updates, 3 jcmd dumps
run_case handler200-telegrambots-default \
  "--port=8080 --updates=200 --hold-max-seconds=2 --label=h200-tb" \
  "$TB" "-Dscenario=handler200 -Dmode=default -Dupdates=200 -DdurationMs=40000" yes 60

run_case handler200-pengrad-default \
  "--port=8080 --updates=200 --hold-max-seconds=2 --label=h200-pg" \
  "$PG" "-Dscenario=handler200 -Dmode=default -Dupdates=200 -DdurationMs=40000" yes 60

run_case handler200-telebof-default \
  "--port=8080 --updates=200 --hold-max-seconds=2 --label=h200-tf" \
  "$TF" "-Dscenario=handler200 -Dupdates=200 -DdurationMs=40000" yes 60

# 3. exception on the 5th update
run_case exception5-telegrambots \
  "--port=8080 --updates=200 --hold-max-seconds=2 --label=e5-tb" \
  "$TB" "-Dscenario=exception5 -Dmode=default -Dupdates=200 -DdurationMs=30000" no 45

run_case exception5-pengrad \
  "--port=8080 --updates=200 --hold-max-seconds=2 --label=e5-pg" \
  "$PG" "-Dscenario=exception5 -Dmode=default -Dupdates=200 -DdurationMs=15000" no 30

run_case exception5-telebof \
  "--port=8080 --updates=200 --hold-max-seconds=2 --label=e5-tf" \
  "$TF" "-Dscenario=exception5 -Dupdates=200 -DdurationMs=30000" no 45

# 4. sendMessage -> HTTP 429 with retry_after
run_case send429-telegrambots \
  "--port=8080 --updates=5 --hold-max-seconds=2 --send-429=true --label=429-tb" \
  "$TB" "-Dscenario=send429 -Dmode=default -Dupdates=5 -DdurationMs=20000" no 30

run_case send429-pengrad \
  "--port=8080 --updates=5 --hold-max-seconds=2 --send-429=true --label=429-pg" \
  "$PG" "-Dscenario=send429 -Dmode=default -Dupdates=5 -DdurationMs=20000" no 30

run_case send429-telebof \
  "--port=8080 --updates=5 --hold-max-seconds=2 --send-429=true --label=429-tf" \
  "$TF" "-Dscenario=send429 -Dupdates=5 -DdurationMs=20000" no 30

# 5. getUpdates -> one HTTP 500
run_case updates500-telegrambots \
  "--port=8080 --updates=0 --hold-max-seconds=2 --updates-500-once=true --label=500-tb" \
  "$TB" "-Dscenario=updates500 -Dmode=default -DdurationMs=12000" no 30

run_case updates500-pengrad \
  "--port=8080 --updates=0 --hold-max-seconds=2 --updates-500-once=true --label=500-pg" \
  "$PG" "-Dscenario=updates500 -Dmode=default -DdurationMs=12000" no 30

run_case updates500-telebof \
  "--port=8080 --updates=0 --hold-max-seconds=2 --updates-500-once=true --label=500-tf" \
  "$TF" "-Dscenario=updates500 -DdurationMs=12000" no 30

run_case updates500-telebof-always \
  "--port=8080 --updates=0 --hold-max-seconds=2 --updates-500-always=true --label=500-tf-always" \
  "$TF" "-Dscenario=updates500 -DdurationMs=5000" no 20

run_case telebof-stop-exit \
  "--port=8080 --updates=0 --hold-max-seconds=2 --label=stop-tf" \
  "$TF" "-Dscenario=startup -DdurationMs=15000 -DstopAfterMs=2000" no 30

# 6. 2000 async sendMessage
run_case async2000-telegrambots \
  "--port=8080 --updates=0 --hold-max-seconds=2 --send-delay-ms=50 --label=async-tb" \
  "$TB" "-Dscenario=async2000 -DdurationMs=180000" no 200

run_case async2000-pengrad \
  "--port=8080 --updates=0 --hold-max-seconds=2 --send-delay-ms=50 --label=async-pg" \
  "$PG" "-Dscenario=async2000 -DdurationMs=180000" no 200

run_case async2000-telebof \
  "--port=8080 --updates=0 --hold-max-seconds=2 --send-delay-ms=50 --label=async-tf" \
  "$TF" "-Dscenario=async2000 -DdurationMs=180000" no 200

# 7. TelegramBots: library parallelStream vs a user parallelStream
run_case parallel-telegrambots-user \
  "--port=8080 --updates=200 --hold-max-seconds=2 --label=par-tb" \
  "$TB" "-Dscenario=parallel -Dupdates=200 -DdurationMs=30000" no 45

# 8. virtual-thread variants with pinning trace
run_case virtual-telegrambots \
  "--port=8080 --updates=200 --hold-max-seconds=2 --label=vt-tb" \
  "$TB" "-Dscenario=handler200 -Dmode=virtual -Dupdates=200 -DdurationMs=40000 -Djdk.tracePinnedThreads=full" no 60

run_case virtual-pengrad \
  "--port=8080 --updates=200 --hold-max-seconds=2 --label=vt-pg" \
  "$PG" "-Dscenario=handler200 -Dmode=virtual -Dupdates=200 -DdurationMs=40000 -Djdk.tracePinnedThreads=full" no 60

run_case virtual-telebof \
  "--port=8080 --updates=200 --hold-max-seconds=2 --label=vt-tf" \
  "$TF" "-Dscenario=handler200 -Dupdates=200 -Dvirtual=true -DdurationMs=15000 -Djdk.tracePinnedThreads=full" no 30

run_case virtual-telebof-20-notrace \
  "--port=8080 --updates=20 --hold-max-seconds=2 --label=vt-tf-20" \
  "$TF" "-Dscenario=handler200 -Dupdates=20 -Dvirtual=true -DdurationMs=12000" no 30

run_case virtual-telebof-200-notrace \
  "--port=8080 --updates=200 --hold-max-seconds=2 --label=vt-tf-200" \
  "$TF" "-Dscenario=handler200 -Dupdates=200 -Dvirtual=true -DdurationMs=60000" no 90

echo "== done: $RESULTS =="
