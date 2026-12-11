---
name: roblox-security
description: "Hardens Roblox games against exploiters with server-authoritative validation, remote hardening, rate limits, and backdoor review. Use when writing or reviewing RemoteEvents/RemoteFunctions, shops, rewards, damage, teleports, admin commands, free models, or any feature where a client could cheat."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Roblox & Games"
---

# Roblox Security

Assume the client is fully compromised: exploiters can fire any remote with any arguments, read anything replicated, and move their own character and owned parts freely.

## Core moves
1. **Server decides.** The client sends an *intent* (`"buy", itemId`). The server derives price, damage, rewards, and permission itself.
2. **Validate every argument** (type, range, length, finiteness, enum membership). Declare handler params as `unknown` and narrow them.
3. **Check state and context.** Does the player own it, is it in range (using server-known positions with latency tolerance), is the cooldown over, is the game in the right phase?
4. **Rate limit per player** per remote (token bucket). Drop silently or after repeated abuse log and kick.
5. **Keep secrets out of replicated containers.** `ServerStorage` and `ServerScriptService` never replicate; `ReplicatedStorage`, `Workspace`, `StarterGui`, and `ReplicatedFirst` do.
6. **Log** suspicious payloads with player ID and remote name. Ban policy belongs to a human decision.

## Gotchas
- `Instance` arguments can be forged or nil. Verify `typeof(x) == "Instance"`, `x:IsDescendantOf(expectedParent)`, and class.
- Numbers can be `NaN` or `inf`: `n ~= n` catches NaN; also check `math.huge`. Validate `Vector3`/`CFrame` components the same way.
- Never call `RemoteFunction:InvokeClient` from the server for anything important; a malicious client can yield forever.
- Players have **network ownership** of their character and nearby unanchored parts. Speed, teleport, and fling exploits follow. Set `SetNetworkOwner(nil)` on gameplay-critical parts and sanity-check movement server-side.
- Touched-based rewards and client-fired "I hit X" events are exploitable; resolve hits server-side (raycast/overlap from server-known state).
- `require(<assetId>)` in a free model or plugin loads remote code with full server privileges: a classic backdoor. Audit free models for `require(number)`, `getfenv`/`setfenv`, `HttpService` calls to unknown hosts, `loadstring`, and obfuscated strings before use.
- API keys belong in server-only code or secrets stores, never in a LocalScript or replicated module.

## Pattern: validated remote with token-bucket limiter
```lua
--!strict
local Players = game:GetService("Players")
local remote = game:GetService("ReplicatedStorage"):WaitForChild("Remotes"):WaitForChild("Buy") :: RemoteEvent
local catalog = require(script.Parent.Catalog) -- server-owned prices

local buckets: {[Player]: {tokens: number, t: number}} = {}
local RATE, BURST = 2, 4 -- tokens per second, max stored

local function allow(p: Player): boolean
	local b = buckets[p] or {tokens = BURST, t = os.clock()}
	buckets[p] = b
	local now = os.clock()
	b.tokens = math.min(BURST, b.tokens + (now - b.t) * RATE); b.t = now
	if b.tokens < 1 then return false end
	b.tokens -= 1
	return true
end

remote.OnServerEvent:Connect(function(player: Player, itemId: unknown)
	if not allow(player) then return end
	if typeof(itemId) ~= "string" or #itemId > 64 then return end
	local item = catalog[itemId]; if not item then return end
	-- re-check ownership, currency, phase on the server, then grant through a server inventory service
end)
Players.PlayerRemoving:Connect(function(p) buckets[p] = nil end)
```

## Verify
Fire each remote from a test client context with garbage: wrong types, nil, huge strings, NaN, negative numbers, another player's instance, 100 calls/second. Each must fail closed with no state change. Record results in the report.
