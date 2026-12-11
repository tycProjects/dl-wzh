---
name: code-review
description: "Reviews changes for correctness, security, data integrity, compatibility, tests, and maintainability with prioritized, actionable findings. Use when asked to review a PR, diff, patch, or AI-generated code, or before merging or releasing a change."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Engineering Practice"
---

# Code Review

## Priorities (review in this order)
1. **Does it do what was intended?** Compare the diff to the issue/spec; look for missing cases, wrong assumptions, off-by-one, null/empty, concurrency, error paths.
2. **Security and data integrity:** untrusted input, authz checks, injection, secrets, migrations, transactions, irreversible operations.
3. **Compatibility:** public API/schema changes, rollout and rollback safety, feature flags.
4. **Tests:** do they fail without the change? Do they cover edge/failure cases or only the happy path?
5. **Performance and resource use** where the code is hot or unbounded.
6. **Maintainability:** naming, structure, duplication, docs. Style is for automated tools.

## Moves
- Read tests first, then the diff, then surrounding code; look for what is **missing** (error handling, tests, docs, cleanup, migration, flag).
- Run the code or tests when possible; say what you ran.
- Each finding: severity (blocker/major/minor/nit/question), `file:line`, why it matters, a concrete fix or question. Group repeats.
- Separate "must fix before merge" from "follow-up". Praise specific good decisions briefly.
- Review the change, not the author; avoid rewriting to personal taste.

## Gotchas
- AI-generated code: check it compiles, handles errors, does not invent APIs, and does not weaken validation to pass tests.
- Large diffs hide risk; ask to split or review by concern.
- Do not approve what you did not understand; ask.

## Output
Summary verdict, blockers, majors, minors/nits, questions, tests reviewed/run.
