---
name: release-management
description: "Prepares, publishes, and rolls out changes with traceability and recovery. Use when cutting a release, writing release notes, planning staged rollout, rollback, or hotfix procedures."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "DevOps & Reliability"
---

# Release Management

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Roll out in stages (canary, percentage) with automated health checks and explicit rollback criteria.
- Keep database migrations backward compatible with the previous release; tag releases and write notes for humans.

## Checklist
- [ ] Versioning.
- [ ] Changelog.
- [ ] Compatibility.
- [ ] Migrations.
- [ ] Release notes.
- [ ] Rollout.
- [ ] Rollback.
- [ ] Monitoring.

## Common failure modes
- Deploying untested artifacts.
- No rollback.
- Untracked schema changes.
- Unclear release owner.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
