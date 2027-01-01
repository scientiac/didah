# PROGRESS.md — Di-Dah

Handoff log so progress and context survive across sessions and model switches.

## Status
- **Stage:** Built, deployed, and running on `Redmi_Note_9_Pro_Max` (`192.168.1.121:39653`).
- **App ID:** `com.didah.app`
- **App Name:** `Di-Dah`
- **Debug APK:** `21 MB`
- **Release APKs (R8 + ABI splits):** `1.3 MB` each (`didah-1.0.0-<abi>-<versionCode>.apk`, `1000001`–`1000004`)

## Completed
- [x] Initialized Android project with `android create empty-activity`
- [x] Configured Gradle `9.9.4`, AGP `9.5.3`, Kotlin `2.5.0`, Compose BOM `2026.12.00` (M3 `1.5.0` Expressive), `compileSdk 37.2`, DataStore `1.1.7`
- [x] Created minimalist vector launcher icon (`· –` amber emblem on dark stone)
- [x] Implemented `MorseAlphabet.kt` (official 40-char Koch order, ITU map, `di-dah` rhythm syllables, ARRL Farnsworth timing)
- [x] Implemented `MorseAudioEngine.kt` (click-free 5ms raised-cosine PCM `AudioTrack` playback + low-latency live oscillator thread)
- [x] Implemented `PreferencesStore.kt` (DataStore persistence for Koch level, timing, tone Hz, daily goal, streak, haptics, hints, dynamic color, keyer mode)
- [x] Implemented `DiDahViewModel.kt` (Koch drill loop + 90%/20-attempt unlock, daily practice clock, soundboard preview, brass pounder decoder/playback)
- [x] Implemented Material 3 Expressive theme (`MaterialExpressiveTheme`, `MotionScheme.expressive()`, warm brass fallback + dynamic color)
- [x] Built 4 zero-prose screens: `KochScreen`, `SoundboardScreen`, `PounderScreen`, `TuneScreen`
- [x] Wired `ShortNavigationBar` shell in `Navigation.kt`
- [x] Created `AGENTS.md`, `PROGRESS.md`, and executable `./run` wireless-ADB deploy script
- [x] First-shot `./gradlew assembleDebug` succeeded with zero errors
- [x] Installed & cold-launched cleanly on wirelessly connected phone (`Redmi_Note_9_Pro_Max`)
- [x] Fixed `PounderScreen` long-code overflow clipping Play/Backspace/Clear buttons and tightened auto-decode gap timing
- [x] Removed `di-dah` syllable text across UI — kept pure `· –` Morse glyphs only
- [x] Anchored expressive morphing Koch answer buttons to the bottom thumb zone (with spring scale/corner/color feedback)
- [x] Fixed `TuneScreen` top timer card contrast (`surfaceContainerHigh` + crisp accent streak pill & wavy bar)
- [x] Redesigned adaptive launcher icon to thinner, smaller, centered waveform-style `· –` mark
- [x] Verified R8-minified ABI-split release build (`1.3 MB` per ABI) and added GitHub Actions release workflow
- [x] Distinguished `DI` (`primaryContainer`) and `DAH` (`tertiaryContainer`) paddle colors (both active, brass `#F7BD48` on press)
- [x] Added NATO phonetic words (`Alfa`, `Bravo`, `Charlie`...) and expanded punctuation (`. , ? / = + - @`) + `CW` procedure signals/abbreviations (`<AR>`, `<SK>`, `<BT>`, `<KN>`, `CQ`, `DE`, `73`, `5NN`, `QTH`) with gapless prosign playback
- [x] Bumped version to `1.0.2`
- [x] Made Tune timer & streak numbers larger and expressive (`displayMedium` / `Black` tabular numerals)
- [x] Added `Chars per prompt` subtitle under `GROUP` in Tune
- [x] Replaced weak `LocalHapticFeedback` with direct `Vibrator` / `VibrationEffect` helper (`Haptics.kt` + `VIBRATE` permission)
- [x] Fixed `AudioTrack` native crash (`IllegalStateException` on rapid chip/tile taps) with generation-guarded thread-safe playback ownership in `MorseAudioEngine.kt`
- [x] Polished `KochScreen` accuracy card, bold wavy progress ring/bar strokes, taller quick-hear chips, and vibrant bottom expressive answer keys
- [x] Replaced per-sound `AudioTrack` create/release with a single persistent foreground continuous PCM mixer (`DiDah-Audio-Mixer`) using `USAGE_MEDIA` + `CONTENT_TYPE_MUSIC`, silent pre-fill warmup, 6 ms raised-cosine voice envelopes, and silent tail drain on `ON_STOP` to eliminate start/end speaker pops
- [x] Rearranged `KochScreen` layout: accuracy/progress tracker card at top, bento metrics dashboard (daily goal ring, streak, Koch level/newest char, WPM/tone/group) + quick-hear chips in the middle, and signal/play block anchored directly above the bottom answer grid
- [x] Added card headings, descriptions, slider/toggle subtitles, and clearer reset dialog text to `TuneScreen`
- [x] Added `README.md` and `assets/didah-icon.svg`, and bumped version to `1.0.4`
- [x] Made `KochScreen` scale dynamically across 3 density tiers (expanded / compact / ultra-compact) so all unlocked characters up to 40 fit cleanly on screen without scrolling
- [x] Fixed `Paddle` quick-tap drop bug in `DiDahViewModel` (electronic keyer behavior: quick taps always finish their full element and register; holding repeats cleanly)
- [x] Changed default `showHints` preference to `false` in `PreferencesStore`
- [x] Added `Copy` / Head-Copy tab (`CopyScreen.kt`) with `Words`/`Groups`/`Calls` modes, raw visual drawn Morse shorthand tape (`· –` with manual letter gaps, never auto-decoded), hand-drawn gesture Copy Pad (tap=`·`, horizontal swipe=`–`, swipe down=gap, swipe up=undo), manual typed answer box, and `Check` button with per-character diff review
- [x] Removed `KEY`, `DI`, and `DAH` text labels from `PounderScreen` key/paddle surfaces

## Next Steps / Verification
- [ ] Add GitHub Actions signing secrets and push `main` + `v1` tag to trigger first release
- [ ] Test all 4 screens end-to-end (Koch 90% unlock flow, Soundboard previews, Straight/Paddle decode, Tune persistence)

## Known Notes / Future Ideas
- Clean up minor Kotlin 2.5 `runCatching` unused-value warnings in `MorseAudioEngine.kt` and deprecated `Slider` overload in `TuneScreen.kt`
- Add optional prosigns (`AR`, `SK`, `BT`) filter tab in Soundboard
- Add unit tests for `MorseAlphabet.timing` and `decode`
- Optional ambient noise / QRM toggle for realistic CW copy practice
