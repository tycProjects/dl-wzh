---
name: functional-programming
description: "Uses pure functions and explicit data flow to reduce hidden state. Use when refactoring toward immutability, composing transformations, or avoiding side-effect bugs in any language."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Languages & Platforms"
---

# Functional Programming

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Keep side effects at the edges; prefer immutable data and pure functions; make illegal states unrepresentable with types.

## Checklist
- [ ] Immutability.
- [ ] Referential transparency.
- [ ] Composition.
- [ ] Effect boundaries.
- [ ] Algebraic data types.

## Common failure modes
- Forcing purity where awkward.
- Excessive indirection.
- Ignoring allocation cost.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
