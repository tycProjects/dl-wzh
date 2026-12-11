# Software Architecture Handbook

## Architecture begins with constraints

Record the users, business capabilities, data sensitivity, availability needs, latency, scale, deployment model, team capability, budget, and migration constraints. Treat quality attributes as trade-offs rather than slogans. A design that is technically elegant but impossible for the team to operate is not a good design.

## Decomposition

Choose boundaries around cohesive capabilities and ownership. A module should expose a small contract and hide implementation details. Separate policy from mechanism, domain logic from delivery concerns, and trusted core logic from untrusted inputs. Avoid both giant modules and excessive microservices.

## Common styles

- Layered: straightforward separation of presentation, application, domain, and infrastructure.
- Modular monolith: one deployable unit with clear internal module boundaries.
- Service-oriented/microservices: independent deployment and ownership at the cost of network, operations, and consistency complexity.
- Event-driven: components react to events; useful for decoupling but needs idempotency, replay, ordering, and schema governance.
- Hexagonal/ports-and-adapters: keep domain logic independent of external details through explicit ports.
- Client-server: separate UI and authoritative server behavior.

No style is universally best. Start with the least complex architecture that satisfies known constraints and leaves a credible evolution path.

## Data and consistency

Identify the source of truth for every important fact. Decide which component owns writes, how changes propagate, what consistency users require, and how conflicts are resolved. Cross-service transactions are difficult; use idempotent workflows, outbox/inbox patterns, sagas, or reconciliation where appropriate. Document eventual consistency in user-visible behavior.

## Failure design

Assume networks partition, dependencies slow down, credentials expire, storage fills, and deployments fail. Set timeouts. Retry only transient failures with bounded exponential backoff and jitter. Use circuit breaking or load shedding where appropriate. Make retries idempotent. Define degraded behavior and recovery steps.

## Architecture decision records

For each material choice, record context, decision, alternatives, trade-offs, consequences, and date. Revisit decisions when assumptions change; do not keep an architecture because it has already been written down.
