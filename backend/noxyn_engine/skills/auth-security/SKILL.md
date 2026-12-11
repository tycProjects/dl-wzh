---
name: auth-security
description: "Protects identity, sessions, permissions, secrets, and authorization decisions. Use when implementing login, password handling, sessions/JWTs, roles and permissions, API keys, password reset, MFA, or reviewing access control for IDOR/privilege escalation."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Security & Privacy"
---

# Authentication and Authorization

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Authorize every request on the server at object level (is *this* user allowed *this* record).
- Hash passwords with Argon2id, scrypt, or bcrypt; compare secrets in constant time; rate-limit login; use generic messages to avoid account enumeration.
- Rotate session IDs on login; invalidate on logout and password change; reset tokens are single-use, short-lived, and stored hashed.
- Prefer a vetted identity provider/library over custom auth.

## Checklist
- [ ] Threat model.
- [ ] Least privilege.
- [ ] Secure session lifecycle.
- [ ] Mfa where appropriate.
- [ ] Csrf.
- [ ] Token storage.
- [ ] Auditability.
- [ ] Recovery path.

## Common failure modes
- Client-trusted roles.
- Long-lived secrets.
- Weak reset flow.
- Confused deputy.
- Authorization only in ui.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
