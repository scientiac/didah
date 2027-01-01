<p align="center">
  <img src="assets/didah-icon.svg" width="144" alt="Di-Dah icon">
</p>

<h1 align="center">Di-Dah</h1>

<p align="center">A minimal Morse code trainer for Android.</p>

Di-Dah teaches Morse code by sound using the Koch method, ARRL Farnsworth timing, real-time CW audio synthesis, and a built-in Brass Pounder keyer.

<p align="center">
  <img src="images/1.png" width="24%">
  <img src="images/2.png" width="24%">
  <img src="images/3.png" width="24%">
</p>
<p align="center">
  <img src="images/4.png" width="24%">
  <img src="images/5.png" width="24%">
  <img src="images/6.png" width="24%">
</p>

---

## Features

- **Koch trainer** — 40-character official sequence starting with `K` and `M`, unlocking the next character at 90% accuracy over 20 attempts.
- **Farnsworth timing** — Adjustable character speed (15–35 WPM), spacing speed, tone pitch (400–1000 Hz), and group size (1, 3, or 5 chars).
- **Soundboard** — Tap to hear letters, digits, punctuation, NATO phonetics, and gapless CW prosigns (`<AR>`, `<SK>`, `<BT>`, `<KN>`, `CQ`, `DE`, `73`, `5NN`, `QTH`).
- **Brass Pounder** — Straight key and dual paddle (`DI` / `DAH`) modes with live Morse-to-text decoding and replay.
- **Click-free PCM audio** — Persistent low-latency sine-wave mixer with raised-cosine envelopes, zero bundled audio assets.
- **Material 3 Expressive** — Dynamic color or warm brass fallback, wavy progress indicators, spring motion, and daily practice tracking.

## Install

<p align="center">
  <a href="https://github.com/scientiac/didah/releases/latest">
    <img src="https://img.shields.io/badge/GitHub-Releases-1C1917?style=for-the-badge&logo=github&logoColor=F5B942" alt="Get Di-Dah on GitHub">
  </a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.didah.app%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fscientiac%2Fdidah%22%2C%22author%22%3A%22scientiac%22%2C%22name%22%3A%22Di-Dah%22%7D">
    <img src="https://img.shields.io/badge/Obtainium-Install-1C1917?style=for-the-badge&logo=android&logoColor=F5B942" alt="Get Di-Dah on Obtainium">
  </a>
</p>

## Develop

```sh
./run build   # build debug APK
./run         # build, install, and launch on a connected device
./run log     # tail logcat for com.didah.app
```

Built with Kotlin, Jetpack Compose, Material 3 Expressive (`1.5.0`), and DataStore Preferences.
