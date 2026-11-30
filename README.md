# LUI Music — Android starter

A native Android music-player starter built with Kotlin, Jetpack Compose, and Media3 ExoPlayer.

## Included
- Glassmorphism-inspired dark interface
- Theme Studio: Midnight, Ocean, Sakura, Latte, Snow
- Import local audio using Android's document picker
- Add and play direct HTTP(S) audio URLs
- Home, Library, Online, Settings tabs
- Mini-player and expanded now-playing screen

## Build an APK
1. Install Android Studio on your PC/laptop.
2. Open this `LUIMusic` folder in Android Studio.
3. Let Gradle sync and install the Android SDK Platform 35 if prompted.
4. Connect an Android phone with USB debugging enabled, or use an emulator.
5. Press Run to test.
6. For an APK: **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
7. The debug APK is normally at `app/build/outputs/apk/debug/app-debug.apk`.

## Music source notes
- Local files are selected through Android's system file picker; no broad storage permission is needed.
- Online playback expects a direct audio/media URL over HTTP(S), not a normal webpage URL.
- Use only audio you own, have permission to use, or that is provided for streaming by its rights holder/service.
- This starter does not download music or bypass Spotify/YouTube restrictions.

## Current starter limitations
- Playback is foreground/in-app oriented. Robust lock-screen controls and background playback require moving the player into a MediaSessionService.
- Track list is held in memory for this starter and is not yet persisted across app restarts.
- No built-in catalog/API provider is connected yet.
- The seek bar is a visual placeholder in this first build.
