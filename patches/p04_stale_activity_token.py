"""Patch 04 (optional) - ignore stale activity tokens in the engine server.

Symptom: "ClassCastException: BinderProxy cannot be cast to ActivityRecord" in
         BActivityManagerService.onActivityCreated, logged as an uncaught remote exception.
Cause:   a screen reports itself with a token the server no longer knows (for example
         after the engine process restarted).
Fix:     return early when the token is not an ActivityRecord instead of throwing.
"""
import re

from .common import PatchSkipped, core_file, read, write

NAME = "stale-activity-token"
REQUIRED = False
TARGET = "core/system/am/BActivityManagerService.java"
MARK = "activityRecord instanceof ActivityRecord"


def apply() -> str:
    path = core_file(TARGET)
    t = read(path)
    if MARK in t:
        return "already applied"
    start = t.find("public void onActivityCreated(")
    cast = t.find("(ActivityRecord) activityRecord", start) if start >= 0 else -1
    if cast < 0:
        raise PatchSkipped("the cast line was not found")
    line_start = t.rfind("\n", 0, cast) + 1
    indent = re.match(r"[ \t]*", t[line_start:]).group(0)
    guard = indent + "if (!(activityRecord instanceof ActivityRecord)) { return; }\n"
    write(path, t[:line_start] + guard + t[line_start:])
    return "stale tokens are now ignored"
