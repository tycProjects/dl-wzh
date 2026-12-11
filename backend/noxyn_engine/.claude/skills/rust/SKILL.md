---
name: rust
description: "Writes Rust with explicit ownership, error propagation, and safe concurrency. Use when working with the borrow checker, lifetimes, Result/Option handling, traits, async Rust, or unsafe code review."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Languages & Platforms"
---

# Rust

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Propagate errors with `?` and typed errors; avoid `unwrap`/`expect` outside tests and truly impossible cases.
- Clone deliberately, not to silence the borrow checker; keep `unsafe` minimal with documented invariants.
- Run `cargo clippy` and `cargo test` in CI.

## Checklist
- [ ] Borrow boundaries.
- [ ] Result.
- [ ] Lifetimes.
- [ ] Trait design.
- [ ] Unsafe audit.
- [ ] Dependency review.
- [ ] Tests.

## Common failure modes
- Unnecessary unsafe.
- Unwrap on runtime input.
- Complex lifetimes from poor boundaries.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
