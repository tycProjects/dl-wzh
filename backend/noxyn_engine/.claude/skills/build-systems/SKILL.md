---
name: build-systems
description: "Makes builds deterministic, incremental, and diagnosable. Use when fixing slow or flaky builds, configuring bundlers, Gradle/Maven/CMake/Make, monorepo tooling, caching, or reproducible artifact builds."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "DevOps & Reliability"
---

# Build Systems

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Pin tool and dependency versions; make builds hermetic and cacheable; fail on warnings you care about.
- Separate build, test, and package steps so each can be cached and re-run alone.

## Checklist
- [ ] Dependency graph.
- [ ] Pinned tools.
- [ ] Cache keys.
- [ ] Hermetic inputs.
- [ ] Artifact paths.
- [ ] Failure logs.
- [ ] Reproducibility.

## Common failure modes
- Hidden environment dependency.
- Mutable inputs.
- Stale caches.
- Giant build targets.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
