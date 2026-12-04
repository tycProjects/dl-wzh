# RYU GCAM – iPhone 13 Edition

Native Android Studio starter project using Camera2.

## Requirements
- Android Studio Hedgehog or newer
- JDK 17
- Android SDK 34
- Minimum Android 8.1 (API 27)

## Build
1. Extract the ZIP.
2. Open the `RYU_GCAM_iPhone13` folder in Android Studio.
3. Allow Gradle sync and install Android SDK 34 if prompted.
4. Connect an Android phone, enable USB debugging, then press Run.
5. To create an APK: Build > Build Bundle(s) / APK(s) > Build APK(s).

## Included
- Camera2 live preview
- Rear/front camera switching (if available)
- Photo capture saved to Pictures/RYU GCAM
- Flash toggle (device-dependent)
- Continuous autofocus and automatic exposure

## Important limitations
This is a working starter project, not a finished GCam computational photography port. HDR+, Night Sight, true iPhone-style Cinematic video, optical 0.5x/2x zoom, and Live Photo are not implemented in this initial build. Those features depend on device camera hardware and require additional implementation/testing. The UI cannot guarantee iPhone-level image quality on every Android phone.
