#!/usr/bin/env bash
# Gives the app its name and its own package id, so it installs next to other BlackBox apps
# instead of replacing them. Works for Groovy (build.gradle) and Kotlin (build.gradle.kts) files.
# Usage: rename_app.sh [engine-dir] [package-id] [app-name]
#   defaults: BlackBox  com.multirun.app  "Multi Run"
set -eu

DIR="${1:-BlackBox}"
PKG="${2:-com.multirun.app}"
LABEL="${3:-Multi Run}"

if [ -d "$DIR/app/src/main/res" ]; then
  grep -rl 'name="app_name"' "$DIR/app/src/main/res" | xargs -r sed -i -E "s#(<string name=\"app_name\"[^>]*>)[^<]*(</string>)#\1${LABEL}\2#"
fi

for f in "$DIR/app/build.gradle" "$DIR/app/build.gradle.kts"; do
  if [ -f "$f" ]; then
    sed -i -E "s/^(\s*)applicationId(\s*=?\s*)[\"'][^\"']*[\"']/\1applicationId\2\"${PKG}\"/" "$f"
  fi
done
echo "app renamed to '${LABEL}' (${PKG})"
