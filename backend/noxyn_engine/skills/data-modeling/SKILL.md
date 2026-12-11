---
name: data-modeling
description: "Represents domain facts with schemas that support integrity and useful queries. Use when designing tables, entities, relationships, constraints, or evolving a schema for a new feature."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Backend, Data & APIs"
---

# Data Modeling

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Normalize first, denormalize deliberately for measured read patterns; give every table a stable key.
- Model time explicitly (created/updated, effective dates); store money as integer minor units with currency.

## Checklist
- [ ] Entity identity.
- [ ] Relationships.
- [ ] Constraints.
- [ ] Normalization.
- [ ] Lifecycle.
- [ ] History.
- [ ] Ownership.

## Common failure modes
- Over-normalization without workload context.
- Duplicate sources of truth.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
