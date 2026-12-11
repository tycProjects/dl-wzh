---
name: roblox-testing
description: "Tests Roblox systems deterministically across server and client boundaries with Studio multi-client sessions, latency simulation, unit tests, static analysis, and exploit-focused cases. Use when adding tests, verifying a feature before release, setting up CI for a Roblox project, or reproducing multiplayer bugs."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Roblox & Games"
---

# Roblox Testing

## Layers
1. **Static:** `luau-analyze`/`luau-lsp` on `--!strict` code, `selene` for lint, `StyLua` for format. Run in CI against the Rojo project.
2. **Unit:** keep game logic in pure ModuleScripts (no `game` access) so it runs under Jest-Lua (TestEZ is legacy) or a standalone Luau runtime such as Lune. Inject clock and random so tests are deterministic.
3. **Integration in Studio:** Test tab > Clients and Servers with 2+ players; use incoming/outgoing replication lag to simulate latency. Run playtests for join, respawn, leave, rejoin, and server shutdown.
4. **Exploit tests:** from a client context, fire each remote with malformed, extreme, and rapid inputs; expect no state change (see `roblox-security`).
5. **Device:** UI in Studio's device emulator and at least one real low-end phone.

## Gotchas
- Behavior that passes solo often fails with two clients (replication timing, ownership). Always run the multi-client case for networked features.
- Tests that call `task.wait()` for fixed times are flaky; wait on events/conditions with timeouts.
- DataStore tests must target a test universe or key prefix.
- With Studio MCP, `execute_luau` in the `Client` or `Server` datamodel can drive assertions; ask approval before mutating.

## Verify
A feature is done when its tests exist, pass, and you can state which layers ran. Report untested layers explicitly.
