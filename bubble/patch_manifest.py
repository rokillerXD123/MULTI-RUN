import re

# ---------- 1. manifest changes ----------
p = 'BlackBox/app/src/main/AndroidManifest.xml'
s = open(p).read()

perms = ('<uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW"/>\n    '
         '<uses-permission android:name="android.permission.FOREGROUND_SERVICE"/>\n    ')
s = s.replace('<application', perms + '<application', 1)

if 'DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION' not in s:
    dyn = ('<permission android:name="${applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" android:protectionLevel="signature"/>\n    '
           '<uses-permission android:name="${applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"/>\n    ')
    s = s.replace('<application', dyn + '<application', 1)
    print('Added DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION')

if 'xmlns:tools=' not in s:
    s = s.replace('<manifest', '<manifest xmlns:tools="http://schemas.android.com/tools"', 1)

m = re.search(r'<application\b[^>]*>', s, re.S)
tag = m.group(0)
new = tag
factory = 'android:appComponentFactory="com.multirun.bubble.MultiRunFactory"'
if 'android:appComponentFactory' in new:
    new = re.sub(r'android:appComponentFactory="[^"]*"', factory, new)
else:
    new = new.replace('<application', '<application ' + factory, 1)
if 'tools:replace="' in new:
    new = re.sub(r'tools:replace="([^"]*)"',
                 lambda mm: 'tools:replace="' + mm.group(1) + ',android:appComponentFactory"', new, 1)
else:
    new = new.replace('<application', '<application tools:replace="android:appComponentFactory"', 1)
s = s.replace(tag, new, 1)

comp = ('<service android:name="com.multirun.bubble.BubbleService" android:exported="false"/>\n'
        '        <activity android:name="com.multirun.bubble.BubbleActivity" android:label="Multi Run Bubble" android:exported="true" android:theme="@android:style/Theme.NoDisplay">\n'
        '            <intent-filter>\n'
        '                <action android:name="android.intent.action.MAIN"/>\n'
        '                <category android:name="android.intent.category.LAUNCHER"/>\n'
        '            </intent-filter>\n'
        '        </activity>\n'
        '        <activity android:name="com.multirun.bubble.RenameActivity" android:exported="false" android:taskAffinity="" android:excludeFromRecents="true" android:theme="@android:style/Theme.Translucent.NoTitleBar"/>\n'
        '        <provider android:name="com.multirun.bubble.BubbleInit" android:authorities="${applicationId}.bubbleinit" android:exported="false"/>\n'
        '        <service android:name="com.multirun.bubble.KeepAliveService" android:process=":black" android:exported="false"/>\n'
        '        <provider android:name="com.multirun.bubble.BlackKeepAlive" android:authorities="${applicationId}.keepalive" android:process=":black" android:exported="false"/>\n    ')
s = s.replace('</application>', comp + '</application>', 1)
print('Added engine keep-alive service')

open(p, 'w').write(s)
print(re.search(r'<application\b[^>]*>', s, re.S).group(0))

# ---------- 2. give every OS process its own WebView data folder ----------
bp = 'BlackBox/Bcore/src/main/java/top/niunaijun/blackbox/app/BActivityThread.java'
src = open(bp).read()
pat = re.compile(r'WebView\.setDataDirectorySuffix\(([^;]*?)\);')
mm2 = pat.search(src)
if not mm2:
    raise SystemExit('PATCH FAILED: setDataDirectorySuffix call not found in BActivityThread.java')
src = src[:mm2.start()] + 'WebView.setDataDirectorySuffix(' + mm2.group(1) + ' + ":" + mrSlot());' + src[mm2.end():]

helper = r'''
    private static String mrSlot() {
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader("/proc/self/cmdline"))) {
            String s = r.readLine();
            if (s == null) return "x";
            int z = s.indexOf('\0');
            if (z >= 0) s = s.substring(0, z);
            s = s.replaceAll("[^A-Za-z0-9_]", "_");
            android.util.Log.e("MultiRunFactory", "webview folder slot=" + s);
            return s;
        } catch (Throwable t) {
            return "x";
        }
    }
'''
last = src.rstrip().rfind('}')
src = src[:last] + helper + '}\n'
open(bp, 'w').write(src)

print('Patched WebView folder line:')
for line in src.splitlines():
    if 'setDataDirectorySuffix' in line:
        print(line.strip())

# ---------- 3. let WebView helper processes start inside clones ----------
ap = 'BlackBox/Bcore/src/main/java/top/niunaijun/blackbox/fake/service/IActivityManagerProxy.java'
a = open(ap).read()

old_cond = 'if (resolveInfo != null || AppSystemEnv.isOpenPackage(intent.getComponent())) {'
if old_cond not in a:
    raise SystemExit('PATCH FAILED: bindService condition not found')
a = a.replace(old_cond,
              'if (resolveInfo != null || AppSystemEnv.isOpenPackage(intent.getComponent()) || mrIsWebView(intent)) {', 1)

old_null = 'args[6] = null;'
if old_null not in a:
    raise SystemExit('PATCH FAILED: instanceName line not found')
a = a.replace(old_null,
              'if (!(args[2] instanceof Intent) || !mrIsWebView((Intent) args[2])) { args[6] = null; }', 1)

helper2 = '''
    static boolean mrIsWebView(Intent i) {
        try {
            ComponentName c = (i == null) ? null : i.getComponent();
            if (c == null) return false;
            String p = c.getPackageName() == null ? "" : c.getPackageName().toLowerCase();
            String n = c.getClassName() == null ? "" : c.getClassName();
            boolean hit = p.contains("webview") || n.contains("SandboxedProcessService") || n.contains("PrivilegedProcessService");
            if (hit) android.util.Log.e("MultiRunFactory", "bind passthrough: " + c.flattenToShortString());
            return hit;
        } catch (Throwable t) {
            return false;
        }
    }
'''
last2 = a.rstrip().rfind('}')
a = a[:last2] + helper2 + '}\n'
open(ap, 'w').write(a)
print('Patched bindService for WebView helper processes')

# ---------- 4. ignore stale activity tokens instead of throwing in the engine ----------
sp = 'BlackBox/Bcore/src/main/java/top/niunaijun/blackbox/core/system/am/BActivityManagerService.java'
t = open(sp).read()
start = t.find('public void onActivityCreated(')
cast = t.find('(ActivityRecord) activityRecord', start) if start >= 0 else -1
if cast < 0:
    print('SKIPPED section 4: the cast line was not found')
else:
    line_start = t.rfind('\n', 0, cast) + 1
    indent = re.match(r'[ \t]*', t[line_start:]).group(0)
    guard = indent + 'if (!(activityRecord instanceof ActivityRecord)) { return; }\n'
    t = t[:line_start] + guard + t[line_start:]
    open(sp, 'w').write(t)
    print('Patched onActivityCreated to ignore stale tokens')
