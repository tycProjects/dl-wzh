---
name: versioning-release
description: "Versions interfaces and artifacts so users can upgrade safely. Use when choosing semantic versioning, deprecation policy, changelogs, API/ABI compatibility, or publishing packages."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "DevOps & Reliability"
---

# Versioning Release

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Follow semantic versioning: breaking changes bump major; document deprecations with timelines.
- Publish changelogs for humans; sign and tag artifacts; never reuse or mutate a published version.

## Checklist
- [ ] Compatibility policy.
- [ ] Semver meaning.
- [ ] Changelog.
- [ ] Deprecation.
- [ ] Migration.
- [ ] Tags.
- [ ] Artifacts.

## Common failure modes
- Version bumps without release notes.
- Silent breaking changes.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
