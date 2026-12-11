---
name: infrastructure-as-code
description: "Manages infrastructure declaratively with reviewed, repeatable changes (Terraform, Pulumi, CloudFormation). Use when writing or reviewing IaC, handling state, modules, drift, or promoting environments."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "DevOps & Reliability"
---

# Infrastructure As Code

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Review plans before applying; store state remotely with locking; never commit secrets or state files.
- Keep modules small and versioned; detect and reconcile drift.

## Checklist
- [ ] State protection.
- [ ] Plans.
- [ ] Modules.
- [ ] Secrets.
- [ ] Drift.
- [ ] Least privilege.
- [ ] Policy.
- [ ] Rollback.

## Common failure modes
- Editing state manually.
- Unreviewed apply.
- Shared state collisions.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
