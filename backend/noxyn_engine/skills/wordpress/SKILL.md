---
name: wordpress
description: "Maintains WordPress sites with secure extensions, updates, and content workflows. Use when writing themes/plugins, hooks, WP_Query, hardening, or troubleshooting WordPress performance and updates."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Backend, Data & APIs"
---

# WordPress

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Use hooks and child themes, never edit core. Escape output (`esc_html`, `esc_attr`, `esc_url`), sanitize input, verify nonces and capabilities (`current_user_can`).
- Use `$wpdb->prepare` for SQL; keep plugins few and updated; back up before updates.

## Checklist
- [ ] Plugin provenance.
- [ ] Updates.
- [ ] Roles.
- [ ] Backups.
- [ ] Staging.
- [ ] Sanitization.
- [ ] Performance.
- [ ] Restore test.

## Common failure modes
- Nulled plugins.
- Editing production directly.
- Abandoned extensions.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
