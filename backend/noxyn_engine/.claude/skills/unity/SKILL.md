---
name: unity
description: "Builds Unity projects with explicit scene, asset, and performance boundaries. Use when writing C# MonoBehaviours, ScriptableObjects, prefabs, addressables, physics, or profiling Unity games."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Roblox & Games"
---

# Unity

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Cache `GetComponent`/`Find` results; never call them in `Update`. Avoid per-frame allocations (GC spikes).
- Physics in `FixedUpdate`; pool frequently spawned objects; keep data in ScriptableObjects; profile on target hardware.

## Checklist
- [ ] Script lifecycle.
- [ ] Serialization.
- [ ] Prefab ownership.
- [ ] Pooling.
- [ ] Build targets.
- [ ] Profiling.
- [ ] Input system.

## Common failure modes
- Heavy work in update.
- Uncontrolled scene coupling.
- Runtime allocations.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
