# Pulse — Haptic Music Player

A local-folder Kotlin/Jetpack Compose music player that generates Apple
Music–style, per-track haptic feedback synced to the beat, tuned for the
rich-haptics hardware in Pixel (6+) and Galaxy S23 devices.

## How the haptics work

1. **Pick a folder.** The library screen uses the Storage Access Framework
   (`ACTION_OPEN_DOCUMENT_TREE`) to scan a folder you grant access to for
   `mp3/flac/wav/m4a/aac/ogg/opus` files — no MediaStore dependency, so it
   works outside the shared Music collection too.
2. **Background pre-analysis.** After a scan, every song is enqueued as a
   `WorkManager` job (`HapticAnalysisWorker`) that decodes the file with
   `MediaExtractor`/`MediaCodec`, runs it through `BeatAnalyzer`, and caches
   the resulting haptic timeline in Room.
3. **Real-time fallback.** If you hit play before a track's background
   analysis has finished, `HapticTimelineRepository` immediately serves a
   coarse steady-pulse timeline built from a fast tempo estimate (first ~20s
   of audio), then hot-swaps to the precise, cached timeline the moment it's
   ready — playback is never blocked on analysis.
4. **Beat detection.** `BeatAnalyzer` splits the decoded signal into three
   bands (bass/mid/treble) with RBJ-cookbook biquad filters, then applies the
   classic instant-energy-vs-local-average onset detector (Patin, 2003) per
   band, plus autocorrelation on the bass envelope for a BPM estimate. Pure
   Kotlin, no native DSP dependency.
5. **Device-aware rendering.** `DeviceHapticProfile` probes the vibrator at
   runtime: on Android 12+ hardware that supports `VibrationEffect.Composition`
   primitives (both Pixel 6+ and Galaxy S23 do), bass hits render as
   `PRIMITIVE_THUD` (+`PRIMITIVE_QUICK_RISE` layered on downbeats), mids as
   `PRIMITIVE_CLICK`, treble as `PRIMITIVE_TICK`. Devices without composition
   support fall back to amplitude-scaled waveforms, then plain on/off.
6. **Sync.** `HapticPlaybackController` polls the ExoPlayer position at
   ~60 Hz and fires due events, scheduling ~60 ms ahead by default
   (`latencyOffsetMs` in prefs) to compensate for actuator start-up lag.

## Project layout

```
app/src/main/java/com/pulse/haptics/
  audio/       AudioDecoder, BeatAnalyzer, HapticTimelineRepository, HapticAnalysisWorker
  haptics/     DeviceHapticProfile, HapticComposer, HapticPlaybackController
  playback/    PlaybackService (Media3 MediaSessionService), PlayerController
  data/        Song/HapticEvent models, Room cache, SAF library scan, DataStore prefs
  ui/          Compose screens (library, player), Material 3 theme, ServiceLocator DI
```

DI is a small hand-rolled `ServiceLocator` (see `di/ServiceLocator.kt`) rather
than Hilt/Dagger — the dependency graph is shallow enough that annotation
processing would be pure overhead.

## Building

This was authored in an environment without a JDK 17 / Android SDK / Gradle
install, so **it has not been compiled here** — review the source before
building. To build it:

1. Open the `HapticMusicPlayer` folder in Android Studio (Ladybug or newer).
   Studio will offer to generate the missing Gradle wrapper JAR on first
   sync — accept it (or run `gradle wrapper --gradle-version 8.9` yourself
   if you have a Gradle install).
2. Let Gradle sync pull AGP 8.7.2 / Kotlin 2.0.20 / Compose BOM 2024.12.01 /
   Media3 1.5.0 / Room 2.6.1.
3. Run on a device — the emulator has no vibrator, so haptics are best
   verified on a real Pixel or Galaxy S23.

## Known follow-ups

- No album art extraction yet (`MediaMetadataRetriever.METADATA_KEY_ALBUMART`
  is easy to wire into `Song` if wanted).
- `latencyOffsetMs` is a fixed default (-60 ms); a proper calibration screen
  (tap-along test) would let a user dial this in per device.
- Beat detection is intentionally simple energy-based onset picking, not a
  full spectral-flux/HMM beat tracker — it works well for tracks with a clear
  rhythmic pulse but will be less precise on ambient/classical material.
