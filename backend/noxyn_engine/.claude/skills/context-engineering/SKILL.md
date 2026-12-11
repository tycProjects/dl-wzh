---
name: context-engineering
description: "Manages an agent's context window as a budget: what is always loaded versus loaded on demand, when to compact or restart, notes and handoff files, subagent isolation, MCP and tool-schema cost, and model routing. Use when sessions get long or sluggish, answers degrade or instructions are ignored, token use or cost is high, or when designing CLAUDE.md/AGENTS.md, rules, memory files, or session handoffs."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.2.0"
  tier: deep
  domain: "AI & Agents"
---

# Context Engineering

Optimize what is in the window; persist everything else outside it.

## Core moves
1. **Budget the always-loaded layer.** Instructions, rules, tool schemas, and MCP tool descriptions are paid on every turn. Keep them short, specific, and non-contradictory. Move procedures and reference into skills, which load on demand.
2. **Retrieve just in time.** Search, then read the needed line ranges; do not load whole files or full logs. Pipe noisy command output through `head`/`tail`/`grep` and keep a summary.
3. **Compact at boundaries, not mid-thought:** after a plan is agreed, after a feature passes its gates, before switching tasks. Do not compact in the middle of debugging.
4. **Persist state outside context:** a notes file (goal, decisions, current state, next steps, exact commands), git commits as checkpoints, a task list.
5. **Isolate exploration in subagents.** Let them read widely and return a short structured summary; the main thread keeps decisions.
6. **Trim the tool surface.** Every enabled MCP server adds schemas to context. Enable what the task needs; prefer a thin CLI or REST wrapper skill for simple integrations.
7. **Route models by job.** Use a faster, cheaper model for exploration, formatting, and mechanical edits; the strongest for planning, hard debugging, and security review. Verify cheap-model output with tests.
8. **Keep a stable prefix** where the platform offers prompt caching: static instructions first, volatile content last, avoid rewriting early text.

## Handoff note (write before ending or compacting)
```
Goal:            <one sentence + acceptance criteria>
Done:            <what is verified, with the command that proved it>
In progress:     <file/function, what remains>
Decisions:       <choice, reason, rejected alternative>
Next steps:      <ordered, each with a check>
Commands:        <build/test/lint exactly as run>
Risks/unknowns:  <list>
```

## Gotchas
- Summaries drop constraints. After compaction, restate acceptance criteria and forbidden actions.
- Quality degrades well before the window is full; long, noisy sessions drift.
- The same rule in three files is three times the cost and a chance to contradict itself.
- Notes go stale; date them and prune. Do not store secrets in notes or memory.
- Pasting a full stack trace or build log burns thousands of tokens; extract the first error and the relevant frames.
- Rules are always loaded, so install only the language and project packs you use.

## Verify
Track tokens (or cost) per merged change and the share of context taken by instructions and tool schemas before the first user message. A change helps only if cost drops without lowering gate pass rates.
