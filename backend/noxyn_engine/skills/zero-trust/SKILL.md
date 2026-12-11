---
name: zero-trust
description: "Applies explicit identity, device, and resource authorization rather than network trust. Use when designing service-to-service auth, segmentation, least-privilege access, or moving away from perimeter-only security."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Security & Privacy"
---

# Zero Trust

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Authenticate and authorize every request regardless of network location; use short-lived credentials.
- Segment services; log and monitor access decisions.

## Checklist
- [ ] Verify explicitly.
- [ ] Least privilege.
- [ ] Segmentation.
- [ ] Device posture.
- [ ] Continuous review.
- [ ] Logs.
- [ ] Recovery.

## Common failure modes
- Equating zero-trust with one product.
- Flat privileged access.
- No lifecycle for credentials.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
