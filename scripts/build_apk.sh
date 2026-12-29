#!/usr/bin/env bash
# Builds the APK. Gradle's output is huge, so it goes to build.log and only the useful
# part is printed when the build fails: the compiler errors and Gradle's own summary.
# Usage: build_apk.sh [project-dir] [gradle-task]
#   defaults: .  :app:assembleDebug
# Uses the project's own ./gradlew when it has one, otherwise the installed `gradle`.
set -u

DIR="${1:-.}"
TASK="${2:-:app:assembleDebug}"
cd "$DIR" || exit 1

if [ -f ./gradlew ]; then
  chmod +x ./gradlew
  GRADLE=./gradlew
else
  GRADLE=gradle
fi
echo "building with $GRADLE $TASK in $(pwd)"

$GRADLE "$TASK" --console=plain --warning-mode none > build.log 2>&1 || {
  echo "=============== BUILD ERRORS ==============="
  grep -E "^e: |: error:" build.log | sort -u | head -40
  echo "=============== SUMMARY ==============="
  grep -A8 "What went wrong" build.log | head -30
  exit 1
}
echo "build finished"
