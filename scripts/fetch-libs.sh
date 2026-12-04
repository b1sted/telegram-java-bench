#!/usr/bin/env bash
# Fetch the exact library sources used by the research notes.
#
# The repositories are cloned into libs/ (git-ignored). The notes under
# research/ reference files as libs/<library>/..., so the layout must stay
# exactly as below.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEST="${1:-$ROOT/libs}"

mkdir -p "$DEST"

clone_at() {
    local name="$1" url="$2" commit="$3" dir="$DEST/$1"

    if [[ -d "$dir/.git" ]]; then
        echo "== updating $name"
        git -C "$dir" fetch --quiet origin
    else
        echo "== cloning $name"
        git clone --quiet --no-checkout "$url" "$dir"
    fi

    git -C "$dir" checkout --quiet --detach "$commit"
    echo "   $(git -C "$dir" describe --tags --always) @ $commit"
}

clone_at TelegramBots \
    https://github.com/rubenlagus/TelegramBots.git \
    4c710951c7967d81530ee639e6c48eaa85300462

clone_at java-telegram-bot-api \
    https://github.com/pengrad/java-telegram-bot-api.git \
    576810c88ce1e666441898e3cf5fcf29f197f544

clone_at TeleightBots \
    https://github.com/Teleight/TeleightBots.git \
    d7decbbf36e4525ceff073a79e366a890bb5f2e7

clone_at telebof \
    https://github.com/natanimn/telebof.git \
    220f6f454243fffd131c8d750b3337fdc96673cd

echo "== library sources are in $DEST"
