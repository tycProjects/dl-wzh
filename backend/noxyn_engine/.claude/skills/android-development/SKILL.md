---
name: android-development
description: "Builds Android apps with lifecycle-aware state, permissions, and device compatibility (Kotlin, Jetpack Compose, ViewModel, Room, WorkManager). Use when working on Android code, Gradle builds, runtime permissions, background work, or Play Store release issues."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Languages & Platforms"
---

# Android Development

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Collect flows with lifecycle awareness; expect process death and restore state.
- Do background work with WorkManager; never hold Activity/Context in long-lived objects; test R8/ProGuard release builds.

## Checklist
- [ ] Activity lifecycle.
- [ ] Process death.
- [ ] Permissions.
- [ ] Background limits.
- [ ] Accessibility.
- [ ] Offline behavior.
- [ ] Signing.

## Common failure modes
- Assuming process stays alive.
- Broad permissions.
- Blocking main thread.
- Leaking context.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
