# Pixel World Launcher (Android)

A retro 8-bit platformer-inspired Android home launcher with zero external dependencies, procedural pixel art, smooth 60fps animations, interactive `?` blocks, warp-pipe app drawer transitions, and synthesized chiptune sound effects.

## Features
- **Real Android `HOME` Launcher**: Works on Android 8.0 (API 26) through Android 15 (API 35) with `<queries>` package visibility.
- **4 Animated World Themes**: Tap the `WORLD` badge in the top HUD (or hit the `WORLD` `?` block) to cycle:
  - `1-1` **Overworld** (bright blue sky, fluffy clouds, green hills, brick pedestals)
  - `1-2` **Underground** (cyan cavern bricks, floating dust motes)
  - `1-3` **Starlight** (twinkling stars, crescent moon, twilight sky)
  - `1-4` **Castle** (flickering torches, bubbling animated lava pit)
- **Interactive Home Screen**:
  - Tap anywhere to make the pixel hero run and hop there
  - Tap the **?** blocks (`APPS`, `TORCH`, `WORLD`, `SFX`) to bump coins, score `+200`, and trigger real device actions (flashlight, world switch, drawer, audio)
  - Tap the **Green Warp Pipe** or swipe up to enter the **Bonus Stage App Drawer** with an iris wipe transition
  - Tap a **Favorite Dock** app to make the hero run over, jump, burst sparkles, and launch the real Android app
  - **Easter Eggs**: Tap floating clouds for puffs (`+50`), catch the drifting golden bonus star (`+500`), and tap the hidden spot just beneath the clock for a `1-UP` green mushroom (`+1000`)!
- **Bonus Stage App Drawer**:
  - Lists every installed launchable app with live search and smooth fling scrolling
  - **8-Bit Pixel Icon Mode** (toggleable in `CONFIG`) downsamples icons into crisp retro sprites
  - **Pin to Dock**: Tap `PIN:OFF` / slot `1–4` at the bottom (or long-press any app for Launch / Pin / App Info)
  - Real-time `AudioTrack` 8-bit chiptune SFX (jump, coin, bump, pipe warp, 1-UP, star, launch)

## Build from CLI (No Gradle download needed)
```bash
bash build_apk.sh
```
Output APK: `build/PixelWorldLauncher.apk`

## Install via ADB
```bash
adb install -r build/PixelWorldLauncher.apk
```
Then press your phone's **Home** button (or open `CONFIG` on the bottom-right of the home screen -> **Set as Default Home App**) and select **Pixel World Launcher**.

## Open in Android Studio
Open the `PixelWorldLauncher/` folder in Android Studio — standard `settings.gradle`, `build.gradle`, and `app/build.gradle` files are included.
