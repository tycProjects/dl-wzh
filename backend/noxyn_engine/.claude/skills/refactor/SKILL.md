---
name: refactor
description: "Improves structure while preserving observable behavior. Use when cleaning up code, splitting large functions or modules, removing duplication, or preparing code for a feature without changing behavior."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Engineering Practice"
---

# Refactor

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Add characterization tests first; change structure in small steps with the build green at each step.
- Never mix refactors with behavior changes in one commit.
- Stop when the original goal is met; do not chase unrelated cleanup.

## Checklist
- [ ] Baseline tests.
- [ ] Small steps.
- [ ] Behavior contract.
- [ ] Dependency map.
- [ ] Migration plan.
- [ ] Diff scope.
- [ ] Rollback.

## Common failure modes
- Mixing refactor and feature changes.
- Large rewrites.
- Changing semantics unintentionally.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
