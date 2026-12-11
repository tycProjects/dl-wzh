---
name: sre-incident-response
description: "Responds to incidents with role clarity, containment, and learning. Use during outages or degraded service, when running an incident, writing a postmortem, or preparing on-call runbooks."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "DevOps & Reliability"
---

# SRE and Incident Response

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Mitigate first (rollback, disable, scale), diagnose second; assign an incident commander and a comms owner.
- Keep a timestamped log; update stakeholders on a fixed cadence; run a blameless postmortem with owned action items.

## Checklist
- [ ] Severity.
- [ ] Incident commander.
- [ ] Timeline.
- [ ] Customer impact.
- [ ] Mitigation.
- [ ] Comms.
- [ ] Evidence.
- [ ] Postmortem.

## Common failure modes
- Blamelessness confused with no accountability.
- Uncoordinated changes.
- Premature root-cause certainty.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
