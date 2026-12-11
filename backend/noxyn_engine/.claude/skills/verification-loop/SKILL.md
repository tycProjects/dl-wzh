---
name: verification-loop
description: "Defines and runs staged verification gates for a change: format and lint, types, build, unit tests, integration or end-to-end, security checks, diff review, and independent review, with a recorded pass or fail for each. Use before declaring work done, before opening a PR or release, when setting up CI or agent completion criteria, or when a result is claimed without evidence."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.2.0"
  tier: deep
  domain: "Engineering Practice"
---

# Verification Loop

Done means every gate required for this kind of change passed and the evidence is recorded.

## Gates (cheapest first; fix at the earliest failure, then rerun from there)
1. Format and lint
2. Type check
3. Build / compile
4. Unit tests (changed code, then the whole suite)
5. Integration or end-to-end tests for affected user journeys
6. Security checks: secret scan, dependency audit, authorization tests for new endpoints
7. Diff review: scope creep, leftover debug code, TODOs, accidental file changes, migrations and rollback
8. Independent review in a fresh context (separate agent or person) against the spec and diff

## Rhythm
- **Checkpoint mode:** run the fast gates (1-4 on changed code) after every meaningful edit.
- **Completion mode:** run the full set before saying done. Stop and escalate after about three failed fix loops instead of thrashing.
- **Cross-model review (optional):** sending a diff to a different provider can catch blind spots. Do it only with the owner's explicit consent, never with secrets or code they are not allowed to share.

## Report
| Gate | Command | Result | Notes |
|---|---|---|---|
| Lint | `...` | pass | |
| Tests | `...` | 214 passed, 0 failed | flaky: none |
Not run: <gate and reason>. Residual risk: <list>.

## Gotchas
- Running only the tests you just wrote; run the suite that could be affected.
- `|| true`, `--no-verify`, skipped or xfailed tests, and broadened lint ignores make gates green without making code correct.
- Cached or stale results. Rerun after the last edit.
- A rerun that passes after a failure is a flake to investigate, not a pass to report.
- Gates that need credentials or services you cannot reach: say "not run", never "passes".
- For agent evaluations use repeated trials: pass@k measures capability, pass^k reliability (see `agent-evaluation`).
