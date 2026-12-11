# NØXYN AI for Android — MVP 0.2.0

A native Kotlin + Jetpack Compose Android client connected to the **NØXYN v7.3 agent runtime** through a FastAPI backend. This release replaces the earlier persona-only prototype with an integrated multi-agent execution route.

## What is included

- Native Android chat interface with a custom dark NØXYN visual style.
- FABLE as the normal user-facing assistant, using the NØXYN Companion prompt.
- SOL, ASTRA, NEON and ARGON persona prompts from the v7.3 project.
- **Team Execution mode:** FABLE planning → six parallel Opus specialist calls → FABLE integration.
- Specialist set: architect, researcher, builder, tester, security and reviewer.
- Bounded concurrency (maximum four simultaneous specialist calls by default).
- SQLite conversation history plus the v7.3 runtime's SQLite task and memory store.
- Cloud provider support for Anthropic and OpenAI-compatible APIs.
- Native Ollama provider support for normal chat and Team Execution.
- Provider credentials remain on the backend and are never stored in the Android source.
- Agent directory, runtime health details and memory-recall API endpoints.

## Architecture

```text
NØXYN Android (Kotlin / Jetpack Compose)
        |
        | HTTPS JSON API
        v
FastAPI backend
        |-- /v1/chat          single selected persona
        |-- /v1/agent/run     real v7.3 multi-agent runtime
        |-- /v1/history       conversation history
        |-- /v1/agent/memory  runtime memory recall
        |
        v
Vendored NØXYN v7.3 runtime
        |-- FABLE lead planner
        |-- parallel Opus specialist workers
        |-- FABLE integrator
        |-- SQLite task + memory storage
        |
        v
Anthropic / OpenAI-compatible provider / Ollama
```

The runtime source is bundled under `backend/noxyn_engine/`. It contains the v7.3 runtime scripts, agent prompts, model profile documentation and `noxyn.config.json`. It is imported by the backend directly; it is not a separate service.

### Execution modes

**Chat mode** sends one message to the selected persona and maintains the backend conversation history. This is the efficient mode for ordinary questions.

**Team Execution mode** sends the task to the real v7.3 runtime. FABLE produces the plan, the configured specialist model runs the six specialist roles concurrently (up to four at once), and FABLE integrates the results. That is eight model calls per full team task (one lead, six specialists, one integrator), so use Chat mode for simple questions and expect Team Execution to use more provider quota. Team runs are saved in the runtime SQLite database and a Markdown report is generated inside `backend/noxyn_engine/.noxyn/`.

The specialist model calls are parallel requests to the configured provider. They are not separate operating-system processes or provider-native agent sessions. Model calls do not directly edit the repository or run arbitrary commands.

## Configure the backend

Use Python 3.11+ (the Docker image uses Python 3.12).

```bash
cd backend
python -m venv .venv
# Activate the virtual environment, then:
pip install -r requirements.txt
```

Set the environment variables in the backend host's secret manager or shell. Do not put API keys in Android code or share them in screenshots.

### Anthropic with separate FABLE and Opus profiles

```bash
export NOXYN_PROVIDER=anthropic
export NOXYN_BASE_URL=https://api.anthropic.com/v1
export NOXYN_API_KEY=YOUR_SERVER_SIDE_KEY
export NOXYN_FABLE_MODEL=YOUR_ACCOUNT_SUPPORTED_FABLE_MODEL_ID
export NOXYN_OPUS_MODEL=YOUR_ACCOUNT_SUPPORTED_OPUS_MODEL_ID
export NOXYN_TIMEOUT=240
export NOXYN_MAX_WORKERS=4
uvicorn main:app --host 0.0.0.0 --port 8000
```

The model IDs in the bundled v7.3 configuration are defaults from that project. Model access and IDs depend on the provider account; set the environment overrides to model IDs enabled for the backend account. Individual persona chats route FABLE to the FABLE profile and SOL / ASTRA / NEON / ARGON to the Opus profile. Team Execution uses the FABLE profile for planning and integration and the Opus profile for the six specialist calls. No live model call was made as part of building this source package.

### OpenAI-compatible provider

```bash
export NOXYN_PROVIDER=openai_compatible
export NOXYN_BASE_URL=https://api.openai.com/v1
export NOXYN_API_KEY=YOUR_SERVER_SIDE_KEY
export NOXYN_MODEL=YOUR_AVAILABLE_MODEL_ID
uvicorn main:app --host 0.0.0.0 --port 8000
```

For a local OpenAI-compatible endpoint, set `NOXYN_BASE_URL` to its `/v1` URL. A remote endpoint is rejected for Team Execution if a backend-side API key is missing. To use different models per agent, configure both `NOXYN_FABLE_MODEL` and `NOXYN_OPUS_MODEL` instead of the shared `NOXYN_MODEL` value.

### Native Ollama

```bash
export NOXYN_PROVIDER=ollama
export NOXYN_BASE_URL=http://127.0.0.1:11434
export NOXYN_MODEL=YOUR_INSTALLED_OLLAMA_MODEL
uvicorn main:app --host 0.0.0.0 --port 8000
```

The backend host must be able to reach Ollama. This is local inference on the backend host, **not on-device inference on the Android phone**. If the backend runs in Docker and Ollama runs on the host machine, `127.0.0.1` inside the container points to the container itself; use the appropriate host address or container network route.

## Verify the API

```bash
curl http://127.0.0.1:8000/health
curl http://127.0.0.1:8000/v1/agents
curl "http://127.0.0.1:8000/v1/agent/memory?query=Android%20app"
```

A completed Team Execution response includes a `task_id`; inspect its saved status and summary with `GET /v1/agent/tasks/{task_id}`.

Run a Team Execution task:

```bash
curl -X POST http://127.0.0.1:8000/v1/agent/run \
  -H 'Content-Type: application/json' \
  -d '{"message":"Design a secure notes app with offline support"}'
```

Run the backend tests:

```bash
cd backend
python -m unittest -v
```

## Build the Android app

Open this project root in Android Studio, allow Gradle sync, and run the `android` app configuration on an Android 8.0+ device or emulator. Toolchain versions are Android Gradle Plugin 8.7.3, Kotlin 2.0.21 and compile SDK 35.

The app's default backend URL (`http://10.0.2.2:8000`) is for the Android emulator. On a physical phone, set the backend URL in **Settings** to the backend computer's LAN IP or a deployed HTTPS URL. The phone and server must be able to reach each other.

This deliverable is Android source code, not a compiled APK. This build environment did not have Android SDK / Gradle configured, so an APK build could not be run here. A GitHub Actions workflow is included at `.github/workflows/build-android.yml`: push the project to a GitHub repository on its `main` branch (or manually run **Build NØXYN Android APK** from the Actions tab), then download the `noxyn-ai-android-debug` artifact after a successful run. The workflow also runs the backend tests. The workflow itself has not been executed in this environment.

## Important security and production gaps

- Deploy the API behind HTTPS. Cleartext HTTP is enabled in the Android manifest for local development; turn it off and add proper network security settings for production.
- Add user authentication, per-user authorization, rate limits and quotas before exposing the service publicly. Current history and runtime-memory endpoints are not user-authenticated and are intended for a private MVP deployment.
- Keep SQLite files on a persistent, access-controlled volume when using containers.
- Configure secrets only on the backend. Never put provider API keys in the Android app.
- The current runtime supports task memory and reports, but it does not give model calls arbitrary shell or file-editing access. Existing guarded patch and command workflows remain separate CLI features.
- Voice, image/document uploads, streaming token output, account sync, push notifications, native on-device model execution and live per-agent progress streaming are not included in this MVP.
