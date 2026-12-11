---
name: event-driven-systems
description: "Designs event flows for decoupled components without losing ordering or consistency. Use when working with message queues, Kafka, pub/sub, event sourcing, sagas, outbox patterns, or at-least-once delivery."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Backend, Data & APIs"
---

# Event Driven Systems

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Delivery is usually at-least-once: make consumers idempotent and de-duplicate by event ID.
- Use the outbox pattern to publish events atomically with database changes; order is guaranteed only within a partition/key.
- Add dead-letter queues, schema versioning, and replay procedures.

## Checklist
- [ ] Event schema.
- [ ] Delivery semantics.
- [ ] Idempotent consumers.
- [ ] Ordering.
- [ ] Replay.
- [ ] Dead letters.
- [ ] Observability.

## Common failure modes
- Assuming exactly once.
- Schema breaks.
- Poison-message loops.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
