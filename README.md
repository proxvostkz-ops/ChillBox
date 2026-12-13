<p align="center">
  <img src="app/src/main/res/drawable-nodpi/mascot_greeting.webp" width="132" alt="Foxy">
</p>
<h1 align="center">ChillBox</h1>
<p align="center"><strong>Eight offline puzzle games for Android</strong><br>
2.9.9 · Android 8.0+ · English / Русский</p>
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

## Inside the app

- Switch between English and Russian in Settings. Foxy’s hints, banter and daily gifts follow your language.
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
