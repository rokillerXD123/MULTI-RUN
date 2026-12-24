"""Patch 05 (optional) - safer process-slot handling.

BlackBox hosts each cloned app in one of 50 stub processes ("slots" p0..p49).

Symptom: after Android closed an app, going back to it could crash a *different*
         app ("Unable to get package info for com.chess" inside another app's process).
Cause:   the lowest free slot number was reused immediately, and a dead process record
         could still be handed back.
Fix (four small parts):
  a) only reuse a process record if its process is really alive
  b) skip slots the engine still tracks as alive, even if Android's list misses them
  c) hand out slot numbers in rotation, so a dead app's slot stays free for a long time
  d) log every assignment ("assign <package> user=N -> slot S") for the crash-log screen
"""
import re

from .common import PatchSkipped, core_file, read, write

NAME = "process-slots"
REQUIRED = False
TARGET = "core/system/BProcessManagerService.java"
MARK = "mrBusySlots"

REUSE = re.compile(r"if \(app\.bActivityThread != null\) \{\s*return app;\s*\}")
REUSE_NEW = '''if (app.bActivityThread != null) {
                        boolean mrAlive = false;
                        try { mrAlive = app.bActivityThread.asBinder().isBinderAlive(); } catch (Throwable mrT) { }
                        if (mrAlive) {
                            return app;
                        }
                        android.util.Log.e("MultiRunFactory", "dropped stale process record: " + processName + " slot=" + app.bpid);
                        bProcess.remove(processName);
                        mPidsSelfLocked.remove(app);
                    }'''

LOOP = re.compile(
    r"for \(int i = 0; i < ProxyManifest\.FREE_COUNT; i\+\+\) \{\s*if \(usingPs\.contains\(i\)\) \{\s*continue;\s*\}\s*return i;\s*\}"
)
LOOP_NEW = '''Set<Integer> mrBusy = mrBusySlots();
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
        }'''

BUSY_HELPER = '''private static int mrLastSlot = -1;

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
HELPER_ANCHOR = "private int getUsingBPidL() {"

ASSIGN = 'Slog.d(TAG, "init bUid = " + buid + ", bPid = " + bpid);'
ASSIGN_NEW = ASSIGN + '\n                android.util.Log.e("MultiRunFactory", "assign " + packageName + " user=" + userId + " -> slot " + bpid);'


def apply() -> str:
    path = core_file(TARGET)
    pm = read(path)
    if MARK in pm:
        return "already applied"
    done, missed = [], []

    if REUSE.search(pm):
        pm = REUSE.sub(lambda m: REUSE_NEW, pm, count=1)
        done.append("a")
    else:
        missed.append("a")

    if LOOP.search(pm) and HELPER_ANCHOR in pm:
        pm = LOOP.sub(lambda m: LOOP_NEW, pm, count=1)
        pm = pm.replace(HELPER_ANCHOR, BUSY_HELPER + HELPER_ANCHOR, 1)
        done.append("b+c")
    else:
        missed.append("b+c")

    if ASSIGN in pm:
        pm = pm.replace(ASSIGN, ASSIGN_NEW, 1)
        done.append("d")
    else:
        missed.append("d")

    if not done:
        raise PatchSkipped("none of the anchors were found")
    write(path, pm)
    msg = "applied " + ", ".join(done)
    if missed:
        msg += "; not found: " + ", ".join(missed)
    return msg
