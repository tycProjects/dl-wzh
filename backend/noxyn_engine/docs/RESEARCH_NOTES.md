# Research Notes (v5.1 upgrade, December 2026)

Purpose: record what was learned from current sources and how it changed this pack. Source content is **referenced, not bundled**; all skill text in this pack is original.

## Sources consulted
- Anthropic, *Skill authoring best practices* (platform docs): concise bodies, descriptions that say what **and** when, third-person voice, progressive disclosure (<500 lines, references one level deep), match instruction freedom to fragility, build evals first, test on every model tier. https://platform.claude.com/docs/en/agents-and-tools/agent-skills/best-practices
- Agent Skills documentation, *Best practices*: ground skills in real expertise (incidents, runbooks, conventions) rather than generic advice; keep gotchas inside SKILL.md; keep SKILL.md under about 5,000 tokens. https://agentskills.io/skill-creation/best-practices
- Google Developers Blog, *Developer's Guide to Building ADK Agents with Skills* (Apr 2026): layered loading (metadata, instructions, resources), meta-skills that generate skills, keep a human in the loop and test generated skills. https://developers.googleblog.com/developers-guide-to-building-adk-agents-with-skills
- arXiv 2605.03353 (SkCC, May 2026): skill portability problems across agent frameworks; cites an audit reporting that over a third of community skills contained security vulnerabilities, some malicious. https://arxiv.org/abs/2605.03353
- Practitioner guides on writing skills (for example flaviocopes.com course on Agent Skills): generic "best practices" generated without real experience change nothing; discovery paths differ by agent (`~/.claude/skills`, `~/.agents/skills`).
- Community roundups of popular skill repositories (secondhand social posts; star counts unverified): official Anthropic skills, methodology packs (spec, plan, test, review), "think first, keep it simple, change only what is needed" rule sets, UI-quality skills, concise-output skills.

## What the original v5.0.0 pack did, and the gap
| Finding | Evidence | Change in 5.1.0 |
|---|---|---|
| All 112 skills shared one boilerplate body (about 80% identical) | skills were ~3.3 KB with 8 checklist bullets of domain content | Rebuilt: deep tier with worked patterns and gotchas; standard tier trimmed and given concrete gotchas |
| One-line descriptions without triggers | Official guidance says the description is the trigger | Every description rewritten: third person, what + "Use when ...", trigger terms |
| No evals | Official guidance: at least three, test on each tier | 34 deep skills x 3 evals plus a runner with baseline and multi-model comparison |
| Routing knew 10 keywords | `route` used a fixed table | Weighted TF-IDF routing over all skill descriptions with synonyms; high-stakes detection |
| `.agents/skills` held 40 stubs that disagreed with `skills/` | stub files vs full files | `python noxyn.py sync` regenerates `.agents/skills` and `.claude/skills` from `skills/` |
| `.claude/agents` files had no frontmatter | Claude Code subagents need name and description | Added valid frontmatter, tool scoping, real role prompts |
| Config said 4.0.0 in a 5.0 pack; manifest not self-checking | `noxyn.config.json` | Version fixed; `verify` also detects unlisted files; `manifest` regenerates |
| No guard for third-party skills | audit finding above | New `skill-vetting` skill, `--security` scan in the validator |
| No cross-model quality mechanism | request: Opus-level output on top models | `engineering-quality-bar` skill, model profiles, eval harness |

## Patterns adopted (re-implemented in original wording)
Plan before building; ask only decision-changing questions; smallest sound change; evidence-based completion claims; independent review; concise reporting; design-quality awareness for UI work.

## Deliberately not done
- No bulk import of third-party skills: licenses vary and community skills carry measurable security risk. Use `skill-vetting` before adding any.
- No benchmark claims: no live model runs were performed here.
- Version-sensitive limits (DataStore sizes, request rates, model IDs, platform policies) are **not hardcoded**; skills say to verify current docs.

## Maintenance
Re-run `python noxyn.py lint --strict`, `python noxyn.py evals`, and review the official docs above at least quarterly.


---

# ECC review (v5.2, December 2026)

Source: https://github.com/affaan-m/ECC ("Everything Claude Code"; MIT, Copyright 2026 Affaan Mustafa). Reviewed with `skills/skill-vetting` rules: read-only, **nothing executed** (no `npx`, no installer, no hooks).

## What was and was not read
Read: the repository README, the LICENSE, and `the-security-guide.md`. GitHub blocked automated access to the `skills/` directory pages, so **ECC's individual skill files were not read**. The new vault skills are therefore original designs informed by the patterns those documents describe, not adaptations of ECC skill text. No ECC text or code is included.

## What ECC is (per its README)
A harness system for Claude Code, Codex, and other agents: 72 agents, 328 skills, about 99 legacy command shims, hooks, rules, a memory vault, a scanner for agent config (AgentShield), and multi-harness installers. Published star counts differed between cached page copies (265k to 318k) and are unverified. It is maintained largely by one person, includes commercial tiers and sponsor material, and ships installers and hooks that run code, which is why it was reviewed rather than installed.

## Adopted (re-expressed in original wording)
| ECC idea | Vault result |
|---|---|
| Agent config (settings, hooks, MCP, env, memory) is an execution surface; sandbox, deny-lists, approval gates, logging, kill switches, minimum-bar checklist | New skill `agent-harness-security` plus read-only `python noxyn.py audit` |
| "Optimize the context window, persist everything else"; always-loaded cost; compaction, handoffs | New skill `context-engineering` |
| Plan, test-first with evidence, fresh-context review | New skills `tdd-workflow`, `verification-loop` |
| Research before coding | New skill `search-first` |
| Skill vs agent vs hook vs rule vs command vs MCP; one install path; doctor/repair/uninstall; few MCP connectors | New skill `agent-harness-design` |
| Continuous learning with review | New skill `session-learning` (review-gated, secrets-excluded) |
| Hidden-Unicode and link guardrails; split parser and actor agents | Added to `skill-vetting` and `prompt-injection-defense` |
| Worktree per parallel agent; heartbeat kill | Added to `multi-agent-orchestration` |

## Deliberately not adopted
- The 300+ domain skills: the vault already covers those domains, and more always-available skills cost context and widen supply-chain risk.
- Hook runtime, installers, and auto-learning daemons: they execute code and write to your agent config. The vault stays read-only unless you approve.
- Commercial integrations, sponsor and compute tooling, outreach and investor content.
- Anything that sends your diffs to another provider by default. Cross-model review is documented as opt-in with consent.

## Secondhand statistics (verify before citing)
The guide cites a Snyk study (3,984 public skills scanned, about 36% with prompt injection, 1,467 malicious payloads), research on Claude Code configuration CVEs, and Microsoft research on memory poisoning. These reached this pack through the guide, not from the primary sources.


---

# Second link: "system_prompts_leaks" Claude Code prompt file (v5.2)

Link: https://github.com/asgeirtj/system_prompts_leaks (file `Anthropic/claude-code/claude-code-fable-5.1.md`).

## What happened
- The GitHub page rendered only its frame: the file is listed as 10,151 lines (about 510 KB) but its text was not included in the fetched page.
- The page's raw-file link is blocked for automated access, so **the file was not read**. No workaround was attempted.

## Decision: not used, and not needed
- **Provenance:** the repository describes its contents as leaked prompts. Authenticity cannot be verified from here, and a pack of verified guidance should not rest on unverified text.
- **Rights:** leaked proprietary prompt text has no license for redistribution. Nothing from it is bundled, quoted, or paraphrased closely.
- **Fit:** the useful knowledge about how a coding agent is configured (permissions, hooks, MCP approval, memory files, subagents) is available from official documentation, which can be checked and cited.

## What was used instead
Official Claude Code documentation: permissions (https://code.claude.com/docs/en/permissions) and settings (https://code.claude.com/docs/en/settings), through search results. Verified items now reflected in `skills/agent-harness-security`:
- Permission rules evaluate deny, then ask, then allow; the host enforces them, not the model.
- Settings scopes (user, project, local), rule merging, and the workspace-trust step for shared project allow rules.
- `permissions.disableBypassPermissionsMode`, `enableAllProjectMcpServers`, `enabledMcpjsonServers`, and live reload of settings files.
- Rule syntax examples (`Bash(curl *)`, `Read(./.env)`), noting an older colon form.

## Correction made
The audit script wrongly treated the permission mode `dontAsk` as a bypass. It now flags only `bypassPermissions`. One community article recommends `enableAllProjectMcpServers: true` as a convenience setting; the audit still flags it HIGH because it removes the approval step for any repository's `.mcp.json`.

## Addendum (v5.3): the same link, requested again
The user asked for an agent team modeled on that repository (lead on Fable, subagents on Opus) and also uploaded two Claude Code prompt files for Opus 5.5 and Fable 5.1.
- The repository's subagent files could not be read: the fetch was rate-limited and a search returned only repository summaries.
- The two uploaded files were read for structure only: the roster of agent types, when to delegate, how a brief should look, and how a final report should read.
- Their authenticity is unverified. No text is bundled, quoted, or closely paraphrased; the new prompts were written from the vault's own skills (`multi-agent-orchestration`, `engineering-quality-bar`, `agentic-workflows`, `search-first`).
- Product facts (model IDs, the `--agent` flag, `effort` frontmatter) are not confirmed against official docs here; `docs/AGENT_TEAM.md` says to verify them.
