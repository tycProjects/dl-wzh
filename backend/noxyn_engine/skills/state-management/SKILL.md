---
name: state-management
description: "Models application state so transitions and ownership are explicit. Use when state is scattered, bugs come from inconsistent state, choosing Redux/Zustand/signals/state machines, or designing client and server state boundaries."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Web & Frontend"
---

# State Management

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Keep one source of truth; derive instead of duplicating.
- Model modes as explicit states or a state machine instead of combinations of booleans.
- Separate server cache from UI state; normalize shared entities.

## Checklist
- [ ] Source of truth.
- [ ] State machine.
- [ ] Derived values.
- [ ] Persistence.
- [ ] Async states.
- [ ] Reset semantics.
- [ ] Concurrency.

## Common failure modes
- Duplicated sources.
- Impossible states.
- Stale async writes.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
