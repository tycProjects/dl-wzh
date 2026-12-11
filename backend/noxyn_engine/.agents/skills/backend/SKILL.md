---
name: backend
description: "Builds reliable server-side application logic and integration layers. Use when implementing services, job queues, background workers, third-party integrations, caching layers, or request handling with validation, timeouts, and retries."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Backend, Data & APIs"
---

# Backend

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Set timeouts, retries with backoff, and idempotency on every outbound call; validate all inbound data at the edge.
- Move slow work to queues; keep handlers thin; make background jobs safe to run twice.
- Expose health/readiness endpoints and handle graceful shutdown.

## Checklist
- [ ] Input validation.
- [ ] Domain boundaries.
- [ ] Transactions.
- [ ] Authorization.
- [ ] Timeouts.
- [ ] Retries.
- [ ] Observability.
- [ ] Graceful failure.

## Common failure modes
- Business logic in controllers.
- Unbounded work.
- Hidden side effects.
- Trusting client input.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
