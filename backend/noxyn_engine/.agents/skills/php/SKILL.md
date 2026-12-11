---
name: php
description: "Builds PHP applications with strict input, output, and dependency practices. Use when writing PHP, Laravel/Symfony code, Composer dependencies, or fixing injection and type-juggling bugs."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Backend, Data & APIs"
---

# PHP

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Use PDO prepared statements, `declare(strict_types=1)`, and `===`; escape output with `htmlspecialchars`.
- Hash passwords with `password_hash`; commit `composer.lock`.

## Checklist
- [ ] Composer lock.
- [ ] Parameterized sql.
- [ ] Output escaping.
- [ ] Session security.
- [ ] Error logging.
- [ ] Types.
- [ ] Tests.

## Common failure modes
- String-built sql.
- Display errors in production.
- Unsafe deserialization.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
