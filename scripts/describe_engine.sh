#!/usr/bin/env bash
# Prints the build layout of an engine checkout: modules, Gradle and Android versions,
# package ids. Used for engines we have not built before, so a failure is easy to read.
# Usage: describe_engine.sh <engine-dir>
set -u
cd "${1:-.}" || exit 1

echo "=== top level ==="
ls -1
echo "=== gradle wrapper ==="
grep -h "distributionUrl" gradle/wrapper/gradle-wrapper.properties 2>/dev/null || echo "(no gradle wrapper)"
echo "=== settings ==="
cat settings.gradle settings.gradle.kts 2>/dev/null | head -40
echo "=== versions and package ids ==="
grep -rnE "com\.android\.tools\.build:gradle|ndkVersion|compileSdk|targetSdk|minSdk|applicationId|namespace" \
  --include=build.gradle --include=build.gradle.kts --include=*.toml . 2>/dev/null | head -50
echo "=== git submodules ==="
cat .gitmodules 2>/dev/null || echo "(none)"
