---
name: debugging
description: "Finds root causes through evidence-driven reproduction, isolation, and verification instead of guessing. Use when something fails, regresses, behaves intermittently, or a fix 'did not work', including flaky tests, production errors, and 'it works on my machine' reports."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Engineering Practice"
---

# Debugging

## Method
1. **Read the evidence:** full error, stack, logs, exact inputs, versions, environment. Do not paraphrase the error from memory.
2. **Reproduce** reliably, then **minimize** (smallest input, fewest steps, fewest dependencies). If you cannot reproduce, add observability instead of guessing.
3. **Hypothesize**, list 2-3 candidate causes, and pick the experiment that best separates them. Change one variable at a time.
4. **Localize** by bisecting: `git bisect` for regressions, binary-search the pipeline for data bugs, toggle features/flags, compare a working vs failing environment.
5. **Fix the cause**, not the symptom. Ask "why was this state possible?" until the answer is a missing invariant, bad assumption, or race.
6. **Prove it:** a test that fails before the fix and passes after; rerun the original reproduction; check neighbors with the same pattern.
7. Remove debug code; write down root cause and prevention.

## Gotchas
- A fix that "works" without an explanation usually hides the bug. Keep going until you can explain it.
- Intermittent failures: suspect timing, shared state, ordering, time zones, random seeds, resource exhaustion, caches.
- Do not trust logs alone: confirm logging itself is not changing timing or swallowing errors.
- Recent diffs and dependency/config changes are the highest-prior suspects.
- Verify you are running the code you think you are (stale build, wrong branch, cached image).

## Output
Symptom, reproduction, root cause, fix, regression test, evidence run, remaining risk.
