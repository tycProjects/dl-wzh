---
name: data-analysis
description: "Turns data into defensible answers through cleaning, analysis, and uncertainty checks. Use when exploring CSV/SQL/dataframes, computing metrics, comparing groups, checking a hypothesis, or when numbers need a sanity check."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Backend, Data & APIs"
---

# Data Analysis

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Inspect distributions, missing values, duplicates, units, and join keys before computing anything.
- Sanity-check totals against a known source; look for confounders; report uncertainty, not just point estimates.
- Keep the analysis reproducible (script or notebook with fixed inputs).

## Checklist
- [ ] Data provenance.
- [ ] Missingness.
- [ ] Units.
- [ ] Definitions.
- [ ] Outliers.
- [ ] Leakage.
- [ ] Reproducibility.
- [ ] Limitations.

## Common failure modes
- Correlation as causation.
- Silent row drops.
- Cherry-picking.
- Misleading axes.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
