# Ahadu Media Player

A modern video and music player for Android (version 1.9.4).

## Features

- Plays video and audio from your device library (MP4, MKV, WebM, MP3, FLAC, OGG, WAV and more)
- Playlist, shuffle and repeat
- Online themes and optional Chromecast casting
- Persistent favorites with quick filters in the music and video libraries
- Video gestures: double-tap seek, left/right brightness and volume swipes, pinch zoom, and pan while zoomed
- Custom video controls with fit/crop/fill scaling, subtitles, chapters, speed, picture-in-picture, and landscape-compact layout
- Subtitle support (embedded tracks and external SRT/VTT files)
- Equalizer, playback speed, sleep timer, A-B repeat
- PIN- or biometric-protected Private section: move library files into app-private storage, or add copies from document providers and cloud drives
- Android 12+ optional media-management access to avoid repeating the system confirmation when moving shared media into Private
- Picture-in-picture, background playback with media notification, and local Chromecast streaming with seek support
- Light/dark theme with accent colors

## Requirements

- Android 8.0 (API 26) or newer
- JDK 17 and Android SDK Platform 37 to build (the project uses Gradle 9.6.0 / Android Gradle Plugin 9.5.3)

## Build

```bash
./gradlew assembleDebug      # debug APK
./gradlew assembleRelease    # optimized release APK
```

The APK is written to `build/outputs/apk/`.
Android Studio debug builds use a separate app ID and cannot install official release updates.

Private media files live in Ahadu's internal app storage and are not individually encrypted. The PIN is an in-app access gate, not an encryption key. Uninstalling Ahadu or clearing its app data deletes private copies; unhide them before doing so. Files added with **Add** are copied and their original document remains unchanged. On Android 12+, users can optionally grant Ahadu the system Media management special access from the Private screen; this avoids repeated per-file confirmation when Ahadu removes originals during a move. On Android 10 and 11, Android still controls the required confirmation UI.

## Developer

Biniyam Gelebo - [biniamgelebo@gmail.com](mailto:biniamgelebo@gmail.com)


## Performance notes (1.9.5)

The decorative equalizer and audio artwork tint animations are suspended while playback is paused. They also remain static when reduced motion is enabled. Media scanning runs on IO dispatchers, with audio and video queries performed concurrently.
