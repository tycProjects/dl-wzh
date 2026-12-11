---
name: oauth-oidc
description: "Integrates delegated identity with correct redirect, scope, and token handling. Use when implementing Sign in with Google/GitHub, OAuth 2.x flows, PKCE, OpenID Connect, token refresh, or reviewing OAuth security."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Security & Privacy"
---

# OAuth and OpenID Connect

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Use Authorization Code with PKCE for browser/mobile clients; do not use the implicit flow.
- Validate `state`, `nonce`, exact redirect URIs, and ID-token signature, `iss`, `aud`, `exp`.
- ID tokens prove authentication; access tokens call APIs. Do not swap them. Request minimal scopes; rotate refresh tokens.

## Checklist
- [ ] Authorization code with pkce where appropriate.
- [ ] State.
- [ ] Nonce.
- [ ] Exact redirects.
- [ ] Audience.
- [ ] Issuer.
- [ ] Token lifecycle.

## Common failure modes
- Implicit assumptions.
- Wildcard redirect uri.
- Storing tokens insecurely.
- Confusing oauth with identity.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
