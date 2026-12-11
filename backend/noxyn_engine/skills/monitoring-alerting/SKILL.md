---
name: monitoring-alerting
description: "Detects user-impacting failures with actionable signals and owned alerts. Use when defining SLIs/SLOs, alert rules, on-call paging, dashboards, or reducing alert noise."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "DevOps & Reliability"
---

# Monitoring Alerting

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Define SLIs/SLOs from user experience; alert on burn rate or symptoms, not CPU noise.
- Every alert needs an owner, a runbook link, and a clear action; delete alerts nobody acts on.
- Page for urgent, ticket for non-urgent; test alert routing.

## Checklist
- [ ] Sli.
- [ ] Slo.
- [ ] Thresholds.
- [ ] Burn rate.
- [ ] Runbook.
- [ ] Ownership.
- [ ] Deduplication.
- [ ] Escalation.

## Common failure modes
- Alert on every error.
- No response owner.
- Thresholds without user impact.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
