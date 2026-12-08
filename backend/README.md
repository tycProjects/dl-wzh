# HOANG SUB backend

FastAPI backend for the Android app. Provider API keys are stored only in the server environment.

## Run with Docker

1. Copy `.env.example` to `.env`.
2. Set a unique `APP_API_TOKEN` (not the example placeholder).
3. Set `OPENAI_API_KEY` for translation.
4. Optionally set `ELEVENLABS_API_KEY` + `ELEVENLABS_DEFAULT_VOICE_ID`.
5. Optionally set `VBEE_APP_ID`, `VBEE_TOKEN`, and `VBEE_DEFAULT_VOICE` from your Vbee API app.
6. Run `docker compose up --build -d`.
7. Put the service behind HTTPS before connecting from outside a trusted LAN.

## API routes

- `POST /api/upload` — upload a video or audio file, returns `file_id`.
- `POST /api/transcribe/{file_id}` — faster-whisper transcription; optional `?language=en`.
- `POST /api/translate` — translate cue JSON with an OpenAI-compatible Chat Completions provider.
- `POST /api/tts` — ElevenLabs or Vbee TTS, returns `audio_id`.
- `GET /api/audio/{audio_id}.mp3` and `.wav` — download generated speech; WAV is converted using FFmpeg.
- `POST /api/render` — render MP4 using translated cue TTS or an imported full narration `audio_id`.
- `GET /api/video/{video_id}.mp4` — download rendered MP4.
- `POST /api/export-srt` — export SRT.

## Vbee notes

Create an API application in https://studio.vbee.vn/apps and obtain App ID + token. The adapter uses the synchronous TTS endpoint and is intended for short subtitle-sized text. Confirm your account's enabled API product, voice code and quota. The public Vbee docs describe both synchronous and asynchronous TTS; batch/async workflow is not yet implemented here.

## Limitations

The renderer overlays dubbed audio and lowers the original track to the selected volume. It does not separate dialogue from music/effects. Long jobs currently run synchronously; add a task queue, progress polling, persistent project records, retention cleanup, resumable uploads, quotas and multi-user auth before public release.
