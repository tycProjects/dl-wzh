---
name: websockets
description: "Builds real-time bidirectional communication with flow control and reconnect safety. Use when implementing WebSockets, SSE, live updates, chat, presence, backpressure, or reconnection and heartbeat logic."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Web & Frontend"
---

# WebSockets

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Use heartbeats; reconnect with exponential backoff and jitter; resume from the last event ID.
- Enforce message size limits and backpressure; authenticate at connect and authorize per action.
- Plan fallbacks (SSE or long polling) for restrictive networks.

## Checklist
- [ ] Auth handshake.
- [ ] Origin policy.
- [ ] Heartbeat.
- [ ] Reconnect backoff.
- [ ] Message schema.
- [ ] Backpressure.
- [ ] Fanout.

## Common failure modes
- Infinite reconnect loops.
- Unbounded message queues.
- Missing authorization per message.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
