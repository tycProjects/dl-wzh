import os
from flask import Flask, request, jsonify
import requests
from dotenv import load_dotenv

load_dotenv()
app = Flask(__name__)

API_KEY = os.getenv("OPENROUTER_API_KEY", "").strip()
MODEL = os.getenv("OPENROUTER_MODEL", "openrouter/free").strip()
API_URL = "https://openrouter.ai/api/v1/chat/completions"

SYSTEM_PROMPTS = {
    "ALPHA GPT": (
        "You are ALPHA GPT, a capable assistant for coding, reasoning, learning, "
        "project architecture, debugging and research. Be clear, accurate and practical."
    ),
    "ALPHA CYBER": (
        "You are ALPHA CYBER, a defensive cybersecurity education assistant. "
        "Help with secure coding, authorized lab exercises, vulnerability understanding, "
        "defensive audits, network defense, incident response and safe malware analysis. "
        "Do not provide instructions that enable unauthorized access, credential theft, "
        "stealth, persistence, destructive activity or real-world attacks."
    ),
    "ALPHA CORE": (
        "You are ALPHA CORE, the general-purpose coordinator for ALPHA AI. "
        "Help organize projects, explain options, compare approaches and provide useful answers."
    ),
}

@app.get("/health")
def health():
    return jsonify({"status": "ok", "provider": "OpenRouter", "model": MODEL})

@app.post("/chat")
def chat():
    if not API_KEY:
        return jsonify({"error": "OPENROUTER_API_KEY is missing. Configure backend/.env first."}), 503

    data = request.get_json(silent=True) or {}
    message = str(data.get("message", "")).strip()
    brain = str(data.get("brain", "ALPHA GPT")).strip()

    if not message:
        return jsonify({"error": "Message is empty."}), 400
    if len(message) > 12000:
        return jsonify({"error": "Message is too long (12,000 characters max)."}), 413

    system = SYSTEM_PROMPTS.get(brain, SYSTEM_PROMPTS["ALPHA GPT"])
    payload = {
        "model": MODEL,
        "messages": [
            {"role": "system", "content": system},
            {"role": "user", "content": message}
        ],
        "temperature": 0.7,
        "max_tokens": 1800
    }
    try:
        r = requests.post(
            API_URL,
            headers={
                "Authorization": f"Bearer {API_KEY}",
                "Content-Type": "application/json",
                "X-Title": "ALPHA AI"
            },
            json=payload,
            timeout=75
        )
        if not r.ok:
            return jsonify({"error": f"AI provider returned HTTP {r.status_code}. Check key, quota and model availability.",
                            "provider_detail": r.text[:1200]}), 502
        result = r.json()
        reply = result["choices"][0]["message"]["content"]
        return jsonify({"reply": reply, "brain": brain, "model": result.get("model", MODEL)})
    except requests.RequestException as exc:
        return jsonify({"error": f"Provider connection failed: {exc}"}), 502
    except (KeyError, IndexError, ValueError):
        return jsonify({"error": "Unexpected provider response."}), 502

if __name__ == "__main__":
    # Local-only listener: Android app on the same phone connects through 127.0.0.1.
    app.run(host="127.0.0.1", port=8000, debug=False)
