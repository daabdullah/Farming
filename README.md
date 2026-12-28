# Meadow Farm

An original offline 2D isometric farming game for Android, written in Kotlin with libGDX.

This is an early test build. Tap the title screen to open a speed test, which checks how fast your phone can draw a full farm.

## Run the speed test

1. Close other apps and turn off battery saver, because both can slow the result.
2. Choose **300**, **600** or **1000** sprites, then tap **RUN TEST**.
3. Leave the phone alone for about 35 seconds while it tests Low, Medium and High quality.
4. Read the results table. A screenshot of it is the easiest way to share the result.

| Average fps | Result |
| --- | --- |
| 55 or more | SMOOTH |
| 30 to 54 | PLAYABLE |
| Below 30 | TOO SLOW |

"Slowest 1%" is the speed during the worst moments, so a low number there means visible stutters. You can also drag to move around the farm and pinch to zoom.

## Install the test APK on your phone

You need an Android phone running Android 7.0 or newer.

1. On your phone, open the browser and **sign in to GitHub**. GitHub only lets signed-in users download build files.
2. Open the [Build APK page](https://github.com/daabdullah/Farming/actions/workflows/android.yml).
3. Tap the newest run with a **green tick**.
4. Scroll down to **Artifacts** and tap **meadow-farm-debug.apk**. If you can't see or tap it, switch the browser to **Desktop site**.
5. Open the downloaded file from the notification or your Downloads folder.
6. If Android asks, allow your browser or file app to **install unknown apps**, then go back and tap **Install**.
7. If Play Protect warns you, that is because this is a test app from outside the Play Store. Choose **More details**, then **Install anyway**.

Installing from a computer: download the APK the same way, copy it to the phone by USB, and open it in the phone's file app.

## Update to a newer build

Repeat the steps above. The new APK installs over the old one.

If Android says **App not installed** or mentions a conflict, the signing key has changed. Uninstall Meadow Farm, then install the new APK. **Uninstalling deletes the game's saved data.** This can happen if no build has run for about 7 days, because GitHub deletes caches that aren't used, and the test key is kept in a cache.

## Make a new APK

Every push builds one automatically. To start a build yourself, open the [Build APK page](https://github.com/daabdullah/Farming/actions/workflows/android.yml), tap **Run workflow**, and wait for the green tick. APKs are kept for 3 days.

## Project layout

| Folder | What it holds |
| --- | --- |
| `core` | Game rules in pure Kotlin, with tests |
| `game` | libGDX drawing, input and menus |
| `android` | Android launcher, saves and reminders |
| `docs` | The game plan |
| `tools` | Script that draws the placeholder art |

To run the core tests on a computer with JDK 17: `./gradlew :core:test`

To redraw the placeholder art with Python 3 and Pillow: `python tools/generate_placeholder_art.py`
