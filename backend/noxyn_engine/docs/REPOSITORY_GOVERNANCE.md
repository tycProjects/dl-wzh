# Repository Governance

## Branches
- `main`: releasable, protected where repository settings permit.
- `feature/<short-name>`: scoped implementation.
- `fix/<short-name>`: bug fixes.
- `release/<version>`: stabilization only.

## Commit convention
Use Conventional Commits: `feat:`, `fix:`, `docs:`, `test:`, `refactor:`, `perf:`, `build:`, `ci:`, `chore:`. Keep each commit logically reviewable.

## Pull request gate
A PR must include purpose, change summary, tests and exact commands, screenshots for UI changes, security/privacy impact, migration/rollback notes, and known limitations. No green checkmark without executed checks.

## Required checks
Run the CI workflow, unit tests, strict skill lint, agent validation, manifest verification, and a human diff review. Add project-specific tests and type/lint checks.

## Secrets and releases
Use repository secrets or local environment variables. Never commit `.env`, tokens, private keys, user data, or model transcripts containing secrets. Release artifacts should include a checksum and a changelog.
