# Multi Run

Run several copies of the same app, or many different apps, side by side on one Android phone, and switch between them from a floating bubble.

Built on the open-source BlackBox virtual engine. Each "user" is a separate box with its own copies of apps, its own logins and its own data.

## Features

- Clone apps from your phone or from an APK file
- Many separate users (boxes), so you can keep several accounts of the same app
- Floating bubble that stays on top of every app
  - Shows which user you are in (U0, U1, ...) with a different colour for each
  - Tap it to jump straight to any cloned app, with no trip to the home screen
  - Drag it anywhere; it hides itself while the panel is open
  - Transparency slider (up to 90%, so you can still find it)
  - Auto-dim after a few seconds without a touch (can be turned off)
- Live RAM meter that adapts to any phone and turns orange or red as memory runs low
- Close button for each running app, to free memory without leaving the panel
- Rename users (for example "Farm" or "Account 2")
- The bubble starts by itself when you open the app

## How to get the APK

No computer needed. GitHub builds it for you.

1. Open the Actions tab of this repo.
2. Pick "Build Multi Run APK" and tap Run workflow.
3. When the run shows a green tick, open it and download the artifact "MultiRun-apk".
4. Unzip it. Phones with 64-bit chips (most phones made after 2017) should use the BlackBox64 file. Use BlackBox32 only for 32-bit phones.

## Installing and first start

1. Install the APK. Android may ask you to allow installs from your file manager.
2. Open the app, then open "Multi Run Bubble" once and allow "Display over other apps".
3. On Xiaomi/MIUI phones, also open the app's Other permissions and allow "Display pop-up windows while running in the background", and set Autostart and Battery saver to no restrictions.
4. Add apps with the + button, swipe between users, and tap an app to start it.

## Good to know

- Memory is the main limit. Each running app uses its own share of RAM, and heavy games can use 1 GB or more each. On a 3 to 4 GB phone, two or three heavy games at once will usually make Android close one of them.
- Some apps and games detect cloned copies, refuse to work, or restrict accounts. Test with a spare account first.
- Android 9 or newer is needed for the "which app am I in" display and the app switching.
- This is a hobby project, tested on a Redmi 8. It is not a replacement for a full virtual phone such as VMOS.

## How it is built

- .github/workflows/build.yml downloads BlackBox, adds the bubble code, and builds the APK
- bubble/ contains the bubble, panel and rename screens (Kotlin)
- settings.gradle.kts and build.gradle.kts glue the BlackBox modules together
- A few old libraries are rebuilt from their source during the build, because their original download locations no longer exist

Builds are signed with a debug key and are meant for personal use, not for the Play Store.

## Credits and licenses

- BlackBox virtual engine: github.com/jlacdroid/BlackBox. All of its code keeps its own license.
- Libraries rebuilt or used during the build: EnFloatingView, CatLoadingView, StateView and FreeReflection. Each keeps its own license.
- The code in this repo (bubble, panel, workflow and settings files) is released under the Apache License 2.0. See the LICENSE file.
