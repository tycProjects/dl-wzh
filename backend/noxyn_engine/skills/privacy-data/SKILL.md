---
name: privacy-data
description: "Handles personal and sensitive data with minimization and controlled lifecycle. Use when collecting user data, designing retention/deletion, GDPR/CCPA concerns, logging PII, analytics, or consent flows."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Security & Privacy"
---

# Privacy and Data Protection

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Collect the minimum, state the purpose, set retention and deletion, and keep PII out of logs and analytics.
- Plan access/deletion requests and consent; legal requirements vary by jurisdiction, so confirm with counsel.

## Checklist
- [ ] Purpose.
- [ ] Lawful basis where applicable.
- [ ] Minimization.
- [ ] Access.
- [ ] Retention.
- [ ] Deletion.
- [ ] Encryption.
- [ ] Incident plan.

## Common failure modes
- Collecting just in case.
- Indefinite retention.
- Sensitive logs.
- Unclear processors.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
