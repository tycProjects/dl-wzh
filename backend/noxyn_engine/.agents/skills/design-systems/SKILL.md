---
name: design-systems
description: "Creates reusable interface rules, tokens, and components with governance. Use when building or auditing a component library, design tokens, theming, or enforcing visual consistency across products."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Web & Frontend"
---

# Design Systems

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Tokens first (color, spacing, type), then components, then patterns; document states and accessibility for each.
- Version the system and communicate breaking changes; measure adoption.

## Checklist
- [ ] Tokens.
- [ ] Semantics.
- [ ] Variants.
- [ ] Accessibility.
- [ ] Documentation.
- [ ] Versioning.
- [ ] Contribution model.

## Common failure modes
- Component explosion.
- Visual-only tokens.
- Inaccessible defaults.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
