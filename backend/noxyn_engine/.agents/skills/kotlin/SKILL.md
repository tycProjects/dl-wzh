---
name: kotlin
description: "Uses Kotlin language features to model nullability, concurrency, and domain state explicitly. Use when writing Kotlin, coroutines/Flow, sealed classes, Android Kotlin, or migrating Java to Kotlin."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Languages & Platforms"
---

# Kotlin

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Avoid `!!`; model state with `sealed` types; keep coroutines in structured scopes with explicit dispatchers and cancellation handling.

## Checklist
- [ ] Null safety.
- [ ] Sealed types.
- [ ] Coroutine cancellation.
- [ ] Structured concurrency.
- [ ] Immutability.

## Common failure modes
- Globalscope-style detached work.
- !! overuse.
- Swallowing cancellation.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
