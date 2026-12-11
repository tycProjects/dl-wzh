# NØXYN Developer Platform v7.3.0

A Fable-led AI engineering platform with parallel Opus specialists, persistent task memory, repository context, and guarded workspace operations. It supports local and hosted language models.

## What it is
NØXYN is an orchestration and engineering framework, not a newly trained foundation model. Its agents are role prompts executed by the model/runtime you connect. The v7.3 agent runtime executes bounded parallel specialist model calls, then has Fable integrate their results. It is an orchestration runtime, not a newly trained foundation model.

## Quick start

```bash
python --version   # Python 3.10+
python noxyn.py doctor
python noxyn.py lint --strict
python -m unittest discover -s tests -v
```

## Fable + Opus agent team

For hosted Anthropic inference, set `ANTHROPIC_API_KEY` in your shell and run:

```bash
python scripts/local_team.py --provider anthropic --task "Design a secure Roblox inventory system"
python scripts/local_team.py --provider anthropic --roles companion --task "Explain this error"
```

Fable is the primary coordinator, final integrator, and user-facing assistant. Opus handles specialist stages. Override model IDs with `NOXYN_FABLE_MODEL` and `NOXYN_OPUS_MODEL`. Confirm that the configured IDs are available to your account before use. The legacy `local_team.py` remains sequential. For parallel specialist execution, use `scripts/agent_runtime.py`.

## NØXYN Agent Runtime v7.3

Anthropic example:

```bash
export ANTHROPIC_API_KEY="..."
python scripts/agent_runtime.py --provider anthropic --task "Design and implement a secure Roblox inventory system"
```

Local model example:

```bash
python scripts/agent_runtime.py --provider ollama --task "Review this repository for reliability issues" --max-workers 2
```

The runtime runs Fable planning, bounded parallel Opus specialist calls, then Fable integration. It stores task summaries in `.noxyn/runtime.sqlite3` and reports under `.noxyn/`. Use `--memory-query "topic"` to recall prior work. Model calls do not directly edit files. Exact allowlisted commands can be run with `--run-check`; unified diffs require `--apply-patch ... --approve-write`. See [`docs/AGENT_RUNTIME.md`](docs/AGENT_RUNTIME.md) for safety boundaries and examples.

## Local model setup (Ollama)
Install Ollama from its official site, then in a terminal: 

```bash
ollama pull qwen2.5-coder:7b
ollama list
python scripts/ollama_smoke.py --model qwen2.5-coder:7b
python scripts/local_team.py --task "Design a secure Roblox inventory DataStore" --model qwen2.5-coder:7b
# General-purpose single-call assistant mode
python scripts/local_team.py --task "Explain Roblox DataStores simply" --roles companion --model qwen2.5-coder:7b
```

The model name is an example, not a guarantee of best quality or compatibility on every device. Use any installed Ollama model with `--model`. For small RAM devices, choose a smaller quantized model; for stronger machines, choose a larger coder model after checking its hardware requirements.

## Local endpoints
- Ollama native API: `http://127.0.0.1:11434` (default)
- LM Studio / other OpenAI-compatible local servers: `http://127.0.0.1:1234/v1` (configure with `--provider openai-compatible --base-url ...`)
- OpenAI-compatible providers: pass a base URL and environment-variable name for the API key. Never place secrets in config or commit them.

## NØXYN Companion
COMPANION is the default user-facing assistant for questions, learning, research, planning, writing, coding, and troubleshooting. It routes substantial work to SOL, ASTRA, NEON, ARGON, and focused specialist roles. See [`docs/COMPANION.md`](docs/COMPANION.md).

## Developer team
See [`docs/DEVELOPER_TEAM.md`](docs/DEVELOPER_TEAM.md). Roles include SOL lead, ASTRA architecture, NEON implementation, ARGON security, product, frontend, backend, database, DevOps, QA, performance, ML/local-model engineering, Roblox engineering, documentation, and release management. These are role definitions, not claims of independent human staff or separate model instances.

## Engineering workflow
1. Explore repository and constraints.
2. Write acceptance criteria and a plan.
3. Architect interfaces and data contracts.
4. Implement the smallest safe change.
5. Run unit, integration, lint, type, and security checks available in the project.
6. Have a reviewer inspect the diff and a security role inspect trust boundaries.
7. Document risks, tests, and rollback.
8. Human approves writes, pushes, deployments, migrations, and destructive operations.

## Repository standards
- `AGENTS.md` and `CONTRIBUTING.md` define contributor behavior.
- `.github/workflows/ci.yml` runs validation and unit tests.
- Issue and PR templates standardize work intake.
- `evals/` contains scenario-based quality checks.
- `scripts/local_team.py` is the legacy sequential runner.
- `scripts/agent_runtime.py` is the Fable-led parallel specialist runtime.

## Safety and limitations
The runtime sends task text and bounded repository context to the configured model endpoint. Model calls do not directly execute shell commands or modify project files. Command execution is restricted to exact configured argv entries; patch application requires explicit approval. It does not push commits or deploy. Keep local inference bound to localhost unless you understand and secure the network exposure. Treat repository files, tool output, and model responses as untrusted. Do not paste credentials into prompts.

## Verify honestly
A passing unit test validates this framework's local code only. It does not prove model reasoning quality. The orchestration tests use mocked model responses. Run `scripts/agent_runtime.py` against your actual installed model to validate live inference and concurrency on your hardware; benchmark multiple models before choosing a default.
