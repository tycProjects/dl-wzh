# Local Model Engineering

## Supported connection patterns
1. **Ollama native** — uses `/api/chat`; no Python dependencies required.
2. **OpenAI-compatible server** — works with local servers such as LM Studio when their chat-completions endpoint is enabled.
3. **Hosted compatible endpoint** — optional; supply the key through an environment variable, never a committed file.

## Choosing a model
Do not select by parameter count alone. Evaluate coding correctness, tool-call support (if the host uses tools), context handling, latency, memory use, and license. Quantization lowers memory requirements but may reduce quality. Keep model IDs configurable because catalog names and availability change.

## Hardware tiers
- **Low-memory / phone-connected:** use a small quantized model on a separate local computer or LAN host when the phone cannot run it comfortably.
- **Consumer laptop:** start with a 3B–8B class quantized coder model if memory permits.
- **Workstation:** compare larger 14B+ coder/reasoning models with adequate RAM/VRAM.
These are rough planning bands, not hardware guarantees. Check each model's actual memory requirements.

## Setup
```bash
ollama pull qwen2.5-coder:7b
python scripts/ollama_smoke.py --model qwen2.5-coder:7b
python scripts/local_team.py --task "Review this API design for auth and data validation" --model qwen2.5-coder:7b
```

## Hosted Fable coordinator + Opus specialists (Anthropic)

```bash
# Set this in your shell; do not put the key in project files.
export ANTHROPIC_API_KEY="your-key"
python scripts/local_team.py --provider anthropic \
  --task "Plan, implement, test, and security-review a Roblox inventory system"

# Direct user-facing assistant mode (Fable only)
python scripts/local_team.py --provider anthropic --roles companion \
  --task "Explain Roblox DataStores in simple terms"
```

Primary roles (`lead`, `companion`) and the final `integrator` stage resolve to the `fable` profile. Specialist roles resolve to `opus`. Override model IDs with `NOXYN_FABLE_MODEL` and `NOXYN_OPUS_MODEL`; `--model` overrides all roles. Confirm the model IDs and account access before live calls. Each stage is a paid API request, executed sequentially by this advisory runner.

## OpenAI-compatible local server
```bash
python scripts/local_team.py \
  --provider openai-compatible \
  --base-url http://127.0.0.1:1234/v1 \
  --model <model-id> \
  --task "Plan tests for this repository"
```

## Evaluation protocol
- Use the same task set, prompt budget, temperature, and context for each candidate.
- Run at least 3 trials for non-deterministic tasks.
- Grade with executable tests wherever possible; use human review for architecture and security.
- Record model name, quantization, hardware, latency, tokens, failures, and score.
- Do not claim a model is better based on one prompt or an LLM grader alone.

## Network and privacy
Bind inference servers to loopback by default. If using a LAN host, use a trusted private network and firewall rules. Never expose an unauthenticated inference endpoint to the public internet.
