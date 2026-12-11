# Install and Usage

## Desktop
1. Extract the ZIP and install Python 3.10 or newer.
2. In the extracted `NOXYN_Developer_Platform_v7.2.0` folder run `python noxyn.py doctor` and `python noxyn.py verify`.
3. Set `NOXYN_PROJECT_ROOT=/path/to/project` to target a separate repository.

## Android / Termux
Install Python in Termux, extract the ZIP into Termux home or shared storage, and run the same `python noxyn.py ...` commands. Studio-based workflows (Roblox MCP) need a desktop; Termux can host code generation only.

## Giving skills to an agent
- Pack-local folders: `python noxyn.py sync` writes `.agents/skills/` and `.claude/skills/`.
- Claude Code: `python noxyn.py sync --target ~/.claude/skills` (personal) or copy into `<project>/.claude/skills/`.
- Codex-style agents: `--target ~/.agents/skills` or `<project>/.agents/skills/`.
- OpenCode: `--target ~/.config/opencode/skills`.
- Agents: copy `.claude/agents/` (Claude Code) or `.opencode/agents/` (OpenCode); see `docs/AGENT_TEAM.md`.
- Other hosts: point them at `AGENTS.md`; see `adapters/`. Verify each host's current discovery paths in its docs.
- Upload-based skill installers (for example in a chat app): zip a single skill folder (its `SKILL.md` at the top level of the folder) and upload where your plan allows custom skills.

## Fable + Opus agent runner
- Hosted: set `ANTHROPIC_API_KEY`, then run `python scripts/local_team.py --provider anthropic --task "..."`.
- Fable runs `lead` and `companion`; Opus runs specialist stages.
- Set `NOXYN_FABLE_MODEL` / `NOXYN_OPUS_MODEL` to override profile model IDs.
- Local: run `python scripts/local_team.py --task "..." --model <installed-ollama-model>`. This overrides all roles with one local model.

## Commands
- `info`, `doctor`: inventory and health (doctor also runs the skill validator).
- `agents`: validate the agent team (host copies identical, model policy, tool scopes); `doctor` runs it too.
- `route "task" [--top N]`: rank skills for a request; `skills [--tier deep|standard]`: list skills.
- `search <terms...>`: text search across knowledge, skills, playbooks, templates, docs.
- `plan "task"`: generic work plan plus relevant skills.
- `lint [--strict] [--security] [PATH]`: validate skills (spec limits, descriptions, links, size). `--security` screens third-party skills heuristically.
- `audit [PATH] [--home] [--json] [--strict]`: read-only audit of agent hooks, MCP servers, env overrides, permissions, and instruction files. Run before opening an untrusted repo with an agent.
- `evals [--skill NAME] [--models a,b] [--baseline] [--grade] [--trials N] [--smoke] [--dry-run] [--yes]`: run evals; `--smoke` checks key and model IDs, runs over 60 paid calls need `--yes` (staged procedure in `docs/MODEL_PROFILES.md`).
- `sync [--target DIR] [--check]`: copy skills into agent-discoverable folders.
- `index`, `manifest`, `verify`: regenerate the skill index/inventory, regenerate checksums after edits, verify integrity.
- `init`, `task create|list|show|status`: project state under `.noxyn/`.
- `secrets`: heuristic secret scan (false positives and negatives possible).
- `run --approve -- <allowlisted command>`: run a configured command after explicit approval.

After editing skills: `python noxyn.py lint --strict && python noxyn.py sync && python noxyn.py index && python noxyn.py manifest`.

The CLI is a local utility, not an autonomous agent runtime. It calls external models only through `evals`, with your API key, when you ask.


## Local multi-role team
Run `python scripts/local_team.py --task "<your task>" --model <installed-model>`. The runner calls one model sequentially under six specialist role prompts and saves `.noxyn/local-team-report.md`. It is advisory only: it does not execute commands or edit source files. See `docs/LOCAL_MODEL_ENGINEERING.md`.
