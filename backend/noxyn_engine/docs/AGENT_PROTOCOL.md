# Agent Handoff Protocol

Each delegated task must specify: objective, context, allowed paths, forbidden paths, expected artifacts, acceptance criteria, test commands, and whether edits are permitted. Return: findings, files changed, tests and exact outcomes, risks, and questions. Coordinator verifies every result before integration. If the host cannot spawn agents, use these role prompts sequentially in the same session.

Delegation is one level deep: the lead starts subagents, and subagents do not start others. Brief with `templates/AGENT_TASK.md`; a subagent knows only its brief. Default team and install steps: `docs/AGENT_TEAM.md`.


## Local team runner
For local-only model workflows, use `scripts/local_team.py`. Its default pipeline is planner → architect → builder → tester → security → reviewer. It passes prior role outputs forward but does not expose tools or permit source modifications. Human review remains mandatory before applying suggestions.
