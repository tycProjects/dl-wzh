# Contributing to NØXYN

1. Read `AGENTS.md`, `docs/REPOSITORY_GOVERNANCE.md`, and the relevant skill.
2. Open an issue for large changes and define acceptance criteria.
3. Create a focused branch and keep changes minimal.
4. Add or update tests and docs.
5. Run `python noxyn.py doctor`, `python noxyn.py lint --strict`, and `python -m unittest discover -s tests -v`.
6. Inspect `git diff --check` and review the final diff.
7. Submit a PR using the template.

Do not commit secrets, generated caches, model weights, or private datasets.
