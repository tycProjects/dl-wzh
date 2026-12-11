---
name: frontend
description: "Builds responsive, accessible, resilient client UIs with clear state boundaries, loading/empty/error states, and good Core Web Vitals. Use when building or reviewing web UI, components, forms, client-side data fetching, state, routing, or fixing layout, performance, or accessibility problems."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Web & Frontend"
---

# Frontend

## Core moves
- Semantic HTML first (`button`, `a`, `label`, landmarks, headings); add ARIA only to fill gaps.
- Design **every state**: loading, empty, error, partial, offline, success. Show progress, allow retry, never leave blank screens.
- Keep state as local as possible; separate **server state** (cached remote data) from **UI state**; derive instead of duplicating.
- Forms: visible labels, inline validation, preserve input on error, disable double submit, clear success feedback.
- Responsive by default (fluid layouts, container/media queries, touch targets >= 44 px); respect `prefers-reduced-motion` and color-scheme.
- Performance: size images and lazy-load, code-split, avoid layout shift (reserve space), minimize main-thread work; track LCP, INP, CLS.
- Keyboard and screen-reader pass for every interactive component.

## Gotchas
- Layout shift from images/fonts without dimensions; huge bundles from one dependency; re-render storms from unstable props.
- Race conditions in fetch-on-input: cancel or ignore stale responses.
- Storing secrets or trusting client-side validation/authorization.
- Fixed-height containers breaking with long text or translations.
- Hydration mismatches from non-deterministic rendering (dates, random).

## Verify
Test at phone and desktop widths, keyboard-only, with throttled network, with empty/error responses, and with long text. Run Lighthouse or equivalent and report numbers.
