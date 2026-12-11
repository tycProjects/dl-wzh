---
name: threat-modeling
description: "Identifies assets, actors, trust boundaries, abuse cases, and mitigations. Use when starting a security review of a feature or system, drawing data-flow diagrams, applying STRIDE, or ranking risks."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Security & Privacy"
---

# Threat Modeling

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Apply STRIDE at each trust boundary; rank risks by likelihood and impact.
- Tie each mitigation to an owner and a test; revisit when architecture or data flows change.

## Checklist
- [ ] Assets.
- [ ] Entry points.
- [ ] Data flows.
- [ ] Attacker goals.
- [ ] Impact.
- [ ] Likelihood.
- [ ] Controls.
- [ ] Residual risk.

## Common failure modes
- Generic threat lists.
- No ownership.
- Treating checklist as proof of security.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
