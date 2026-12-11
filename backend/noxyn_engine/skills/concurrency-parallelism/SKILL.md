---
name: concurrency-parallelism
description: "Coordinates asynchronous and parallel work without races or deadlocks. Use when dealing with threads, async/await, locks, queues, worker pools, shared mutable state, or intermittent bugs that smell like race conditions."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Engineering Practice"
---

# Concurrency Parallelism

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Shared mutable state needs one owner or synchronization; prefer message passing and immutability.
- Keep critical sections short, never do blocking I/O under a lock, and acquire locks in a consistent order.
- Bound pools and queues; support cancellation and timeouts; use race detectors (TSan, `go test -race`) and stress tests.

## Checklist
- [ ] Shared state.
- [ ] Ownership.
- [ ] Cancellation.
- [ ] Synchronization.
- [ ] Bounded queues.
- [ ] Ordering.
- [ ] Backpressure.

## Common failure modes
- Unbounded task spawning.
- Lock inversion.
- Swallowed cancellation.
- Unsafe shared mutation.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
