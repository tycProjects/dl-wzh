---
name: cloud-infrastructure
description: "Designs, configures, and operates cloud resources with repeatability (AWS, GCP, Azure). Use when choosing managed services, networking, IAM, storage, scaling, cost controls, or deploying an app to the cloud."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "DevOps & Reliability"
---

# Cloud Infrastructure

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Least-privilege IAM, no public storage by default, encryption on, budgets and alerts set from day one.
- Design for failure of a zone; tag resources for ownership and cost.

## Checklist
- [ ] Identity and access.
- [ ] Network boundaries.
- [ ] Encryption.
- [ ] Cost budgets.
- [ ] Backups.
- [ ] Infrastructure as code.
- [ ] Region assumptions.
- [ ] Recovery.

## Common failure modes
- Public storage by default.
- Manual configuration drift.
- Excessive permissions.
- Untested backups.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
