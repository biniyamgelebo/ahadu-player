# Ahadu Media Player

A modern video and music player for Android.

## Features

- Plays video and audio from your device library (MP4, MKV, WebM, MP3, FLAC, OGG, WAV and more)
- Playlist, shuffle and repeat
- Open direct HTTP/HTTPS media links and import live TV channels from M3U/M3U8 playlists
- Persistent favorites with quick filters in the music and video libraries
- Gesture controls: double-tap seek, volume, lock
- Subtitle support (embedded tracks and external SRT/VTT files)
- Equalizer, playback speed, sleep timer, A-B repeat
- PIN- or biometric-protected private folder for local files moved into app-private storage
- Picture-in-picture, background playback with media notification
- Light/dark theme with accent colors

## Requirements

- Android 8.0 (API 26) or newer
- JDK 17 and the Android SDK to build

## Build

```bash
./gradlew assembleDebug      # debug APK
./gradlew assembleRelease    # optimized release APK
```

The APK is written to `build/outputs/apk/`.
Android Studio debug builds use a separate app ID and cannot install official release updates.

## Developer

Biniyam Gelebo - [biniamgelebo@gmail.com](mailto:biniamgelebo@gmail.com)

## Legal

- [Privacy Policy](docs/privacy.html)
- [Terms of Use](docs/terms.html)
