# Troubleshooting

## The crash-log screen
Bubble -> **Settings -> View last crash log**.

1. Tap **Start fresh** (marks the log).
2. Reproduce the problem.
3. Open the screen again, tap **Refresh**, then **Copy**.

Top line, for example:
`FIX CHECK: engine started 0x, slot assignments 5, stale dropped 0, slots skipped 0, guard refusals 0`

| Number | Meaning |
|---|---|
| engine started | Times the engine process (`:black`) started since *Start fresh*. Several in a minute means Android keeps killing it |
| slot assignments | Apps placed into a process slot |
| stale dropped | Dead process records thrown away (patch 05a) |
| slots skipped | Slots avoided because the engine still held them (05b) |
| guard refusals | Launches refused because they would have run in the wrong process (patch 06) |

**MEMORY WHEN APPS DIED** shows, for each `App Died`, the free memory and the *headroom* (free memory minus the level where Android starts closing apps) at the last 2-second sample before it. Headroom near zero or negative means Android ran out of memory. A large headroom means something else closed the app (for example MIUI's own background cleaner).

The **TIMELINE** lists slot assignments, process starts, `App Died` and crashes in order.
An `App Died` with no `FATAL EXCEPTION` just before it usually means Android closed the app to free memory.

## Known limits
- **Memory.** Each running app is a full process. Heavy games use ~1 GB. On a 3-4 GB phone expect Android to close old apps. The panel's RAM bar shows free memory at that moment only.
- **Google services** (BlackBox's *GMS Manager*, in Multi Run settings) copy Google Play Services into a user. That starts about six extra processes per user, so enable it only where needed. It does not pass Play Integrity checks.
- **Clone detection.** Some apps refuse to run in a clone or restrict accounts. This project does not try to hide the clone from them.
- **Tested mostly with** Chess.com, Bulu Monster and small utility apps on a Redmi 8 (Android 10). Other phones and apps may behave differently.
- **Silent restarts.** An app that Android closed starts again from the beginning when you open it.

## "Patch FAILED" in the build
The engine source differs from what a required patch expects (usually a new BlackBox version).
Pin the engine (`BLACKBOX_REF`) to the last good commit, then use the `inspect` topics to read
the new code and update the patch.
