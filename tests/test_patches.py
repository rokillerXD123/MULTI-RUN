"""Tests for the BlackBox patches, using tiny stand-ins for the real engine files.

The stand-ins contain only the lines each patch looks for. They are copied from the real
BlackBox sources we inspected. Run with:  python3 -m unittest discover -s tests -v
"""
import os
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT))

from patches import (  # noqa: E402
    p01_manifest, p02_webview_folder, p03_webview_helper_bind,
    p04_stale_activity_token, p05_process_slots, p06_wrong_process_guard,
)
from patches.common import PatchError, PatchSkipped  # noqa: E402

CORE = "Bcore/src/main/java/top/niunaijun/blackbox/"

MANIFEST = '''<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools"
    package="top.niunaijun.blackboxa">

    <uses-permission android:name="android.permission.INTERNET" />

    <application
        android:name=".app.App"
        android:allowBackup="true"
        tools:targetApi="n">
        <activity android:name=".view.main.MainActivity" android:exported="true" />
    </application>

</manifest>
'''

ACTIVITY_THREAD = '''package top.niunaijun.blackbox.app;

public class BActivityThread {
    private void bindApplication() {
        WebView.setDataDirectorySuffix(getUserId() + ":" + packageName + ":" + processName);
    }
}
'''

AM_PROXY = '''package top.niunaijun.blackbox.fake.service;

public class IActivityManagerProxy {
    @ProxyMethod("bindService")
    public static class BindService extends MethodHook {
        protected Object hook(Object who, Method method, Object[] args) throws Throwable {
            Intent intent = (Intent) args[2];
            ResolveInfo resolveInfo = null;
            if (resolveInfo != null || AppSystemEnv.isOpenPackage(intent.getComponent())) {
                return 1;
            }
            return 0;
        }
    }

    // 10.0
    @ProxyMethod("bindIsolatedService")
    public static class BindIsolatedService extends BindService {
        @Override
        protected Object beforeHook(Object who, Method method, Object[] args) throws Throwable {
            // instanceName
            args[6] = null;
            return super.beforeHook(who, method, args);
        }
    }
}
'''

AM_SERVICE = '''package top.niunaijun.blackbox.core.system.am;

public class BActivityManagerService {
    public void onActivityCreated(int taskId, IBinder token, IBinder activityRecord) throws RemoteException {
        ProcessRecord process = null;
        ActivityRecord record = (ActivityRecord) activityRecord;
        userSpace.mStack.onActivityCreated(process, taskId, token, record);
    }
}
'''

PROCESS_MANAGER = '''package top.niunaijun.blackbox.core.system;

public class BProcessManagerService {
    public ProcessRecord startProcessLocked(String packageName, String processName, int userId, int bpid) {
        ProcessRecord app;
        synchronized (mProcessLock) {
            if (bpid == -1) {
                app = bProcess.get(processName);
                if (app != null) {
                    if (app.initLock != null) {
                        app.initLock.block();
                    }
                    if (app.bActivityThread != null) {
                        return app;
                    }
                }
                bpid = getUsingBPidL();
                Slog.d(TAG, "init bUid = " + buid + ", bPid = " + bpid);
            }
        }
        return app;
    }

    private int getUsingBPidL() {
        Set<Integer> usingPs = new HashSet<>();
        for (int i = 0; i < ProxyManifest.FREE_COUNT; i++) {
            if (usingPs.contains(i)) {
                continue;
            }
            return i;
        }
        return -1;
    }
}
'''

CALLBACK_PROXY = '''package top.niunaijun.blackbox.fake.service;

public class HCallbackProxy {
    private boolean handleLaunchActivity(Object client) {
        ActivityInfo activityInfo = stubRecord.mActivityInfo;
            // bind
            if (!BActivityThread.currentActivityThread().isInit()) {
                return true;
            }

            int taskId = BRIActivityManager.get(BRActivityManagerNative.get().getDefault()).getTaskForActivity(token, false);
            BlackBoxCore.getBActivityManager().onActivityCreated(taskId, token, stubRecord.mActivityRecord);
        return false;
    }
}
'''

FIXTURES = {
    "app/src/main/AndroidManifest.xml": MANIFEST,
    CORE + "app/BActivityThread.java": ACTIVITY_THREAD,
    CORE + "fake/service/IActivityManagerProxy.java": AM_PROXY,
    CORE + "core/system/am/BActivityManagerService.java": AM_SERVICE,
    CORE + "core/system/BProcessManagerService.java": PROCESS_MANAGER,
    CORE + "fake/service/HCallbackProxy.java": CALLBACK_PROXY,
}

ALL_PATCHES = [
    p01_manifest, p02_webview_folder, p03_webview_helper_bind,
    p04_stale_activity_token, p05_process_slots, p06_wrong_process_guard,
]


def write_fixtures(base: Path, overrides=None) -> Path:
    """Create a fake BlackBox tree under `base` and return its path."""
    root = base / "BlackBox"
    for rel, text in {**FIXTURES, **(overrides or {})}.items():
        path = root / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")
    return root


class PatchTests(unittest.TestCase):
    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp())
        self.root = write_fixtures(self.tmp)
        os.environ["BLACKBOX_DIR"] = str(self.root)

    def tearDown(self):
        os.environ.pop("BLACKBOX_DIR", None)
        shutil.rmtree(self.tmp, ignore_errors=True)

    def text(self, rel):
        return (self.root / rel).read_text(encoding="utf-8")

    def test_every_patch_applies(self):
        for mod in ALL_PATCHES:
            with self.subTest(patch=mod.NAME):
                self.assertNotEqual(mod.apply(), "already applied")

        manifest = self.text("app/src/main/AndroidManifest.xml")
        self.assertIn("SYSTEM_ALERT_WINDOW", manifest)
        self.assertIn('android:appComponentFactory="com.multirun.bubble.MultiRunFactory"', manifest)
        self.assertIn('tools:replace="android:appComponentFactory"', manifest)
        self.assertIn("com.multirun.bubble.KeepAliveService", manifest)
        self.assertIn("DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION", manifest)

        self.assertIn('+ ":" + mrSlot());', self.text(CORE + "app/BActivityThread.java"))

        proxy = self.text(CORE + "fake/service/IActivityManagerProxy.java")
        self.assertIn("|| mrIsWebView(intent)) {", proxy)
        self.assertIn("static boolean mrIsWebView", proxy)

        service = self.text(CORE + "core/system/am/BActivityManagerService.java")
        self.assertIn("        if (!(activityRecord instanceof ActivityRecord)) { return; }\n", service)

        slots = self.text(CORE + "core/system/BProcessManagerService.java")
        for needle in ("dropped stale process record", "mrBusySlots()", "mrLastSlot", '"assign "'):
            self.assertIn(needle, slots)

        self.assertIn("guard: refused", self.text(CORE + "fake/service/HCallbackProxy.java"))

    def test_patches_are_idempotent(self):
        for mod in ALL_PATCHES:
            mod.apply()
        snapshot = {rel: self.text(rel) for rel in FIXTURES}
        for mod in ALL_PATCHES:
            with self.subTest(patch=mod.NAME):
                self.assertEqual(mod.apply(), "already applied")
        self.assertEqual(snapshot, {rel: self.text(rel) for rel in FIXTURES})

    def test_required_patch_fails_when_its_anchor_is_missing(self):
        (self.root / CORE / "app/BActivityThread.java").write_text("public class X {}\n", encoding="utf-8")
        with self.assertRaises(PatchError):
            p02_webview_folder.apply()

        (self.root / CORE / "fake/service/IActivityManagerProxy.java").write_text("public class Y {}\n", encoding="utf-8")
        with self.assertRaises(PatchError):
            p03_webview_helper_bind.apply()

    def test_optional_patch_is_skipped_when_its_anchor_is_missing(self):
        (self.root / CORE / "core/system/am/BActivityManagerService.java").write_text("public class Z {}\n", encoding="utf-8")
        with self.assertRaises(PatchSkipped):
            p04_stale_activity_token.apply()

        (self.root / CORE / "fake/service/HCallbackProxy.java").write_text("public class W {}\n", encoding="utf-8")
        with self.assertRaises(PatchSkipped):
            p06_wrong_process_guard.apply()

    def test_process_slots_reports_partial_success(self):
        slots = self.root / CORE / "core/system/BProcessManagerService.java"
        slots.write_text(slots.read_text(encoding="utf-8").replace('Slog.d(TAG, "init bUid', 'Slog.d(TAG, "other'), encoding="utf-8")
        message = p05_process_slots.apply()
        self.assertIn("a, b+c", message)
        self.assertIn("not found: d", message)


class RunnerTests(unittest.TestCase):
    def run_runner(self, root: Path):
        env = {**os.environ, "BLACKBOX_DIR": str(root)}
        return subprocess.run(
            [sys.executable, str(ROOT / "scripts" / "apply_patches.py")],
            capture_output=True, text=True, env=env,
        )

    def test_runner_succeeds_on_good_sources(self):
        tmp = Path(tempfile.mkdtemp())
        try:
            result = self.run_runner(write_fixtures(tmp))
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn("6 ok, 0 skipped, 0 failed", result.stdout)
        finally:
            shutil.rmtree(tmp, ignore_errors=True)

    def test_runner_fails_when_a_required_patch_cannot_apply(self):
        tmp = Path(tempfile.mkdtemp())
        try:
            root = write_fixtures(tmp, {CORE + "app/BActivityThread.java": "public class X {}\n"})
            result = self.run_runner(root)
            self.assertEqual(result.returncode, 1)
            self.assertIn("PATCH FAILED", result.stdout)
        finally:
            shutil.rmtree(tmp, ignore_errors=True)


if __name__ == "__main__":
    unittest.main()
