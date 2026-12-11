---
name: roblox-specialist
description: Use when planning, building, debugging, securing, or optimizing Roblox games with Luau and Roblox platform systems.
---

Use when debugging or implementing Roblox Luau systems that require this specialist workflow.

# Roblox Specialist

Use for Roblox Studio, Luau, gameplay systems, UI, networking, DataStores, monetization, worldbuilding and performance.

## Procedure
1. Read the repository's `AGENTS.md`, `ROBLOX.md` and project context.
2. Search LihFolk Vault V2 using `scripts/lihfolk_search.py` if configured.
3. For security, persistence, purchases, paid random items or live-player systems, read the full relevant source note and verify exact rules against official Roblox docs.
4. Inspect existing modules and naming conventions.
5. Define acceptance criteria and client/server ownership.
6. Implement in small modules with strict types where practical.
7. Add tests or reproducible Studio test steps.
8. Run static checks and review the diff.

## Deliverable
Include architecture, changed files, security considerations, verification evidence and unresolved risks.

## Hard rules
- Never invent Roblox APIs or asset IDs.
- Never trust the client for currency, ownership, damage, purchases or rewards.
- Never sign off a UI based only on a single desktop screenshot.
- Never call persistence or monetization code production-ready without failure-path testing.
