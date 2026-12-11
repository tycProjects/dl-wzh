---
name: error-handling
description: "Represents failures consistently and preserves useful diagnostic context. Use when designing error types, retries, fallbacks, user-facing messages, or fixing swallowed exceptions and misleading errors."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Engineering Practice"
---

# Error Handling

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Never swallow errors. Wrap with context but preserve the cause; separate expected failures (validation) from bugs.
- Retry only idempotent operations, with capped exponential backoff and jitter.
- Show users safe messages; log detail with a correlation ID; fail fast on invalid startup config.

## Checklist
- [ ] Error taxonomy.
- [ ] Retryability.
- [ ] User-safe messages.
- [ ] Correlation ids.
- [ ] Cleanup.
- [ ] Cause chains.

## Common failure modes
- Catch and ignore.
- Leaking internals.
- Retrying permanent failures.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
