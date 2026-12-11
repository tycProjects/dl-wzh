---
name: agent-evaluation
description: "Measures whether an AI agent or prompt reliably completes tasks using task sets, deterministic graders, rubric/LLM judges, repeated trials, and transcript review. Use when building evals, comparing models or prompts, checking a skill's value against a baseline, or diagnosing regressions in agent behavior."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "AI & Agents"
---

# Agent Evaluation

## Core moves
1. **Collect tasks from reality:** real failures, edge cases, and tasks users actually ask. Start with 20-50; unambiguous, with a known good outcome.
2. **Grade outcomes, not just wording.** Prefer deterministic checks (tests pass, file exists, schema valid, DB state correct). Use rubric-based LLM judges for subjective quality, with a clear rubric and periodic human calibration.
3. **Run each task multiple times** (non-determinism). Track pass@k (any of k succeeds) for capability and pass^k (all k succeed) for reliability.
4. **Compare against a baseline:** same task without the skill/prompt, and across the model tiers you intend to ship.
5. Track cost, latency, tool calls, and error categories alongside accuracy.
6. **Read transcripts.** Scores hide why failures happen; sample failures and passes.
7. Keep two suites: capability (hard, improving) and regression (must stay green).

## Gotchas
- Ambiguous tasks or wrong graders make scores meaningless; fix the eval before blaming the agent.
- Graders can be gamed (agent edits the test); isolate graders and reset environments between runs.
- LLM judges prefer longer, confident answers; use pairwise comparisons or explicit rubrics and check judge agreement with humans.
- Overfitting: do not tune the prompt on the same tasks you report.

## Eval case format used in this pack
`evals/<skill>/evals.json`: `{ "skills": [...], "query": "...", "files": [], "expected_behavior": ["observable, checkable behaviors"] }`. Run with `python noxyn.py evals --help`.

## Verify
A change ships only if capability improves or holds and the regression suite stays green across target models.
