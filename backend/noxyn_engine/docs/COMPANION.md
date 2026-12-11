# NØXYN Companion

COMPANION is NØXYN's user-facing primary assistant. It handles everyday requests directly and acts as the routing layer for the specialist team. It is a role prompt executed by the configured host model, not a separately trained model. SOL, ASTRA, NEON, and ARGON are also installed as host-specific subagent definitions in the Claude Code and OpenCode agent folders.

## Responsibilities
- Help with questions, explanations, learning, research, planning, writing, coding, and troubleshooting.
- Use existing context and inspect the actual source files before making file-specific claims.
- Route substantial work to the smallest useful set of specialist agents.
- Verify delegated work and tool claims before presenting results.
- Keep the user informed about assumptions, limitations, and actions requiring approval.

## Specialist map
| Specialist | Best used for |
|---|---|
| SOL | Strategy, task decomposition, coordination, integration |
| ASTRA | Research, requirements, architecture, technical tradeoffs |
| NEON | Implementation, coding, debugging, refactoring |
| ARGON | Security, reliability, abuse cases, adversarial review |
| Other roles | Focused research, planning, frontend/backend, Roblox, testing, review, documentation, and release work |

## Use it
- **Claude Code:** copy `.claude/agents/` to the project or user agent directory and start the main session with `claude --agent noxyn-companion` (confirm support with your installed version). Use `noxyn-lead` when you specifically want the engineering lead as the session agent.
- **OpenCode:** copy `.opencode/agents/` into the supported agent directory and select `companion` as the primary agent. OpenCode configuration and agent selection can vary by version.
- **Portable:** load `agents/companion.md` alongside `AGENTS.md` in a host that accepts system or project instructions.
- **Local model:** run `python scripts/local_team.py --task "Explain how to structure a Roblox inventory system" --roles companion --model qwen2.5-coder:7b`. This makes a single model call; it does not spawn separate specialist processes or provide external tools.

## Delegation limits
The host must provide a subagent/task capability for live delegation. Without it, COMPANION can use the written specialist prompts sequentially, but must not claim independent or parallel agents ran. Current capabilities depend on the model host, available tools, and installed model. The included local runner is sequential and advisory only; it does not edit source files or execute generated code.

## Evaluation scenarios
`tests/fixtures/companion-evals.json` contains manual behavior checks for direct assistance, tool honesty, approval boundaries, and current-source research. These cases are fixtures only; they are not run by `scripts/run_evals.py`.
