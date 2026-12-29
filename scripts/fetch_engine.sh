#!/usr/bin/env bash
# Downloads an engine repository.
# Usage: fetch_engine.sh <repo-url> <destination> [branch|tag|commit] [recurse]
#   no ref  -> fast shallow clone of the default branch
#   ref     -> full clone, then checkout of that exact version
#   recurse -> also fetch git submodules (some engines vendor native code that way)
set -eu

URL="$1"
DEST="$2"
REF="${3:-}"
RECURSE="${4:-}"

FLAGS=""
if [ "$RECURSE" = "recurse" ]; then
  FLAGS="--recurse-submodules"
fi

if [ -n "$REF" ]; then
  git clone $FLAGS "$URL" "$DEST"
  git -C "$DEST" checkout "$REF"
  if [ -n "$FLAGS" ]; then
    git -C "$DEST" submodule update --init --recursive
  fi
else
  git clone --depth 1 $FLAGS "$URL" "$DEST"
fi

echo "Engine repository: $URL"
echo "BlackBox commit: $(git -C "$DEST" rev-parse HEAD)"
