# MAYA AI – module guide

Single Gradle module `:app`, package `com.mayaai.assistant`. Layers: **UI (Compose) → ViewModel → engine/repository → Android/HTTP**.
Dependency injection: Hilt. Classes with `@Inject constructor` are wired automatically; plain classes (repositories,
database, HTTP services) are provided in `di/AppModule.kt`.

| Package | Responsibility | Key files |
|---|---|---|
| `/` | App entry | `MayaApplication` (`@HiltAndroidApp`), `MainActivity` (hosts Compose; stops the voice loop in `onStop`) |
| `di` | Hilt providers | `AppModule` – SecureStore, Credentials, AppSettings, Room DB, OkHttp, Retrofit services, repositories |
| `network` | Shared HTTP + error model | `NetworkModule` (OkHttp/Retrofit, no logging interceptor on purpose), `MayaError` (every user-facing error: English `uiMessage`, Hinglish `spokenMessage`), `ApiResult`, `ApiErrorClassifier` (HTTP code → `MayaError`), `NetworkMonitor`, `MayaException` |
| `gemini` | Gemini REST (`v1beta`, header `x-goog-api-key`) | `GeminiApiService`, `GeminiRequest/Response`, `GeminiRepository` (chat, image, test, list models, retries), `PromptBuilder` (system prompt + user-approved facts), `ModelSelector`, `GeminiViewModel` |
| `elevenlabs` | ElevenLabs TTS | `ElevenLabsApiService` (`POST /v1/text-to-speech/{voiceId}`), `ElevenLabsRepository` (writes mp3 to cache), `AudioPlayer` (MediaPlayer, pause/stop), `AndroidTtsFallback`, `ElevenLabsViewModel` |
| `security` | Secrets | `SecureStore` (AES-256-GCM key in Android Keystore), `CredentialsRepository` (separate entries for Gemini key, ElevenLabs key, Voice ID; detects corrupted data), `Masking` |
| `settings` | Non-secret prefs | `AppSettings` (model, language, memory on/off, fallback voice, country code), `SettingsViewModel` |
| `speech` | Microphone | `SpeechRecognizerManager` – new `SpeechRecognizer` per utterance (restart strategy) |
| `voice` | **Voice engine** | `VoiceEngine` state machine IDLE→LISTENING→PROCESSING→THINKING→SPEAKING→(LISTENING)/ERROR; mic closed while speaking; `SpeechOutput`, `AudioFocusHelper`, `VoiceState`, `VoiceViewModel` |
| `commands` | Voice commands | `CommandParser` (pure rules, EN/Hinglish/Hindi/Bangla), `CommandExecutor` (validates + runs via Intents), `ConfirmationParser` (yes/no, choice), `CommandOutcome`/`PendingAction` |
| `actions`, `contacts`, `calling`, `messaging`, `youtube` | Android integrations | `AppLauncher`+`AppNameMatcher`, `SystemActions` (settings-panel whitelist), `ContactsRepository`+`ContactAliases`, `CallManager` (ACTION_CALL only after confirmation, else DIAL), `WhatsAppMessenger` (wa.me link), `SmsMessenger`, `YouTubeLauncher` (search results only) |
| `database`, `memory` | Room | `Entities`, `Daos`, `MayaDatabase` (v1). `MemoryRepository`: conversation history (toggleable) and separate long-term facts (explicit only) |
| `vision`, `camera` | Images | `ImageUtils` (EXIF, resize, JPEG), `CameraCapture` (CameraX), `VisionViewModel` |
| `ui` | Compose | `theme`, `components` (AiCore, GlassCard…), `navigation/MayaNavHost`, 8 screens in `screens` |
| `utils` | Helpers | `PermissionChecker`, `PhoneNumberNormalizer`, `TextCleaner` |

## Data flow of one voice turn
mic → `SpeechRecognizerManager` → `VoiceEngine.processUtterance` → `CommandParser.parse`
→ (command) `CommandExecutor` → outcome → spoken reply; or (chat) `GeminiRepository.chat` → `SpeechOutput` (ElevenLabs → `AudioPlayer`) → listen again.
Sensitive actions (call, WhatsApp, SMS) always go through a `PendingAction` that needs a spoken or tapped confirmation.

## Where to change things
* New voice command: add a `CommandType`/field in `CommandTypes.kt`, a recogniser in `CommandParser`, a branch in `CommandExecutor.execute`, a unit test in `src/test`.
* New screen: composable in `ui/screens`, route in `ui/navigation/MayaNavHost.kt`, entry on `HomeScreen`.
* New setting: field in `SettingsSnapshot` + setter in `AppSettings`, control in `ApiSettingsScreen`.
* New DB column/table: change `Entities.kt`, raise `MayaDatabase.version` and add a `Migration` (see Bengali guide) – never wipe user data.
* New error: add a subclass in `network/MayaError.kt` (both messages).
