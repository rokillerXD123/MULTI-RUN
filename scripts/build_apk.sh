#!/usr/bin/env bash
# Builds the APK. Gradle's output is huge, so it goes to build.log and only the useful
# part is printed when the build fails: the compiler errors and Gradle's own summary.
set -u

gradle :app:assembleDebug --console=plain --warning-mode none > build.log 2>&1 || {
  echo "=============== BUILD ERRORS ==============="
  grep -E "^e: |: error:" build.log | sort -u | head -40
  echo "=============== SUMMARY ==============="
  grep -A8 "What went wrong" build.log | head -30
  exit 1
}
echo "build finished"
