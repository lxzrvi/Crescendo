# Crescendo 🎵

A YouTube Music–style player for Android, built with **Kotlin + Jetpack Compose**.

## Current status
- [x] Floating glass navigation bar with **live backdrop blur** (Haze)
  - Pill with **Home / Library / Settings** and an animated selector that follows your finger
  - Separate circular **Search** button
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
