---
name: requirements-analysis
description: "Turns an ambiguous request into verifiable scope, assumptions, and acceptance criteria before building. Use when a request is vague, spans multiple stakeholders, lacks success criteria, or when starting a feature, project, or large change."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Engineering Practice"
---

# Requirements Analysis

## Core moves
1. **Restate** the goal in one or two sentences and who benefits.
2. **Surface unknowns.** Ask at most 3 questions whose answers would change the design; for the rest, state a labeled assumption and proceed.
3. Write **acceptance criteria** as observable behaviors (Given/When/Then or checklists) that a test or demo can prove.
4. Define **non-goals** and constraints (platform, deadlines, budget, compliance, performance targets).
5. Separate must-have from nice-to-have; propose the smallest valuable slice first.
6. Identify risks: dependencies, data, security/privacy, rollout.
7. Trace each requirement to a test or check.

## Gotchas
- Solutions disguised as requirements ("add a dropdown"): ask for the underlying need.
- Unmeasurable words ("fast", "intuitive"): attach a number or an observable.
- Hidden stakeholders and edge users (admins, support, offline, accessibility).
- Scope creep: record new asks as backlog items, not silent additions.

## Output
Goal, users, scope/non-goals, acceptance criteria, assumptions, open questions, risks, first slice.
