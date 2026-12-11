---
name: skill-authoring
description: "Creates, audits, and improves Agent Skills (SKILL.md) that trigger reliably and stay lean: names, trigger-rich descriptions, progressive disclosure, scripts, and evals. Use when writing a new skill, fixing a skill that does not trigger or gives weak results, reviewing skill quality, or converting repeated instructions into a reusable skill."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "AI & Agents"
---

# Skill Authoring

## Principles (from current official guidance)
- **Concise.** Add only what the model does not already know. Every token competes with the task.
- **Description is the trigger.** Third person; say what it does **and** when to use it, with the words users actually say. Be a little pushy; skills tend to under-trigger. Max 1,024 chars, no XML tags.
- **Name:** lowercase letters, digits, hyphens; at most 64 chars; no reserved words (`anthropic`, `claude`); matches the folder.
- **Progressive disclosure.** `SKILL.md` body under 500 lines; move detail to `references/` linked **one level deep** from SKILL.md; add a table of contents to files over ~100 lines; scripts go in `scripts/` and are run, not read.
- **Match freedom to fragility.** Open-ended judgment: guidance. Fragile sequences: exact commands or scripts.
- **Concrete over abstract:** one real example beats a paragraph of rules. Put non-obvious **gotchas** in SKILL.md itself.
- **Consistent terminology; no time-sensitive facts** (say "verify current docs" instead of hardcoding versions and limits).

## Workflow
1. Find the gap: run representative tasks **without** the skill; note concrete failures.
2. Write 3+ evals for those gaps (`evals/<skill>/evals.json`).
3. Write the minimal skill that fixes them.
4. Run with and without the skill on each model tier you ship; compare; read transcripts.
5. Tighten wording; test triggering with realistic prompts (including near-misses that should **not** trigger).
6. Validate: `python scripts/validate_skills.py` (NØXYN pack) or the official validator.

## Gotchas
- Generic "best practices" text changes nothing; ground the skill in real incidents, schemas, and conventions.
- Overlapping skills with similar descriptions confuse selection; sharpen boundaries.
- Windows-style paths and nested reference chains break file loading.
- Never bundle secrets or unreviewed third-party scripts (see `skill-vetting`).
