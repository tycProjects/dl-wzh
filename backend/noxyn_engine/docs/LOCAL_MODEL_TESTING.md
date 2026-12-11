# Local model testing with Ollama

This is a real connectivity and generation smoke test, not a benchmark. It proves that the selected local model can be reached and return text. It does not prove that the model can reliably complete complex engineering tasks.

## 1. Install and start Ollama
Install Ollama from its official distribution for your operating system. Start the Ollama service and confirm its API is reachable at `http://127.0.0.1:11434`.

## 2. Pull a coding model
Example:
```bash
ollama pull qwen2.5-coder:7b
ollama list
```
Use a model that fits available RAM/VRAM. The example is a default, not a requirement.

## 3. Run the smoke test
From the NØXYN project root:
```bash
python scripts/ollama_smoke.py --model qwen2.5-coder:7b
```
If Ollama runs on another device or port:
```bash
python scripts/ollama_smoke.py --host http://192.168.1.20:11434 --model qwen2.5-coder:7b
```
Replace the host with the actual reachable address of your Ollama server. Do not expose Ollama to the public internet.

## 4. Run the NØXYN validation suite
```bash
python noxyn.py lint --strict
python noxyn.py agents
python noxyn.py verify
python noxyn.py route "debug Roblox DataStore security issue"
python noxyn.py doctor
```

## 5. Optional OpenAI-compatible clients
Ollama also exposes an OpenAI-compatible API in supported versions. Configure the host application's base URL and API key according to that application's own documentation. A local Ollama endpoint is not the same as a hosted OpenAI API and may not support every provider feature.

## Troubleshooting
- Connection refused: start Ollama or use the correct host and port.
- Model missing: run `ollama list`, then pass the exact model name shown.
- Timeout: choose a smaller model, increase `--timeout`, or allow more time for initial loading.
- Remote host unreachable: verify same network, firewall rules, and bind address. Do not disable firewall protections broadly.
