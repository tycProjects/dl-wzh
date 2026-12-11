---
name: engineering-quality-bar
description: "Applies a pre-delivery quality gate to substantial work: requirement trace, verification evidence, adversarial self-review, honest reporting, and calibration for the model tier in use. Use before finalizing any non-trivial code, plan, analysis, or document, when output must be production-grade, or when running on a smaller or faster model that needs more explicit structure."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.2.0"
  tier: deep
  domain: "Engineering Practice"
---

# Engineering Quality Bar

The goal is consistently senior-level output from any capable model. Skills cannot add capability a model lacks; they remove avoidable mistakes and make weak spots visible.

## 1. Scale effort to the task
- **Trivial** (typo, rename, one-line answer): do it, check it, stop.
- **Standard** (feature, bug, analysis): inspect, plan briefly, implement minimally, verify.
- **High-stakes** (security, money, data migration, public API, production change): write the plan first, identify failure modes, get approval for irreversible steps, verify with independent checks, and say what remains unverified.

## 2. Think before building
- Restate the goal and acceptance criteria. Name the riskiest assumption and test it first.
- If two readings of the request lead to different work, ask one precise question; otherwise state the assumption and proceed.
- Choose the simplest design that meets the requirement. No speculative abstraction.

## 3. Change surgically
- Touch only what the task requires; match existing style and architecture; mention (do not silently fix) unrelated problems.
- Prefer boring, well-supported tools. Do not invent APIs, flags, versions, file contents, or results. When unsure, look it up in current official docs or say so.

## 4. Verify with evidence
- Run the narrowest real check first (test, type check, lint, build, reproduction), then widen. Gate list and report format: `verification-loop`; test-first discipline: `tdd-workflow`. A check you did not run is "not verified", never "passes".
- For bugs: demonstrate the failure before and the fix after. For analysis: sanity-check magnitudes and a second method. For writing: re-read against the brief.

## 5. Adversarial self-review (before delivering)
Ask: What requirement did I miss? What input breaks this (empty, huge, malformed, concurrent, hostile)? What did I assume? What would a skeptical reviewer ask? Is any claim unsupported? Could this harm data or users? Fix findings, then deliver.

## 6. Report honestly
Summary, what changed, checks run and results, assumptions, known limits, next step. Short and scannable; no filler; no overstated confidence.

## Model-tier calibration
| Tier | Typical risk | Adjust |
|---|---|---|
| Small/fast models | Skip steps, guess APIs, shallow edge cases | Follow the checklist literally; keep tasks small; require tool-based verification; use examples |
| Mid-tier | Good defaults, occasional overreach | Enforce plan-then-implement and the self-review pass |
| Frontier reasoning models | Over-engineering, scope creep, long outputs | Keep instructions lean; state constraints and success criteria; ask for minimal diffs |

Test any skill or prompt on each tier you ship, using `python noxyn.py evals`.
