---
name: cryptography-fundamentals
description: "Uses established cryptographic primitives correctly and manages keys safely. Use when choosing hashing, encryption, signatures, KDFs, random sources, or TLS settings, or reviewing code that handles keys, tokens, or sensitive data at rest."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Security & Privacy"
---

# Cryptography Fundamentals

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Use vetted libraries and AEAD modes (AES-GCM, ChaCha20-Poly1305); never reuse a nonce with the same key.
- Use a CSPRNG for keys and tokens (`secrets`, `crypto.randomBytes`), never `Math.random`.
- Hashing is not encryption. Passwords need a slow KDF; message authentication needs HMAC or AEAD.
- Separate keys by purpose, rotate them, and keep them out of code and logs.

## Checklist
- [ ] Threat model.
- [ ] Vetted libraries.
- [ ] Authenticated encryption.
- [ ] Key rotation.
- [ ] Randomness.
- [ ] Protocol review.

## Common failure modes
- Custom cryptography.
- Hardcoded keys.
- Nonce reuse.
- Encryption without authentication.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
