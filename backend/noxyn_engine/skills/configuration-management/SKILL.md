---
name: configuration-management
description: "Makes configuration explicit, validated, and environment-aware. Use when handling env vars, config files, feature defaults, secrets separation, or bugs caused by differences between dev, staging, and production."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "DevOps & Reliability"
---

# Configuration Management

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Validate configuration at startup and fail fast with clear messages; separate secrets from config.
- Keep the same config shape across environments; document every variable with a default and example.

## Checklist
- [ ] Schema.
- [ ] Defaults.
- [ ] Secret separation.
- [ ] Precedence.
- [ ] Startup validation.
- [ ] Drift.
- [ ] Documentation.

## Common failure modes
- Secrets committed.
- Magic defaults.
- Configuration spread across code.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
