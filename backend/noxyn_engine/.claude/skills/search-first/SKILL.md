---
name: search-first
description: "Researches before building: search the repository, installed dependencies, standard library, and official docs, then vet external libraries, and decide adopt, extend, or build with a recorded reason. Use before writing new utilities, adding a dependency, integrating an API, or implementing something that may already exist, and when asked how to do X in an unfamiliar library."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.2.0"
  tier: deep
  domain: "Engineering Practice"
---

# Search First

Writing code is the most expensive way to find out something already exists.

## Steps (time-box each)
1. **Repo:** search for existing helpers, patterns, and similar features (`grep`/semantic search on names, error strings, domain words). Read how neighbors do it.
2. **Dependencies already installed:** check the lockfile and standard library before adding anything.
3. **Official docs** for the exact version in use (APIs and limits change; do not rely on memory).
4. **Ecosystem search** for maintained libraries if 1-3 fail.
5. **Vet candidates:** maintenance activity, release cadence, open security advisories, license compatibility, size and transitive dependencies, API fit, test quality. Popularity alone is not trust.
6. **Decide:** adopt, extend, or build. Write one line of rationale; for non-trivial choices record it (`DECISIONS.md`/ADR).

## Output
| Option | Fit | Maintenance | License | Risk | Verdict |
|---|---|---|---|---|---|

## Gotchas
- Typosquatted or look-alike package names: verify the exact name and publisher before installing.
- Copying snippets from unknown sources imports their bugs and licenses.
- Dependency bloat for a ten-line function; not-invented-here for a payment library. Match the choice to risk and size.
- Docs for another major version look right and fail at runtime; check the version.
- Broad searches burn context; use targeted queries and read only the relevant ranges (see `context-engineering`).
- A new dependency changes your supply chain: pin it and review install scripts (`skill-vetting`, `application-security`).
