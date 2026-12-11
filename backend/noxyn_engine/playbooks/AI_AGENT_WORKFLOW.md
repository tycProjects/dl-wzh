# Safe AI Agent Workflow

1. Translate the request into a task envelope with objective, constraints, allowed paths, and acceptance criteria.
2. Inspect repository instructions and classify untrusted content.
3. Delegate only bounded tasks with one clear owner per file set.
4. Use tools through explicit schemas and least-privilege scopes.
5. Require approval for destructive, external, financial, publishing, or credential-related actions.
6. Validate every tool result; never trust self-reported completion.
7. Run deterministic tests and inspect the diff.
8. Stop on missing permissions, unclear scope, or repeated failures.
9. Return a factual report with evidence and unverified items.
