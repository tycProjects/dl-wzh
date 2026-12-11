---
name: documentation
description: "Creates documentation that helps a new reader complete a real task. Use when writing READMEs, guides, API docs, runbooks, or ADRs, or when existing docs are outdated or unusable."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Engineering Practice"
---

# Documentation

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Start from the reader's task; a quickstart must be run end-to-end by someone fresh.
- Copy-pasteable examples with expected output; state versions and dates; keep docs next to the code they describe.

## Checklist
- [ ] Audience.
- [ ] Prerequisites.
- [ ] Tested commands.
- [ ] Expected output.
- [ ] Troubleshooting.
- [ ] Ownership.
- [ ] Version context.

## Common failure modes
- Stale setup steps.
- Unexplained acronyms.
- Examples that cannot run.
- Giant undifferentiated pages.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
