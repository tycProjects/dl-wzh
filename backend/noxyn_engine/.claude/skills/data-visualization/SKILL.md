---
name: data-visualization
description: "Presents data so readers can compare values and understand uncertainty. Use when choosing chart types, building dashboards, labeling axes, or fixing charts that mislead or confuse."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Backend, Data & APIs"
---

# Data Visualization

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Pick the chart by the comparison (trend, ranking, part-to-whole, distribution); start bar axes at zero; label units; avoid dual axes and 3D.

## Checklist
- [ ] Question.
- [ ] Encoding.
- [ ] Scale.
- [ ] Units.
- [ ] Labels.
- [ ] Accessibility.
- [ ] Context.
- [ ] Uncertainty.

## Common failure modes
- Truncated axes without notice.
- 3d clutter.
- Decorative chart types.
- Missing denominator.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
