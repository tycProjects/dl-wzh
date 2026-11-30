# MAYA AI – Android voice assistant

Kotlin · Jetpack Compose · MVVM + Clean-ish layering · Hilt · Room · Retrofit/OkHttp · kotlinx.serialization · CameraX · Gemini API · ElevenLabs TTS.

> **Build status (read this first):** this project could **not** be built by Gradle where it was written (no Android SDK and no access to
> Google/Maven repositories). **No APK exists yet.** What *was* verified is listed under "Verification". Open it in Android Studio, let Gradle
> sync, and fix any compile error that appears (send them to the developer/assistant; they are usually one-liners).
> Release signing is prepared (`keystore.properties`, `scripts/`) but nothing has been signed.

## Setup
1. Install **Android Studio** (Ladybug 2024.2 or newer) with JDK 17+ and Android SDK 35.
2. Open the `MAYA-AI` folder. Let Gradle sync (Gradle 8.10.2 wrapper, AGP 8.7.3, Kotlin 2.0.21).
3. Run on a real device (Android 8.0+, API 26+). Speech recognition and microphone are unreliable on emulators.
4. Command line: `./gradlew assembleDebug`, `./gradlew test`, `./gradlew lint` (Windows: `gradlew.bat …`).
   Debug APK: `app/build/outputs/apk/debug/app-debug.apk`.

## API configuration (inside the app → Settings icon → API Settings)
* **Gemini**: create a key at https://aistudio.google.com/apikey → paste → *Save* → *Test Connection*.
  Model is chosen automatically (newest available Flash model from the ListModels endpoint); you can pick another with *List models*.
* **ElevenLabs**: API key from your ElevenLabs account + a **Voice ID** (Voices → copy ID) → *Save* → *Test Voice*.
  The saved Voice ID is used for every spoken reply.
* Keys are encrypted with an Android Keystore AES-GCM key, masked in the UI, never logged, excluded from backups.
  Do not commit keys. A key inside any APK/app can be extracted from a rooted device; **for production put a backend proxy
  in front of Gemini/ElevenLabs** that holds the keys, authenticates users and rate-limits – the app would then call your proxy URL
  instead of the vendor endpoints (see `network/NetworkModule.kt`).

## Architecture (`app/src/main/java/com/mayaai/assistant`)
| Package | Role |
|---|---|
| `voice` | `VoiceEngine` state machine IDLE→LISTENING→PROCESSING→THINKING→SPEAKING→(LISTENING)/ERROR, audio focus, `SpeechOutput` (ElevenLabs, optional Android-TTS fallback) |
| `speech` | `SpeechRecognizerManager` (Android `SpeechRecognizer`, restarted per utterance) |
| `gemini`, `elevenlabs` | API service / request / response / repository / ViewModel |
| `commands`, `actions`, `contacts`, `calling`, `messaging`, `youtube` | Voice-command parser and executor using official Intents; confirmation for call/WhatsApp |
| `memory`, `database` | Room: conversation history (searchable) and separate long-term facts |
| `security` | Keystore-backed `SecureStore`, credentials repository, key masking |
| `vision`, `camera` | Gallery (Photo Picker) + CameraX analysis through Gemini |
| `ui` | Compose theme, components, 8 screens, navigation |

## Honest limitations
* **Listening only while the app is on screen.** There is no foreground service and **no wake-word detection**; saying "MAYA AI" only works inside an active conversation. The loop stops when the app goes to the background.
* The microphone is closed while MAYA AI speaks, so it cannot hear itself. `SpeechRecognizer` sessions are restarted after each utterance/timeout.
* **Calls** open the dialer for the confirmed number; you press call. **Incoming calls** cannot be answered by a normal app (default-dialer role required) – not implemented.
* **WhatsApp** opens the chat with the message prepared; **you must press Send**. MAYA AI says so.
* **YouTube** opens search results (app, or browser fallback); it does not auto-play.
* Wi-Fi / Bluetooth / volume commands open the system panel; Android blocks silent toggling.
* Continuous camera analysis is off by default, shows an "ACTIVE" banner and sends one frame every 10 s only while that screen is open.

## Verification performed (and not performed)
Done without an Android SDK:
* **Type-check:** all 56 non-UI Kotlin files (voice engine, repositories, ViewModels, DI module, commands, security, database…) compile with
  `kotlinc` 2.0.21 against the real Android API 34 `android.jar`, with *hand-written stubs* for Hilt, Room, Retrofit, OkHttp,
  kotlinx.serialization and CameraX. 0 errors. Stubs are written from memory, so correct use of those libraries' real APIs is **not** proven.
* **Unit tests:** 38 tests on the pure-Kotlin logic (command parser, confirmations, app/contact matching, masking, prompt, model picker,
  phone numbers, text cleaner) were compiled and run with a minimal JUnit stand-in: all pass.
* Gradle: `gradle clean assembleDebug --offline` parses the build scripts but stops at plugin resolution (no network) – expected.

**Not done:** Compose UI files (`ui/`, `MainActivity`) were checked only by reading and import/resource cross-checks, not compiled; Gradle sync;
`assembleDebug`; lint; Hilt/Room/KSP code generation; real Gemini/ElevenLabs calls; on-device tests of speech, camera, contacts, calling.

Signing a release: see `docs/` and `docs/MAYA_AI_Future_Update_Guide_Bengali.pdf`. Module documentation: `docs/ARCHITECTURE.md`.
