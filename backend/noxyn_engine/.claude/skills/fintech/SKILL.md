---
name: fintech
description: "Builds financial workflows with auditability, reconciliation, and strict correctness. Use when handling money, ledgers, balances, transfers, KYC flows, interest, or regulated financial data."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Product & Commerce"
---

# Fintech

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Use integer minor units and an append-only ledger; reconcile with external systems routinely.
- Idempotent operations, audit logs, and strict state machines for money movement; confirm regulatory requirements with professionals.

## Checklist
- [ ] Decimal precision.
- [ ] Ledger invariants.
- [ ] Idempotency.
- [ ] Authorization.
- [ ] Reconciliation.
- [ ] Audit.
- [ ] Privacy.
- [ ] Regulatory review.

## Common failure modes
- Floating point for money.
- Mutable ledger history.
- Assuming webhook order.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
