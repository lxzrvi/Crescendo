# Crescendo 🎵

A YouTube Music–style player for Android, built with **Kotlin + Jetpack Compose**.

## Current status
- [x] Premium monochrome dock with **live blur** (Haze): nav pill + search + mini player
  - Pill with **Home / Library / Settings**, selector follows your finger
  - Search circle expands into a search bar; dock folds into compact mode on scroll
  - Mini player with play/pause, next and a hairline progress
- [ ] YouTube Music data (planned: `innertubex` behind a swappable `MusicSource`)
- [ ] Playback with Media3 / ExoPlayer

## Build
```bash
./gradlew :app:assembleDebug
```
APK lands in `app/build/outputs/apk/debug/`.

Every push to `main` is built by GitHub Actions; download the APK from the workflow's **Artifacts**.

## Stack
| Thing | Choice |
|---|---|
| Language | Kotlin 2.2 |
| UI | Jetpack Compose (Material 3) |
| Blur | [Haze](https://github.com/chrisbanes/haze) |
| Min SDK | 26 (real blur on Android 12+, translucent fallback below) |
