---
name: algorithms-data-structures
description: "Selects data structures and algorithms by constraints, complexity, and correctness. Use when a task involves performance of searching, sorting, graphs, trees, heaps, hashing, dynamic programming, caching structures, big-O reasoning, or choosing between collections."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Engineering Practice"
---

# Algorithms Data Structures

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- State input sizes and constraints, pick the structure by operation mix (lookup, insert, order, range), and analyze worst-case and memory.
- Verify with edge cases (empty, one, duplicates, max) and a brute-force cross-check.

## Checklist
- [ ] Input size.
- [ ] Time/space complexity.
- [ ] Invariants.
- [ ] Edge cases.
- [ ] Memory.
- [ ] Stable ordering.
- [ ] Benchmark context.

## Common failure modes
- Optimizing before constraints.
- Off-by-one errors.
- Ignoring pathological input.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
