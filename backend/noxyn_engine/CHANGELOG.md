# Changelog

## 7.2.0 — Fable Command / Opus Specialist Team
- Made the local agent runner model-aware: Fable handles primary roles (`companion`, `lead`) and Opus handles specialist roles by default.
- Added direct Anthropic Messages API support to the local team runner, including separate Fable and Opus model overrides via environment variables and adaptive-thinking effort profiles.
- Added an engineering lead stage to the default pipeline so Fable coordinates specialist outputs before review.
- Kept Ollama and OpenAI-compatible local endpoints available; explicit `--model` continues to override every role.
- Added model-routing and Anthropic request-shape tests. Live provider inference still requires user credentials and an accessible model ID.


## 7.1.0 — NØXYN Companion
- Added COMPANION as the default user-facing assistant role, with direct-help behavior, specialist routing, safety boundaries, and honest capability reporting.
- Added Claude Code, OpenCode, and portable role prompts plus a Companion setup guide.
- Promoted SOL, ASTRA, NEON, and ARGON to discoverable host-specific subagents with role-scoped tools.
- Updated agent validation to support multiple primary agents, verify flagship persona wrappers, and prohibit nested Agent delegation for subagents.
- Added a single-call COMPANION mode to the local model runner.
- Updated setup documentation and release metadata.
- Live inference against a real local model remains an external test.

## 6.0.0
- Merged Knowledge Vault v5.3.0 with MultiPlatform Engineering OS v1.0.0.
- Added SOL, ASTRA, NEON, and ARGON specialist role prompts for Claude Code, OpenCode, and portable persona docs.
- Added Opus Flagship workflow skill and architecture documentation.
- Added dependency-free Ollama connectivity and generation smoke test plus setup guide.
- Updated project version and local model profile example.
- Live Ollama inference remains an external test requiring a running local Ollama server and installed model.


## 5.3.0 (2026-12-11)
### Added
- Agent team: `lead` (Fable, runs as the session agent) plus two new subagents, `worker` and `researcher`. All three exist in `agents/`, `.claude/agents/`, and `.opencode/agents/`.
- `docs/AGENT_TEAM.md`: roster, why the lead is the main session, install steps, delegation rules, cost, checks, limits.
- `python noxyn.py agents` (also run by `doctor`): checks the three copies match, the model policy holds, subagents have explicit tools without Agent, and read-only roles cannot edit. Tested against nine deliberately broken copies.
- `fable` model profile (`claude-fable-5-2`, verify before use) and `agent_team` policy in `noxyn.config.json`. `info` and `INVENTORY.json` now count agents.
### Changed
- The seven existing `.claude/agents` roles now use `model: opus` with an `effort` setting; the builder gets an explicit tool list.
- README, AGENTS.md, CLAUDE.md, adapter READMEs, install docs, and model profiles point to the team.
### Not done
- No live run of the team and no agent evals. The `--agent` flag and the `effort` key are host features that were not verified against current docs.
- The supplied repository link could not be read; two uploaded prompt files were used for structure only and nothing was copied (see `docs/RESEARCH_NOTES.md`).

## 5.2.1 (2026-12-10)
- Eval runner: `--smoke` (one tiny call per model to validate key and model IDs), spend guard (over 60 paid calls needs `--yes`), `--trials N`, failed calls reported and excluded from scores, non-zero exit on failures.
- Documented a staged live-test procedure (`docs/MODEL_PROFILES.md`). Runner tested against a local mock API only; no live model results exist yet.

## 5.2.0 (2026-12-10)
### Added (informed by a vetted review of ECC, see docs/RESEARCH_NOTES.md)
- Seven deep skills: `agent-harness-security`, `context-engineering`, `tdd-workflow`, `verification-loop`, `search-first`, `agent-harness-design`, `session-learning`. Library is now **123 skills (41 deep)** with 21 more evals.
- `python noxyn.py audit [PATH] [--home] [--json] [--strict]`: read-only audit of hooks, MCP definitions, env overrides, permissions, instruction files, and skill scripts.
- Routing synonyms for the new skills.
### Changed
- `skill-vetting`: harness-surface audit step, hidden-content scan command, external-link guardrail; reworded so it no longer trips its own scanners.
- `prompt-injection-defense`: sanitize-before-privileged-read section. `multi-agent-orchestration`: worktrees and kill switch. `engineering-quality-bar`: links to gates.
### Verified against official docs
- `agent-harness-security` now reflects the official Claude Code permission and settings behavior (deny, ask, allow order; scopes; trust step; `disableBypassPermissionsMode`; MCP project approval; live settings reload) with the current rule syntax.
- Audit fix: the `dontAsk` permission mode is no longer flagged; only `bypassPermissions` is.
### Not done
- ECC's individual skill files were not read (site blocked automated access) and nothing from ECC was installed or executed.
- A link to a third-party "leaked system prompts" file was not read (page rendered no file text; raw access blocked) and nothing from it is used. See docs/RESEARCH_NOTES.md.

## 5.1.0 (2026-12-10)
### Skills
- Rebuilt the library: **116 skills** (34 deep, 82 standard). Deep skills have worked patterns, gotchas, and verification steps.
- Every description rewritten in third person with explicit "Use when" triggers.
- Standard-tier boilerplate removed; concrete gotchas added to 77 skills.
- New skills: `roblox-engineering` (merged from the NØXYN Roblox plugin, with Studio MCP tool map), `engineering-quality-bar`, `skill-authoring`, `skill-vetting`.
- Fixed Roblox guidance gaps: receipts, DataStore shutdown/failure behavior, remote hardening, backdoor review.
### Quality and measurement
- `evals/`: 34 skills x 3 scenarios; `scripts/run_evals.py` (baseline vs skill, multi-model, optional grading, OpenAI-compatible providers).
- `scripts/validate_skills.py`: spec and best-practice linter plus heuristic security scan.
- `docs/MODEL_PROFILES.md`, `docs/RESEARCH_NOTES.md`.
### Tooling
- `noxyn.py`: weighted routing over all skills; new `lint`, `evals`, `sync`, `index`, `manifest`; `verify` detects unlisted files; more secret patterns.
- `.claude/agents` and `.opencode/agents` now have valid frontmatter, tool scoping, and real role prompts.
- Adapter docs corrected and extended.
- `noxyn.config.json`: version 5.1.0, `model_profiles`, `quality_gate`.
### Known limits
- No live model evaluations were run in this build.
- Standard-tier skills are checklists plus gotchas, not full guides.

## 5.0.0
Initial Ultimate release (112 template-based skills, 22 handbooks, 10 playbooks, 12 templates, CLI).


## 7.0.0 — Developer Platform
- Added sequential local-model engineering team runner for Ollama and OpenAI-compatible endpoints.
- Added specialist engineering role definitions and team handoff contract.
- Added local model selection, privacy, evaluation, and hardware guidance.
- Added repository governance, contribution and security policies, GitHub issue/PR templates, and CI workflow.
- Added dependency-free unit tests for the local team runner.
- Clarified that role prompts are not independent model instances and the runner does not execute generated code.

## 7.3.0 - Agent Runtime

- Added Fable-led orchestration with bounded parallel Opus specialist calls and Fable integration.
- Added persistent SQLite task history and relevance-based memory recall.
- Added repository context collection (Git status and source-file index).
- Added exact-argv allowlisted command execution without a shell.
- Added Git patch validation and explicit approval before workspace writes.
- Added runtime task reports, specialist failure tracking, and unit tests.
- Model calls remain advisory and cannot directly edit files or execute commands.
