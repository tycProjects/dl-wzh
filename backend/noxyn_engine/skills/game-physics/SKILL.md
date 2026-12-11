---
name: game-physics
description: "Implements physics interactions with stable simulation and clear ownership. Use when working on collisions, forces, projectiles, vehicles, ragdolls, fixed timesteps, or jittery/unstable physics."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Roblox & Games"
---

# Game Physics

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Use a fixed timestep and interpolate rendering; avoid scaling mass or speed extremes that destabilize solvers.
- Decide authority (server vs client) for each physics object up front; test at low frame rates.

## Checklist
- [ ] Fixed/variable timestep.
- [ ] Units.
- [ ] Collision layers.
- [ ] Tunneling.
- [ ] Network authority.
- [ ] Solver cost.

## Common failure modes
- Frame-rate-dependent forces.
- Unstable impulses.
- Trusting client physics for rewards.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
