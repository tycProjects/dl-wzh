# HOANG SUB — Android MVP source

Native Android app scaffold built with Kotlin, Jetpack Compose and Material 3.

## MVP currently implemented

- Native Android UI with dark charcoal / purple / blue theme.
- Bottom navigation: Home, Projects, Tools, Settings.
- Android Storage Access Framework video selection.
- SRT import using the system document picker.
- SRT parser and serializer with original timestamps retained.
- List-based subtitle editor: edit subtitle text and start/end timestamps, delete cues, normalize whitespace/line breaks.
- Export edited SRT through Android's Create Document flow.
- Basic project screen and backend URL / default target language settings.

## Not implemented yet (requires additional engineering/services)

- Real machine translation, Whisper transcription, ElevenLabs/Vbee synthesis.
- Backend authentication and job queue.
- Audio mixing / speech alignment / FFmpeg video rendering.
- MP4/MP3/WAV export and background processing.
- Durable project database and encrypted server credential management.

The UI must not claim those operations are complete. API keys should be held by a backend, not embedded in the APK. The backend URL field is only a configuration placeholder in this MVP.

## Build

Requirements: Android Studio (Ladybug or newer), JDK 17, Android SDK Platform 35.

1. Open this folder in Android Studio.
2. Allow Gradle to sync and download dependencies.
3. Build > Build Bundle(s) / APK(s) > Build APK(s).

Package: `com.hoangsub.app`
Minimum Android: 10 (API 29)
Target SDK: 35

## Important validation note

This source package was generated in an environment without Android SDK or Gradle installed, so an APK could not be compiled or device-tested here. Open it in Android Studio to resolve dependencies and build the installable APK.
