# MAYA AI (core build, not yet compiled)

## Build
1. Open this folder in Android Studio (JDK 17, Android SDK 35).
2. The Gradle wrapper is not included. Use Gradle 8.9: run `gradle wrapper --gradle-version 8.9`, or select a local Gradle 8.9 in Settings > Build Tools > Gradle.
3. Sync, then Build > Build APK(s).

## Setup
In Settings, save a Gemini key (Google AI Studio), an ElevenLabs key and a Voice ID. Tap Start conversation.

## Included
Voice loop (listen, Gemini, ElevenLabs, play, listen), Stop, Keystore-encrypted settings, in-session history.

## Not yet included
Room memory, voice commands, contacts/calls/WhatsApp, YouTube, photo and camera vision,
connection tests, retries, pause/resume, TTS fallback, animations, extra screens, Hilt, tests.

## Limits
Listening stops when the app leaves the screen; there is no wake word.
A key stored on a phone can't be guaranteed secret; use a backend proxy for production.
