---
name: unreal-engine
description: "Builds Unreal projects with clear gameplay framework, asset, and profiling practices. Use when working with Blueprints, C++ gameplay classes, replication, GAS, or Unreal Insights profiling."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Roblox & Games"
---

# Unreal Engine

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Check authority before gameplay changes in replicated code; mark references with UPROPERTY so GC sees them.
- Prefer events and timers over Tick; profile with Unreal Insights.

## Checklist
- [ ] Actor lifecycle.
- [ ] Replication.
- [ ] Blueprint/c++.
- [ ] Asset references.
- [ ] Tick cost.
- [ ] Profiling.
- [ ] Packaging.

## Common failure modes
- Every actor ticking.
- Replicated state without ownership.
- Hard asset coupling.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
