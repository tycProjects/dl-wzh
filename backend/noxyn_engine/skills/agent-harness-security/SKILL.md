---
name: agent-harness-security
description: "Hardens the runtime around an AI coding agent: separate identities, sandboxing, permission deny-lists, approval gates, logging, kill switches, memory hygiene, and audits of hooks, MCP definitions, env overrides, and instruction files. Use when running agents autonomously or unattended, opening an untrusted repo, enabling hooks or MCP servers, reviewing .claude/settings.json or .mcp.json, considering a skip-permissions flag, or giving an agent credentials, network, or filesystem access."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.2.0"
  tier: deep
  domain: "AI & Agents"
---

# Agent Harness Security

The config around an agent (settings, hooks, MCP definitions, env overrides, memory, skills, instruction files) is an **execution surface**. Opening a hostile repo or reading hostile text must be survivable. The system prompt is not a security boundary; the policy between the model and the action is.

## Minimum bar
1. **Separate identity.** Give the agent its own accounts and short-lived, scoped tokens. If it holds your credentials, a compromised agent is you.
2. **Isolate untrusted work.** Use a container, devcontainer, VM, or remote sandbox with only the workspace mounted, capabilities dropped, and no-new-privileges.
3. **Deny egress by default.** Allow only what the task needs (model API, package registry, git remote); block host, LAN, link-local, and cloud-metadata ranges; test the boundary from inside.
4. **Deny rules for secrets and risky commands**; narrow allow rules. Never allow bare shell.
5. **Approval gates (least agency):** unsandboxed shell, network egress, reading secret-bearing paths, writes outside the repo, deploys and workflow dispatch.
6. **Log** tool name, input summary, files touched, approval decision, network attempts, session ID. Hijacked runs look strange in the trace first.
7. **Kill switch:** kill the whole process group, not just the parent; give unattended loops a heartbeat and stop them when it stalls.
8. **Narrow memory:** no secrets, project and user memory kept separate, reset after untrusted runs, off for high-risk workflows.
9. **Treat skills, hooks, MCP configs, and agent files as supply chain:** pin, review, scan (see `skill-vetting`).

## Audit first
`python noxyn.py audit [PATH]` runs [scripts/audit_harness.py](scripts/audit_harness.py) (read-only, no network). It flags: hooks that call network tools or pipe to a shell, bare-shell allow rules, permission bypass modes, auto-approved project MCP servers, unpinned `npx`/`uvx` MCP packages, plain-HTTP remote MCP servers, literal secrets in env/MCP/instruction files, API base-URL overrides, hidden Unicode, instruction-override text, and risky skill scripts. Run it before trusting a cloned repo and in CI. Exit code 1 on any HIGH finding.

## Baseline deny list
Shape and rule syntax below follow the official Claude Code settings docs at the time of writing (older docs used a `Bash(curl:*)` form). Verify in the current docs; other hosts differ.
```json
{ "permissions": { "deny": [
  "Read(./.env)", "Read(./.env.*)", "Read(./secrets/**)",
  "Read(~/.ssh/**)", "Read(~/.aws/**)",
  "Bash(curl *)", "Bash(ssh *)", "Bash(scp *)", "Bash(nc *)" ] } }
```
A deny list is a floor, not a policy. If a workflow only needs the repo and the test runner, do not let it read your home directory.

## How the host enforces it (Claude Code, per official docs)
- Rules are checked in the order **deny, then ask, then allow**; the first match decides. The host enforces them, not the model, so a sentence in CLAUDE.md cannot grant or revoke access.
- Scopes: user (`~/.claude/settings.json`), project (`.claude/settings.json`, shared through git), local (`.claude/settings.local.json`, not checked in). Permission rules merge across scopes instead of overriding.
- Project `allow` rules are subject to the workspace trust step; your own local file is not. Treat the shared project file as input from other people.
- To rule out bypass mode, set `permissions.disableBypassPermissionsMode` to `"disable"`, ideally in managed (organization) settings that users and projects cannot override.
- Project `.mcp.json` servers prompt for approval by default. `enableAllProjectMcpServers: true` removes that prompt; prefer listing reviewed servers in `enabledMcpjsonServers`.
- Settings files are watched and reloaded while a session runs, so anything that can write `.claude/` or `.mcp.json` (including the agent) changes the policy live. Deny agent writes to those files.

## Offline sandbox (Docker Compose)
```yaml
services:
  agent:
    image: node:20            # pin a digest in real use
    user: "1000:1000"
    working_dir: /workspace
    volumes: ["./workspace:/workspace:rw"]
    cap_drop: [ALL]
    security_opt: ["no-new-privileges:true"]
    networks: [isolated]
networks:
  isolated:
    internal: true            # no route out unless you add one deliberately
```
When the agent needs the network, add one constrained egress path (allowlist or proxy) and verify it from inside.

## Gotchas
- Project-scoped config travels with the repo. A pull request can add a hook, an MCP server, or an env override; review those files like code.
- Disclosed agent-CLI flaws have involved code running before a trust prompt and API base-URL overrides leaking keys. Keep tools updated and distrust project-level env overrides.
- A container shares the host kernel and does not isolate editor extensions running on the host. A VM is stronger.
- Permission-bypass options in agent CLIs (the "dangerously skip permissions" family) belong only in a disposable sandbox with no credentials and no network.
- `npx -y some-package` in an MCP config runs the newest release every time.
- Persistent memory lets a payload arrive in pieces and assemble later; scan and reset it after untrusted input.
- Hidden Unicode, HTML comments, and buried base64 in rules, skills, and docs are invisible to reviewers but not to models.
- Killing only the parent process can leave children running.

## Verify
Run the audit on the target project and on your home agent config (`--home`). Confirm from inside the sandbox that a request to an arbitrary host fails and that `~/.ssh` is unreachable. Report remaining HIGH/MEDIUM findings and what you did not check.
