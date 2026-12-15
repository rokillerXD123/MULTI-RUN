P=BlackBox/Bcore/src/main/java/top/niunaijun/blackbox
echo "=== BlackBoxCore public methods ==="
grep -n "public " $P/BlackBoxCore.java | grep -v "class " | head -70
echo "=== BActivityManager public methods ==="
grep -n "public " $P/fake/frameworks/BActivityManager.java | head -40
echo "=== ProxyManifest ==="
grep -n "FREE_COUNT\|getProxyActivity" $P/proxy/ProxyManifest.java | head -8
echo "=== HCallbackProxy: launching the real screen ==="
grep -n "LAUNCH_ACTIVITY\|StubRecord\|stubRecord\|getPackageName\|getUserId" $P/fake/service/HCallbackProxy.java | head -30
sed -n '110,200p' $P/fake/service/HCallbackProxy.java
