# Ahadu Player 1.9.5 — Optimization report

## Changes in this pass

- Decorative equalizer animation now runs only while audio is playing and reduced motion is disabled.
- Audio artwork colour breathing now runs only while audio is playing and reduced motion is disabled.
- Both animations use cancellable Compose effects, so their work stops when their conditions become false or their composables leave composition.
- Existing MediaStore audio/video scanning remains concurrent and dispatched to `Dispatchers.IO`.
- Existing Media3 playback architecture and Material 3 Compose UI are retained to minimize regression risk.

## Existing project configuration

- Gradle parallel execution and build caching are enabled.
- Gradle configuration cache is enabled.
- Release optimization is enabled in the Android release build type.
- Media3 is used for playback and session integration.

## Not claimed as verified

This environment cannot resolve `services.gradle.org` and has no Android SDK platform installed. Therefore Gradle compilation, unit/instrumentation tests, APK size, runtime frame timing, battery consumption, and real-device playback have not been measured. Run `./gradlew clean testDebugUnitTest assembleDebug` with the configured Android SDK before release, then exercise playback, casting, private files, notifications, permissions, and library scanning on representative devices.
