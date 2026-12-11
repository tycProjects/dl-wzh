# Changelog

## 0.2.0
- Integrated the NØXYN Developer Platform v7.3 runtime into the FastAPI backend.
- Added Team Execution endpoint using FABLE planning, parallel specialist model calls and FABLE integration.
- Bundled v7.3 agent prompts, personas, runtime scripts, model profiles and configuration.
- Added runtime status, agent directory and memory recall endpoints.
- Added native Ollama chat support and hardened remote compatible-provider checks for Team Execution.
- Updated Android client with Team Execution toggle, run metadata, new-chat action and longer request timeouts.
- Expanded backend tests for orchestration routing, persona prompts, Ollama, history and provider security.

## 0.1.0
- Initial Android Compose client and FastAPI backend.
- Added FABLE, SOL, ASTRA, NEON and ARGON selectable personas.
- Added OpenAI-compatible and Anthropic server-side provider adapters.
- Added backend SQLite conversation history and health endpoint.
