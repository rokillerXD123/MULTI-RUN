P=BlackBox/Bcore/src/main/java/top/niunaijun/blackbox
echo "=== HCallbackProxy 60-112 ==="
sed -n '60,112p' $P/fake/service/HCallbackProxy.java
echo "=== AppConfig ==="
head -60 $P/entity/AppConfig.java
echo "=== BActivityThread static getters ==="
grep -n "public static" $P/app/BActivityThread.java | head -30
