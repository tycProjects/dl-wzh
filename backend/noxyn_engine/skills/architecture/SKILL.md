---
name: architecture
description: "Chooses system boundaries and dependencies that stay understandable as they grow. Use when planning a new system, splitting or merging services/modules, writing an ADR, weighing monolith vs microservices, or when a design discussion needs trade-offs made explicit."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Engineering Practice"
---

# Architecture

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Record significant decisions as ADRs with alternatives and consequences.
- Draw boundaries around things that change together; start as a modular monolith unless there is a measured reason to distribute.
- Rank quality attributes (latency, availability, cost, security) and test the design against the top ones.

## Checklist
- [ ] Business capabilities.
- [ ] Constraints.
- [ ] Quality attributes.
- [ ] Trust boundaries.
- [ ] Data ownership.
- [ ] Coupling.
- [ ] Failure modes.
- [ ] Migration path.

## Common failure modes
- Premature microservices.
- Abstraction without use.
- Circular dependencies.
- Ignoring operational cost.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
