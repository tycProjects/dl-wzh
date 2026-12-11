---
name: luau-debugging
description: "Diagnoses Roblox and Luau runtime issues by narrowing scope and inspecting real state: nil indexing, infinite yield, replication timing, duplicate listeners, silent handler errors. Use when a Roblox script errors, behaves differently on server vs client, only breaks after respawn, or output shows 'attempt to index nil' or 'Infinite yield possible'."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Roblox & Games"
---

# Luau Debugging

## Method
1. Read the exact error and stack (Output window; expand tracebacks). Note which side (server/client) printed it.
2. Reproduce minimally; decide whether it is deterministic. If intermittent, suspect timing: replication, streaming, respawn, race between `PlayerAdded` and character load.
3. Bisect with `print`/`warn` including `RunService:IsServer()` and the instance's `GetFullName()`, or use Studio breakpoints and the Watch window.
4. Fix the cause, not the symptom (adding `if x then` hides a lifecycle bug). Add a regression check.

## Frequent causes
- `attempt to index nil`: instance not replicated or streamed in yet, wrong parent, misspelled name, or `Players.LocalPlayer` used on the server. Use `WaitForChild` with timeout on the client.
- `Infinite yield possible`: waiting for something that never exists in that context (server-only object awaited by client, or a typo).
- `X is not a valid member of Y`: same family; check class, spelling, and which side owns it.
- Works once, breaks after respawn: a GUI with `ResetOnSpawn` or a character script re-registering listeners; stale references to the old character.
- Handler "does nothing": it errored earlier in the same thread, or an earlier handler yielded. Check the Output for the first error.
- Value is correct on server but wrong on client: not replicated (set on a client-only copy, or inside a server-only container).
- Duplicate effects: connected twice (script re-run, multiple modules connecting the same event).

## Tools
Output window, Studio debugger, `debug.traceback()`, `xpcall`, MicroProfiler (for timing), Developer Console (server logs, memory, network), Test > Clients and Servers for two-sided reproduction.

## Verify
Confirm the failure is gone in the scenario that triggered it plus respawn and rejoin, and state what you ran.
