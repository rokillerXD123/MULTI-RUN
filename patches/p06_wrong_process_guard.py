"""Patch 06 (optional, experimental) - never start an app inside another app's process.

Symptom: restoring an old screen from recents could start Chess inside the process that
         now hosts Bulu Monster; both died ("Unable to get package info for ...").
Cause:   handleLaunchActivity does not check that the process already belongs to the
         same app as the screen it is about to launch.
Fix:     if the packages differ, launch our invisible GhostActivity instead. It closes
         itself and asks BlackBox to start the right app the normal way, in its own slot.
Scope:   Android 9 to 11 only (BuildCompat.isPie() && !isS()). Logs "guard: ..." lines.
"""
import re

from .common import PatchSkipped, core_file, read, write

NAME = "wrong-process-guard"
REQUIRED = False
TARGET = "fake/service/HCallbackProxy.java"
MARK = "guard: refused"

ANCHOR = re.compile(r"\n[ \t]*int taskId = BRIActivityManager\.get\(")

GUARD = '''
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


def apply() -> str:
    path = core_file(TARGET)
    h = read(path)
    if MARK in h:
        return "already applied"
    anchor = ANCHOR.search(h)
    if not anchor:
        raise PatchSkipped("anchor line not found")
    write(path, h[: anchor.start()] + GUARD + h[anchor.start():])
    return "guard installed in handleLaunchActivity"
