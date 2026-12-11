---
name: architecture-review
description: "Challenges architecture decisions before expensive implementation or migration. Use when asked to review a design, RFC, or proposal; to find single points of failure, coupling, scaling limits, or hidden costs; or before committing to a rewrite."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Engineering Practice"
---

# Architecture Review

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Test the design against failure (what if this dependency is down?), scale (10x), security, and cost; ask what would force a rewrite.

## Checklist
- [ ] Requirements traceability.
- [ ] Alternatives.
- [ ] Failure modes.
- [ ] Data ownership.
- [ ] Deployment complexity.
- [ ] Cost.
- [ ] Exit strategy.

## Common failure modes
- Diagram-only review.
- Defending sunk cost.
- Ignoring team operational maturity.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
