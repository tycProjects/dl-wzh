---
name: content-management
description: "Models editorial content and publishing workflows with clear roles and states. Use when building a CMS, draft/review/publish flows, content models, media handling, or localization of content."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Backend, Data & APIs"
---

# Content Management

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Model content states (draft, review, published, archived) with roles and audit history.
- Sanitize rich text, version content, and plan localization from the start.

## Checklist
- [ ] Content schema.
- [ ] Revisions.
- [ ] Permissions.
- [ ] Preview.
- [ ] Localization.
- [ ] Media lifecycle.
- [ ] Publishing status.

## Common failure modes
- Unstructured blobs.
- No revision history.
- Weak upload validation.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
