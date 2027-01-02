# Crescendo

A free music player for Android that streams from YouTube Music, written in Kotlin and Jetpack Compose.

**Download:** get the universal APK from [Releases](https://github.com/lxzrvi/Crescendo/releases/latest). Android 8.0 or newer.

## Features
- Home, Library, Search and an optional Discover tab; no account needed
- Optional YouTube Music sign-in for your library, likes and history
- Full-screen player with synced lyrics, translation, animated covers and Material 3 or iOS styles
- Gapless queue, crossfade, 10-band equaliser, spatial audio
- Downloads for offline play and songs already on the phone
- Follow artists and see their short videos, releases and news
- Three player styles: iOS, Material 3 and Crescendo
- Themes, accent colour, custom background and 20 app icons
- Home screen widgets: a spinning record, and a studio to build your own

## Engines

| Engine | What it does | How | Why |
|---|---|---|---|
| **CRI** (Crescendo Runtime Intelligence) | Turns a song into a playable stream | NewPipe extractor first, InnerTube as backup; results are checked and a failing source is rested | YouTube changes often, so one source is not enough |
| **Artwork** | Finds sharp, correct covers | Several sources, matched by title and artist, verified and cached | Video thumbnails are low quality |
| **Sound** | Equaliser, bass, treble, spatial | Own processing inside the player, ending in a limiter | Device effects cut out on some phones |
| **Crossfade** | Blends one song into the next | Two players overlap; the next one is prepared early | No silent gap |
| **Reque** | Suggests what to play | Learns plays, repeats, skips and mood on the phone; genre is read from titles | Personal without sending a profile anywhere |

Lyrics come from free providers such as LRCLIB, BetterLyrics and KuGou.

## Build
```bash
./gradlew :app:assembleDebug
```
JDK 21 and Android SDK 37.2 are needed. Every push to `main` is built by GitHub Actions and published to Releases.

For a signed release add the repository secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`. Without them the debug APK is published.

## Credits
[NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) (GPL-3.0), innertubex, [Media3](https://github.com/androidx/media), [Coil](https://github.com/coil-kt/coil), [Haze](https://github.com/chrisbanes/haze).

Crescendo is an independent project and is not affiliated with YouTube, Google or Apple.

---
<p align="center">Crescendo · 2026 · lxzrvi</p>
