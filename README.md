# Meadow Farm

An original offline 2D isometric farming game for Android, written in Kotlin with libGDX.

This is an early test build with the first playable part of the farm.

## How to play

1. **Plow:** press the shovel at the bottom and drag it over the fields.
2. **Plant:** drag wheat or corn over the plowed soil. Seeds cost Coins.
3. **Water:** drag the watering can over the seeds. Crops start growing once they are watered.
4. **Harvest:** drag the sickle over ripe crops.
5. **Chickens:** tap the coop to feed all chickens, and tap it again later to collect the eggs.
6. **Land:** at level 2, tap the Feed Mill. Pay for the land, clear it, repair the mill and make the first poultry feed. The Bakery follows at level 4.
7. **Sell:** tap the market. The farm gate buys at once for half the price. From level 6 the stall sells for more, but takes time.
8. **Orders:** from level 3, tap the board beside the red truck.
9. **Fields:** tap the + sign beside your fields. Each level allows more.
10. **Storage:** tap the barn. Crops go to the Silo and the rest to the Barn. Rewards that do not fit wait in the mailbox.
11. **Farmhands and quests:** the lantern button shows who can come home next, and the trophy button shows the main quest.

Tap anything that is growing or being made to see the time left, or to finish it early with Gems. The game always asks before it spends Gems. You can also drag to move around and pinch to zoom.

The farm saves itself after every action. Timers continue while the game is closed, and nothing ever dies.

## Run the speed test

1. Close other apps and turn off battery saver, because both can slow the result. Then tap the gear button and **SPEED TEST**.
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
| `docs` | The game design, story and exact content numbers |
| `tools` | Scripts that draw the art, and the font they use |

To run the core tests on a computer with JDK 17: `./gradlew :core:test`

To redraw the art with Python 3, Pillow and NumPy: `python tools/render_icons.py` for the 3D icons, `python tools/generate_farm_art.py` for the farm and `python tools/generate_placeholder_art.py` for the speed test. Change the title in both `GameInfo.kt` and the `logo` function of the farm script. The buildings, crops and animals are cut from the project owner's own painting; the pieces are in [tools/parts](tools/parts). Bars, buttons and windows are drawn by `tools/interface_art.py`. [docs/ART_LIST.md](docs/ART_LIST.md) lists the pictures still needed.

Prices, times, recipes and levels are in [docs/content.json](docs/content.json). The build packs that file into the game, so changing a number there changes the game. `android/src/main/assets/content/in_game.json` lists which of that content is in the game so far, with its names and the few numbers the design file does not hold.

The font is [Baloo Da 2](https://github.com/EkType/Baloo2), used under the [SIL Open Font License](tools/fonts/OFL.txt).
