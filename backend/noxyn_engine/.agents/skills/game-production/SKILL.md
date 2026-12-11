---
name: game-production
description: "Coordinates game scope, milestones, content, quality, and release readiness. Use when planning a game project, cutting scope, scheduling milestones, triaging bugs, or preparing a launch."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Roblox & Games"
---

# Game Production

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Cut scope early; define a vertical slice; track risks weekly; set a bug triage policy and a ship checklist.

## Checklist
- [ ] Vertical slice.
- [ ] Dependency map.
- [ ] Content pipeline.
- [ ] Risk register.
- [ ] Playtest.
- [ ] Platform matrix.
- [ ] Rollback.

## Common failure modes
- Feature creep.
- No playable slice.
- Late integration.
- Unclear asset ownership.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
