---
name: nosql
description: "Chooses and models non-relational stores according to access patterns and consistency needs. Use when working with MongoDB, DynamoDB, Redis, Firestore, or deciding between document, key-value, wide-column, and relational stores."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Backend, Data & APIs"
---

# NoSQL

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Model for access patterns first; avoid unbounded arrays and hot partitions.
- Know the consistency model (eventual vs strong) and the cost of secondary indexes.
- Plan for schema evolution; documents without versions become migration debt.

## Checklist
- [ ] Partition key.
- [ ] Query shape.
- [ ] Consistency.
- [ ] Indexes.
- [ ] Hot keys.
- [ ] Ttl.
- [ ] Migration.
- [ ] Backup.

## Common failure modes
- Using nosql without modeling.
- Unbounded partition.
- Assuming relational constraints.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
