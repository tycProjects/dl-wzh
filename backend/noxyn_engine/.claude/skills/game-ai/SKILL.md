---
name: game-ai
description: "Builds game agents and NPC behaviors that are testable and legible. Use when implementing pathfinding, behavior trees, state machines, utility AI, enemy logic, or tuning NPC difficulty."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Roblox & Games"
---

# Game Ai

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Prefer simple, debuggable structures (state machines, behavior trees, utility scores) and expose AI state for debugging.
- Budget AI computation per frame and stagger updates; make difficulty tunable by data.

## Checklist
- [ ] Behavior tree/state machine.
- [ ] Perception bounds.
- [ ] Deterministic tests.
- [ ] Nav failure.
- [ ] Fairness.
- [ ] Performance.

## Common failure modes
- Per-frame global searches.
- Impossible reactions.
- Unbounded pathfinding.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
