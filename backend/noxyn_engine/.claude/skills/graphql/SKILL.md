---
name: graphql
description: "Designs GraphQL schemas and resolvers that are safe, efficient, and evolvable. Use when building GraphQL APIs, fixing N+1 resolver problems, adding auth, pagination, or limiting query depth/cost."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Backend, Data & APIs"
---

# GraphQL

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Batch with DataLoader to avoid N+1; limit query depth and cost; authorize at the field/resolver level.
- Use connection-style pagination; avoid exposing internal IDs and error details.

## Checklist
- [ ] Authorization per object.
- [ ] Query depth/complexity.
- [ ] Pagination.
- [ ] N+1.
- [ ] Nullability.
- [ ] Schema evolution.

## Common failure modes
- Unbounded nested queries.
- Auth only at root.
- Leaking private fields.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
