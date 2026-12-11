# Roblox Feature Delivery

1. Define player-facing behavior, states, edge cases, and acceptance criteria.
2. Identify server-owned state and client presentation.
3. Design ModuleScript boundaries and remotes before adding UI.
4. Validate every remote on the server: type, bounds, ownership, cooldown, context, and permission.
5. Persist valuable state with retry-safe update semantics and schema versioning.
6. Add responsive UI for touch, mouse, and gamepad.
7. Test multi-client behavior, latency, reconnects, and player removal.
8. Profile on low-end devices and monitor errors.
9. Verify purchase/reward flows server-side and idempotently.
10. Release with telemetry and rollback plan.
