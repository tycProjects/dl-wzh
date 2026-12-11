---
name: postgres
description: "Uses PostgreSQL features with attention to plans, transactions, and operational safety. Use when writing Postgres queries, EXPLAIN analysis, indexes, JSONB, locking, migrations, or replication and vacuum issues."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Backend, Data & APIs"
---

# PostgreSQL

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Run `EXPLAIN (ANALYZE, BUFFERS)` on realistic data before adding indexes; confirm the planner actually uses them.
- In production create indexes with `CREATE INDEX CONCURRENTLY`; add constraints with `NOT VALID` then `VALIDATE CONSTRAINT` to avoid long locks.
- Long-running transactions block vacuum and hold locks. Keep transactions short and set `statement_timeout`/`lock_timeout`.
- Use `timestamptz` for instants and `numeric` (or integer minor units) for money. Pool connections (for example PgBouncer).

## Checklist
- [ ] Explain.
- [ ] Indexes.
- [ ] Constraints.
- [ ] Mvcc.
- [ ] Vacuum.
- [ ] Lock contention.
- [ ] Migrations.
- [ ] Backup restore.

## Common failure modes
- Long transactions.
- Unused indexes.
- Unbounded json blobs.
- Assuming ddl always instant.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
