#!/usr/bin/env python3
"""Validate NØXYN agent role prompts (standard library only).

Checks that every role in agents/ exists for Claude Code (.claude/agents) and OpenCode
(.opencode/agents), that the three bodies stay identical, and that the team policy in
noxyn.config.json holds: primary agents use the primary model, subagents use the
subagent model, subagents have an explicit tool list without Agent, and read-only roles
have no edit tools.
"""
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from skilllib import read_skill  # noqa: E402

ROOT = Path(__file__).resolve().parents[1]
KNOWN_TOOLS = {"Read", "Grep", "Glob", "Edit", "Write", "Bash", "WebFetch", "WebSearch", "NotebookEdit"}
EDIT_TOOLS = {"Edit", "Write", "NotebookEdit"}
READ_ONLY = {"explorer", "planner", "reviewer", "security", "researcher"}
MODELS = {"opus", "sonnet", "haiku", "fable", "inherit"}
EFFORTS = {"low", "medium", "high", "xhigh", "max"}
REQUIRED_RULES = ("untrusted data", "Never claim a check passed")
FLAGSHIP_PERSONAS = {"noxyn-sol": "sol", "noxyn-astra": "astra", "noxyn-neon": "neon", "noxyn-argon": "argon"}


def body_of(path: Path) -> str:
    """Body without frontmatter and without the first heading line."""
    _, body = read_skill(path)
    lines = body.strip().splitlines()
    if lines and lines[0].startswith("#"):
        lines = lines[1:]
    return "\n".join(lines).strip()


def check(root: Path = ROOT) -> list:
    errs = []
    cfg = json.loads((root / "noxyn.config.json").read_text(encoding="utf-8"))
    team = cfg.get("agent_team", {})
    lead = team.get("lead", "lead")
    primary_roles = set(team.get("primary_roles", [])) | {lead}
    roles = sorted(p.stem for p in (root / "agents").glob("*.md"))
    expected = set(cfg.get("agent_roles", []))
    user_facing_primary = team.get("user_facing_primary")
    if not primary_roles.issubset(expected):
        errs.append(f"agent_team.primary_roles contains unknown roles: {sorted(primary_roles - expected)}")
    if user_facing_primary not in primary_roles:
        errs.append("agent_team.user_facing_primary must name one of agent_team.primary_roles")
    if set(roles) != expected:
        errs.append(f"agents/ roles {sorted(roles)} differ from config agent_roles + lead {sorted(expected)}")
    for role in roles:
        base = root / "agents" / f"{role}.md"
        claude = root / ".claude" / "agents" / f"{role}.md"
        opencode = root / ".opencode" / "agents" / f"{role}.md"
        for f in (claude, opencode):
            if not f.exists():
                errs.append(f"missing {f.relative_to(root)}")
        if not (claude.exists() and opencode.exists()):
            continue
        body = body_of(base)
        for f in (claude, opencode):
            if body_of(f) != body:
                errs.append(f"{f.relative_to(root)} body differs from agents/{role}.md")
        for phrase in REQUIRED_RULES:
            if phrase not in body:
                errs.append(f"agents/{role}.md is missing the rule containing: {phrase}")
        meta, _ = read_skill(claude)
        meta = meta or {}
        where = f".claude/agents/{role}.md"
        if meta.get("name") != f"noxyn-{role}":
            errs.append(f"{where}: name must be noxyn-{role}")
        desc = meta.get("description", "")
        if not (20 <= len(desc) <= 1024):
            errs.append(f"{where}: description must be 20-1024 characters")
        is_primary = role in primary_roles
        want = team.get("lead_model") if is_primary else team.get("subagent_model")
        if want and meta.get("model") != want:
            errs.append(f"{where}: model is {meta.get('model')!r}, team policy says {want!r}")
        if meta.get("model") not in MODELS:
            errs.append(f"{where}: unknown model {meta.get('model')!r}")
        if "effort" in meta and meta["effort"] not in EFFORTS:
            errs.append(f"{where}: unknown effort {meta['effort']!r}")
        tools_raw = meta.get("tools")
        if not is_primary:
            if not tools_raw:
                errs.append(f"{where}: subagents need an explicit tools list")
            else:
                tools = {t.strip() for t in tools_raw.split(",")}
                for t in sorted(tools - KNOWN_TOOLS):
                    errs.append(f"{where}: tool {t!r} is not allowed for a subagent (Agent is never allowed)")
                if role in READ_ONLY and tools & EDIT_TOOLS:
                    errs.append(f"{where}: read-only role has edit tools {sorted(tools & EDIT_TOOLS)}")
        ometa, _ = read_skill(opencode)
        ometa = ometa or {}
        if not ometa.get("description"):
            errs.append(f".opencode/agents/{role}.md: description missing")
        expected_mode = "primary" if is_primary else "subagent"
        if ometa.get("mode") != expected_mode:
            errs.append(f".opencode/agents/{role}.md: mode must be {expected_mode}")

    configured_flagship = set(cfg.get("flagship_persona_agents", []))
    if configured_flagship != set(FLAGSHIP_PERSONAS):
        errs.append(f"flagship_persona_agents must be {sorted(FLAGSHIP_PERSONAS)}")
    for agent_name, persona_name in FLAGSHIP_PERSONAS.items():
        portable = root / "agents" / "personas" / f"{persona_name}.md"
        claude = root / ".claude" / "agents" / f"{agent_name}.md"
        opencode = root / ".opencode" / "agents" / f"{agent_name}.md"
        for f in (portable, claude, opencode):
            if not f.exists():
                errs.append(f"missing flagship persona prompt {f.relative_to(root)}")
        if not all(f.exists() for f in (portable, claude, opencode)):
            continue
        body = body_of(portable)
        for f in (claude, opencode):
            if body_of(f) != body:
                errs.append(f"{f.relative_to(root)} body differs from agents/personas/{persona_name}.md")
        for phrase in REQUIRED_RULES:
            if phrase not in body:
                errs.append(f"agents/personas/{persona_name}.md is missing the rule containing: {phrase}")
        meta, _ = read_skill(claude)
        meta = meta or {}
        if meta.get("name") != agent_name:
            errs.append(f".claude/agents/{agent_name}.md: name must be {agent_name}")
        if not (20 <= len(meta.get("description", "")) <= 1024):
            errs.append(f".claude/agents/{agent_name}.md: description must be 20-1024 characters")
        if meta.get("model") != team.get("subagent_model"):
            errs.append(f".claude/agents/{agent_name}.md: model must match agent_team.subagent_model")
        tools_raw = meta.get("tools")
        if not tools_raw:
            errs.append(f".claude/agents/{agent_name}.md: subagent needs an explicit tools list")
        else:
            tools = {t.strip() for t in tools_raw.split(",")}
            for tool in sorted(tools - KNOWN_TOOLS):
                errs.append(f".claude/agents/{agent_name}.md: tool {tool!r} is not allowed for a subagent")
            if "Agent" in tools:
                errs.append(f".claude/agents/{agent_name}.md: subagents cannot have Agent delegation")
            if persona_name in {"sol", "astra", "argon"} and tools & EDIT_TOOLS:
                errs.append(f".claude/agents/{agent_name}.md: read-only flagship role has edit tools")
        ometa, _ = read_skill(opencode)
        ometa = ometa or {}
        if not ometa.get("description"):
            errs.append(f".opencode/agents/{agent_name}.md: description missing")
        if ometa.get("mode") != "subagent":
            errs.append(f".opencode/agents/{agent_name}.md: mode must be subagent")
    return errs


def main(argv=None) -> int:
    errs = check()
    n = len(list((ROOT / "agents").glob("*.md")))
    flagship = len(FLAGSHIP_PERSONAS)
    for e in errs:
        print("-", e)
    print(f"Agents: {n} standard roles + {flagship} flagship persona subagents checked across both hosts")
    print("Status:", "FAILED" if errs else "OK")
    return 1 if errs else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
