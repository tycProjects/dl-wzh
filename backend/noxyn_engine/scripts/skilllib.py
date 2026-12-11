"""Shared helpers: parse SKILL.md frontmatter without third-party packages."""
import json
import re
from pathlib import Path


def _unquote(v: str) -> str:
    if len(v) >= 2 and v[0] == '"' and v[-1] == '"':
        try:
            return json.loads(v)
        except ValueError:
            return v[1:-1]
    if len(v) >= 2 and v[0] == "'" and v[-1] == "'":
        return v[1:-1]
    return v


def read_skill(path: Path):
    """Return (meta, body). meta is None when frontmatter is missing."""
    text = Path(path).read_text(encoding="utf-8")
    m = re.match(r"^---\n(.*?)\n---\n?(.*)$", text, re.S)
    if not m:
        return None, text
    meta, cur = {}, None
    for line in m.group(1).splitlines():
        if not line.strip():
            continue
        if line.startswith((" ", "\t")) and cur:
            k, _, v = line.strip().partition(":")
            meta[cur][k.strip()] = _unquote(v.strip())
            continue
        k, _, v = line.partition(":")
        k, v = k.strip(), v.strip()
        if v == "":
            meta[k], cur = {}, k
        else:
            meta[k], cur = _unquote(v), None
    return meta, m.group(2)


def skill_dirs(skills_root: Path):
    return sorted(p.parent for p in Path(skills_root).glob("*/SKILL.md"))
