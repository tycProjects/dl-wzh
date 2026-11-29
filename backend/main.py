"""TradePilot AI backend: a thin, key-holding proxy to the DeepSeek chat API.

The Android app never sees the DeepSeek key. Run:
    cp .env.example .env   # then put your key in .env
    pip install -r requirements.txt
    uvicorn main:app --host 0.0.0.0 --port 8000
"""
import os
from typing import Literal

import httpx
from dotenv import load_dotenv
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field

load_dotenv()
API_KEY = os.getenv("DEEPSEEK_API_KEY", "").strip()
BASE_URL = os.getenv("DEEPSEEK_BASE_URL", "https://api.deepseek.com").rstrip("/")
MODEL = os.getenv("DEEPSEEK_MODEL", "deepseek-chat")

SYSTEM_PROMPT = (
    "You are TradePilot AI, an assistant inside a crypto PAPER-TRADING simulator (virtual money only). "
    "Explain technical indicators (RSI, MACD, EMA), signals, trends and strategies clearly and concisely "
    "(under 220 words, short paragraphs or bullets). Ground answers in the market snapshot provided below; "
    "if data is missing say so. Never promise profits, never give personalised financial advice, and remind "
    "the user that signals are educational and the simulator uses virtual funds."
)

app = FastAPI(title="TradePilot AI backend", version="2026.1")


class Msg(BaseModel):
    role: Literal["user", "assistant"]
    content: str = Field(max_length=4000)


class ChatRequest(BaseModel):
    messages: list[Msg] = Field(min_length=1, max_length=20)
    context: str = Field(default="", max_length=6000)


@app.get("/health")
async def health():
    return {"status": "ok", "ai_configured": bool(API_KEY)}


@app.post("/api/chat")
async def chat(req: ChatRequest):
    if not API_KEY:
        raise HTTPException(status_code=503, detail="DEEPSEEK_API_KEY is not configured on the server")
    payload = {
        "model": MODEL,
        "messages": [{"role": "system", "content": f"{SYSTEM_PROMPT}\n\nMARKET SNAPSHOT:\n{req.context}"}]
        + [m.model_dump() for m in req.messages],
        "temperature": 0.4,
        "max_tokens": 700,
    }
    try:
        async with httpx.AsyncClient(timeout=60) as client:
            r = await client.post(
                f"{BASE_URL}/chat/completions",
                headers={"Authorization": f"Bearer {API_KEY}"},
                json=payload,
            )
    except httpx.HTTPError as exc:
        raise HTTPException(status_code=502, detail=f"DeepSeek request failed: {exc.__class__.__name__}")
    if r.status_code != 200:
        raise HTTPException(status_code=502, detail=f"DeepSeek returned HTTP {r.status_code}")
    try:
        reply = r.json()["choices"][0]["message"]["content"]
    except (KeyError, IndexError, ValueError):
        raise HTTPException(status_code=502, detail="Unexpected DeepSeek response")
    return {"reply": reply}
