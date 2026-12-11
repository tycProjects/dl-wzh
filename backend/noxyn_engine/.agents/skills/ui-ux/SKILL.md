---
name: ui-ux
description: "Designs interaction flows that help users understand choices and recover from errors. Use when designing screens, onboarding, forms, navigation, empty/error/loading states, or critiquing usability."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Web & Frontend"
---

# UI/UX

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Make system status visible and actions reversible; confirm or allow undo for destructive actions.
- Design empty, loading, error, and success states with the same care as the happy path.
- Validate flows with 3-5 real users; observe behavior instead of asking opinions.

## Checklist
- [ ] User goal.
- [ ] Information hierarchy.
- [ ] Affordances.
- [ ] Feedback.
- [ ] Accessibility.
- [ ] Consistency.
- [ ] Usability tests.

## Common failure modes
- Design by taste only.
- Hidden status.
- Destructive action without recovery.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
