---
name: devops-ci
description: "Automates repeatable build, test, and delivery workflows. Use when writing or fixing CI/CD pipelines (GitHub Actions, GitLab CI), deployment automation, environments, caching, or release gating."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "DevOps & Reliability"
---

# DevOps and CI/CD

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Pin third-party actions to a full commit SHA and set least-privilege `permissions:` on workflow tokens.
- Never run untrusted PR code with secrets (`pull_request_target` pitfalls); never echo secrets.
- Cache by lockfile hash; run the same commands locally and in CI; keep the pipeline fast and parallel.
- Gate deploys on tests and keep a tested rollback path.

## Checklist
- [ ] Reproducibility.
- [ ] Least-privilege tokens.
- [ ] Cache correctness.
- [ ] Artifact provenance.
- [ ] Test gates.
- [ ] Rollback.
- [ ] Protected environments.

## Common failure modes
- Secrets in logs.
- Mutable latest tags.
- Flaky gates.
- Deploy from untrusted forks.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
