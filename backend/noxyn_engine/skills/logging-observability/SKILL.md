---
name: logging-observability
description: "Makes system behavior explainable through logs, metrics, traces, and alerts. Use when adding structured logging, OpenTelemetry, dashboards, correlation IDs, or debugging production issues with poor visibility."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "DevOps & Reliability"
---

# Logging Observability

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Structured logs with request/correlation IDs and consistent levels; never log secrets or PII.
- Track rate, errors, and duration per service; use traces for cross-service latency.
- Alert on user-visible symptoms, not every internal cause.

## Checklist
- [ ] Structured events.
- [ ] Correlation ids.
- [ ] Useful dimensions.
- [ ] Privacy.
- [ ] Alert actionability.
- [ ] Slo context.

## Common failure modes
- Logging secrets.
- High-cardinality metrics.
- Alert storms.
- Dashboards without decisions.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
