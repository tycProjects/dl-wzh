---
name: application-security
description: "Integrates security into design, code, and release: threat-aware design, input validation, authorization, secrets handling, dependency hygiene, and secure defaults. Use when writing or reviewing code that handles user input, authentication, data storage, file uploads, external requests, or secrets, and before releases of internet-facing features."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Security & Privacy"
---

# Application Security

## Core moves
1. **Threat-model the feature** (assets, actors, entry points, trust boundaries); see `threat-modeling`.
2. **Validate input** by allowlist at trust boundaries; **encode output** for its context (HTML, SQL, shell, URL).
3. **Parameterize** queries and commands; never build SQL/shell from strings.
4. **Authenticate and authorize on the server** for every request; enforce object-level checks (can *this* user access *this* record?). Deny by default.
5. **Secrets** in a secret manager or environment, never in code, logs, client bundles, or prompts. Rotate on exposure.
6. Use maintained crypto libraries and current algorithms; passwords with Argon2id/scrypt/bcrypt; never custom crypto.
7. **Dependencies:** pin, scan, and update; prefer fewer; review install scripts.
8. Safe defaults: least privilege, secure headers, limited error detail to users, rate limits, audit logs without sensitive data.
9. Guard against SSRF, path traversal, unsafe deserialization, and open redirects.

## Gotchas
- IDOR/BOLA (changing an ID in a request) is the most common serious flaw; test it explicitly.
- Client-side checks are UX, not security.
- Verbose errors, debug endpoints, and permissive CORS in production.
- Logging tokens, passwords, or full request bodies.
- Trusting `Host`, `X-Forwarded-*`, file names, MIME types, or JWT claims without verification.

## Verify
Test authorization across two accounts, malformed/oversized inputs, injection strings, and secret scanning (`python noxyn.py secrets`). Note findings by severity and what remains untested.
