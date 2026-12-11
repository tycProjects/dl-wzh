---
name: agent-harness-design
description: "Chooses the right surface for each agent capability (skill, subagent, hook, rule, command, or MCP server) and designs installs that are portable, small, and reversible. Use when building or reorganizing an agent toolkit, plugin, or skill pack; deciding whether something should be a hook or a skill; adding MCP servers; or debugging duplicated, conflicting, or bloated agent configuration."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.2.0"
  tier: deep
  domain: "AI & Agents"
---

# Agent Harness Design

## Pick the surface
| Need | Use |
|---|---|
| On-demand procedure or domain knowledge | **Skill** (loads only when relevant) |
| Scoped worker with its own context and tool limits | **Subagent** |
| Deterministic enforcement outside the model (block a command, run a formatter, record a log) | **Hook** |
| Short always-true standards | **Rule / instruction file** (AGENTS.md, CLAUDE.md) |
| A memorable entry point | **Command**: a thin wrapper that calls a skill |
| Access to a live external system | **MCP server**, or a CLI/REST wrapper skill when that is simpler |

Put each fact in one place and generate the rest (the vault's `python noxyn.py sync` copies `skills/` into host folders).

## Principles
- **Always-loaded costs every turn.** Keep rules short; make procedures skills (see `context-engineering`).
- **Deterministic beats instructed.** If a rule must never be broken (never push to main, never touch `.env`), enforce it with a hook or permission, not a sentence.
- **Hooks must be fast, idempotent, local, and fail safe.** No network calls, no hidden side effects, clear output, a way to disable them.
- **Fewer connectors.** Each MCP server adds tool schemas, credentials, and attack surface. Pin versions, scope tokens, and prefer a small wrapper for simple REST/CLI needs (see `mcp-integration`).
- **Installs must be reversible.** One install path per host; record which files you own; provide `doctor` (check), `repair`, and `uninstall --dry-run`; never overwrite user-owned files.
- **Be honest about parity.** Document what each host supports; do not imply a hook works where only instructions load.
- **Test the harness:** lint skills, run evals, audit config (`agent-harness-security`).

## Gotchas
- Stacking install methods (plugin plus manual copy) duplicates skills and runs hooks twice.
- Copying plugin hooks into user settings as well as the plugin causes double execution.
- Commands that duplicate skill logic drift apart; keep them thin.
- Discovery paths differ per host and version; check current docs before documenting them.
- Language and framework rule packs for stacks you do not use still cost context.
- Hooks that exit non-zero can block work in surprising ways; decide intentionally what blocks.

## Verify
Fresh machine test: install, run doctor, use one skill, uninstall, and confirm nothing user-owned changed.
