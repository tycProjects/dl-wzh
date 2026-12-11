---
name: git-workflow
description: "Uses version control for traceable, reversible collaboration: small commits, clear messages, safe branching, rebasing, bisecting, and recovery. Use when committing, branching, resolving conflicts, cleaning history, undoing mistakes, preparing PRs, or removing leaked secrets."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Engineering Practice"
---

# Git Workflow

## Core moves
- Small, atomic commits that build and pass tests; imperative subject (<= 72 chars), body explains **why**. Conventional Commits if the project uses them.
- Branch per change; keep branches short-lived; rebase or merge per project policy, consistently.
- Inspect before acting: `git status`, `git diff`, `git log --oneline --graph -20`.
- Never rewrite shared history. When updating your own pushed branch use `git push --force-with-lease`, never plain `--force`.
- Undo safely: `git restore` (working tree), `git revert` (published commits), `git reset` (local only), `git reflog` to recover "lost" commits.
- Find regressions with `git bisect`; find who/why with `git blame` and `git log -S`.
- PRs: link the issue, describe what/why/how tested, keep them reviewable.

## Gotchas
- Committed secrets stay in history: rotate the secret first, then clean history if needed; deleting the file is not enough.
- Large binaries bloat repos; use LFS or external storage.
- `git add -A` can stage junk or secrets; review with `git diff --staged`.
- Merge conflicts: understand both sides' intent; run tests after resolving.
- Destructive commands (`reset --hard`, `clean -fd`, force push, branch delete) need explicit approval.

## Verify
After history operations, confirm the tree matches intent (`git diff <expected>`), tests pass, and nothing unrelated changed.
