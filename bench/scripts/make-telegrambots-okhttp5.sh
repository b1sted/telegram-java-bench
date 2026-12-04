#!/usr/bin/env bash
# Diagnostic only: TelegramBots 10.4.0 with OkHttp 5.3.2 instead of 4.12.0.
# Used to check whether the OkHttp version explains the s3 sync d0 gap.
# Not part of the main benchmark matrix.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SRC="$ROOT/bot-telegrambots/build/install/bot-telegrambots"
PENGRAD_LIB="$ROOT/bot-pengrad/build/install/bot-pengrad/lib"
DEST="$ROOT/build/telegrambots-okhttp5"

rm -rf "$DEST"

cp -r "$SRC" "$DEST"

cd "$DEST/lib"

rm -f \
  okhttp-4.12.0.jar \
  okio-jvm-3.6.0.jar \
  kotlin-stdlib-1.9.10.jar \
  kotlin-stdlib-common-1.9.10.jar \
  kotlin-stdlib-jdk7-1.9.10.jar \
  kotlin-stdlib-jdk8-1.9.10.jar

cp \
  "$PENGRAD_LIB/okhttp-jvm-5.3.2.jar" \
  "$PENGRAD_LIB/okio-jvm-3.16.4.jar" \
  "$PENGRAD_LIB/kotlin-stdlib-2.3.21.jar" \
  "$PENGRAD_LIB/kotlin-stdlib-jdk7-2.3.21.jar" \
  "$PENGRAD_LIB/kotlin-stdlib-jdk8-2.3.21.jar" \
  .

SCRIPT="$DEST/bin/bot-telegrambots"

# shellcheck disable=SC2016  # $APP_HOME is a literal token in the generated launcher.
sed -i \
  -e 's#okhttp-4\.12\.0\.jar#okhttp-jvm-5.3.2.jar#g' \
  -e 's#okio-jvm-3\.6\.0\.jar#okio-jvm-3.16.4.jar#g' \
  -e 's#kotlin-stdlib-jdk8-1\.9\.10\.jar#kotlin-stdlib-jdk8-2.3.21.jar#g' \
  -e 's#kotlin-stdlib-jdk7-1\.9\.10\.jar#kotlin-stdlib-jdk7-2.3.21.jar#g' \
  -e 's#kotlin-stdlib-1\.9\.10\.jar#kotlin-stdlib-2.3.21.jar#g' \
  -e 's#:\$APP_HOME/lib/kotlin-stdlib-common-1\.9\.10\.jar##g' \
  "$SCRIPT"

echo "created $DEST"
