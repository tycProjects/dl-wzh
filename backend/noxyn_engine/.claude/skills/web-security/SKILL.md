---
name: web-security
description: "Protects web applications against browser and HTTP-layer threats: XSS, CSRF, CORS mistakes, session/cookie issues, clickjacking, injection, and insecure headers. Use when building or reviewing web endpoints, forms, cookies, sessions, CORS/CSP configuration, redirects, uploads, or frontend code that renders user content."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Security & Privacy"
---

# Web Security

## Core moves
- **XSS:** encode output by context; avoid `innerHTML`/`dangerouslySetInnerHTML` with untrusted data; sanitize rich text with a vetted library; deploy a strict CSP (nonces/hashes) as defense in depth.
- **CSRF:** `SameSite=Lax/Strict` cookies plus anti-CSRF tokens for state-changing requests; verify `Origin`.
- **Cookies/sessions:** `HttpOnly`, `Secure`, `SameSite`, short lifetimes, rotate on login, invalidate on logout.
- **CORS:** explicit origin allowlist; never reflect arbitrary origins or use `*` with credentials.
- **Headers:** HSTS, `X-Content-Type-Options: nosniff`, `frame-ancestors`/clickjacking protection, `Referrer-Policy`, `Permissions-Policy`.
- **Redirects and URLs:** allowlist redirect targets; validate URLs fetched server-side (SSRF).
- **Uploads:** check type and size, store outside the web root, generate names, serve with safe content types.
- **JWT/tokens:** verify signature and algorithm, validate `exp`/`aud`/`iss`; avoid storing long-lived tokens in `localStorage` when XSS is plausible.
- `postMessage`: check `origin`; subresources: SRI for third-party scripts.

## Gotchas
- Framework auto-escaping is bypassed by raw HTML sinks and URL contexts (`javascript:` URLs).
- CORS is not authentication; it only relaxes browser reads.
- Open redirect plus OAuth can leak tokens.
- Security headers do not fix vulnerable code.

## Verify
Check headers with a scanner or `curl -I`; test XSS payloads in each input and render context; test CSRF on state-changing endpoints with a cross-site form; test CORS with a hostile `Origin`.
