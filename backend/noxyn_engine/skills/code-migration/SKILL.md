---
name: code-migration
description: "Moves code or data between APIs, frameworks, languages, or schemas with controlled risk. Use when upgrading major versions, replacing a library, porting a codebase, or running a phased cutover with rollback."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Engineering Practice"
---

# Code Migration

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Migrate in reversible phases (dual-run, shadow, canary); keep an automated comparison between old and new behavior.
- Freeze unrelated changes during cutover; write the rollback plan before starting.

## Checklist
- [ ] Inventory.
- [ ] Compatibility matrix.
- [ ] Adapters.
- [ ] Dual-run.
- [ ] Data migration.
- [ ] Validation.
- [ ] Rollback.
- [ ] Deprecation plan.

## Common failure modes
- Big-bang rewrite.
- No backfill verification.
- Deleting old path too early.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
