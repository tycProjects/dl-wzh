---
name: accessibility
description: "Builds and audits interfaces for keyboard, screen-reader, low-vision, motor, and cognitive accessibility against WCAG 2.2 AA. Use when building or reviewing UI, forms, modals, focus order, color contrast, ARIA, touch targets, or any request mentioning a11y, screen readers, or inclusive design."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Web & Frontend"
---

# Accessibility

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Use native elements first; add ARIA only to fill gaps; every control needs an accessible name and visible focus.
- Everything must work by keyboard; keep text contrast at least 4.5:1 and never rely on color alone.
- Announce dynamic changes (`aria-live`), respect `prefers-reduced-motion`, and keep targets large enough (WCAG 2.2 sets a 24 CSS px minimum).

## Checklist
- [ ] Semantic structure.
- [ ] Keyboard reachability.
- [ ] Visible focus.
- [ ] Labels and names.
- [ ] Contrast.
- [ ] Motion preferences.
- [ ] Zoom/reflow.
- [ ] Screen-reader status updates.

## Common failure modes
- Color-only meaning.
- Inaccessible custom widgets.
- Focus traps.
- Unlabeled controls.
- Tiny hit targets.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
