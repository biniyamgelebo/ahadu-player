# Ahadu Player 1.9.5 — UI and Stability Audit

Audit date: 2026-12-26

## Static checks completed

- ZIP archive integrity: passed.
- Android XML resources: 23 files parsed successfully; 0 XML parse errors.
- Kotlin source inventory: 61 files.
- Compose source files: 37 files contain Jetpack Compose imports.
- Material 3 usage: 29 Kotlin files contain Material 3 usage.
- TODO/FIXME markers in Kotlin source: 0 found.
- User-facing IPTV/Open Link screens and actions: no matching implementation strings found in the main UI source. Legacy IPTV preference keys and migration routines remain in PlayerPrefs to preserve/clean up data from older installations; they are not a user-facing IPTV feature.

## Modern UI indicators found

- Jetpack Compose UI architecture.
- Material 3 components and theming.
- Custom light/dark color schemes and configurable accent colors.
- Bundled Manrope typography with a defined type scale.
- Animated tab content and reusable Compose components.
- Dedicated player, library, playlist, settings, equalizer, private media, and legal screens.

These are source-level indicators only. A visual review of rendered screens on phones/tablets was not possible in this environment.

## Issues / limitations still requiring attention

1. A complete Android build and unit/instrumentation test run could not be performed. The Gradle wrapper attempted to download Gradle 9.6.0 from services.gradle.org, but network DNS access was unavailable (`UnknownHostException`). Therefore compilation and runtime behavior are not certified.
2. The manifest sets `android:usesCleartextTraffic="true"`. The project contains a local HTTP casting/streaming server, which may explain this choice, but allowing cleartext traffic application-wide is broader than ideal. Review whether it can be constrained without breaking local casting.
3. The manifest requests `MANAGE_EXTERNAL_STORAGE` and `MANAGE_MEDIA`. These are powerful permissions and should be retained only if the app's file-management behavior genuinely requires them; distribution through Google Play is subject to special-access policy review.
4. Device-level checks remain outstanding: playback across codecs, background audio/notification controls, Android storage permissions, cast, private-folder security, accessibility, responsive layouts, battery, memory, and startup performance.

## Conclusion

The source shows a modern Compose/Material 3 interface foundation and the static archive/XML checks pass. This audit does **not** establish that every feature works or that there are no runtime defects. A successful Gradle build, automated tests, and representative physical-device/emulator testing are required before calling the release fully verified.
