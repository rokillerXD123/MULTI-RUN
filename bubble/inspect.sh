P=BlackBox/Bcore/src/main/java/top/niunaijun/blackbox
echo "=== BlackBoxCore GMS methods ==="
sed -n '328,350p' $P/BlackBoxCore.java
echo "=== files that mention gms ==="
grep -rli "gms" $P --include=*.java | head -20
echo "=== GmsCore ==="
F=$(grep -rl "class GmsCore" $P --include=*.java | head -1)
echo "file: $F"
[ -n "$F" ] && sed -n '1,140p' "$F"
echo "=== where the BlackBox demo app uses it ==="
grep -rn "installGms\|isInstallGms\|isSupportGms\|uninstallGms" BlackBox/app/src --include=*.kt --include=*.java | head -15
