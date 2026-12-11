---
name: reliability-engineering
description: "Designs systems to meet availability and recovery objectives under failure. Use when planning for redundancy, graceful degradation, timeouts/retries/circuit breakers, capacity, disaster recovery, or chaos testing."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "DevOps & Reliability"
---

# Reliability Engineering

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Set timeouts on every network call; retry with backoff and jitter only idempotent work; use circuit breakers and bulkheads.
- Define SLOs; practice failure with game days; test restore and failover, not just backup.

## Checklist
- [ ] Slo.
- [ ] Error budget.
- [ ] Dependency map.
- [ ] Overload behavior.
- [ ] Redundancy.
- [ ] Backup restore.
- [ ] Game days.

## Common failure modes
- Availability claims without measurement.
- Retries that amplify outages.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
