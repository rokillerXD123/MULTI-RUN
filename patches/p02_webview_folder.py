"""Patch 02 - one WebView data folder per OS process.

Symptom: opening an app twice crashed it after ~3 seconds with
  "Using WebView from more than one process at once with the same data directory".
Cause:   BlackBox names the folder from user id + package + *virtual* process name,
         which is identical for two OS processes running the same app.
Fix:     append the real OS process name (p0, p1, ...) to that folder name.
"""
import re

from .common import PatchError, append_to_class, core_file, read, write

NAME = "webview-folder"
REQUIRED = True
TARGET = "app/BActivityThread.java"
MARK = "mrSlot()"

CALL = re.compile(r"WebView\.setDataDirectorySuffix\(([^;]*?)\);")

HELPER = r'''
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


def apply() -> str:
    path = core_file(TARGET)
    src = read(path)
    if MARK in src:
        return "already applied"
    m = CALL.search(src)
    if not m:
        raise PatchError("setDataDirectorySuffix call not found in BActivityThread.java")
    src = (
        src[: m.start()]
        + "WebView.setDataDirectorySuffix(" + m.group(1) + ' + ":" + mrSlot());'
        + src[m.end():]
    )
    src = append_to_class(src, HELPER)
    write(path, src)
    return "WebView folder name now ends with the real process slot"
