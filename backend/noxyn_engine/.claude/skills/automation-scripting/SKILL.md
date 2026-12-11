---
name: automation-scripting
description: "Automates repetitive work with safe inputs, repeatability, and clear failure output. Use when writing glue scripts, cron jobs, batch file processors, data-cleanup scripts, or any task the user will run more than once."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Engineering Practice"
---

# Automation Scripting

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Make scripts idempotent with a dry-run mode and clear exit codes; validate inputs and log what changed.
- Never hardcode secrets or absolute personal paths.

## Checklist
- [ ] Dry run.
- [ ] Idempotence.
- [ ] Quoting.
- [ ] Timeouts.
- [ ] Exit codes.
- [ ] Logging.
- [ ] Least privilege.
- [ ] Cleanup.

## Common failure modes
- Unquoted shell variables.
- Silent failure.
- Irreversible default behavior.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
