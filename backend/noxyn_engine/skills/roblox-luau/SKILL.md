---
name: roblox-luau
description: "Writes idiomatic, strictly typed Luau for Roblox with correct scheduling, lifecycle handling, and cleanup. Use whenever writing or reviewing Roblox scripts or ModuleScripts, using task scheduling, events and connections, CollectionService, or when code uses wait(), spawn(), tick(), or untyped globals."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Roblox & Games"
---

# Roblox Luau

## Core moves
- Start files with `--!strict`; annotate function signatures and exported types (`export type`). Use `unknown` plus a `typeof` check at boundaries instead of `any`.
- Fetch services once at the top: `game:GetService("Players")`. Never rely on `game.Players`.
- Scheduling: `task.spawn`, `task.defer`, `task.delay`, `task.wait`. Do not use `wait()`, `spawn()`, `delay()`.
- Prefer events over polling. If you must loop per frame, use `RunService.Heartbeat` and keep the body cheap.
- Set all properties first and `Parent` **last** when building instances. Do not pass a parent to `Instance.new`.
- Tag-driven behavior via `CollectionService` plus attributes for config beats hard-coded paths.
- Time: `os.clock()` for durations, `workspace:GetServerTimeNow()` for time shared across server and clients, `os.time()`/`DateTime` for wall clock. Avoid `tick()`.

## Gotchas
- `PlayerAdded` misses players already in the game when the script starts. Connect, then iterate `Players:GetPlayers()`, and make the handler idempotent (a `handled` set).
- A `ModuleScript` runs once per environment (server and client separately) and returns the same table to every `require`. Shared mutable module state leaks across callers; circular requires hang or error.
- Errors inside `task.spawn` or event handlers do not propagate to the caller; wrap with `xpcall(fn, debug.traceback)` where failure must be seen.
- Connections made per character or per player leak unless disconnected. `StarterCharacterScripts` and `ResetOnSpawn = true` GUIs re-run on every respawn and duplicate listeners if you connect to long-lived objects.
- On the client, replicated instances may not exist yet: `WaitForChild(name, timeout)` and handle the timeout. With `StreamingEnabled`, any instance outside the streamed radius can be nil.
- `typeof` (not `type`) for Roblox datatypes. Compare floats with a tolerance. Dictionaries with non-string keys or mixed array/dictionary tables break DataStores and remotes.
- `Humanoid` and `Animator`: load animations through the `Animator`, not `Humanoid:LoadAnimation`.

## Pattern: idempotent per-player setup with cleanup
```lua
--!strict
local Players = game:GetService("Players")
local handled: {[Player]: boolean} = {}
local cleanups: {[Player]: {() -> ()}} = {}

local function setup(player: Player)
	if handled[player] then return end
	handled[player] = true
	cleanups[player] = {}
	-- table.insert(cleanups[player], function() conn:Disconnect() end)
end

Players.PlayerAdded:Connect(setup)
for _, p in Players:GetPlayers() do task.spawn(setup, p) end

Players.PlayerRemoving:Connect(function(player)
	for _, fn in cleanups[player] or {} do fn() end
	cleanups[player], handled[player] = nil, nil
end)
```

## Verify
Run Studio's script analysis (no warnings under `--!strict`), or `luau-analyze` / `luau-lsp` in CI. Playtest respawn, rejoin, and player-leave paths for leaks (`Developer Console > Memory`).
