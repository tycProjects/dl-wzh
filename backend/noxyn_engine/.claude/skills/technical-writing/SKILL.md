---
name: technical-writing
description: "Explains technical systems accurately for a defined audience and task. Use when writing design docs, tutorials, changelogs, or explanations where audience, structure, and precision matter."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Engineering Practice"
---

# Technical Writing

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Define audience and goal first; lead with the answer; use consistent terms and verified examples.

## Checklist
- [ ] Purpose.
- [ ] Audience.
- [ ] Prerequisites.
- [ ] Terminology.
- [ ] Examples.
- [ ] Warnings.
- [ ] Maintenance owner.
- [ ] Source links.

## Common failure modes
- Marketing language.
- Unsupported claims.
- Hidden assumptions.
- Untested examples.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
