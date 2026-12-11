# NØXYN Agent Runtime v7.3

The runtime executes a real orchestration cycle:

1. Fable (`lead`) reads the task, repository index, Git status, and relevant saved memories and creates the plan.
2. Opus specialist roles run concurrently (bounded by `--max-workers`).
3. Fable (`integrator`) reconciles specialist outputs and writes one report.
4. Task metadata and the final summary are stored in `.noxyn/runtime.sqlite3` (SQLite WAL mode).

## Run

Anthropic:

```bash
export ANTHROPIC_API_KEY="..."
python scripts/agent_runtime.py --provider anthropic --task "Design and implement a secure Roblox inventory system"
```

Ollama:

```bash
ollama pull qwen2.5-coder:7b
python scripts/agent_runtime.py --provider ollama --task "Review this repository for reliability issues"
```

Choose specialists and concurrency:

```bash
python scripts/agent_runtime.py --provider anthropic --task "..." --specialists architect,builder,tester,security --max-workers 3
```

## Persistent memory

Task reports are saved under `.noxyn/`. Structured task state and summaries are stored in `.noxyn/runtime.sqlite3`.

```bash
python scripts/agent_runtime.py --memory-query "Roblox inventory"
```

## Guarded tools

The runtime can run only an exact argument-vector entry from `allowlisted_commands` in `noxyn.config.json`; it never invokes a shell:

```bash
python scripts/agent_runtime.py --run-check "git status --short"
```

Model-generated edits are not applied automatically. Save a reviewed unified diff inside the workspace, inspect it, then explicitly approve:

```bash
python scripts/agent_runtime.py --apply-patch .noxyn/proposed.patch --approve-write
```

The patch is checked with `git apply --check` before it is applied. Destructive actions, dependency installation, publishing, deployment, migrations, and credential changes remain approval-gated by policy.

## Honest execution boundaries

- Specialist calls are concurrent model requests, not autonomous background processes.
- Each model call receives repository status and a bounded file index, not the full repository contents.
- Model calls have no direct shell, browser, GitHub, or filesystem tools.
- File changes require a human-reviewed patch and explicit `--approve-write`.
- Command execution is limited to exact configured commands and runs without a shell.
- Local inference concurrency depends on the local model server's capacity; reduce `--max-workers` if memory is constrained.
