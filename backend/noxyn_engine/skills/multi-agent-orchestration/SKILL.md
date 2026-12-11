---
name: multi-agent-orchestration
description: "Splits work across multiple agents with explicit task envelopes, non-overlapping write ownership, independent verification, and controlled integration. Use when delegating to subagents, parallelizing research or coding tasks, designing coordinator/worker setups, or deciding whether multi-agent is worth the cost."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.2.0"
  tier: deep
  domain: "AI & Agents"
---

# Multi-Agent Orchestration

## When it pays off
Parallelizable breadth (research, scanning many files), context isolation (keep the coordinator lean), and **independent verification** (a reviewer who did not write the code). When steps are tightly coupled or share heavy context, a single agent is cheaper and often better. Multi-agent runs can use many times the tokens of a single agent; budget for it.

## Core moves
- Coordinator owns the plan and integration. Each worker gets a **task envelope**: objective, inputs, allowed and forbidden paths, expected artifacts, acceptance criteria, test commands, edit permission (schema: `schemas/task-envelope.schema.json`).
- One writer per file at a time. Parallel agents do read-only exploration or edit disjoint paths/worktrees.
- Workers return compact results: findings, files changed, exact test output, risks, open questions; not their whole transcript.
- The coordinator **verifies** (re-runs tests, reads diffs) before integrating. A worker's claim is not evidence.
- Use separate agents for build and review; give the reviewer the spec and diff, not the builder's reasoning.
- Give each parallel writer its own git worktree or branch; merge through the coordinator after verification (`git-workflow`).
- Cap fan-out, depth, and retries; stop when marginal gains flatten. For unattended runs use a heartbeat and kill the whole process group on stall (`agent-harness-security`).

## Gotchas
- Conflicting assumptions across workers: share one source of truth (spec file) and re-sync after each merge.
- Hidden duplication of work; assign non-overlapping scopes.
- Agents that cannot spawn subagents in the host: run the role prompts in `agents/` sequentially instead.

## Verify
Check that merged output passes the full test suite, the diff matches the plan, and no two workers touched the same file unreviewed.
