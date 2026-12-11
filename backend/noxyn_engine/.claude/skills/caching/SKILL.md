---
name: caching
description: "Uses caches to reduce repeated work without serving stale or cross-user data. Use when adding Redis/CDN/HTTP/in-memory caches, designing invalidation or TTLs, debugging stale data, or diagnosing cache stampedes."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Backend, Data & APIs"
---

# Caching

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Cache keys must include everything that changes the result (user, locale, version, permissions).
- Define TTL and invalidation up front; add TTL jitter and stampede protection (request coalescing, locks, stale-while-revalidate).
- Never cache user-specific data under a shared key. Monitor hit rate and memory.

## Checklist
- [ ] Cache key.
- [ ] Ttl.
- [ ] Invalidation.
- [ ] Scope.
- [ ] Stampede protection.
- [ ] Consistency.
- [ ] Metrics.
- [ ] Fallback.

## Common failure modes
- Cache as source of truth.
- Missing tenant key.
- Unbounded memory.
- Invalidation by guesswork.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
