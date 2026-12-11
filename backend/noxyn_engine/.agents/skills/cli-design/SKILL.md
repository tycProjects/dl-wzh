---
name: cli-design
description: "Designs command-line tools that are discoverable, scriptable, and safe. Use when building a CLI, choosing flags/subcommands, exit codes, output formats (human vs JSON), help text, or interactive prompts."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: standard
  domain: "Engineering Practice"
---

# CLI Design

**Method:** inspect first, make the smallest change, verify with a real check, report evidence. Apply `engineering-quality-bar` for high-stakes or irreversible work.

## Gotchas
- Follow conventions: `--help`, `--version`, `-` for stdin/stdout, exit 0 on success and non-zero on failure.
- Offer machine-readable output (`--json`); send errors to stderr; confirm before destructive actions and support `--yes`/`--dry-run`.

## Checklist
- [ ] Help.
- [ ] Predictable exit codes.
- [ ] Stdout/stderr.
- [ ] Stable flags.
- [ ] Dry-run.
- [ ] Validation.
- [ ] Config precedence.

## Common failure modes
- Ambiguous flags.
- Noisy machine output.
- Destructive defaults.
- Breaking scripts.

## Freshness
Where behavior depends on a changing SDK, framework, or platform limit, check the official docs for the exact version in use.
