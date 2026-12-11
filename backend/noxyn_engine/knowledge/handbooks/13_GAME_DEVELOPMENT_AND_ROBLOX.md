# Game Development and Roblox Engineering

## Game loop and player experience

Define the core loop: player action, system response, feedback, reward, and next goal. Onboard players gradually. Test with real players and observe confusion, pacing, session length, and drop-off. Avoid equating retention with fun or using manipulative pressure as a design shortcut.

## Server authority

The server owns valuable state: currency, inventory, item ownership, purchases, damage, progression, trade settlement, and privileged actions. The client requests actions; the server validates identity, permissions, range, cooldown, state, and economic rules before applying them.

## Remote communication

Assume RemoteEvent and RemoteFunction arguments can be forged. Validate type, bounds, ownership, rate, and context. Never accept client-reported price, reward, damage, or admin status as authoritative. Limit payload size and avoid sending private information to clients that do not need it.

## Persistence

Use safe update patterns, retry budgets, schema versions, session ownership where needed, and graceful failure UI. Make migrations idempotent and test with copied data. Do not erase player progress on transient errors. Reconcile valuable transaction flows.

## Performance

Profile on representative low-end mobile devices. Watch instance count, physics work, rendering, UI complexity, memory growth, network replication, and per-frame loops. Pool expensive temporary objects where measured beneficial. Clean up connections and state on player/character removal.

## Economy and monetization

Model faucets, sinks, progression, inflation, scarcity, and player trading. Make purchases transparent. Verify receipts server-side and process them idempotently. Keep odds and limitations clear where applicable and follow current platform rules.

## Release

Use staged tests, multiple clients, latency simulation, persistence tests, exploit-focused test cases, mobile review, telemetry, and a rollback plan.
