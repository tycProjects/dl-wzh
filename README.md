# XYYA MOUSE — Android Native Starter

A native Kotlin Android Studio project targeting Android 10+ (minSdk 29).

## Included in this build
- Black premium native Android interface.
- Dashboard and navigation.
- Local mapping-profile creation, editing, deletion and persistence.
- Input-device discovery using Android InputDevice APIs.
- Key-event detection while the Mapping page is open.
- Overlay-permission settings shortcut.
- Modular model, storage and device-scanner classes.

## Important implementation boundary
This is the first native foundation, **not yet a complete working mouse-to-touch mapper**.
Android does not let an ordinary app inject arbitrary touch events into other apps. A real mapper needs a separately implemented and tested privileged input bridge (for example a user-authorized ADB/Shizuku service), lifecycle handling, device compatibility checks, and a clear permission flow. This starter intentionally does not pretend that pointer movement or saved bindings already control games.

Macro playback is also not implemented. Add it only with transparent user control, explicit start/stop, and per-game compatibility testing.

## Build
1. Install Android Studio (current stable) and Android SDK Platform 35.
2. Open this folder in Android Studio.
3. Allow Gradle sync.
4. Build > Build Bundle(s) / APK(s) > Build APK(s).
5. Install the generated debug APK on an Android 10+ device.

JDK 17 is recommended for Android Gradle Plugin 8.7.x.

## Next engineering milestones
1. Instrumentation tests for profile storage and device scanning.
2. Input-event capture screen and mapping editor with real key-code selection.
3. Overlay window with permission checks and lifecycle-safe cleanup.
4. Authorized ADB/Shizuku bridge in a separate module.
5. Touch injection implementation and validation on a test device.
6. Compatibility matrix, crash reporting, accessibility review and release signing.

## Security
Never request root or broad permissions without explaining why. Do not collect game credentials. Keep profiles local unless the user explicitly enables backup/sync.
