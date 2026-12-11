---
name: sql
description: "Writes correct, efficient SQL and reasons about relational semantics. Use when writing joins, aggregates, window functions, CTEs, fixing wrong results from NULLs or duplicates, or tuning slow queries."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Backend, Data & APIs"
---

# SQL

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- `= NULL` is never true; use `IS NULL`. `NOT IN (subquery)` returns nothing if the subquery yields a NULL; prefer `NOT EXISTS`.
- Aggregating after a one-to-many join double-counts. Aggregate in a CTE/subquery first, then join.
- Results without `ORDER BY` are unordered. Paginate large sets with keyset (`WHERE id > :last ORDER BY id LIMIT n`), not deep `OFFSET`.
- Parameterize every value; never concatenate user input into SQL.

## Checklist
- [ ] Joins.
- [ ] Null behavior.
- [ ] Constraints.
- [ ] Transactions.
- [ ] Indexes.
- [ ] Plans.
- [ ] Parameterization.
- [ ] Pagination.

## Common failure modes
- Select * in hot paths.
- Missing join conditions.
- Implicit type casts.
- Dynamic sql injection.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
