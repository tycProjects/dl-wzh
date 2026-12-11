---
name: html-semantic
description: "Uses HTML elements according to meaning and interaction behavior. Use when writing markup, forms, landmarks, headings, buttons vs links, or fixing structure that breaks accessibility and SEO."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Web & Frontend"
---

# Semantic HTML

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- `button` for actions, `a[href]` for navigation; one `h1`, headings in order; labels tied to inputs.
- Use landmarks (`header`, `nav`, `main`, `footer`), set `lang`, and use tables only for tabular data.

## Checklist
- [ ] Landmarks.
- [ ] Heading order.
- [ ] Form labels.
- [ ] Native controls.
- [ ] Alt text.
- [ ] Validation.
- [ ] Progressive enhancement.

## Common failure modes
- Div soup.
- Clickable non-controls.
- Invalid nesting.
- Missing document language.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
