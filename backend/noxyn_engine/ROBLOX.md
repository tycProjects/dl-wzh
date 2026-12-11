# NØXYN Roblox Engineering Standard

Apply this file whenever the project uses Roblox Studio, Luau, Roblox services, remotes, UI, monetization or publishing.

## Required workflow
1. Inspect the existing place/project structure and scripts before proposing a new architecture.
2. Search the configured LihFolk Vault V2 before Roblox-specific non-trivial work.
3. Verify current and version-sensitive API details against official Roblox Creator Documentation.
4. Identify client/server boundaries and threat model before implementing networked features.
5. Implement typed modules with explicit ownership and lifecycle.
6. Test in Studio and, where applicable, on real target devices.
7. Audit security, performance, persistence and monetization before calling work complete.

## Luau standards
- Use `--!strict` where practical.
- Define exported types for module interfaces.
- Keep server-authoritative state on the server.
- Use `task` APIs rather than legacy `wait`, `spawn` and `delay`.
- Disconnect event connections and clean up instances/connections when owners are destroyed.
- Avoid unbounded loops, excessive allocations and per-frame work without a measured need.
- Prefer clear module boundaries and dependency injection over giant scripts.

## Client/server security
- Treat every RemoteEvent and RemoteFunction payload as hostile.
- Validate types, ranges, ownership, state transitions and rate limits on the server.
- Derive prices, rewards, damage, inventory changes and permissions from server-owned state.
- Make purchase and reward operations idempotent.
- Never trust a client-side UI state as proof of entitlement.
- Log suspicious events without leaking sensitive player data.

## Player data
- Design for retries, server shutdowns, session locks and partial failures.
- Use safe update patterns and explicit schema versions.
- Do not overwrite valid data with defaults after a failed read.
- Test migration, retry and recovery behavior.
- Verify current DataStore limits and semantics in official docs.

## UI and input
- Support touch, mouse, keyboard and gamepad when the game targets them.
- Prefer `GuiButton.Activated` for cross-input button activation.
- Respect safe areas, top bar insets, text scaling preferences and reduced motion.
- Use responsive constraints; avoid relying on one desktop viewport.
- Avoid tiny tap targets and colour-only status signals.
- Test on the smallest intended screen and a real phone before sign-off.

## Monetization
- Verify current Roblox policy and product information APIs before implementation.
- Show required odds and disclosures for paid randomized items.
- Never fabricate prices or rely on client-provided purchase results.
- Process receipts idempotently and persist grants safely.
- Do not implement manipulative or policy-violating purchase flows.

## Performance
- Profile before optimizing.
- Budget client memory, draw calls, physics, replication and network traffic.
- Pool only when measurements justify it.
- Avoid replicating high-frequency cosmetic state unnecessarily.
- Test on low-end mobile hardware where mobile is a target.

## Finish checklist
- [ ] Server owns all valuable state.
- [ ] Remote payloads are validated and rate-limited.
- [ ] Data persistence handles failure and retries.
- [ ] UI fits supported devices and input methods.
- [ ] Monetization rules and disclosures are verified.
- [ ] Performance has been profiled where relevant.
- [ ] Tests and Studio playtest evidence are reported.
