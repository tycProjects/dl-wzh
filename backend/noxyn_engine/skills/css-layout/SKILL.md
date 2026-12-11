---
name: css-layout
description: "Creates robust layouts that adapt to content, viewport, and user settings (flexbox, grid, container queries). Use when fixing overflow, alignment, responsive breakpoints, z-index/stacking issues, or building page and component layouts."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Web & Frontend"
---

# CSS Layout

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Flex/grid children need `min-width: 0` to shrink; otherwise long content overflows.
- `100vh` ignores mobile dynamic toolbars; use `dvh`/`svh` where supported.
- `z-index` only competes within a stacking context; `transform`, `opacity`, and positioned elements create new ones.
- Prefer `gap`, `clamp()`, and intrinsic sizing over fixed heights and magic margins.

## Checklist
- [ ] Layout primitives.
- [ ] Intrinsic sizing.
- [ ] Responsive breakpoints.
- [ ] Overflow.
- [ ] Stacking context.
- [ ] Reduced motion.

## Common failure modes
- Fixed heights for text.
- Selector wars.
- Unnecessary absolute positioning.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
