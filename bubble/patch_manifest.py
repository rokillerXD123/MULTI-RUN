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
        '        <activity android:name="com.multirun.bubble.GhostActivity" android:exported="false" android:taskAffinity="" android:excludeFromRecents="true" android:theme="@android:style/Theme.NoDisplay"/>\n'
        '        <provider android:name="com.multirun.bubble.BubbleInit" android:authorities="${applicationId}.bubbleinit" android:exported="false"/>\n'
        '        <service android:name="com.multirun.bubble.KeepAliveService" android:process=":black" android:exported="false"/>\n'
        '        <provider android:name="com.multirun.bubble.BlackKeepAlive" android:authorities="${applicationId}.keepalive" android:process=":black" android:exported="false"/>\n    ')
s = s.replace('</application>', comp + '</application>', 1)
print('Added engine keep-alive service and ghost activity')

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
    guard4 = indent + 'if (!(activityRecord instanceof ActivityRecord)) { return; }\n'
    t = t[:line_start] + guard4 + t[line_start:]
    open(sp, 'w').write(t)
    print('Patched onActivityCreated to ignore stale tokens')

# ---------- 5. process slots: rotate instead of reusing the lowest free number ----------
pp = 'BlackBox/Bcore/src/main/java/top/niunaijun/blackbox/core/system/BProcessManagerService.java'
pm = open(pp).read()

reuse = re.compile(r'if \(app\.bActivityThread != null\) \{\s*return app;\s*\}')
if reuse.search(pm):
    pm = reuse.sub('''if (app.bActivityThread != null) {
                        boolean mrAlive = false;
                        try { mrAlive = app.bActivityThread.asBinder().isBinderAlive(); } catch (Throwable mrT) { }
                        if (mrAlive) {
                            return app;
                        }
                        android.util.Log.e("MultiRunFactory", "dropped stale process record: " + processName + " slot=" + app.bpid);
                        bProcess.remove(processName);
                        mPidsSelfLocked.remove(app);
                    }''', pm, count=1)
    print('Patched section 5a: stale record check')
else:
    print('SKIPPED section 5a: reuse block not found')

loop = re.compile(r'for \(int i = 0; i < ProxyManifest\.FREE_COUNT; i\+\+\) \{\s*if \(usingPs\.contains\(i\)\) \{\s*continue;\s*\}\s*return i;\s*\}')
if loop.search(pm):
    pm = loop.sub('''Set<Integer> mrBusy = mrBusySlots();
        int mrN = ProxyManifest.FREE_COUNT;
        if (mrLastSlot < 0) { mrLastSlot = new java.util.Random().nextInt(mrN); }
        for (int mrK = 1; mrK <= mrN; mrK++) {
            int i = (mrLastSlot + mrK) % mrN;
            if (usingPs.contains(i)) {
                continue;
            }
            if (mrBusy.contains(i)) {
                android.util.Log.e("MultiRunFactory", "slot " + i + " skipped: engine still holds it");
                continue;
            }
            mrLastSlot = i;
            return i;
        }''', pm, count=1)
    busy = '''private static int mrLastSlot = -1;

    private Set<Integer> mrBusySlots() {
        Set<Integer> s = new HashSet<>();
        try {
            synchronized (mProcessMap) {
                for (Object m : mProcessMap.values()) {
                    for (Object o : ((Map) m).values()) {
                        ProcessRecord r = (ProcessRecord) o;
                        boolean alive = false;
                        try { alive = r.bActivityThread != null && r.bActivityThread.asBinder().isBinderAlive(); } catch (Throwable mrT) { }
                        if (alive) s.add(r.bpid);
                    }
                }
            }
        } catch (Throwable mrT) { }
        return s;
    }

    '''
    pm = pm.replace('private int getUsingBPidL() {', busy + 'private int getUsingBPidL() {', 1)
    print('Patched section 5b: slots now rotate')
else:
    print('SKIPPED section 5b: slot loop not found')

assign = 'Slog.d(TAG, "init bUid = " + buid + ", bPid = " + bpid);'
if assign in pm:
    pm = pm.replace(assign, assign + '\n                android.util.Log.e("MultiRunFactory", "assign " + packageName + " user=" + userId + " -> slot " + bpid);', 1)
    print('Patched section 5c: assignment log')
else:
    print('SKIPPED section 5c: assignment line not found')

open(pp, 'w').write(pm)

# ---------- 6. refuse to start an app inside another app's process ----------
hp = 'BlackBox/Bcore/src/main/java/top/niunaijun/blackbox/fake/service/HCallbackProxy.java'
h = open(hp).read()
anchor = re.search(r'\n[ \t]*int taskId = BRIActivityManager\.get\(', h)
if not anchor:
    print('SKIPPED section 6: anchor line not found')
else:
    guard = '''
            top.niunaijun.blackbox.entity.AppConfig mrCfg = BActivityThread.getAppConfig();
            if (BuildCompat.isPie() && !BuildCompat.isS() && mrCfg != null && mrCfg.packageName != null
                    && !mrCfg.packageName.equals(activityInfo.packageName)) {
                try {
                    android.util.Log.e("MultiRunFactory", "guard: refused " + activityInfo.packageName
                            + " inside the process of " + mrCfg.packageName + ", relaunching it in its own slot");
                    android.content.Intent mrGhost = new android.content.Intent();
                    mrGhost.setComponent(new android.content.ComponentName(BlackBoxCore.getHostPkg(), "com.multirun.bubble.GhostActivity"));
                    mrGhost.putExtra("mr_pkg", activityInfo.packageName);
                    mrGhost.putExtra("mr_user", stubRecord.mUserId);
                    android.content.pm.ActivityInfo mrInfo = BlackBoxCore.getPackageManager().getActivityInfo(mrGhost.getComponent(), 0);
                    LaunchActivityItemContext mrCtx = BRLaunchActivityItem.get(r);
                    mrCtx._set_mIntent(mrGhost);
                    mrCtx._set_mInfo(mrInfo);
                    return false;
                } catch (Throwable mrT) {
                    android.util.Log.e("MultiRunFactory", "guard: failed " + mrT);
                }
            }'''
    h = h[:anchor.start()] + guard + h[anchor.start():]
    open(hp, 'w').write(h)
    print('Patched section 6: guard against launching in the wrong process')
