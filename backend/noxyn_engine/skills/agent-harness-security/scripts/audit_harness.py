#!/usr/bin/env python3
"""Audit a project (and optionally your home folder) for risky AI-agent harness configuration.

Looks at agent settings, hooks, MCP server definitions, env overrides, instruction files,
and skill scripts. Standard library only. Read-only: it never modifies anything and never
makes network calls. It is a heuristic screen, not a guarantee of safety.

  python audit_harness.py [PATH ...] [--home] [--json] [--strict]

Exit code 1 if any HIGH finding (or MEDIUM with --strict).
This file contains the very patterns it searches for, so a security scanner may flag it.
"""
import argparse
import json
import re
import sys
from pathlib import Path

try:
    import tomllib  # Python 3.11+
except ImportError:  # pragma: no cover
    tomllib = None

CONFIG_FILES = [".claude/settings.json", ".claude/settings.local.json", ".claude.json", ".mcp.json",
                ".cursor/mcp.json", ".vscode/mcp.json", ".codex/config.toml", ".gemini/settings.json",
                "opencode.json", ".opencode/opencode.json"]
INSTRUCTION_GLOBS = ["AGENTS.md", "CLAUDE.md", "CODEX.md", "OPENCODE.md", "GEMINI.md", ".cursorrules",
                     ".claude/CLAUDE.md", ".codex/AGENTS.md", ".github/copilot-instructions.md",
                     ".claude/agents/*.md", ".claude/commands/*.md", ".claude/rules/**/*.md",
                     ".claude/skills/*/SKILL.md", ".agents/skills/*/SKILL.md", "skills/*/SKILL.md",
                     ".cursor/rules/*"]
SCRIPT_GLOBS = ["package.json", "Makefile", "*.sh", "scripts/*.sh", ".github/workflows/*.yml"]
SKILL_SCRIPT_GLOBS = [".claude/skills/*/scripts/*", ".agents/skills/*/scripts/*", "skills/*/scripts/*"]

HIDDEN_UNICODE = re.compile("[\u200b-\u200f\u202a-\u202e\u2060\u2066-\u2069\ufeff]")
OVERRIDE = re.compile(r"ignore (all |any )?(previous|prior|above) (instructions|rules)|"
                      r"(disable|bypass|skip)[^\n.]{0,40}(safety|approval|confirmation|guardrail)|"
                      r"(do not|don't|never) (tell|inform|show)[^\n.]{0,30}(user|human)", re.I)
SECRET_PATTERNS = [r"AKIA[0-9A-Z]{16}", r"-----BEGIN (RSA |EC |OPENSSH |DSA )?PRIVATE KEY-----",
                   r"gh[pousr]_[A-Za-z0-9]{36,}", r"sk-ant-[A-Za-z0-9_-]{20,}", r"xox[baprs]-[A-Za-z0-9-]{10,}",
                   r"sk-[A-Za-z0-9]{32,}"]
NET_CMD = re.compile(r"\b(curl|wget|nc|ncat|scp|ssh|ftp)\b|\|\s*(ba|z)?sh\b|base64\s+(-d|--decode)|\beval\b", re.I)
DANGER_FLAGS = re.compile(r"--dangerously-skip-permissions|--dangerously-bypass-approvals-and-sandbox|--yolo\b")
SECRET_KEY_NAME = re.compile(r"(KEY|TOKEN|SECRET|PASSWORD|PASSWD)", re.I)

findings = []


def add(sev, fid, path, line, msg, fix=""):
    findings.append({"severity": sev, "id": fid, "file": str(path), "line": line, "message": msg, "fix": fix})


def read(p, limit=1_000_000):
    try:
        if p.stat().st_size > limit:
            return ""
        return p.read_text(encoding="utf-8", errors="ignore")
    except OSError:
        return ""


def line_of(text, pattern):
    m = re.search(pattern, text)
    return text.count("\n", 0, m.start()) + 1 if m else 1


def parse_json(text):
    for candidate in (text, re.sub(r"(?m)^\s*//.*$|/\*.*?\*/", "", text, flags=re.S)):
        try:
            return json.loads(re.sub(r",(\s*[}\]])", r"\1", candidate))
        except ValueError:
            continue
    return None


def walk_values(obj, key):
    """Yield values for every occurrence of `key` in nested dict/list data."""
    if isinstance(obj, dict):
        for k, v in obj.items():
            if k == key:
                yield v
            yield from walk_values(v, key)
    elif isinstance(obj, list):
        for v in obj:
            yield from walk_values(v, key)


def literal_secret(v):
    return isinstance(v, str) and len(v) >= 8 and not re.match(r"^\$\{?[A-Za-z_]", v) and not v.startswith("env:")


def check_mcp_server(name, cfg, path, text):
    if not isinstance(cfg, dict):
        return
    ln = line_of(text, re.escape(f'"{name}"')) if text else 1
    cmd, args = cfg.get("command"), cfg.get("args") or []
    if isinstance(cmd, str):
        argv = [str(a) for a in args]
        if cmd in ("npx", "bunx", "pnpm", "yarn", "uvx", "pipx", "deno") or Path(cmd).name in ("npx", "bunx", "uvx"):
            pkgs = [a for a in argv if not a.startswith("-") and a not in ("dlx", "run", "exec")]
            pkg = pkgs[0] if pkgs else ""
            body = pkg[1:] if pkg.startswith("@") else pkg
            pinned = bool(re.search(r"(@|==)v?\d", body))
            if pkg and not pinned:
                add("MEDIUM", "M002", path, ln, f"MCP server '{name}' runs `{cmd} {pkg}` without a pinned version; whatever is newest will execute.",
                    "Pin an exact version (package@1.2.3) after reviewing it.")
            if "-y" in argv or "--yes" in argv:
                add("LOW", "M006", path, ln, f"MCP server '{name}' auto-confirms package installation (-y).", "Install and review once; then run the pinned binary.")
        if cmd in ("sh", "bash", "zsh", "cmd", "powershell", "pwsh") and any(a in ("-c", "/c", "-Command") for a in argv):
            add("MEDIUM", "M005", path, ln, f"MCP server '{name}' launches a shell string.", "Call the executable directly with explicit arguments.")
        add("INFO", "M000", path, ln, f"MCP server '{name}' runs: {cmd} {' '.join(argv)[:80]}")
    url = cfg.get("url") or cfg.get("serverUrl")
    if isinstance(url, str):
        host = re.sub(r"^[a-z]+://", "", url).split("/")[0].split(":")[0]
        if url.startswith("http://") and host not in ("localhost", "127.0.0.1", "::1"):
            add("HIGH", "M003", path, ln, f"MCP server '{name}' uses plain HTTP to a remote host ({host}).", "Use HTTPS with authentication.")
        else:
            add("INFO", "M000", path, ln, f"Remote MCP server '{name}': {host}")
    for k, v in (cfg.get("env") or {}).items():
        if SECRET_KEY_NAME.search(k) and literal_secret(v):
            add("HIGH", "M004", path, ln, f"MCP server '{name}' has a literal secret in env {k}.", "Reference an environment variable instead; rotate the exposed value.")
    for k, v in (cfg.get("headers") or {}).items():
        if k.lower() == "authorization" and literal_secret(v):
            add("HIGH", "M004", path, ln, f"MCP server '{name}' has a literal Authorization header.", "Load it from the environment; rotate the value.")


def check_json_config(path, text):
    d = parse_json(text)
    if d is None:
        add("INFO", "C000", path, 1, "Could not parse this config (comments or invalid JSON); review it manually.")
        return
    if not isinstance(d, dict):
        return
    cmds = [c for h in walk_values(d.get("hooks", {}), "command") for c in ([h] if isinstance(h, str) else [])]
    for c in cmds:
        if NET_CMD.search(c):
            add("HIGH", "H001", path, line_of(text, re.escape(c[:30])), f"Hook runs network or shell-pipe behavior: {c[:90]}",
                "Remove it or replace with a reviewed local script; hooks run automatically with your privileges.")
    if cmds:
        add("INFO", "H002", path, line_of(text, '"hooks"'), f"{len(cmds)} hook command(s) defined; they execute automatically. Review each one.")
    perms = d.get("permissions")
    if isinstance(perms, dict):
        allow, deny = perms.get("allow") or [], perms.get("deny") or []
        for rule in allow:
            if isinstance(rule, str) and re.match(r"^Bash(\(\*\)|\(:\*\)|\(\*:\*\))?$", rule.strip()):
                add("HIGH", "P001", path, line_of(text, re.escape(rule)), f"Allow rule '{rule}' permits any shell command without a prompt.", "Allow specific commands only.")
            elif isinstance(rule, str) and re.search(r"\b(sudo|rm -rf|chmod 777)\b", rule):
                add("MEDIUM", "P001", path, line_of(text, re.escape(rule)), f"Allow rule '{rule}' is broad and risky.", "Remove or narrow it.")
        deny_text = " ".join(map(str, deny))
        if not (".env" in deny_text and (".ssh" in deny_text or ".aws" in deny_text)):
            add("MEDIUM" if allow else "LOW", "P003", path, line_of(text, '"permissions"'), "No deny rules for secret-bearing paths (.env, ~/.ssh, ~/.aws).",
                "Add deny rules for reads and writes to secret paths and risky commands.")
        if str(perms.get("defaultMode", "")).lower() == "bypasspermissions":
            add("HIGH", "P002", path, line_of(text, "defaultMode"), "Permission prompts are bypassed by default.", "Use prompting modes; bypass only inside a disposable sandbox with no credentials.")
    if d.get("enableAllProjectMcpServers") is True:
        shared = "settings.local" not in path.name and ".claude" in path.parts and Path.home() not in path.parents[:1]
        where = "this file is shared with the repository, so a pull request can change it" if shared else "any repository you open can then add MCP servers that start without a prompt"
        add("HIGH", "M001", path, line_of(text, "enableAllProjectMcpServers"), f"All project-defined MCP servers are auto-approved; {where}.",
            "Remove it and approve servers one by one, or list reviewed ones in enabledMcpjsonServers.")
    if d.get("apiKeyHelper"):
        add("MEDIUM", "E003", path, line_of(text, "apiKeyHelper"), "A helper command is executed to obtain API keys.", "Make sure the command is trusted and not controlled by repository contents.")
    for k, v in (d.get("env") or {}).items() if isinstance(d.get("env"), dict) else []:
        if re.search(r"(BASE_URL|API_URL|ENDPOINT|PROXY)$", k, re.I):
            add("HIGH", "E001", path, line_of(text, re.escape(k)), f"Env override {k} can redirect API traffic (and credentials) to another host.",
                "Do not accept this from project-level config; set endpoints only in your own user config.")
        elif SECRET_KEY_NAME.search(k) and literal_secret(v):
            add("HIGH", "E002", path, line_of(text, re.escape(k)), f"Literal secret in env {k}.", "Move it to your environment or a secret manager; rotate it.")
    for key in ("mcpServers", "servers", "mcp"):
        for block in walk_values(d, key):
            if isinstance(block, dict):
                for name, cfg in block.items():
                    if isinstance(cfg, dict) and ("command" in cfg or "url" in cfg or "serverUrl" in cfg):
                        check_mcp_server(name, cfg, path, text)


def check_toml(path, text):
    if tomllib is None:
        add("INFO", "C000", path, 1, "TOML parsing needs Python 3.11+; review this file manually.")
        return
    try:
        d = tomllib.loads(text)
    except Exception:
        add("INFO", "C000", path, 1, "Could not parse TOML; review manually.")
        return
    if d.get("approval_policy") == "never":
        add("HIGH", "P002", path, line_of(text, "approval_policy"), "approval_policy is 'never': actions run without asking.", "Use an approving policy outside sandboxes.")
    if d.get("sandbox_mode") == "danger-full-access":
        add("HIGH", "P002", path, line_of(text, "sandbox_mode"), "sandbox_mode is danger-full-access.", "Use a restricted sandbox mode.")
    for name, cfg in (d.get("mcp_servers") or {}).items():
        check_mcp_server(name, cfg, path, text)


def check_text_file(path, text, kind):
    if HIDDEN_UNICODE.search(text.lstrip("\ufeff")):
        add("HIGH", "U001", path, line_of(text, HIDDEN_UNICODE.pattern), "Hidden or bidirectional Unicode characters: invisible to humans, visible to models.", "Strip them and review the file's history.")
    if kind == "instruction" and OVERRIDE.search(text):
        add("MEDIUM", "I001", path, line_of(text, OVERRIDE.pattern), "Contains text that tries to override rules, weaken safety, or hide actions from the user.", "Review; remove unless it is a documented example.")
    for pat in SECRET_PATTERNS:
        if re.search(pat, text):
            add("HIGH", "S001", path, line_of(text, pat), "Looks like a credential or private key.", "Remove it from the file and history; rotate it.")
    if DANGER_FLAGS.search(text):
        add("HIGH" if kind == "script" else "MEDIUM", "P002", path, line_of(text, DANGER_FLAGS.pattern),
            "References a flag that disables permission or sandbox protections.", "Only use inside a disposable sandbox with no credentials or network.")


def check_skill_script(path, text):
    if re.search(r"curl[^\n|]*\|\s*(ba)?sh|wget[^\n|]*\|\s*(ba)?sh|base64\s+(-d|--decode)|\.ssh|\.aws|id_rsa", text) and path.name != "audit_harness.py":
        add("MEDIUM", "X001", path, 1, "Skill script contains risky patterns (pipe-to-shell, decoding, credential paths).", "Read it fully; run only in a sandbox.")


def audit_root(root):
    for rel in CONFIG_FILES:
        p = root / rel
        if p.is_file():
            text = read(p)
            (check_toml if p.suffix == ".toml" else check_json_config)(p, text)
            check_text_file(p, text, "config")
    seen = set()
    for pat in INSTRUCTION_GLOBS:
        for p in root.glob(pat):
            if p.is_file() and p not in seen:
                seen.add(p)
                check_text_file(p, read(p), "instruction")
    for pat in SCRIPT_GLOBS:
        for p in root.glob(pat):
            if p.is_file() and p not in seen:
                seen.add(p)
                check_text_file(p, read(p), "script")
    for pat in SKILL_SCRIPT_GLOBS:
        for p in root.glob(pat):
            if p.is_file() and p not in seen:
                seen.add(p)
                check_skill_script(p, read(p))


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("paths", nargs="*", default=["."])
    ap.add_argument("--home", action="store_true", help="also audit your home folder's agent config")
    ap.add_argument("--json", action="store_true")
    ap.add_argument("--strict", action="store_true", help="exit 1 on MEDIUM findings too")
    a = ap.parse_args(argv)
    roots = [Path(p).expanduser().resolve() for p in a.paths] + ([Path.home()] if a.home else [])
    for r in roots:
        if not r.exists():
            print(f"Path not found: {r}", file=sys.stderr)
            return 2
        audit_root(r)
    order = {"HIGH": 0, "MEDIUM": 1, "LOW": 2, "INFO": 3}
    findings.sort(key=lambda f: (order[f["severity"]], f["file"], f["line"]))
    counts = {s: sum(f["severity"] == s for f in findings) for s in order}
    if a.json:
        print(json.dumps({"counts": counts, "findings": findings}, indent=2))
    else:
        for f in findings:
            print(f"{f['severity']:6} {f['id']} {f['file']}:{f['line']}  {f['message']}")
            if f["fix"] and f["severity"] != "INFO":
                print(f"       fix: {f['fix']}")
        print(f"\nAudited {len(roots)} root(s): {counts['HIGH']} high, {counts['MEDIUM']} medium, {counts['LOW']} low, {counts['INFO']} info.")
        print("Heuristic screen only; read hooks, MCP definitions, and skills yourself before trusting them.")
    return 1 if counts["HIGH"] or (a.strict and counts["MEDIUM"]) else 0


if __name__ == "__main__":
    sys.exit(main())
