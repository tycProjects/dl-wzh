---
name: react
description: "Builds React interfaces with predictable state, component boundaries, and effects. Use when writing React components, hooks, effects, context, performance memoization, or debugging re-renders and stale closures."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Web & Frontend"
---

# React

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Effects synchronize with external systems; derive values during render instead of copying props to state via effects.
- Use stable IDs as `key`, not array indexes, for reorderable lists. Never mutate state.
- Stale closures: list real dependencies, use functional updates (`setN(n => n + 1)`), and clean up subscriptions, timers, and in-flight fetches.
- Unstable object/function props defeat memoization; measure before adding `useMemo`/`useCallback`.

## Checklist
- [ ] State ownership.
- [ ] Stable keys.
- [ ] Effect cleanup.
- [ ] Memoization evidence.
- [ ] Loading states.
- [ ] Accessible semantics.

## Common failure modes
- Derived state duplication.
- Effects for calculations.
- Unstable keys.
- Premature memoization.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
