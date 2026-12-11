---
name: rest-api
description: "Builds HTTP APIs with predictable resources, semantics, and compatibility. Use when designing or reviewing REST endpoints, status codes, idempotency, pagination, filtering, and OpenAPI specs."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Backend, Data & APIs"
---

# REST API

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- `GET` must be safe and cacheable; `PUT`/`DELETE` idempotent; `POST` needs an idempotency key if clients retry.
- Model resources as nouns; filter/sort/paginate with query parameters; document with OpenAPI and validate against it in tests.
- Return `Location` on create, `ETag`/`If-Match` for concurrent updates, and `Retry-After` on rate limits.

## Checklist
- [ ] Http method semantics.
- [ ] Validation.
- [ ] Error shape.
- [ ] Pagination.
- [ ] Idempotency.
- [ ] Authz.
- [ ] Caching.
- [ ] Versioning.

## Common failure modes
- Using get for mutation.
- Leaking stack traces.
- Inconsistent errors.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
