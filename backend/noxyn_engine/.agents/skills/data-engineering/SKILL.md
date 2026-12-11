---
name: data-engineering
description: "Builds dependable pipelines for ingesting, transforming, and serving data. Use when designing ETL/ELT, schedulers, schemas for analytics, backfills, data quality checks, or idempotent batch and streaming jobs."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Backend, Data & APIs"
---

# Data Engineering

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Make jobs idempotent and re-runnable (partition overwrite, upserts); validate data at ingest with schema and quality checks.
- Track lineage and freshness; design backfills deliberately.

## Checklist
- [ ] Source contracts.
- [ ] Schema evolution.
- [ ] Idempotence.
- [ ] Late data.
- [ ] Quality checks.
- [ ] Lineage.
- [ ] Partitioning.
- [ ] Replay.

## Common failure modes
- Exactly-once assumptions.
- Silent data loss.
- Unmonitored freshness.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
