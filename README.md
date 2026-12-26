<p align="center">
  <img src="app/src/main/res/drawable-nodpi/mascot_greeting.webp" width="132" alt="Foxy">
</p>
<h1 align="center">ChillBox</h1>
<p align="center"><strong>Eight offline puzzle games for Android</strong><br>
3.0.40 · Android 8.0+ · English / Русский</p>
<p align="center"><a href="README.ru.md">Описание и сборка на русском</a></p>

Play a quiet round on your own or challenge a friend over local Wi-Fi or Bluetooth. Each game has a Classic mode, a second puzzle variant and a two-player duel. No ads or internet connection required to play.

<table>
<tr>
<td align="center"><img src="app/src/main/res/drawable-nodpi/toy_hex.png" width="74" alt=""><br>Hexa Stacks</td>
<td align="center"><img src="app/src/main/res/drawable-nodpi/toy_blocks.png" width="74" alt=""><br>Blocks 8×8</td>
<td align="center"><img src="app/src/main/res/drawable-nodpi/toy_flasks.png" width="74" alt=""><br>Flasks</td>
<td align="center"><img src="app/src/main/res/drawable-nodpi/toy_brix.png" width="74" alt=""><br>Brix</td>
</tr>
<tr>
<td align="center"><img src="app/src/main/res/drawable-nodpi/toy_arrows.png" width="74" alt=""><br>Arrows</td>
<td align="center"><img src="app/src/main/res/drawable-nodpi/toy_numbers.png" width="74" alt=""><br>2048 Numbers</td>
<td align="center"><img src="app/src/main/res/drawable-nodpi/toy_gems.png" width="74" alt=""><br>Match 3</td>
<td align="center"><img src="app/src/main/res/drawable-nodpi/toy_lines.png" width="74" alt=""><br>Color Lines</td>
</tr>
</table>

## Premium

The crown opens the Premium tour and plans. Local Wi-Fi and Bluetooth duels are free. Premium unlocks ChillTown and backups to Google Drive. Existing one-time ChillTown purchases are recognized. Internet duels are planned. Use Google backup in the home settings for optional Drive backups and restore. The preview has a separate sandbox. Voluntary tips grant no features.

## Winter decorations

Winter decorations appear from December 15 through January 15 in regular builds. The preview shows them year-round for testing. Set `ENABLED = false` in `WinterDecoration.kt` to remove them.

## ChillTown interface

Select a theme and graphics style in ChillBox settings. Buttons, status panels, the catalogue, search, tables and dialogs use the shared interface across all four styles and three themes. Install the 3.0.4 preview directly over the 3.0.3 preview to update.

## City statistics

Open Statistics below the map or City Hall → City statistics. Tap a lot for a detailed view of its building. Pinch to zoom from 0.55× up to 5× on an 8×8 map and 10× on a 16×16 map. Recenter restores the full view.

- Economy shows active and built lots by sector. Output includes roads, upgrades and both local and citywide bonuses. Each row rounds separately.
- Energy shows load and capacity by plant type, including range and actual consumer assignment. Reactors have a radius limit only. Power shortages count mandatory consumers whose other requirements have been met.
- People shows occupancy, transport access and local destinations within two orthogonal steps. A link joins one occupied home to one working destination. Each resident counts once per category in the coverage table. No individual trip history is tracked.

Statistics follow current layout changes. Guest views omit the owner's balance. Install the 3.0.4 preview over 3.0.0 preview to retain local data.

## ChillTown

Tap ChillTown below the ChillBox title. Try placing the park in different spots. Once unlocked, choose First block or tap an empty lot. For roads, tap the last tile of a straight line or tap the same lot again. Hold a building to move or swap it. Drag to pan and pinch to zoom.

The 300 starting funds and City Hall income stay in town. Review any shared star cost before confirming. Demolition returns 70% of each currency rounded down. Visit & share lets you copy a layout code, view a friend's town or share a PNG. A layout code does not include balances or restore a save.

Use gradlew.bat :app:assemblePreview :app:testPreviewUnitTest for a separate test installation without payments. Debug and release use Google Play for a one-time purchase and require an internet connection to purchase or restore. Configure the non-consumable product chilltown_full and set CHILLTOWN_PLAY_PUBLIC_KEY in your local Gradle properties. Without it, purchases are disabled. See [release notes](play_store/PLAY_CONSOLE_GUIDE.md).

## Inside the app

- Switch between English and Russian in Settings. Foxy’s hints, banter and daily gifts follow your language.
- Drag Foxy to a comfortable spot in any puzzle. He remembers each game's portrait and landscape positions and cheers for standout moves. Tap him to dismiss a message or turn off Foxy in Settings to hide the floating companion everywhere.
- Mix four art styles with three themes, or switch between Eco, Balanced and Maximum power profiles.
- Earn stars in one game and spend them on boosters in another. Progress stays on the device.
- Listen to eight gameplay tracks and a separate ambient loop for the menus.

## Build and test

Install JDK 17 or 21 and Android SDK Platform 36. Open the repository root in Android Studio and let Gradle sync. For a command-line build, set `ANDROID_HOME` to your SDK directory. The Gradle Wrapper uses Gradle 8.11.1. The first sync downloads dependencies.

**Windows**

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

**macOS and Linux**

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Release signing keys are kept outside this repository.

## Project files

- [Game code](app/src/main/java/com/chill/box/games) · [Shared UI and settings](app/src/main/java/com/chill/box/core) · [Tests](app/src/test)
- [Audio assets](app/src/main/assets/music) · [Privacy policy](play_store/privacy_policy.html)
- [Font credits and licenses](docs/fonts/README.md)

## Roadmap

- 12-month development roadmap (`v3.1`–`v3.4`, RU): [`docs/ROADMAP.ru.md`](docs/ROADMAP.ru.md)
- Execution prompts per release (RU): [`docs/ROADMAP_PROMPTS.ru.md`](docs/ROADMAP_PROMPTS.ru.md)
