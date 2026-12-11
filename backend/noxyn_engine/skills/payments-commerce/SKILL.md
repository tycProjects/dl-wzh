---
name: payments-commerce
description: "Integrates payments and orders with correctness, idempotency, privacy, and reconciliation. Use when adding checkout payments, webhooks, subscriptions, refunds, payouts, ledgers, or debugging duplicate charges, missing payments, or mismatched balances."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Product & Commerce"
---

# Payments and Commerce

## Core moves
- Use a PCI-compliant provider's hosted fields/checkout; **never store or log card numbers or CVV**. Store provider tokens/IDs only.
- **Idempotency keys** on every create-charge/refund call; make your own order-creation endpoint idempotent.
- Treat the **webhook as the source of truth** for payment success: verify the signature, handle retries and out-of-order delivery, respond fast, process asynchronously, de-duplicate by event ID.
- Model payments as a state machine; allow only valid transitions; record every transition with timestamp and actor.
- Amounts as integer minor units with currency code; never use floats.
- Keep an append-only ledger (double-entry where money moves between accounts); reconcile with provider reports on a schedule and alert on drift.
- Plan for refunds, partial refunds, disputes/chargebacks, failed renewals (dunning), and SCA/3-D Secure flows.

## Gotchas
- Trusting the redirect-back/success page instead of the webhook.
- Race conditions between webhook and user return; duplicate fulfillment.
- Time zones and currency conversion/rounding errors.
- Test-mode vs live keys mixed up; secrets in client code.
- Taxes, invoicing, and regulatory requirements vary by region; confirm with a qualified professional.

## Verify
Test with provider test cards for success, decline, 3DS, and dispute; replay webhooks twice and out of order; reconcile totals against the provider dashboard.
