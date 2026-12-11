---
name: api-design
description: "Designs stable, discoverable, evolvable interfaces between systems. Use when defining endpoints, SDK surfaces, request/response schemas, pagination, error formats, versioning, idempotency, or reviewing an API for breaking changes."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Backend, Data & APIs"
---

# API Design

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Prefer additive changes; never change the meaning or type of an existing field without a new version.
- Define one error shape (code, message, details, request ID) and use correct status codes (401 vs 403, 404 vs 409, 400/422).
- Make unsafe operations retryable with idempotency keys; use cursor pagination for large or changing collections and cap page size.
- Do not leak internal IDs, stack traces, or existence of resources the caller cannot access.

## Checklist
- [ ] Resource and action semantics.
- [ ] Schemas.
- [ ] Validation.
- [ ] Pagination.
- [ ] Idempotency.
- [ ] Auth.
- [ ] Versioning.
- [ ] Error contract.
- [ ] Rate limits.

## Common failure modes
- Ambiguous status codes.
- Leaking internals.
- Unbounded lists.
- Breaking changes.
- Undocumented side effects.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
