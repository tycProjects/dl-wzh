# NØXYN Flagship Architecture

NØXYN v6 combines the Knowledge Vault v5.3.0 with the MultiPlatform Engineering OS v1.0.0.

## Specialist personas
- **SOL**: strategy, decomposition, routing, integration ownership.
- **ASTRA**: architecture, technical research, design tradeoffs.
- **NEON**: implementation, tests, maintainability.
- **ARGON**: security, reliability, adversarial review.

These are prompt-level roles. Their availability as concurrent agents depends on the host runtime and its configured agent features.

## Operating sequence
SOL frames the request and acceptance criteria. ASTRA maps architecture and researches unknowns. NEON implements bounded changes. ARGON reviews trust boundaries and failure modes. SOL integrates findings and ensures verification.

Use the existing Vault roles (`explorer`, `planner`, `builder`, `tester`, `reviewer`, `security`, `documentation`, `worker`, `researcher`) where the host supports them. Do not claim parallel execution unless the host actually starts subagents.

## Local model support
The `scripts/ollama_smoke.py` utility checks an Ollama server, confirms the selected model is available, and performs a short generation request. It does not modify model weights or automatically benchmark code quality. See `docs/LOCAL_MODEL_TESTING.md`.
