---
name: developer-experience
description: "Reduces friction for building, testing, debugging, and onboarding. Use when improving setup scripts, README quickstarts, local dev environments, error messages, CI feedback time, or contributor workflows."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Engineering Practice"
---

# Developer Experience

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Time a new contributor's first successful build/test; fix the slowest step first.
- Make errors actionable (what failed, why, what to do next).

## Checklist
- [ ] Time-to-first-run.
- [ ] Clear errors.
- [ ] Fast feedback.
- [ ] Templates.
- [ ] Docs.
- [ ] Stable tooling.
- [ ] Ownership.

## Common failure modes
- Tooling complexity greater than benefit.
- Undocumented local setup.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
