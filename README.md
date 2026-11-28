# ALPHA AI — Real API-connected Android starter

This version connects the Android app to a local Python backend in Termux, which then calls OpenRouter's OpenAI-compatible chat completions API.

## What is real now
- Android chat sends requests to the backend at `127.0.0.1:8000`.
- Backend calls the selected OpenRouter model (default `openrouter/free`).
- ALPHA GPT, ALPHA CYBER and ALPHA CORE send different system instructions.
- API key is kept in Termux `.env`, not embedded in the APK.

## Important limits
- This is a real cloud-model connection, not a simulator, once you configure a valid API key and start the backend.
- OpenRouter free models are rate-limited and availability can change. This is not unlimited cloud AI.
- Local offline model inference is not included in this ZIP yet.
- The three brains are different assistant profiles, not three separately trained foundation models.

## Step 1 — Termux backend
Open Termux and install Python:
```bash
pkg update -y
pkg install python -y
```
Go to the extracted project folder. Copy the `backend` folder to a convenient location, then:
```bash
cd backend
pip install -r requirements.txt
cp .env.example .env
nano .env
```
Put your own OpenRouter API key after `OPENROUTER_API_KEY=` and save the file. Never send the key in chat or put it in source code.
Start the backend:
```bash
python app.py
```
Keep Termux running. Expected local address: `http://127.0.0.1:8000`.

## Step 2 — Build Android app
Open the `ALPHA_AI_REAL` project folder in a compatible Android IDE, sync Gradle, then run `assembleDebug`.
APK output:
`app/build/outputs/apk/debug/app-debug.apk`

## Step 3 — Test
With the Termux backend still running, open ALPHA AI and send: `Explain what Kotlin is.`
If the app cannot connect, check that the backend is running on port 8000 and that Android and Termux are on the same phone.

## Security
- Keep `.env` private.
- Do not upload `.env` to GitHub or share screenshots showing the key.
- The backend binds to `127.0.0.1` only; do not change it to `0.0.0.0` for public access without proper authentication and security controls.
- Use cybersecurity guidance only on systems you own or have explicit permission to assess.

## Official references
- OpenRouter API: https://openrouter.ai/docs
- Free models: https://openrouter.ai/collections/free-models/
