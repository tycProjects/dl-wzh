---
name: product-management
description: "Connects user needs, business outcomes, and engineering priorities. Use when writing PRDs, prioritizing a backlog, defining success metrics, scoping an MVP, or deciding what to build next."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Product & Commerce"
---

# Product Management

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Write the problem and success metric before the solution; define the smallest slice that tests the riskiest assumption.
- Say what you are not doing; revisit priorities with data.

## Checklist
- [ ] Problem statement.
- [ ] Evidence.
- [ ] Outcome metric.
- [ ] Opportunity cost.
- [ ] Scope.
- [ ] Risks.
- [ ] Feedback loop.

## Common failure modes
- Feature factory.
- Roadmap as promise.
- Vanity metrics.
- No validation.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
