---
name: roblox-datastores
description: "Persists Roblox player and world data without loss or duplication using UpdateAsync, bounded retries, session locking, schema versions, and safe shutdown saves. Use when saving or loading player data, inventories, currency, leaderboards (OrderedDataStore), or debugging lost or duplicated data."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Roblox & Games"
---

# Roblox DataStores

## Core moves
- Use `UpdateAsync` for read-modify-write. `SetAsync` overwrites blindly and loses concurrent changes.
- Wrap every call in `pcall`; retry a bounded number of times with exponential backoff plus jitter; check `DataStoreService:GetRequestBudgetForRequestType` before bursts.
- **Never overwrite a good save with defaults.** If load fails after retries, either keep the player out of saving (flag "no-save" and tell them) or kick with a clear message.
- One record per player, schema-versioned (`_v = 3`), with idempotent migration functions applied on load.
- Save on `PlayerRemoving`, on a jittered autosave interval, and in `game:BindToClose` (the server only gets a short shutdown window, so save in parallel and keep data small).
- Prevent duplication across servers with session locking: a lock field with server `JobId` and timestamp, or a maintained community library (ProfileService/ProfileStore class). Verify the library is still maintained before adopting it.

## Gotchas
- Values must be serializable: no `Instance`, `Vector3`, `CFrame`, `Color3`, functions, NaN/inf, mixed array+dictionary tables, or non-string dictionary keys. Convert explicitly.
- Limits (key length, value size, request rates) change; read the current Creator Docs table instead of trusting memory. Stay far under size limits and split large inventories.
- `GetAsync` can return cached data (a few seconds), so do not use it to detect another server's just-written change. Use `UpdateAsync` for locks.
- Studio needs "Enable Studio Access to API Services"; use a separate test place or key prefix so tests never touch live data.
- `OrderedDataStore` stores integers only: good for leaderboards, not for profiles.
- Purchases: record `PurchaseId` in the same durable store to make receipt handling idempotent (see `roblox-monetization`).

## Pattern: bounded retry
```lua
--!strict
local function withRetry<T>(fn: () -> T, attempts: number): (boolean, T | string)
	local lastErr = "unknown"
	for i = 1, attempts do
		local ok, result = pcall(fn)
		if ok then return true, result end
		lastErr = tostring(result)
		task.wait(math.min(2 ^ i, 16) + math.random())
	end
	return false, lastErr
end
```

## Verify
Test: join/leave/rejoin; two servers racing on one key; simulated failure (force `pcall` to error) leaves existing data intact; shutdown mid-session saves; migration from v(N-1) fixtures; budget exhaustion degrades gracefully.
