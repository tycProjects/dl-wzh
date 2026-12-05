<!-- Markdown / Android project documentation; target: 8cordVR. -->

# 8cord VR 0.2 — Android development project

**Target:** Android phone + VR Box (stereo split-screen), Kotlin, CameraX, MediaPipe Tasks Vision.

This project uses the supplied YorkMR APK as a technical reference. The APK's manifest identifies package `com.handmr.passthrough`, version `26.2-lite`, `versionCode 37`, `minSdkVersion 24`, `targetSdkVersion 34`, `compileSdkVersion 34`; it includes ARCore native libraries, CameraX/MediaPipe native libraries, and `assets/hand_landmarker_lite.task` (4,412,361 bytes). The hand landmark model was copied unchanged into this project.

## Implemented in this source

- Dark launcher menu and installed-app list/search (opens apps through Android's normal launcher intent).
- Side-by-side WebView mode for VR Box, with Google/YouTube/web URL navigation.
- Live rear-camera hand landmarks using the APK's MediaPipe hand model; VIDEO-mode frame processing, two-hand detection, normalized pinch hysteresis/debounce, visual index cursor, haptic/click feedback, and the heuristic L-pose trigger. Rear camera is selected because it faces outward when the phone is seated in a VR Box; hand visibility still depends on camera field of view and room lighting.
- Jarvis local voice flow: speech recognition, confirmation token `13`/`treze`, Portuguese TTS, opening Google searches, YouTube searches, Android Settings, and installed apps.
- Second-phone LAN pointer: WebSocket server on TCP `48123`, controller web page on HTTP `48124`, laser cursor and pinch-to-tap injection.
- Manual VR Box visual scale setting and calibration guidance.

## 0.2 hand-tracking notes

The hand-tracking screen is a diagnostic interaction stage: it recognizes a pinch and emits visible/haptic click feedback on that screen. This does **not yet** route hand clicks into the stereo WebView scene. The `ABRIR VR` button leaves the camera diagnostic screen and opens stereo browsing; simultaneous camera tracking + VR cursor injection is the next integration task. Frame analysis is synchronous in a single CameraX analyzer executor so the bitmap remains alive until MediaPipe finishes processing it.

## Not represented as completed

- **Room-wide collision boundary:** not implemented. A phone camera alone cannot guarantee a complete, continuously updated room mesh; a real boundary requires ARCore depth/plane support where available, robust tracking, and an explicit calibration/validation flow. Do not treat this build as a collision-prevention safety device.
- **AI lens measurement:** not implemented. The phone camera cannot infer the actual optical prescription/distortion of the VR Box lenses simply by looking outward. The current screen provides manual adjustment only.
- **Arbitrary Android apps rendered inside stereo VR:** not implemented. The launcher can open installed apps normally; embedding arbitrary third-party app surfaces inside the VR scene requires a separately designed MediaProjection/virtual-display flow and user consent, and is not equivalent to a normal WebView.
- **Cloud conversational AI:** not configured. Jarvis currently uses on-device Android speech/TTS and local command routing; no API key or backend was supplied.

## Build

Open this folder in Android Studio (Giraffe or newer) with JDK 17 and Android SDK Platform 35 installed. Let Gradle sync, then build the `app` configuration. Or, with a Gradle 8.9+ installation and Android SDK configured:

```bash
gradle :app:assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Run and pair the second phone

1. Install the debug APK on the VR Box phone and grant Camera and Microphone permissions when requested.
2. Start **Rastreamento de mãos** to test tracking; pinch is detected from thumb/index tips. Hold the approximate L pose to open Jarvis.
3. Start **INICIAR MODO VR** to enter stereo WebView mode.
4. Connect the second phone to the same Wi-Fi. In its browser, open `http://<IP shown at the bottom of the VR screen>:48124`. The page connects to WebSocket port `48123` and sends normalized pointer movement and pinch taps.

The controller ports must be reachable on the local network. This starter does not require Shizuku or wireless ADB.

## Source reference identity

Supplied APK SHA-256: `1cfc5439eb7601e593708438dcb1c899b4ea97f66a40971f11fb3604c90ab351`.

Observed from APK: package/activity strings `com.handmr.passthrough`, `com.handmr.passthrough.MainActivity`, `com.handmr.passthrough.StartActivity`; embedded `hand_landmarker_lite.task`; ARCore and MediaPipe native libraries for arm64-v8a and armeabi-v7a. Binary was not decompiled to reconstruct the original source code.
