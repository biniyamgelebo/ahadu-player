# Ahadu Media Player

A modern video and music player for Android.

## Features

- Plays video and audio from your device library (MP4, MKV, WebM, MP3, FLAC, OGG, WAV and more)
- Playlist, shuffle and repeat
- Open direct HTTP/HTTPS media links and import live TV channels from M3U/M3U8 playlists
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

## Release signing (GitHub Actions)

The `Build APK` workflow needs the upload keystore that originally signed the published release. Store these four values as repository secrets (**Settings > Secrets and variables > Actions**) and never commit the keystore or its password:

- `UPLOAD_KEYSTORE_BASE64` — base64 contents of the upload `.jks` file
- `UPLOAD_KEYSTORE_PASSWORD` — keystore password
- `UPLOAD_KEY_ALIAS` — upload key alias
- `UPLOAD_KEY_PASSWORD` — upload key password

Locally, the same values can be supplied via environment variables or an untracked `keystore.properties` file (ignored by Git). Replacing the upload key with a new one changes the app's signing signature, so existing release installs can no longer update in place.

Private media files live in Ahadu's internal app storage and are not individually encrypted. The PIN is an in-app access gate, not an encryption key. Uninstalling Ahadu or clearing its app data deletes private copies; unhide them before doing so. Files added with **Add** are copied and their original document remains unchanged. On Android 12+, users can optionally grant Ahadu the system Media management special access from the Private screen; this avoids repeated per-file confirmation when Ahadu removes originals during a move. On Android 10 and 11, Android still controls the required confirmation UI.

## Developer

Biniyam Gelebo - [biniamgelebo@gmail.com](mailto:biniamgelebo@gmail.com)
