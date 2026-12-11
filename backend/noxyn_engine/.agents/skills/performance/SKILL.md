---
name: performance
description: "Improves latency, throughput, memory, and responsiveness using measurements. Use when something is slow, memory use grows, throughput must increase, or before optimizing anything without data."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Engineering Practice"
---

# Performance

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Profile first; fix the largest measured cost; measure again.
- N+1 queries, missing indexes, and chatty I/O beat micro-optimizations almost every time.
- Watch tail latency (p95/p99) and test with production-sized data; premature caching or concurrency adds bugs.

## Checklist
- [ ] Baseline.
- [ ] Representative workload.
- [ ] Profiler.
- [ ] Hot path.
- [ ] Budgets.
- [ ] Regression test.
- [ ] User impact.

## Common failure modes
- Premature optimization.
- Microbenchmarks only.
- Optimizing non-bottlenecks.
- Ignoring tail latency.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
