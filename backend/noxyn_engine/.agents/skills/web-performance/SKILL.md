---
name: web-performance
description: "Improves loading and interaction performance across real devices and networks. Use when optimizing Core Web Vitals (LCP, INP, CLS), bundle size, images, fonts, caching, or slow page loads."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Web & Frontend"
---

# Web Performance

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Optimize LCP (hero image/priority, server time), INP (long tasks, main-thread work), and CLS (reserve space).
- Measure with field data where possible, not only lab tests; budget JavaScript size.

## Checklist
- [ ] Core web vitals context.
- [ ] Critical path.
- [ ] Image sizing.
- [ ] Caching.
- [ ] Js cost.
- [ ] Fonts.
- [ ] Mobile throttling.

## Common failure modes
- Optimizing lab score only.
- Shipping oversized assets.
- Too much client javascript.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
