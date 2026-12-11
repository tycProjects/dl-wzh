---
name: technical-interview
description: "Solves engineering problems by clarifying constraints and explaining trade-offs. Use when practicing or running coding and system-design interviews, or when asked to explain a solution step by step with complexity analysis."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Engineering Practice"
---

# Technical Interview

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Clarify requirements and constraints, state assumptions, outline the approach and complexity before coding, then test with examples and edge cases.

## Checklist
- [ ] Examples.
- [ ] Edge cases.
- [ ] Complexity.
- [ ] Correctness proof.
- [ ] Communication.
- [ ] Tests.
- [ ] Alternative approach.

## Common failure modes
- Coding before clarifying.
- Memorized answer without invariants.
- Ignoring complexity.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
