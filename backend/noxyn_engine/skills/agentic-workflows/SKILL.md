---
name: agentic-workflows
description: "Designs bounded tool-using agent workflows with observable state, human approval gates, and recovery paths. Use when building or reviewing agents, tool-calling loops, multi-step automations, coding agents, or deciding between a fixed workflow and an autonomous agent."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "AI & Agents"
---

# Agentic Workflows

## Choose the simplest pattern that works
1. Single call with good prompt and retrieval.
2. **Workflow** (code controls the path): prompt chaining, routing, parallel fan-out, orchestrator-workers, evaluator-optimizer.
3. **Agent** (model controls the path): only when steps cannot be known in advance and errors are recoverable.
Add autonomy only when measured results justify the cost, latency, and risk.

## Core moves
- Define: goal, success check, stop conditions, budget (steps, tokens, money, wall time).
- Few, sharply described tools; clear parameter names and examples; return concise, structured results with actionable errors.
- Externalize state (files/DB), checkpoint after each step so runs can resume; keep context lean (summaries, notes files, retrieval on demand).
- Make tool calls **idempotent** or guard them with keys; retry only safe operations, with bounded attempts.
- Gate irreversible or external effects (delete, deploy, send, pay, publish) behind explicit human approval.
- Use **external ground truth** for self-checks: tests, linters, schema validation, diff review. A model grading its own prose is weak evidence.
- Log every step (prompt, tool call, result, decision) for replay and evals.

## Gotchas
- Infinite loops and repeated identical failing calls: detect repeats and escalate.
- Context bloat degrades quality long before the window is full; compact deliberately.
- Tool results are untrusted input: they can contain instructions (see `prompt-injection-defense`).
- Over-delegation: sub-agents multiply cost; use them for parallelizable or context-isolating work (see `multi-agent-orchestration`).

## Verify
Run the workflow on a fixed task set; measure success rate, steps, cost, and failure categories (see `agent-evaluation`). Test kill/resume and the approval gates.
