# Agent Team: Companion front desk, SOL/ASTRA/NEON/ARGON specialists

COMPANION is the everyday user-facing primary agent. It answers routine requests directly and routes substantial work to the smallest useful set of specialists. For engineering-heavy work, `lead` remains an alternate primary coordinator that owns planning, delegation, integration, and verification. Primary agents use the configured lead model; specialist subagents use the configured subagent model. The bundled local runner remains sequential, but now routes primary roles to Fable and specialist roles to Opus when using the Anthropic provider.

## Roster
| Role group | Agents | Model | Purpose |
|---|---|---|---|
| User-facing primary | `companion` | fable | Everyday help and routing to specialists |
| Engineering primary | `lead` | fable | Engineering planning, delegation, integration, and verification |
| Product and design | `product_manager`, `frontend` | opus | Requirements, UX, accessibility, and frontend work |
| Architecture and platforms | `architect`, `backend`, `database`, `devops`, `ml_engineer`, `roblox_engineer`, `performance` | opus | Technical design and specialist implementation |
| Delivery and quality | `planner`, `builder`, `worker`, `tester`, `reviewer`, `code_reviewer`, `security`, `release_manager`, `documentation` | opus | Planning, implementation, testing, review, security, and release |
| Discovery | `explorer`, `researcher` | opus | Repository exploration and evidence-based research |

The separate flagship persona prompts are SOL (orchestration), ASTRA (architecture and research), NEON (implementation), and ARGON (security and reliability). In Claude Code, these specialist agents use the configured Opus model; Fable remains the session-level primary model.
Prompts live in `agents/` (plain role prompts), `.claude/agents/` (Claude Code), and `.opencode/agents/` (OpenCode). For the standard role prompts, the three copies must stay identical below the title; `python noxyn.py agents` checks that. The model policy lives in `noxyn.config.json` under `agent_team`. COMPANION setup and routing details are in [`COMPANION.md`](COMPANION.md).

## Why the lead is the main session
A subagent is started by the session agent and does not start subagents of its own (verify in your host's current docs). So the lead cannot be one of the subagents. Run `claude --agent noxyn-companion` for the everyday assistant or `claude --agent noxyn-lead` for engineering orchestration (check `claude --help` for your version). The selected primary agent can delegate to configured subagent roles when the host exposes that capability. None of them has the Agent tool, which is what keeps delegation one level deep.

## Fable + Opus local runner

Set `ANTHROPIC_API_KEY` in your shell, then run the default engineering pipeline:

```bash
python scripts/local_team.py --provider anthropic --task "Design and test a secure Roblox inventory system"
```

The opening `lead` and final `integrator` stages use the configured Fable model. Planner, architect, builder, tester, security, and reviewer stages use the configured Opus model. For a direct everyday assistant response:

```bash
python scripts/local_team.py --provider anthropic --roles companion --task "Explain this error"
```

Override model IDs without editing the ZIP using `NOXYN_FABLE_MODEL` and `NOXYN_OPUS_MODEL`. The config defaults are aliases/model IDs and must be confirmed against the model access and API version available to your account. The runner is sequential and advisory: it does not spawn independent concurrent agents, inspect your project, edit files, or run tests. For true tool-using subagents, use a supported host such as Claude Code and start a Fable primary agent; its specialist definitions are configured for Opus.

## Install
- **Claude Code:** copy `.claude/agents/` to `<project>/.claude/agents/` or `~/.claude/agents/`, run `/agents` to confirm, then start `noxyn-companion` for everyday help or `noxyn-lead` for engineering-focused sessions.
- **OpenCode:** copy `.opencode/agents/`. `companion` and `lead` are `mode: primary`; specialist roles are `mode: subagent`. Model IDs are provider-specific there, so add `model: <provider>/<model-id>` to each file yourself.
- **Other hosts:** load `AGENTS.md` and `agents/companion.md` for everyday help, or `agents/lead.md` for engineering orchestration. Run specialist role prompts one after another when native delegation is unavailable.
- If you do not have Fable access, set `model: opus` in both primary agent frontmatters and set `lead_model` to `opus` in `noxyn.config.json`; the validator then still passes.

## How the lead delegates
- **Delegate:** broad reading across many files, independent work that can run in parallel, and reviews that must not inherit the lead's conclusions (give the reviewer the spec and the diff).
- **Do not delegate:** a lookup whose target you already know, an edit you can finish in a few tool calls, or anything you would then redo yourself.
- **Brief:** use `templates/AGENT_TASK.md`. A subagent knows only its brief, so include what is already ruled out and which `SKILL.md` files to read.
- **Limits:** one writer per file set, separate worktrees for parallel writers, at most four subagents at once.
- **Trust:** a subagent's report is a claim. The lead rereads the diff and reruns the checks before integrating.

Example brief:

```
Objective: find every caller of parseConfig() and say which ones pass untrusted input.
Known: src/config.ts defines it; tests/config.test.ts already covers the happy path.
Read: skills/application-security/SKILL.md
Allowed paths: src/, tests/. Forbidden: everything else. Edits: none.
Done when: list of callers as path:line, each marked trusted/untrusted with one-line reason.
```

## Cost
Each subagent starts from the brief alone, and multi-agent runs can use many times the tokens of one agent. The lead should work alone unless breadth, parallelism, or independence pays for that. Check current model pricing in the provider's docs before choosing the split.

## Checks
- `python noxyn.py agents` (also run by `doctor`): all three copies exist and match, names and models follow the team policy, subagents have an explicit tool list without Agent, read-only roles have no edit tools, and the untrusted-data and no-unverified-claims rules are present in every role.
- `tests/fixtures/companion-evals.json` contains manual scenarios for evaluating Companion behavior. It is not wired into the skill-evaluation runner. For a team benchmark, run the same fixed tasks with and without delegation, then compare success, steps, and cost (`skills/agent-evaluation`).

## Honest limits
- The team has not been run against a live model. Everything above was checked statically.
- `model`, `effort`, and the `--agent` flag are host features. If your version ignores one, nothing breaks, but the setting does nothing. Verify in current docs.
- Fable access and its safeguards depend on your account. Opus subagents are not Fable; the vault cannot make one model match another (`docs/MODEL_PROFILES.md`).

## Provenance
The shape (one selected primary agent on the strongest model, specialist subagents on a second model, the brief as their only context, reports that the coordinator verifies) follows how Claude Code teams are commonly described. The prompt text is original. Two prompt dumps and a repository link were supplied while building this; their authenticity is unverified and no wording from them is bundled (see `docs/RESEARCH_NOTES.md` and `DECISIONS.md`).
