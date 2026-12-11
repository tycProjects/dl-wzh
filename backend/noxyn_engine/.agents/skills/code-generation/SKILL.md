---
name: code-generation
description: "Generates code that fits repository conventions and remains verifiable. Use when asked to scaffold features, boilerplate, clients, or tests so output matches existing style, compiles, and is checked before delivery."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Engineering Practice"
---

# Code Generation

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Match existing conventions by reading neighboring code first; compile/run what you generate.
- Do not invent imports, APIs, or config keys; check them against the codebase or docs.

## Checklist
- [ ] Source of truth.
- [ ] Deterministic output.
- [ ] Formatting.
- [ ] Generated markers.
- [ ] Validation.
- [ ] Reproducibility.
- [ ] Review.

## Common failure modes
- Hand-editing generated files.
- Opaque generators.
- Unchecked output.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
