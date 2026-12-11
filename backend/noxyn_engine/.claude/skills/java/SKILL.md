---
name: java
description: "Builds maintainable Java systems with clear object boundaries and concurrency behavior. Use when working with Java/Spring, streams, collections, threading, JVM tuning, or exceptions and resource management."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Languages & Platforms"
---

# Java

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Use try-with-resources; prefer immutability; keep `equals` and `hashCode` consistent.
- Use `java.util.concurrent` instead of raw threads; avoid returning null (use Optional at API boundaries).

## Checklist
- [ ] Type safety.
- [ ] Resource management.
- [ ] Exception contracts.
- [ ] Thread safety.
- [ ] Package boundaries.
- [ ] Tests.

## Common failure modes
- Mutable shared state.
- Broad catch.
- Unclosed resources.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
