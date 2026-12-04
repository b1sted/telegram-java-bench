#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

./gradlew :corpus-gen:installDist -q
GEN="$ROOT/corpus-gen/build/install/corpus-gen/bin/corpus-gen"
mkdir -p corpus

"$GEN" --seed 42 --count 50000 --out corpus/corpus-50000.jsonl
"$GEN" --seed 7  --count 200   --profile messages --out corpus/corpus-200-messages.jsonl
"$GEN" --seed 9  --count 50000 --profile messages --out corpus/corpus-50000-messages.jsonl

echo
echo "Generated:"
ls -lh corpus/*.jsonl corpus/*.meta.json
