---
name: feature-flags
description: "Releases functionality progressively with explicit ownership and cleanup. Use when adding toggles, gradual rollouts, kill switches, A/B experiments, or removing stale flags."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "DevOps & Reliability"
---

# Feature Flags

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Each flag has an owner, default, expiry date, and kill-switch behavior; test both states.
- Remove flags after rollout. Never rely on a client-side flag for a security decision.

## Checklist
- [ ] Flag purpose.
- [ ] Target rules.
- [ ] Safe defaults.
- [ ] Telemetry.
- [ ] Rollback.
- [ ] Expiry.
- [ ] Testing combinations.

## Common failure modes
- Permanent stale flags.
- Client-only enforcement.
- Uncontrolled flag combinations.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
