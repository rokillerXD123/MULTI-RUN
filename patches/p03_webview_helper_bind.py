"""Patch 03 - let the system WebView start its helper (renderer) process.

Symptom: web screens stayed blank or loading; the log filled with
  "ChildProcessConnection.start failed, trying again" about 30 times a second.
Cause:   BlackBox's bindService hook answers "failed" (0) for any service that is not
         inside a cloned app. The WebView renderer service lives in the Google WebView
         package, so every request was refused. For isolated services BlackBox also
         blanks the `instanceName`, which the web engine needs.
Fix:     pass WebView services straight through and keep their instanceName.
"""
from .common import append_to_class, core_file, read, replace_once, write

NAME = "webview-helper-bind"
REQUIRED = True
TARGET = "fake/service/IActivityManagerProxy.java"
MARK = "mrIsWebView"

OLD_CONDITION = "if (resolveInfo != null || AppSystemEnv.isOpenPackage(intent.getComponent())) {"
NEW_CONDITION = "if (resolveInfo != null || AppSystemEnv.isOpenPackage(intent.getComponent()) || mrIsWebView(intent)) {"

OLD_INSTANCE = "args[6] = null;"
NEW_INSTANCE = "if (!(args[2] instanceof Intent) || !mrIsWebView((Intent) args[2])) { args[6] = null; }"

HELPER = '''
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


def apply() -> str:
    path = core_file(TARGET)
    src = read(path)
    if MARK in src:
        return "already applied"
    src = replace_once(src, OLD_CONDITION, NEW_CONDITION, "bindService condition")
    src = replace_once(src, OLD_INSTANCE, NEW_INSTANCE, "instanceName line")
    src = append_to_class(src, HELPER)
    write(path, src)
    return "WebView helper services are now passed through"
