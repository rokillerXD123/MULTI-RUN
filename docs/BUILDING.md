# Building, signing, installing

You do not need a computer. GitHub Actions builds the APK.

## 1. Get the code
Fork or copy this repository to your own GitHub account.

## 2. Create a permanent signing key (once)
Android only installs an update over an app if both are signed with the **same key**.
Without a stored key, every build gets a random one and you would have to uninstall first
(which erases your clones).

On any computer with Java:

```
keytool -genkeypair -keystore multirun.keystore -storepass android -alias androiddebugkey \
  -keypass android -keyalg RSA -keysize 2048 -validity 20000 \
  -dname "CN=Multi Run,O=Multi Run,C=US"
base64 -w 0 multirun.keystore
```

Copy the single long line that `base64` prints. In your repository open
**Settings -> Secrets and variables -> Actions -> New repository secret**, name it
`KEYSTORE_B64`, paste the line, save. **Keep a private copy of that line.** If you lose it you
can never update the installed app, and never commit it to the repository.

The build log prints the key's SHA-256 fingerprint so you can check that every build uses the same key.

## 3. Build
**Actions -> Build Multi Run APK -> Run workflow.** It also starts on every push, except
pushes that only touch docs, tests or markdown files.

When it is green, open the run, download the artifact `MultiRun-apk`, unzip it. Install the
file in the `BlackBox64` folder (for 64-bit phones, which is nearly every phone since 2017).
`BlackBox32` is for 32-bit phones. The `...Beta` variants are only for testing.

## 4. First start
1. Open the app and the **Multi Run Bubble** icon once; allow *Display over other apps*.
2. On Xiaomi/MIUI also allow *Display pop-up windows while running in the background*, and set Autostart and battery saver to "no restrictions".

## Pinning the engine version
The build downloads the latest BlackBox. To make builds repeatable, copy the line
`BlackBox commit: <id>` from a good build log into `BLACKBOX_REF` at the top of
`.github/workflows/build.yml`.

## Reading engine source (diagnostics)
When you press **Run workflow** you can type a topic in the `inspect` box:
`core`, `launch`, `slots`, `bind`, `gms`, `webview`. The build prints the matching engine source
(`scripts/inspect.sh`) so you can read it before writing a patch.

## Comparing engines, and switching patches off
**Run workflow** has four boxes:

| Box | What it does |
|---|---|
| `build` | `multirun` (default) builds our app. `newblackbox` builds the NewBlackbox engine exactly as its authors ship it: its own Gradle setup, no overlay, no patches. It installs as **Engine Test** (`com.multirun.test`), so it sits next to Multi Run and any other BlackBox app. |
| `engine_ref` | A branch, tag or commit of the engine. Empty = our pinned version (`multirun`) or the engine's latest (`newblackbox`). |
| `skip_patches` | `multirun` only. Patch numbers to leave out, for example `05,06`. Use it to test whether a patch changes behaviour. Skipping a required patch (01 to 03) will probably break the app. |
| `inspect` | `multirun` only. Prints engine source for a topic (see above). |

Pushes always build `multirun` with the pinned engine and all patches.
The unmodified-engine build gets a different package id on purpose, and it is signed with your
key, so Android will refuse (not overwrite) it if another app already uses that package id.

A fair comparison: same phone, same battery level (ideally charging), same apps opened in the
same order, and count how many apps close by themselves.

## Tests
```
python3 -m unittest discover -s tests -v
```
They run automatically on GitHub whenever `patches/`, `scripts/` or `tests/` change.
