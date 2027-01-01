# AGENTS.md — Di-Dah

Compact context guide for any AI agent or developer resuming work on **Di-Dah** (`com.didah.app`).

## Overview
Minimal, self-explanatory Android Morse code teacher built with **Jetpack Compose + Material 3 Expressive (`1.5.0`)**.
Zero instructional prose in UI: communicate purely through sound, rhythm glyphs (`· –`), numeric badges, expressive springs, and native components.

## Core Pedagogy
1. **Learn by sound** — Play CW audio tones (`di-dah` for A, `dah-di-dah` for K) instead of dot/dash counting.
2. **Farnsworth timing** — Send characters at `charWpm` (default `20 WPM`, range `15–35`) with ARRL Farnsworth extra inter-char/word spacing controlled by `spaceWpm` (default `10 WPM`, clamped `<= charWpm`).
3. **Koch method** — Official 40-char sequence (`K M R S U A P T L O ...`). Start with 2 chars (`K M`). Unlock the next char when accuracy ≥ `90%` over ≥ `20` attempts.
4. **Little and often** — Daily practice ring & streak (`10 min` default goal, range `5–30 min`), tracked while Koch sessions are active.
5. **Brass Pounder** — Live low-latency PCM oscillator with Straight Key (tap=dit, hold=dah) and dual Paddle (`DI` / `DAH`) modes, plus real-time Morse-to-text decoding & replay.

## Stack & Toolchain
- Gradle `9.9.4` (cached locally), AGP `9.5.3`, Kotlin `2.5.0`, JVM `17`
- `compileSdk = 37`, `compileSdkMinor = 2`, `buildToolsVersion = "37.0.0"`, `minSdk = 26`, `targetSdk = 37`
- Compose BOM `2026.12.00` (Material 3 `1.5.0` Expressive APIs via `@OptIn(ExperimentalMaterial3ExpressiveApi::class)`)
- DataStore Preferences `1.1.7` (no database, tiny APK footprint)
- Pure `AudioTrack` PCM sine synthesis (`44100 Hz`, 16-bit mono, `5 ms` raised-cosine ramp — zero audio asset files)

## Architecture Map
```
app/src/main/kotlin/com/didah/app/
├── MainActivity.kt               # Edge-to-edge host + DiDahTheme
├── Navigation.kt                 # ShortNavigationBar + Crossfade 4-tab shell
├── NavigationKeys.kt             # DiDahTab enum (KOCH, SOUND, KEY, TUNE)
├── data/
│   ├── MorseAlphabet.kt          # KOCH_SEQUENCE, ITU map, rhythm cues, ARRL Farnsworth math
│   ├── MorseAudioEngine.kt       # AudioTrack playback + live Brass Pounder oscillator thread
│   └── PreferencesStore.kt       # DataStore persistence (level, WPM, tone, goal, streak)
└── ui/
    ├── DiDahViewModel.kt         # Single state holder for Koch, Pounder, Soundboard, Settings
    ├── theme/{Color,Type,Theme}.kt # MaterialExpressiveTheme + warm brass fallback + dynamic color
    └── screens/
        ├── KochScreen.kt         # Koch trainer + wavy accuracy bar + unlock CTA + answer grid
        ├── SoundboardScreen.kt   # 40-char soundboard with filter chips & live pulse
        ├── PounderScreen.kt      # Brass Pounder straight key & dual paddles + live decoder
        └── TuneScreen.kt         # Sliders (Char/Space WPM, Tone, Koch, Goal), group size, toggles
```

## Build & Deploy
- `./run` — builds debug APK, auto-connects wireless ADB via mDNS if needed, installs, launches.
- `./run build` — builds debug APK only.
- `./run connect <ip:port>` — pairs/connects wireless ADB device and deploys.
- `./run log` — filters logcat for `com.didah.app`.

## Design Rules
- Keep UI **zero-prose** — no paragraphs, tooltips, or onboarding walls.
- Keep APK small — avoid unnecessary libraries, bundled audio, or heavy bitmaps.
- Use native Material 3 Expressive components (`ShortNavigationBar`, `LinearWavyProgressIndicator`, `CircularWavyProgressIndicator`, `SegmentedButton`, `FilterChip`, `MaterialTheme.motionScheme`).
- Update `PROGRESS.md` after every meaningful milestone.
