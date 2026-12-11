---
name: bash-shell
description: "Writes portable shell automation with careful quoting and error handling. Use when writing or reviewing bash/sh scripts, CI shell steps, deployment scripts, or fixing quoting, word-splitting, and exit-code bugs."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Languages & Platforms"
---

# Bash and Shell

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Quote every expansion (`"$var"`), use arrays, `[[ ]]` in bash, and run `shellcheck`.
- `set -euo pipefail` helps but has edge cases; handle errors explicitly where it matters.
- Use `mktemp` with `trap` cleanup; never parse `ls`; use `find -print0 | xargs -0`; validate variables before `rm -rf`.

## Checklist
- [ ] Set behavior.
- [ ] Quoted expansions.
- [ ] Temp cleanup.
- [ ] Traps.
- [ ] Pipefail.
- [ ] Safe paths.
- [ ] Shellcheck.
- [ ] Portability.

## Common failure modes
- Eval.
- Word splitting.
- Parsing ls.
- Unsafe rm patterns.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
