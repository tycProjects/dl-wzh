---
name: roblox-performance
description: "Finds and fixes Roblox performance problems with MicroProfiler, Developer Console, streaming, part/physics budgets, and Parallel Luau. Use when a game lags, drops frames on mobile, has memory growth, high ping from replication, long load times, or before shipping a content-heavy place."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Roblox & Games"
---

# Roblox Performance

**Measure first.** Open the MicroProfiler (Studio: Ctrl+F6) and the Developer Console (F9) before changing anything; fix the largest measured cost.

## Core moves
- Script cost: no per-frame work that can be event-driven; cache `FindFirstChild` results; avoid `GetDescendants()` in hot paths; spread heavy work across frames with `task.wait()` budgets.
- Spatial queries: `workspace:Raycast`, `GetPartBoundsInBox/Radius` with `RaycastParams`/`OverlapParams` filters, not loops over all parts.
- Parts and physics: anchor static geometry; turn off `CanCollide`/`CanQuery`/`CanTouch` on decorative parts; use simple `CollisionFidelity` (Box/Hull); set `Massless` where appropriate; limit unanchored parts.
- Content: enable `StreamingEnabled` for large worlds; keep mesh/triangle counts and texture sizes proportionate to target devices; cap particle counts and light counts.
- Pool short-lived objects (projectiles, hit effects) when profiling shows allocation churn.
- Parallel Luau (`Actor`, `task.desynchronize()`/`task.synchronize()`) for pure computation such as pathing scores or procedural generation; not for code that touches many instances.
- Network: see `roblox-networking` (batching, deltas, unreliable events).

## Gotchas
- Memory leaks usually mean undisconnected connections, tables keyed by Instances/Players never cleared, or cloned instances never destroyed.
- `Debris:AddItem` is fine for simple cleanup; for effects tied to gameplay, own the lifecycle yourself.
- Test on a real low-end phone; Studio on a desktop hides most problems.

## Verify
Record before/after: server heartbeat time, client frame time (MicroProfiler), script activity, memory, network KB/s. Report numbers, not impressions.
