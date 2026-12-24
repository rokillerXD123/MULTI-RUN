# Engine patches

Run in numeric order by `scripts/apply_patches.py`. Each patch prints one line in the build log:

```
BlackBox patch summary
  [OK  ] 01 manifest ...
  [SKIP] 04 stale-activity-token ...   (optional patch, anchor not found)
  [FAIL] 02 ...                        (required patch: the build stops)
```

| # | File patched | Required | Problem it fixes |
|---|---|---|---|
| 01 | `app/.../AndroidManifest.xml` | yes | Registers the overlay; adds the `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` |
| 02 | `BActivityThread.java` | yes | Crash when an app runs twice (shared WebView folder) |
| 03 | `IActivityManagerProxy.java` | yes | Web screens blank or loading forever |
| 04 | `BActivityManagerService.java` | no | `ClassCastException` in the engine server |
| 05 | `BProcessManagerService.java` | no | Crash in another app after a process slot was reused |
| 06 | `HCallbackProxy.java` | no | An app launched inside another app's process |

## 01 manifest
**Seen:** `OneTrust snapshot failed ... Permission com.multirun.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION is required`.
**Cause:** newer AndroidX checks a permission named after the host package; our manifest lacked it.
**Fix:** declare it. The same patch registers the bubble service, helper activities, the two content providers, and `MultiRunFactory`.

## 02 WebView folder per OS process
**Seen:** `Using WebView from more than one process at once with the same data directory ... lock owner com.chess (pid ...) is alive`, 3 seconds after opening an app a second time.
**Cause:** BlackBox names the folder from user id + package + *virtual* process name, identical for two OS processes of the same app.
**Fix:** append the real process name (`p0`, `p1`, ...).

## 03 WebView helper process
**Seen:** `cr_ChildProcLauncher: ChildProcessConnection.start failed, trying again` about 30 times a second; web screens never loaded.
**Cause:** the `bindService` hook returns "failed" for services outside cloned apps. WebView's renderer service lives in the Google WebView package. For isolated services BlackBox also blanks `instanceName`.
**Fix:** pass WebView services through and keep `instanceName`. Look for `bind passthrough:` lines in the log.

## 04 stale activity token (optional)
**Seen:** `ClassCastException: android.os.BinderProxy cannot be cast to ...ActivityRecord` at `BActivityManagerService.onActivityCreated`.
**Fix:** return early when the token is not an `ActivityRecord`.

## 05 process slots (optional)
BlackBox hosts each cloned app in one of 50 stub processes.
**Seen:** `Unable to get package info for com.chess; is package not installed?` inside a *different* app's process, after Android closed an app and its slot number was reused straight away.
**Fix:** (a) reuse a process record only if its process is alive; (b) skip slots the engine still tracks as alive; (c) hand out slot numbers in rotation; (d) log `assign <package> user=N -> slot S`.

## 06 wrong-process guard (optional, experimental)
**Seen:** same crash as 05, from the launch side: Chess restored into the Bulu Monster process.
**Fix:** if the process already belongs to a different package, launch `GhostActivity` instead; it closes itself and relaunches the app the normal way. Only active on Android 9 to 11. Look for `guard: refused` / `guard: relaunch` lines.
**Status:** not yet exercised by a real crash. Treat as unproven.

## Adding a patch
See `CONTRIBUTING.md`.
