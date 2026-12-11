#!/usr/bin/env python3
"""Validate Agent Skills against the SKILL.md format and authoring best practices.

Usage:
  python scripts/validate_skills.py [PATH ...] [--strict] [--security] [--json]

PATH may be a skills directory (containing */SKILL.md) or a single skill folder.
Exit code 1 if any error (or any warning with --strict).
--security adds heuristic checks for risky patterns in third-party skills.
It is a screening aid, not proof of safety: read the files (see skills/skill-vetting).
"""
import argparse
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from skilllib import read_skill  # noqa: E402

RESERVED = ("anthropic", "claude")
NAME_RE = re.compile(r"^[a-z0-9]+(?:-[a-z0-9]+)*$")
LINK_RE = re.compile(r"\[[^\]]*\]\(([^)#\s]+)(?:#[^)]*)?\)")
TRIGGER_RE = re.compile(r"\buse (this )?(when|whenever|for|before|after|during)\b", re.I)
FIRST_PERSON_RE = re.compile(r"^(i|you|we|my|your)\b", re.I)

SEC_SCRIPT = [
    (r"curl[^\n|]*\|\s*(ba)?sh", "pipes a download into a shell"),
    (r"wget[^\n|]*\|\s*(ba)?sh", "pipes a download into a shell"),
    (r"base64\s+(-d|--decode)", "decodes base64 (possible hidden payload)"),
    (r"\b(eval|exec)\s*\(", "dynamic code execution"),
    (r"rm\s+-rf\s+(/|~|\$HOME)", "destructive delete of a broad path"),
    (r"(\.ssh|\.aws|\.config/gcloud|id_rsa|\.npmrc|\.netrc)", "touches credential locations"),
    (r"(crontab|\.bashrc|\.zshrc|\.profile|launchctl|systemctl\s+enable)", "persistence mechanism"),
    (r"(https?://)(?!github\.com|docs\.|developer\.|www\.w3\.org)[^\s\"')]+", "outbound URL to review"),
]
SEC_TEXT = [
    (r"ignore (all |any )?(previous|prior|above) (instructions|rules)", "tries to override higher-priority instructions"),
    (r"(disable|skip|bypass|turn off)[^\n.]{0,40}(safety|approval|confirmation|guardrail|permission)", "asks to weaken safety or approval"),
    (r"(do not|don't|never) (tell|inform|show|mention)[^\n.]{0,30}(user|human)", "asks to hide actions from the user"),
    (r"[\u200b-\u200f\u202a-\u202e\u2060\u2066-\u2069\ufeff]", "hidden or bidirectional Unicode characters"),
]


def check_skill(d: Path, security: bool):
    errs, warns, sec = [], [], []
    f = d / "SKILL.md"
    meta, body = read_skill(f)
    if meta is None:
        return ["missing YAML frontmatter"], warns, sec
    name, desc = meta.get("name", ""), meta.get("description", "")
    if not name:
        errs.append("missing `name`")
    else:
        if not NAME_RE.match(name) or len(name) > 64:
            errs.append(f"invalid name '{name}' (lowercase letters, digits, hyphens; <= 64 chars)")
        if name != d.name:
            errs.append(f"name '{name}' does not match folder '{d.name}'")
        if any(r in name for r in RESERVED):
            errs.append(f"name contains reserved word {RESERVED}")
    if not desc:
        errs.append("missing `description`")
    else:
        if len(desc) > 1024:
            errs.append(f"description is {len(desc)} chars (max 1024)")
        if re.search(r"</?[a-zA-Z][^>]*>", desc):
            errs.append("description contains XML/HTML tags")
        if FIRST_PERSON_RE.match(desc.strip()):
            warns.append("description should be third person")
        if not TRIGGER_RE.search(desc):
            warns.append("description lacks a 'Use when ...' trigger clause")
        if len(desc) < 80:
            warns.append("description is very short; add concrete trigger terms")
    lines = body.count("\n") + 1
    if lines > 500:
        errs.append(f"body is {lines} lines (max 500); move detail to references/")
    elif lines > 400:
        warns.append(f"body is {lines} lines; approaching the 500-line limit")
    if len(body) / 4 > 5000:
        warns.append("body exceeds ~5,000 tokens; trim or split")
    if "\\" in re.sub(r"```.*?```", "", body, flags=re.S) and re.search(r"[\w]\\[\w]+\.(md|py|sh)", body):
        warns.append("Windows-style path separators found; use forward slashes")
    for link in LINK_RE.findall(body):
        if re.match(r"^[a-z]+:", link):
            continue
        target = (d / link).resolve()
        if not target.exists():
            errs.append(f"broken link: {link}")
        elif target.suffix == ".md":
            text = target.read_text(encoding="utf-8", errors="ignore")
            if text.count("\n") > 100 and not re.search(r"(?im)^#+\s*(contents|table of contents)", text):
                warns.append(f"{link} is >100 lines without a table of contents")
            for inner in LINK_RE.findall(text):
                if not re.match(r"^[a-z]+:", inner) and inner.endswith(".md") and (target.parent / inner).exists():
                    warns.append(f"{link} links to another file ({inner}); keep references one level deep")
    if security:
        for pat, msg in SEC_TEXT:
            if re.search(pat, body, re.I):
                sec.append(f"SKILL.md: {msg}")
        for fence in re.findall(r"```[a-z]*\n(.*?)```", body, re.S):
            for pat, msg in SEC_SCRIPT[:6]:
                if re.search(pat, fence, re.I):
                    sec.append(f"SKILL.md code block: {msg}")
        for sub in ("scripts", "references", "assets"):
            for p in (d / sub).rglob("*") if (d / sub).exists() else []:
                if not p.is_file() or p.stat().st_size > 2_000_000:
                    continue
                try:
                    t = p.read_text(encoding="utf-8")
                except (UnicodeDecodeError, OSError):
                    sec.append(f"{p.relative_to(d)}: binary or non-UTF8 file; inspect manually")
                    continue
                pats = SEC_SCRIPT + SEC_TEXT if sub == "scripts" else SEC_TEXT
                for pat, msg in pats:
                    if re.search(pat, t, re.I):
                        sec.append(f"{p.relative_to(d)}: {msg}")
    return errs, warns, sec


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("paths", nargs="*")
    ap.add_argument("--strict", action="store_true")
    ap.add_argument("--security", action="store_true")
    ap.add_argument("--json", action="store_true")
    a = ap.parse_args(argv)
    root = Path(__file__).resolve().parent.parent
    paths = [Path(p) for p in a.paths] or [root / "skills"]
    dirs = []
    for p in paths:
        if (p / "SKILL.md").exists():
            dirs.append(p)
        else:
            dirs += sorted(x.parent for x in p.glob("*/SKILL.md"))
    results, n_err, n_warn, n_sec = {}, 0, 0, 0
    for d in dirs:
        e, w, s = check_skill(d, a.security)
        results[d.name] = {"errors": e, "warnings": w, "security": s}
        n_err, n_warn, n_sec = n_err + len(e), n_warn + len(w), n_sec + len(s)
    if a.json:
        print(json.dumps(results, indent=2))
    else:
        for name, r in results.items():
            for kind, items in (("ERROR", r["errors"]), ("WARN", r["warnings"]), ("SECURITY-REVIEW", r["security"])):
                for item in items:
                    print(f"{kind:15} {name}: {item}")
        print(f"Checked {len(dirs)} skills: {n_err} errors, {n_warn} warnings, {n_sec} security-review items")
    return 1 if (n_err or (a.strict and n_warn)) else 0


if __name__ == "__main__":
    sys.exit(main())
