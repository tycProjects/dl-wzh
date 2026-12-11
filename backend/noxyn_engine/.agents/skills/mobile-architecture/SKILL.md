---
name: mobile-architecture
description: "Structures mobile apps around lifecycle, offline state, navigation, and platform contracts. Use when designing iOS/Android/React Native/Flutter app architecture, sync and offline behavior, or state restoration."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Languages & Platforms"
---

# Mobile Architecture

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Assume offline and flaky networks: local source of truth, sync queue, conflict policy.
- Handle lifecycle (backgrounding, process death) and design navigation state to be restorable.

## Checklist
- [ ] Unidirectional state.
- [ ] Lifecycle.
- [ ] Offline cache.
- [ ] Deep links.
- [ ] Secure storage.
- [ ] Accessibility.
- [ ] Tests.

## Common failure modes
- Assuming process lifetime.
- Storing secrets in preferences.
- Blocking ui thread.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
