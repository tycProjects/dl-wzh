#!/usr/bin/env python3
"""Small, dependency-free Ollama connectivity and generation smoke test."""
import argparse
import json
import os
import sys
import urllib.error
import urllib.request

def request_json(url, payload=None, timeout=45):
    data = None if payload is None else json.dumps(payload).encode("utf-8")
    req = urllib.request.Request(url, data=data, headers={"Content-Type":"application/json"} if data else {})
    with urllib.request.urlopen(req, timeout=timeout) as response:
        raw = response.read().decode("utf-8", "replace")
        return json.loads(raw) if raw else {}

def main():
    ap = argparse.ArgumentParser(description="Test a local Ollama model")
    ap.add_argument("--host", default=os.getenv("OLLAMA_HOST", "http://127.0.0.1:11434"))
    ap.add_argument("--model", default=os.getenv("OLLAMA_MODEL", "qwen2.5-coder:7b"))
    ap.add_argument("--prompt", default="Reply with exactly: NOXYN_LOCAL_MODEL_OK")
    ap.add_argument("--timeout", type=int, default=90)
    args = ap.parse_args()
    host = args.host.rstrip("/")
    print(f"[1/3] Checking Ollama at {host}")
    try:
        tags = request_json(host + "/api/tags", timeout=args.timeout)
    except Exception as exc:
        print(f"FAIL: Cannot reach Ollama: {exc}", file=sys.stderr)
        print("Start Ollama and ensure its API is reachable from this device.", file=sys.stderr)
        return 2
    models = [m.get("name", "") for m in tags.get("models", [])]
    print("[2/3] Available models:", ", ".join(models) if models else "(none)")
    if args.model not in models:
        # Ollama may report a model with a :latest tag; require an exact installed name.
        print(f"FAIL: model '{args.model}' is not installed. Pull it first or pass --model with an installed name.", file=sys.stderr)
        return 3
    print(f"[3/3] Sending generation request to {args.model}")
    try:
        result = request_json(host + "/api/generate", {
            "model": args.model,
            "prompt": args.prompt,
            "stream": False,
            "options": {"temperature": 0, "num_predict": 64}
        }, timeout=args.timeout)
    except Exception as exc:
        print(f"FAIL: Generation request failed: {exc}", file=sys.stderr)
        return 4
    response = (result.get("response") or "").strip()
    if not response:
        print("FAIL: Model returned an empty response.", file=sys.stderr)
        return 5
    print("PASS: Model generated a response.")
    print("Response:", response)
    print("Model:", result.get("model", args.model))
    print("Duration (ns):", result.get("total_duration", "not reported"))
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
