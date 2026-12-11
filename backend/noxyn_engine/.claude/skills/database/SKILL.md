---
name: database
description: "Models, queries, migrates, and operates persistent data safely. Use when designing storage, indexes, transactions, migrations, backups, or diagnosing slow queries and data-integrity problems."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Backend, Data & APIs"
---

# Database

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Use expand, migrate, contract for schema changes so old and new code both work during deploys.
- Enforce integrity in the database (FK, UNIQUE, CHECK, NOT NULL), not only in application code.
- A backup you have not restored is a hope. Test restores and record RPO/RTO.
- Keep transactions short; choose isolation levels deliberately; retry on deadlock/serialization errors.

## Checklist
- [ ] Access patterns.
- [ ] Constraints.
- [ ] Indexes.
- [ ] Transactions.
- [ ] Isolation.
- [ ] Migrations.
- [ ] Backups.
- [ ] Retention.
- [ ] Query plans.

## Common failure modes
- N+1 queries.
- No constraints.
- Destructive migration.
- Unbounded scans.
- Storing derived data carelessly.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
