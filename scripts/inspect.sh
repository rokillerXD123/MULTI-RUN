#!/usr/bin/env bash
# Prints parts of the BlackBox engine source so we can read how it works before patching it.
# Usage: bash scripts/inspect.sh <topic>
# Topics: core | launch | slots | bind | gms | webview
set -u
P=BlackBox/Bcore/src/main/java/top/niunaijun/blackbox
topic="${1:-}"

case "$topic" in
  core)
    echo "=== BlackBoxCore public methods ==="
    grep -n "public " $P/BlackBoxCore.java | grep -v "class " | head -70
    echo "=== BActivityManager public methods ==="
    grep -n "public " $P/fake/frameworks/BActivityManager.java | head -40
    ;;
  launch)
    echo "=== HCallbackProxy: launching the real screen ==="
    sed -n '60,200p' $P/fake/service/HCallbackProxy.java
    echo "=== ActivityStack.startActivityLocked ==="
    N=$(grep -n "int startActivityLocked" $P/core/system/am/ActivityStack.java | head -1 | cut -d: -f1)
    [ -n "$N" ] && sed -n "${N},$((N+75))p" $P/core/system/am/ActivityStack.java
    ;;
  slots)
    echo "=== BProcessManagerService (process slots) ==="
    sed -n '60,200p' $P/core/system/BProcessManagerService.java
    ;;
  bind)
    echo "=== bindService hook ==="
    sed -n '232,292p' $P/fake/service/IActivityManagerProxy.java
    echo "=== ActiveServices.bindService ==="
    sed -n '95,160p' $P/core/system/am/ActiveServices.java
    ;;
  gms)
    echo "=== GmsCore ==="
    sed -n '1,140p' $P/core/GmsCore.java
    echo "=== where the demo app uses it ==="
    grep -rn "installGms\|isInstallGms\|isSupportGms\|uninstallGms" BlackBox/app/src --include=*.kt --include=*.java | head -15
    ;;
  webview)
    echo "=== who sets the WebView folder ==="
    grep -rn "DataDirectorySuffix" BlackBox --include=*.java --include=*.kt | head -20
    echo "=== WebView mentions in the engine ==="
    grep -rln "WebView" $P --include=*.java | head -15
    ;;
  *)
    echo "Unknown topic '$topic'. Use one of: core launch slots bind gms webview"
    ;;
esac
