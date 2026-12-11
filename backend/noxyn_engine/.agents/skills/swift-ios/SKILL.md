---
name: swift-ios
description: "Builds iOS software with lifecycle, concurrency, and privacy controls. Use when writing Swift/SwiftUI/UIKit, async/await and actors, App Store requirements, permissions, or iOS-specific debugging."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Languages & Platforms"
---

# Swift and iOS

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Update UI on the main actor; avoid retain cycles with `[weak self]`; prefer Swift concurrency over ad-hoc threads.
- Provide permission usage strings and follow current App Store privacy requirements (verify in Apple docs).

## Checklist
- [ ] Swift concurrency.
- [ ] Actor isolation.
- [ ] Permissions.
- [ ] Keychain.
- [ ] Lifecycle.
- [ ] Accessibility.
- [ ] Signing.

## Common failure modes
- Force unwrap untrusted input.
- Detached tasks.
- Sensitive data in logs.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
