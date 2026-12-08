# HOANG SUB — Android app + AI backend

HOANG SUB is a native Android project (Kotlin + Jetpack Compose) backed by a self-hosted FastAPI service. It is a private single-user alpha source package, not a verified release APK.

## What is wired in this source

### Android
- Dark Material 3 interface and four navigation tabs.
- Select a video from Android storage and upload it to the backend.
- Run faster-whisper transcription from the selected video.
- Import/edit/export SRT; edit cue text and start/end timestamps; normalize line breaks; find/replace all; merge with previous cue; split cue.
- Translate subtitle cues through an OpenAI-compatible Chat Completions endpoint.
- AI Voice Studio: ElevenLabs or Vbee TTS, generate a preview, play it, save MP3 or WAV.
- Import MP3/WAV narration from CapCut and upload it for mixing with a video.
- Render MP4 with translated speech aligned to subtitle start timestamps; adjust source/dub volume; save MP4 through Android's document picker.
- Backend URL and app token stored using AndroidX encrypted preferences. Provider keys stay on the backend.

### Backend
- Authenticated upload endpoint for video and audio.
- faster-whisper speech recognition.
- OpenAI-compatible subtitle translation endpoint.
- ElevenLabs TTS endpoint.
- Vbee synchronous TTS adapter (`POST /v1/tts`, `mode=sync`).
- MP3 and WAV download; WAV is converted with FFmpeg.
- FFmpeg MP4 render, subtitle-time-aligned generated TTS or imported full-length narration, and source/dub volume mix.
- SRT export endpoint.

## Important limitations (do not mistake this alpha for a finished commercial release)

- The Android project has **not** been built or installed in this environment. Android SDK/Gradle are not available here, and there is no Gradle wrapper in the archive. Open it in Android Studio, sync Gradle and fix any environment-specific build errors before distributing.
- Vbee credentials, available voice codes, account quota and API entitlement must be supplied by the owner. The Vbee adapter follows the current synchronous API shape; test it with the actual App ID/token and voice code from your Vbee account. For long text or batch production, add the Vbee asynchronous batch workflow.
- Background music/effects are not separated from original dialogue. The renderer only mixes the original audio at the selected volume. Lowering original volume also lowers music/effects. Speech-only replacement requires a source-separation model and additional GPU/CPU resources.
- Imported CapCut audio is overlaid as one complete audio track with an adjustable start offset in the backend API. Per-segment imported-audio editing/timeline is not yet exposed in the app.
- Video rendering and Whisper run synchronously. Large videos may exceed a small server's memory, CPU or HTTP timeout. A production version needs a background job queue, progress polling, resumable uploads, project database, cleanup/retention policy, per-user authentication, quotas and rate limiting.
- No production APK, Play Store signing, backend hosting, API account, or API key is included.

## Build the Android app

Requirements: Android Studio with JDK 17, Android SDK 35, internet access for Gradle dependencies.

1. Extract this ZIP.
2. Open the `hoang-sub` folder in Android Studio.
3. Allow Gradle sync to download dependencies.
4. Select **Build > Build APK(s)**.
5. Android Studio should create the debug APK under `app/build/outputs/apk/debug/` if the build succeeds.
6. For personal use, install that APK on Android 10+ and configure the backend URL and app token in Settings.

The current package uses `applicationId=com.hoangsub.app`, portrait orientation, minSdk 29 and targetSdk 35.

## Deploy the backend

A Linux VPS or your own computer/server with Docker is required. The Android phone alone is not a suitable always-on Whisper/FFmpeg server.

1. Install Docker Engine + Docker Compose on the server.
2. Open `backend/` and copy `.env.example` to `.env`.
3. Generate a unique app token, for example `openssl rand -hex 32`, and set `APP_API_TOKEN`.
4. Add `OPENAI_API_KEY` for translation.
5. Add `ELEVENLABS_API_KEY` and `ELEVENLABS_DEFAULT_VOICE_ID` if using ElevenLabs.
6. Add `VBEE_APP_ID`, `VBEE_TOKEN`, and `VBEE_DEFAULT_VOICE` if using Vbee. Create the API app in https://studio.vbee.vn/apps and obtain the credentials there.
7. Start it with `docker compose up --build -d`.
8. Verify `https://YOUR_DOMAIN/health` after placing the service behind HTTPS (Caddy/Nginx/reverse proxy). Do not expose plain HTTP on the public Internet.
9. In the app's Settings, enter the HTTPS base URL (no `/` at the end) and the same `APP_API_TOKEN`, then test connection.

### Environment variables

See `backend/.env.example`. Never send provider API keys in chat or put them in Android source. Keep `.env` private and out of Git. `APP_API_TOKEN` is a private single-user gate for this alpha, not production-grade multi-user authentication.

## Main API routes

- `GET /health`
- `POST /api/upload`
- `POST /api/transcribe/{file_id}`
- `POST /api/translate`
- `POST /api/tts`
- `GET /api/audio/{audio_id}.mp3`
- `GET /api/audio/{audio_id}.wav`
- `POST /api/render`
- `GET /api/video/{video_id}.mp4`
- `POST /api/export-srt`

## Quick troubleshooting

- `503 Backend is not secured`: set a unique `APP_API_TOKEN` in backend `.env` and restart.
- `503 Translation provider is not configured`: set `OPENAI_API_KEY`.
- `503 Configure ELEVENLABS...`: set the ElevenLabs key and a valid voice ID.
- Vbee 401/400: verify App ID, Bearer token, voice code, quota and the Vbee API product enabled for your account. The synchronous endpoint is for short text; long segments should be split or sent through Vbee batch TTS.
- Whisper is slow on CPU: use a server with more RAM/CPU or configure a supported GPU deployment; the first run downloads the model.
- Render fails: confirm the server has enough disk space and FFmpeg is installed (the Docker image installs FFmpeg).
