---
name: clean-code
description: "Improves readability by making intent, boundaries, and behavior obvious. Use when naming things, simplifying functions, reducing nesting, removing duplication, or when asked to make code easier to maintain."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Engineering Practice"
---

# Clean Code

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Names carry intent; functions do one thing at one level of abstraction; delete dead code; comments explain why, not what.

## Checklist
- [ ] Naming.
- [ ] Cohesive functions.
- [ ] Explicit errors.
- [ ] Low coupling.
- [ ] Simple control flow.
- [ ] Tests.
- [ ] Useful comments.

## Common failure modes
- Abstraction for abstraction sake.
- Cleverness.
- Giant functions.
- Comments that restate code.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
