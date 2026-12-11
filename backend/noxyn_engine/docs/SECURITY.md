# Security and Approval Model

NØXYN CLI never executes arbitrary shell strings. It only runs a command whose executable and argument prefix match an allowlist entry in the project config, and only after `--approve` is supplied. The CLI does not run network commands. Review allowlists before use. Approval is not a guarantee that a command is safe; inspect its effects first. Secret scanning is heuristic and cannot guarantee detection.


## Third-party skills and plugins
Skills are instructions plus optional scripts that an agent will trust, and community skills have been reported with a meaningful rate of security problems. Before importing any skill, plugin, prompt pack, or MCP server: read every file, pin the commit, check the license, screen with `python noxyn.py lint --security <path>`, and run unfamiliar scripts only in a disposable sandbox. Details: `skills/skill-vetting/SKILL.md`. The scan is heuristic: `skill-vetting` itself triggers one expected false positive because it quotes the phrases it tells you to reject.

## Evals and credentials
`noxyn.py evals` reads API keys only from environment variables, never from files in this pack. Transcripts are stored under `.noxyn/eval-results/`; do not put secrets in eval prompts.

## Agent harness audit
`python noxyn.py audit [PATH] [--home]` reads agent settings, hooks, MCP definitions, instruction files, and skill scripts and reports risky patterns (auto-approved MCP servers, network-calling hooks, unpinned `npx` MCP packages, base-URL overrides, literal secrets, permission bypass, hidden Unicode). It never modifies files and makes no network calls. It is a heuristic screen; `skills/agent-harness-security` covers sandboxing, approvals, logging, and kill switches. `audit_harness.py` and that skill contain the patterns they teach you to block, so `lint --security` reports them as review items.
