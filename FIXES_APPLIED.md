# Ahadu Player — source review and fixes

This pass re-checks the Private section, video/audio playback surfaces, and local Chromecast serving. The app version is now 1.9.2.

## Private section

- Load the saved PIN state as one atomic flow so an existing PIN is not briefly treated as unset during startup.
- Validate PINs as 4–8 digits and wait for the PIN hash to persist before unlocking or clearing the form.
- Keep salted PBKDF2 PIN hashing and failed-attempt lockout; legacy PIN hashes are upgraded after a successful unlock.
- Copy imported documents into app-private storage without deleting the original document. This supports read-only document providers and cloud files.
- Use write-ahead recovery journals for private file moves, permanent deletes, and post-restore cleanup. Recovery checks whether the private metadata commit completed before removing any old private copy.
- Verify whether a source still exists before discarding a staged private copy when a provider reports an ambiguous delete result.
- Use Android's MediaStore delete confirmation on Android 11+ and RecoverableSecurityException confirmation on Android 10.
- Declare optional `MANAGE_MEDIA` special access for Android 12+ and expose a clear, user-initiated Settings route from the unlocked Private screen. With access granted, `MediaStore.createDeleteRequest()` can complete without repeated confirmation sheets; Android 10/11 still require the platform confirmation.
- Avoid the extra in-app delete confirmation dialog: launch the platform operation directly from the user-initiated Move action and let Android show its required system confirmation only when necessary.
- Validate saved MediaStore restore paths against media-collection root directories. If an OEM-specific path such as `snaptube/` is rejected, restore to `Movies/Ahadu/` or `Music/Ahadu/`, then fall back to the standard `Movies/` or `Music/` root. Keep the vault original until the shared copy is fully written, published, and its metadata commit succeeds.
- Persist multiple private items atomically and update matching local, IPTV, history, playlist, and queue references.
- Preserve the metadata for all remaining hidden files when restoring one item; keep favorites, IPTV entries, playback positions, lyrics, subtitles, and playlist references consistent when an item is restored.
- Update IPTV references when storing/restoring private entries, remove stale saved-queue references when items are deleted, and remove stale private metadata on deletion. Deleting a legacy entry without an Ahadu-owned copy removes it from Private without deleting an original shared-storage file.
- Remove private playback items from active queues when the protected screen is locked/left, when returning from the full player, or when the app backgrounds; allow an item to keep playing during the transition into the full player.
- Serialize move, restore, and permanent-delete operations to prevent concurrent changes to the same private entries.
- Roll back a newly restored shared-storage copy if its metadata cannot be committed, preventing duplicate copies on retry; keep a completed public restore even if cleanup of the old private copy fails, and retry that cleanup on a later app launch.
- Exclude hidden items from the library, search, playlists, Android Auto browsing, and exported backups; remove deleted entries from saved playback queues as well.

## Playback and casting

- Avoid blocking the playback service's main-thread shutdown with `runBlocking`; save the final queue snapshot on an IO coroutine while preserving periodic snapshots.
- Bound local Chromecast client concurrency, close rejected sockets and active connections, and shut down the executor when the server stops.
- Sanitize provider-supplied MIME values before placing them in HTTP response headers.
- Parse HTTP byte ranges and return `416 Range Not Satisfiable` for invalid or unsatisfiable ranges; omit response bodies for HEAD requests.

## Video player improvements

- Keep the existing Media3 video engine and Compose control design; no playback engine replacement was made.
- Separate two-finger transform gestures from one-finger taps and vertical swipes so pinch/pan does not consume volume or brightness gestures.
- Use a TextureView-backed Media3 surface so Compose zoom/pan transforms affect the actual video pixels; support one-finger panning while zoomed, clamp zoom to 1×–3×, constrain pan to the visible image bounds, and add a tap-to-reset zoom indicator. TextureView uses a regular view-rendered surface rather than SurfaceView, so protected DRM playback and some device-specific HDR paths may have different support/performance.
- Restore the exact pre-video per-window brightness override when leaving the video gesture layer.
- Compact video controls in landscape and reset zoom/pan when media, orientation, or scale mode changes.
- Keep video-only auto-hide and Back behavior separate from the always-visible audio player controls.

## Security notes

- Private media copies are stored in Android app-private internal storage and are not included in app backups. They are **not individually encrypted**; the PIN is an in-app access gate, not a file-encryption key.
- Cleartext HTTP remains enabled because user-selected IPTV sources and the local Chromecast HTTP stream can use HTTP. Prefer HTTPS for remote IPTV sources; HTTP traffic is not encrypted.

## Verification limits

- XML resources were parsed successfully. A focused smoke runner for HTTP byte-range parsing passed closed, open-ended, suffix, absent, zero-size, multi-range, and out-of-bounds cases.
- A Kotlin parser smoke check found no syntax diagnostics in the reviewed source files, but it could not resolve Android/Compose dependencies; this is not a successful Android compile. The project unit-test suite was not run.
- Archive integrity was checked after packaging.
- The Android Gradle build and emulator/device tests could not be run in this environment: the Gradle distribution could not be downloaded because the environment could not resolve `services.gradle.org`, and no Android SDK platform is installed here.
- Treat this as a source-level repair pass, not a claim that runtime testing has passed. Build and test with Android SDK 37 and the configured Gradle/AGP toolchain before release.

## Private-section compatibility repair (1.9.2)

- Fixed the reported `Primary directory snaptube not allowed` restore failure. The app now validates the saved MediaStore relative path for the media collection and uses `Movies/Ahadu/` or `Music/Ahadu/` for invalid OEM-specific top-level folders. If a vendor rejects the nested Ahadu folder, it falls back to the standard `Movies/` or `Music/` root.
- Keep the app-private vault copy intact until the shared media copy is fully written, published, and the Private metadata transaction commits.
- Removed the redundant Ahadu confirmation dialog before the Android media delete flow.
- Added optional Android 12+ `MANAGE_MEDIA` special app access, exposed with a clear explanation in the unlocked Private screen. When granted, it prevents repeated per-file confirmation for MediaStore delete requests. Android 10 and 11 still use the platform's required confirmation flow.
- Bumped the app to version 1.9.2 / version code 14 so a built update can supersede 1.9.1 / version code 13.

## Latest verification

- Kotlin PSI syntax parser: all project Kotlin source and test files parsed without syntax errors.
- XML parser: all 23 Android XML resources and manifest files parsed successfully.
- Restore path policy smoke checks: rejected `snaptube/` as a video root and retained valid `Movies/...` and `Music/...` paths.
- Full Gradle test/build was attempted but could not start because `services.gradle.org` could not be resolved (`UnknownHostException`). No Android SDK platform is installed in this environment, so Android compilation and on-device tests remain outstanding.


## Version 1.9.4 follow-up

- Removed the IPTV playlist and Open Link entry points from the music/video library add controls.
- Removed legacy IPTV tracks from the visible video library, Private library, and saved-playlist browse source.
- Updated the in-app and web Terms of Use and Privacy Policy to describe the current feature set and data handling.
- Updated app metadata and project documentation for version 1.9.4.
- Kept legacy preference decoding paths in place for safe compatibility with existing installs; old IPTV records may remain in local app storage but are no longer surfaced by the current library UI.
- Build verification could not be completed in this environment because the Gradle 9.6.0 distribution was not cached and network access to services.gradle.org was unavailable.


## Version 1.9.5 performance pass

- Replaced always-running decorative equalizer animation with a Compose coroutine animation that runs only during playback and when reduced motion is off.
- Replaced the always-running audio artwork tint transition with a playback-aware animation; it becomes static while paused and in reduced-motion mode.
- Kept Media3 playback and the established Material 3 interface intact to avoid risky feature rewrites without device-level regression testing.
- Updated app version to 1.9.5 / version code 16.
- MediaStore audio and video scans already run concurrently on `Dispatchers.IO`; retained this architecture.

### Verification limits

- Source-level edits and archive checks completed.
- Gradle build/tests remain blocked because this environment cannot resolve `services.gradle.org`; Android SDK platforms are not installed here. No APK or device-level performance claim is made.
