---
name: django
description: "Builds Django applications with explicit models, permissions, migrations, and deployment practices. Use when working with Django ORM, views, DRF, admin, migrations, settings, N+1 queries, or Django security configuration."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Backend, Data & APIs"
---

# Django

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Avoid N+1 with `select_related`/`prefetch_related`; wrap multi-step writes in `transaction.atomic`.
- Production: `DEBUG=False`, strict `ALLOWED_HOSTS`, secret `SECRET_KEY`, secure cookie settings.
- Declare DRF permission classes explicitly; never format raw SQL strings.

## Checklist
- [ ] Queryset efficiency.
- [ ] Validation.
- [ ] Csrf.
- [ ] Admin access.
- [ ] Migrations.
- [ ] Settings separation.
- [ ] Tests.

## Common failure modes
- N+1 orm queries.
- Debug mode in production.
- Trusting model forms for authorization.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
