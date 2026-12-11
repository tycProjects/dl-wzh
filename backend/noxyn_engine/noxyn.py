#!/usr/bin/env python3
"""NØXYN Developer Platform runtime (v7.2). Standard library only, Python 3.10+.

Commands: info doctor init plan route skills search lint agents audit sync evals index manifest verify
          secrets task run
"""
import argparse
import hashlib
import json
import math
import os
import re
import shlex
import shutil
import subprocess
import sys
from collections import Counter
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT / "scripts"))
from skilllib import read_skill, skill_dirs  # noqa: E402

TEXT_EXT = {".md", ".txt", ".py", ".ts", ".lua", ".sql", ".html", ".yml", ".json"}
SKIP_DIRS = {".git", ".venv", "node_modules", "dist", "build", ".noxyn", "__pycache__"}


# ---------- helpers ----------
def project():
    return Path(os.environ.get("NOXYN_PROJECT_ROOT", ".")).resolve()


def pack_cfg():
    return json.loads((ROOT / "noxyn.config.json").read_text(encoding="utf-8"))


def cfg(p):
    f = p / ".noxyn" / "config.json"
    return json.loads(f.read_text()) if f.exists() else pack_cfg()


def state(p):
    d = p / ".noxyn"
    d.mkdir(parents=True, exist_ok=True)
    return d


def version():
    return pack_cfg().get("version", "?")


def load_skills():
    out = []
    for d in skill_dirs(ROOT / "skills"):
        meta, _ = read_skill(d / "SKILL.md")
        meta = meta or {}
        md = meta.get("metadata") or {}
        out.append({"name": d.name, "desc": meta.get("description", ""), "tier": md.get("tier", "?"), "domain": md.get("domain", "Other")})
    return out


# ---------- routing ----------
STOP = set("a an the and or of to for in on with is are be it this that i my me we our you your how do does can should would could what why when where which from at as by about into over under make build create write add fix new use using need want help please get so not request requests".split())
SYN = {
    "exploit": ["security"], "exploiter": ["security"], "cheat": ["security"], "hack": ["security"], "backdoor": ["security"],
    "lag": ["performance", "networking"], "slow": ["performance"], "fps": ["performance"], "memory": ["performance"],
    "crash": ["debugging"], "bug": ["debugging"], "broken": ["debugging"], "fail": ["debugging"],
    "gui": ["ui"], "menu": ["ui"], "hud": ["ui"], "shop": ["commerce"], "purchase": ["monetization", "payments"],
    "save": ["datastores", "persistence"], "data": ["datastores", "database"], "robux": ["monetization"], "gamepass": ["monetization"],
    "prompt": ["prompt", "engineering"], "agent": ["agentic", "workflows"], "llm": ["prompt", "machine"], "finetune": ["machine", "learning"],
    "train": ["machine", "learning"], "pr": ["review"], "pull": ["review", "code"], "diff": ["review"], "deploy": ["devops", "release"], "pipeline": ["devops"],
    "store": ["commerce"], "shopify": ["commerce"], "checkout": ["commerce", "payments"], "xss": ["web", "security"],
    "vulnerability": ["security"], "password": ["auth", "security"], "login": ["auth", "security"],
    "sandbox": ["harness", "security"], "hook": ["harness"], "mcp": ["harness", "mcp"], "permission": ["harness", "security"],
    "tdd": ["tdd", "test"], "red": ["tdd"], "context": ["context", "engineering"], "token": ["context"], "compact": ["context"],
    "memory": ["session", "learning"], "remember": ["session", "learning"], "lesson": ["session", "learning"],
    "worktree": ["multi", "agent"], "verify": ["verification", "loop"], "gate": ["verification"], "research": ["search"],
    "library": ["search"], "dependency": ["search"], "plugin": ["harness", "design"], "forget": ["context", "engineering"], "instruction": ["context"], "session": ["context", "session"], "clone": ["harness", "security"],
}
HIGH_STAKES = {"production", "payment", "payments", "money", "migration", "delete", "deploy", "security", "credentials", "refund", "database", "publish"}


def stem(t):
    if t.endswith("ies") and len(t) > 4:
        return t[:-3] + "y"
    for suf in ("ing", "ed"):
        if t.endswith(suf) and len(t) > len(suf) + 3:
            t = t[: -len(suf)]
            break
    if t.endswith("s") and not t.endswith("ss") and len(t) > 3:
        t = t[:-1]
    return t


def toks(s):
    s = re.sub(r"([a-z])([A-Z])", r"\1 \2", s)  # split camelCase: RemoteEvents -> Remote Events
    return [stem(t) for t in re.findall(r"[a-z0-9]+", s.lower()) if t not in STOP and len(t) > 1]


def route_scores(request, skills):
    q = toks(request)
    exp = list(q)
    for t in q:
        exp += SYN.get(t, [])
    docs = {s["name"]: Counter() for s in skills}
    for s in skills:
        for t in toks(s["name"].replace("-", " ")):
            docs[s["name"]][t] += 3
        for t in toks(s["desc"]):
            docs[s["name"]][t] += 1
    n = len(skills)
    df = Counter(t for c in docs.values() for t in c)
    scored = []
    for s in skills:
        sc = sum(min(docs[s["name"]][t], 3) * math.log(1 + n / df[t]) for t in set(exp) if t in docs[s["name"]])
        if s["tier"] == "deep":
            sc *= 1.1
        scored.append((sc, s))
    scored.sort(key=lambda x: -x[0])
    scored = [x for x in scored if x[0] > 0]
    if scored:  # drop weak incidental matches relative to the best hit
        scored = [x for x in scored if x[0] >= 0.3 * scored[0][0]]
    return scored


def cmd_route(a):
    skills = load_skills()
    hits = route_scores(a.request, skills)[: a.top]
    print("Request:", a.request)
    if not hits:
        print("No strong match. Start with: requirements-analysis, architecture, code-review")
        return
    print("Recommended skills (read the full SKILL.md of each before acting):")
    for sc, s in hits:
        print(f"- {s['name']}  [{s['tier']}, score {sc:.1f}]  {s['desc'].split('. Use')[0]}")
    if HIGH_STAKES & set(toks(a.request)):
        print("- engineering-quality-bar  [high-stakes keywords detected]")
    print("Suggested flow: explorer -> planner -> builder -> tester -> reviewer (security for sensitive changes)")


def cmd_plan(a):
    steps = ["Inspect repository structure, conventions, and existing tests",
             "Confirm requirements, constraints, and acceptance criteria (ask only what changes the design)",
             "Identify affected modules, trust boundaries, and the riskiest assumption",
             "Implement the smallest coherent change",
             "Add or update focused tests; see them fail before the fix where applicable",
             "Run approved checks; review the diff for scope, security, and regressions",
             "Report: files changed, checks run with results, assumptions, residual risks"]
    print("NØXYN PLAN:", a.request.strip())
    for i, s in enumerate(steps, 1):
        print(f"{i}. {s}")
    print("\nRelevant skills:")
    for sc, s in route_scores(a.request, load_skills())[:4]:
        print(f"- {s['name']}")
    print("\nRoles: explorer -> planner -> builder -> tester -> reviewer")


# ---------- info / health ----------
def counts():
    sk = load_skills()
    return {"release": version(), "skills": len(sk), "deep_skills": sum(s["tier"] == "deep" for s in sk),
            "standard_skills": sum(s["tier"] == "standard" for s in sk),
            "evals": len(list((ROOT / "evals").glob("*/evals.json"))),
            "agents": len(list((ROOT / "agents").glob("*.md"))) + len(pack_cfg().get("flagship_persona_agents", [])),
            "handbooks": len(list((ROOT / "knowledge" / "handbooks").glob("*.md"))),
            "playbooks": len([p for p in (ROOT / "playbooks").glob("*.md") if p.name != "README.md"]),
            "templates": len([p for p in (ROOT / "templates").glob("*.md") if p.name != "README.md"]),
            "examples": len([p for p in (ROOT / "examples").rglob("*") if p.is_file() and p.name != "README.md"])}


def cmd_info(a):
    c = counts()
    print(f"NØXYN Developer Platform v{c['release']}")
    print(f"Skills: {c['skills']} ({c['deep_skills']} deep, {c['standard_skills']} standard) | Evals: {c['evals']} skills | "
          f"Agents: {c['agents']} | Handbooks: {c['handbooks']} | Playbooks: {c['playbooks']} | Templates: {c['templates']} | Examples: {c['examples']}")


def cmd_doctor(a):
    from validate_skills import check_skill
    p, problems = project(), []
    for x in ["AGENTS.md", "NOXYN_SYSTEM_PROMPT.md", "skills", "agents", "noxyn.py", "scripts/validate_skills.py", "evals"]:
        if not (ROOT / x).exists():
            problems.append("missing pack item: " + x)
    if not p.exists():
        problems.append("project root does not exist")
    errs = warns = 0
    for d in skill_dirs(ROOT / "skills"):
        e, w, _ = check_skill(d, False)
        errs, warns = errs + len(e), warns + len(w)
    if errs:
        problems.append(f"{errs} skill validation errors (run: python noxyn.py lint)")
    import validate_agents
    agent_errs = validate_agents.check()
    if agent_errs:
        problems.append(f"{len(agent_errs)} agent validation errors (run: python noxyn.py agents)")
    print(f"NØXYN Developer Platform v{version()} doctor")
    print("Pack:", ROOT)
    print("Project:", p)
    print(f"Skills: {len(load_skills())}  validation errors: {errs}  warnings: {warns}")
    print("Status:", "ISSUES" if problems else "READY")
    for x in problems:
        print("-", x)
    return bool(problems)


def cmd_skills(a):
    for s in load_skills():
        if a.tier and s["tier"] != a.tier:
            continue
        print(f"{s['name']:32} {s['tier']:9} {s['domain']}")


def cmd_search(a):
    terms = [x.lower() for x in a.terms]
    hits = []
    for folder in [ROOT / "knowledge", ROOT / "skills", ROOT / "playbooks", ROOT / "templates", ROOT / "docs"]:
        for f in sorted(folder.rglob("*")) if folder.exists() else []:
            if not f.is_file() or f.suffix.lower() not in TEXT_EXT:
                continue
            try:
                lines = f.read_text(encoding="utf-8", errors="ignore").splitlines()
            except OSError:
                continue
            for i, line in enumerate(lines, 1):
                if all(t in line.lower() for t in terms):
                    hits.append((str(f.relative_to(ROOT)), i, line.strip()))
                    if len(hits) >= a.limit:
                        break
            if len(hits) >= a.limit:
                break
    if not hits:
        print("No matches found. Try fewer or broader terms.")
        return
    for path, line, text in hits:
        print(f"{path}:{line}: {text[:240]}")


# ---------- maintenance ----------
def cmd_lint(a):
    import validate_skills
    return validate_skills.main(a.rest)


def cmd_evals(a):
    import run_evals
    return run_evals.main(a.rest)


def cmd_agents(a):
    import validate_agents
    return validate_agents.main([])


def cmd_audit(a):
    """Audit agent-harness config (hooks, MCP, env, permissions, instruction files) read-only."""
    import runpy
    script = ROOT / "skills" / "agent-harness-security" / "scripts" / "audit_harness.py"
    mod = runpy.run_path(str(script), run_name="audit_harness")
    return mod["main"](a.rest or [str(project())])


def cmd_sync(a):
    """Copy skills/ into agent-discoverable folders (default: .agents/skills and .claude/skills in this pack)."""
    names = [d.name for d in skill_dirs(ROOT / "skills")]
    targets = [Path(t).expanduser() for t in a.target] or [ROOT / ".agents" / "skills", ROOT / ".claude" / "skills"]
    for t in targets:
        t.mkdir(parents=True, exist_ok=True)
        drift = 0
        for n in names:
            src, dst = ROOT / "skills" / n, t / n
            if a.check:
                if not dst.exists() or (src / "SKILL.md").read_bytes() != (dst / "SKILL.md").read_bytes():
                    drift += 1
                continue
            if dst.exists():
                shutil.rmtree(dst)
            shutil.copytree(src, dst)
        print(f"{'drift in' if a.check else 'synced'} {t}: {drift if a.check else len(names)} skills")
        if a.check and drift:
            return 1


def cmd_index(a):
    sk = load_skills()
    groups = {}
    for s in sk:
        groups.setdefault(s["domain"], []).append(s)
    lines = ["# NØXYN Skill Library", "",
             f"**{len(sk)} skills** ({sum(s['tier'] == 'deep' for s in sk)} deep, {sum(s['tier'] == 'standard' for s in sk)} standard). "
             "Deep skills carry worked patterns, gotchas, verification steps, and evals. Find the right one with `python noxyn.py route \"<request>\"`.", ""]
    for g in sorted(groups):
        lines += [f"## {g}", ""]
        for s in sorted(groups[g], key=lambda x: x["name"]):
            mark = " (deep)" if s["tier"] == "deep" else ""
            lines.append(f"- [{s['name']}](./{s['name']}/SKILL.md){mark}: {s['desc'].split('. Use')[0]}.")
        lines.append("")
    (ROOT / "skills" / "INDEX.md").write_text("\n".join(lines), encoding="utf-8")
    (ROOT / "INVENTORY.json").write_text(json.dumps(counts(), indent=2) + "\n", encoding="utf-8")
    print("Wrote skills/INDEX.md and INVENTORY.json")


def manifest_files():
    for f in sorted(ROOT.rglob("*")):
        if f.is_file() and f.name != "MANIFEST.sha256" and not any(p in SKIP_DIRS for p in f.relative_to(ROOT).parts):
            yield f


def cmd_manifest(a):
    rows = [f"{hashlib.sha256(f.read_bytes()).hexdigest()}  {f.relative_to(ROOT).as_posix()}" for f in manifest_files()]
    (ROOT / "MANIFEST.sha256").write_text("\n".join(rows) + "\n", encoding="utf-8")
    print(f"Wrote MANIFEST.sha256 ({len(rows)} files)")


def cmd_verify(a):
    manifest = ROOT / "MANIFEST.sha256"
    if not manifest.exists():
        print("Manifest missing")
        return 1
    errors, checked, listed = [], 0, set()
    for row in manifest.read_text(encoding="utf-8").splitlines():
        if not row.strip():
            continue
        digest, rel = row.split("  ", 1)
        listed.add(rel)
        f = ROOT / rel
        if not f.is_file():
            errors.append(f"MISSING {rel}")
            continue
        checked += 1
        if hashlib.sha256(f.read_bytes()).hexdigest() != digest:
            errors.append(f"HASH MISMATCH {rel}")
    for f in manifest_files():
        if f.relative_to(ROOT).as_posix() not in listed:
            errors.append(f"UNLISTED {f.relative_to(ROOT).as_posix()}")
    print(f"Verified {checked} files")
    for e in errors:
        print("-", e)
    print("Status:", "FAILED (run `python noxyn.py manifest` after intentional edits)" if errors else "OK")
    return bool(errors)


# ---------- project state ----------
def cmd_init(a):
    p = project()
    d = state(p)
    dest = d / "config.json"
    if not dest.exists():
        dest.write_text(json.dumps(cfg(p), indent=2))
    for name, content in [("tasks.json", "[]"), ("memory.md", "# NØXYN Project Memory\n\nStable non-secret facts only.\n"), ("decisions.md", "# NØXYN Decisions\n")]:
        f = d / name
        if not f.exists():
            f.write_text(content)
    print("Initialized", d)


def load_tasks(p):
    try:
        return json.loads((state(p) / "tasks.json").read_text())
    except Exception:
        return []


def save_tasks(p, t):
    (state(p) / "tasks.json").write_text(json.dumps(t, indent=2))


def cmd_task(a):
    p, tasks = project(), load_tasks(project())
    if a.action == "create":
        t = {"id": "NX-" + datetime.now(timezone.utc).strftime("%Y%m%d%H%M%S"), "title": a.title, "objective": a.title, "status": "queued",
             "created_at": datetime.now(timezone.utc).isoformat(), "assigned_role": "planner", "allowed_paths": [],
             "forbidden_paths": [".env", "secrets", "credentials"],
             "acceptance_criteria": ["Implementation meets the stated objective", "Relevant tests pass"], "test_commands": [], "notes": []}
        tasks.append(t)
        save_tasks(p, tasks)
        print(json.dumps(t, indent=2))
    elif a.action == "list":
        print(json.dumps(tasks, indent=2))
    elif a.action == "show":
        t = next((x for x in tasks if x["id"] == a.id), None)
        print(json.dumps(t, indent=2) if t else "Task not found")
    elif a.action == "status":
        t = next((x for x in tasks if x["id"] == a.id), None)
        if not t:
            print("Task not found")
            return 1
        if a.value not in ["queued", "planned", "in_progress", "blocked", "review", "done"]:
            print("Invalid status")
            return 1
        t["status"] = a.value
        save_tasks(p, tasks)
        print("Updated", t["id"], t["status"])


def cmd_run(a):
    p, c, argv = project(), cfg(project()), a.command
    if not argv:
        print("Provide command after --")
        return 2
    if not any(argv[: len(prefix)] == prefix for prefix in c.get("allowlisted_commands", [])):
        print("BLOCKED: command is not allowlisted")
        return 3
    if not a.approve:
        print("BLOCKED: rerun with --approve after inspecting the command")
        return 4
    print("Running approved command:", shlex.join(argv))
    return subprocess.run(argv, cwd=p).returncode


SECRET_PATTERNS = [
    (r"(?i)(api[_-]?key|secret|password|token)\s*[:=]\s*[\"'][^\"']{8,}", "possible hardcoded credential"),
    (r"AKIA[0-9A-Z]{16}", "possible AWS access key"),
    (r"-----BEGIN (RSA |EC |OPENSSH |DSA )?PRIVATE KEY-----", "private key material"),
    (r"gh[pousr]_[A-Za-z0-9]{36,}", "possible GitHub token"),
    (r"sk-ant-[A-Za-z0-9_-]{20,}", "possible Anthropic API key"),
    (r"xox[baprs]-[A-Za-z0-9-]{10,}", "possible Slack token"),
]


def cmd_secrets(a):
    p, findings = project(), []
    for f in p.rglob("*"):
        if not f.is_file() or any(x in SKIP_DIRS for x in f.parts) or f.stat().st_size > 1_000_000:
            continue
        try:
            s = f.read_text(errors="ignore")
        except Exception:
            continue
        for pat, label in SECRET_PATTERNS:
            for m in re.finditer(pat, s):
                findings.append((str(f.relative_to(p)), s.count("\n", 0, m.start()) + 1, label))
    if findings:
        for x in findings:
            print(f"{x[0]}:{x[1]}: {x[2]}")
        print("Heuristic scan only; manually verify findings and inspect unscanned secret sources.")
    else:
        print("No heuristic matches. This is not proof that secrets are absent.")


def main():
    # Pass-through commands keep their own flags (argparse REMAINDER drops leading options).
    if len(sys.argv) > 1 and sys.argv[1] in ("lint", "evals", "audit"):
        if sys.argv[1] == "audit":
            sys.exit(cmd_audit(argparse.Namespace(rest=sys.argv[2:])))
        import run_evals
        import validate_skills
        sys.exit((validate_skills.main if sys.argv[1] == "lint" else run_evals.main)(sys.argv[2:]))
    ap = argparse.ArgumentParser(prog="noxyn", description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest="cmd", required=True)
    for name, fn in [("doctor", cmd_doctor), ("init", cmd_init), ("secrets", cmd_secrets), ("verify", cmd_verify),
                     ("info", cmd_info), ("index", cmd_index), ("manifest", cmd_manifest), ("agents", cmd_agents)]:
        sub.add_parser(name).set_defaults(fn=fn)
    x = sub.add_parser("plan")
    x.add_argument("request")
    x.set_defaults(fn=cmd_plan)
    x = sub.add_parser("route", help="Recommend skills for a request")
    x.add_argument("request")
    x.add_argument("--top", type=int, default=5)
    x.set_defaults(fn=cmd_route)
    x = sub.add_parser("skills")
    x.add_argument("--tier", choices=["deep", "standard"])
    x.set_defaults(fn=cmd_skills)
    x = sub.add_parser("search", help="Search knowledge, skills, playbooks, templates, docs")
    x.add_argument("terms", nargs="+")
    x.add_argument("--limit", type=int, default=30)
    x.set_defaults(fn=cmd_search)
    x = sub.add_parser("sync", help="Copy skills into .agents/skills and .claude/skills (or --target dirs)")
    x.add_argument("--target", action="append", default=[])
    x.add_argument("--check", action="store_true")
    x.set_defaults(fn=cmd_sync)
    for name, fn in [("lint", cmd_lint), ("evals", cmd_evals), ("audit", cmd_audit)]:
        x = sub.add_parser(name, add_help=False)
        x.add_argument("rest", nargs=argparse.REMAINDER)
        x.set_defaults(fn=fn)
    t = sub.add_parser("task")
    ts = t.add_subparsers(dest="action", required=True)
    z = ts.add_parser("create")
    z.add_argument("title")
    z.set_defaults(fn=cmd_task)
    z = ts.add_parser("list")
    z.set_defaults(fn=cmd_task)
    z = ts.add_parser("show")
    z.add_argument("id")
    z.set_defaults(fn=cmd_task)
    z = ts.add_parser("status")
    z.add_argument("id")
    z.add_argument("value")
    z.set_defaults(fn=cmd_task)
    r = sub.add_parser("run")
    r.add_argument("--approve", action="store_true")
    r.add_argument("command", nargs=argparse.REMAINDER)
    r.set_defaults(fn=cmd_run)
    a = ap.parse_args()
    result = a.fn(a)
    sys.exit(result if isinstance(result, int) else (1 if result else 0))


if __name__ == "__main__":
    main()
