---
name: performance-profiling
description: "Collects representative profiles and optimizes measured bottlenecks. Use when running CPU/memory/flame-graph profiling, benchmarking, or locating hot paths and allocation churn."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Engineering Practice"
---

# Performance Profiling

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Profile with realistic data and a representative workload; warm up before measuring and run multiple iterations.
- Read flame graphs for wide frames (time) and allocation profiles for churn; change one thing and re-measure.
- Record baseline, change, and result so the gain is verifiable.

## Checklist
- [ ] Repeatable workload.
- [ ] Warmup.
- [ ] Sampling.
- [ ] Flame graph.
- [ ] Allocations.
- [ ] P95/p99.
- [ ] Comparison.
- [ ] Regression guard.

## Common failure modes
- Profiling toy data only.
- Optimizing noisy samples.
- Ignoring measurement overhead.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
