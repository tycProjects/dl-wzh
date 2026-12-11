---
name: docker-containers
description: "Builds small, reproducible, secure container images and runtime configurations. Use when writing Dockerfiles, Compose files, fixing image size or build cache issues, or hardening containers."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "DevOps & Reliability"
---

# Docker Containers

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Order layers for cache: copy dependency manifests, install, then copy source.
- Multi-stage builds, non-root `USER`, pinned base images (tag or digest), and a `.dockerignore` that excludes `.git` and secrets.
- Secrets baked into any layer persist in image history; use build secrets or runtime injection.
- Use exec-form `CMD ["app"]` so signals reach the process; add a `HEALTHCHECK`.

## Checklist
- [ ] Minimal base.
- [ ] Pinned inputs.
- [ ] Non-root.
- [ ] Health checks.
- [ ] Signals.
- [ ] Image scanning.
- [ ] Secret handling.
- [ ] Resource limits.

## Common failure modes
- Root runtime.
- Secrets in layers.
- Oversized images.
- Assuming container equals sandbox.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
