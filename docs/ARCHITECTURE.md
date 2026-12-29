# Architecture

Multi Run is **not** a new virtualization engine. It is the open-source
[BlackBox](https://github.com/jlacdroid/BlackBox) engine plus three things we add at build time:

1. **An overlay** (`bubble/*.kt`): the floating bubble, its panel, the crash-log screen and helpers.
2. **Patches** (`patches/`): small, tested edits to the engine source that fix problems we found.
3. **Build glue** (`scripts/`, `settings.gradle.kts`, `build.gradle.kts`, `.github/workflows/`).

Nothing from BlackBox is copied into this repository. The build downloads it every time.

## Build pipeline

```
GitHub Actions (.github/workflows/build.yml)
  1. fetch the BlackBox engine                      -> BlackBox/
  2. (optional) print engine source for a topic     scripts/inspect.sh
  3. build two old libraries from source            scripts/prepare_libs.sh  -> libs/
  4. copy the overlay + apply the patches           scripts/add_overlay.sh
                                                    scripts/apply_patches.py -> patches/p01..p06
  5. rename the app (name + package id)             scripts/rename_app.sh
  6. Gradle builds the APK, signed with your key    scripts/build_apk.sh
```

The workflow has two jobs. `multirun` is the pipeline above and is what every push builds. `newblackbox` only runs when you choose it in **Run workflow**: it fetches the NewBlackbox engine (`scripts/fetch_engine.sh`), prints its build setup (`scripts/describe_engine.sh`), gives it its own package id, and builds it with its own Gradle wrapper, with no overlay and no patches. It exists so engines can be compared on a real phone.

`settings.gradle.kts` wires the Gradle modules together: `:app` and `:Bcore` (and its helper
modules) come from `BlackBox/`, and `libs/*` are the rebuilt libraries. `build.gradle.kts`
provides the version values BlackBox's own build files expect and maps the old Maven
coordinates of the two rebuilt libraries to the local modules.

## Processes at run time

| Process | What runs there |
|---|---|
| `com.multirun.app` | The Multi Run screens (BlackBox's own UI) |
| `com.multirun.app:black` | The engine server. Our `KeepAliveService` runs here so Android keeps it alive |
| `com.multirun.app:p0` ... `:p49` | 50 stub "slots". Each running cloned app lives in exactly one slot |
| `com.multirun.app` (service) | The floating bubble (`BubbleService`) |

A "user" in Multi Run is a separate box with its own copies of apps and data.
The same app can run once per user.

## Overlay files (`bubble/`)

| File | Responsibility |
|---|---|
| `BubbleService.kt` | Service lifecycle, the floating bubble, RAM reading, finding running clones, shared UI helpers |
| `BubblePanel.kt` | The panel window: header, RAM bar, settings, user sections, app rows |
| `CrashLog.kt` | The crash-log screen (reads logcat, collapses repeats, shows the FIX CHECK summary) |
| `RenameActivity.kt` | The dialog for naming a user |
| `BubbleActivity.kt` | The "Multi Run Bubble" launcher icon: asks for the overlay permission, starts the bubble |
| `BubbleInit.kt` | Content provider that starts the bubble when the app opens |
| `KeepAliveService.kt`, `BlackKeepAlive.kt` | Foreground service in the engine process, started by a provider |
| `MultiRunFactory.kt` | `appComponentFactory`: first code to run in every process; logs the process name and start-up time |
| `GhostActivity.kt` | Invisible helper used by patch 06 to relaunch an app in its own slot |

Settings are stored in `SharedPreferences` named `bubble`:
`transp` (bubble transparency), `autodim`, and `uname_<user>` (user names).

## Design rules

- **Engine edits live in `patches/`, never by hand.** Each patch is one file, checks its own
  anchor text, is safe to run twice, and is covered by `tests/`.
- **Required vs optional patches.** A required patch that cannot apply stops the build.
  An optional one is skipped and reported, so a slightly different engine version still builds.
- **Evidence first.** Each patch documents the log line that proved the problem
  (see `PATCHES.md`).
