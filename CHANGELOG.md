# Changelog

## 1.9.4 — 26 December 2026

- Removed IPTV playlist importing, IPTV channel management and direct Open Link playback.
- Removed IPTV parsing and playback-service discovery paths.
- Removed IPTV records from current library, Private browsing and saved-playlist selection sources. Legacy preference data is retained only for safe compatibility with older installs and is not surfaced as a current feature.
- Simplified the library Add control to open Android's file picker directly.
- Updated the in-app and web Privacy Policy and Terms of Use.
- Updated project documentation and app version metadata.

## Verification note

Static checks passed for the version metadata JSON, Android manifest XML, legal document structure, and removal of the IPTV/Open Link UI and active playback/import APIs. A Gradle build and automated test run could not be completed in this environment because the Gradle 9.6.0 distribution was not cached and the environment could not reach `services.gradle.org`.


## 1.9.5 — Performance and polish

- Suspend the decorative equalizer animation while playback is paused or reduced motion is enabled.
- Run the audio artwork colour transition only during active playback; keep it static while paused and in reduced-motion mode.
- Preserve the existing Material 3 UI, Media3 playback pipeline, and library behaviour.
- Increment Android version code to 16 for upgrade compatibility.
