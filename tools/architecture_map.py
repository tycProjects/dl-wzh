#!/usr/bin/env python3
"""Peta arsitektur otomatis untuk ARCHITECTURE.md.

Membaca struktur sumber nyata (berkas, jumlah baris, deklarasi tingkat atas, kalimat pertama komentar
header) dan menulisnya di antara penanda AUTO:BEGIN / AUTO:END di ARCHITECTURE.md.

  python3 tools/architecture_map.py --update   # tulis ulang bagian otomatis
  python3 tools/architecture_map.py --check    # gagal (exit 1) bila bagian otomatis sudah usang

Bagian di luar penanda ditulis manusia/AI dan tidak disentuh skrip ini.
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DOC = ROOT / "ARCHITECTURE.md"
BEGIN = "<!-- AUTO:BEGIN -->"
END = "<!-- AUTO:END -->"

# (judul, folder relatif, ekstensi yang dihitung)
GROUPS = [
    ("Aplikasi utama (Kotlin/Java)", "app/src/main/java/com/faris/island", (".kt", ".java")),
    ("Tes unit (JVM)", "app/src/test/java/com/faris/island", (".kt", ".java")),
    ("Tes engine dengan shim JUnit", "tools/engine-tests", (".java",)),
    ("Server aktivasi (Cloudflare Worker)", "server", (".js", ".mjs", ".sql", ".toml", ".md")),
    ("Skrip dan dokumen tools", "tools", (".py", ".md")),
    ("Aidl, aset, dan resource XML", "app/src/main", (".aidl", ".xml", ".txt", ".md")),
]

# Deklarasi tingkat atas: dimulai di kolom 0 (bukan anggota kelas).
TOP_DECL = re.compile(
    r"^(?:(?:private|internal|public|protected|open|abstract|sealed|data|enum|inline|const|"
    r"suspend|@Volatile|@Deprecated\([^)]*\))\s+)*"
    r"(class|object|interface|fun|val|var|typealias|public|final)\s+"
    r"(?:(?:class|object|interface|fun)\s+)?"
    r"(?:<[^>]+>\s*)?(?:[\w.]+\.)?(\w+)"
)
JAVA_TOP = re.compile(r"^(?:public\s+|final\s+|abstract\s+)*(?:class|interface|enum)\s+(\w+)")
JAVA_STATIC = re.compile(r"^    (?:public|private|protected)?\s*static\s+[\w<>\[\], .?]+\s+(\w+)\s*\(")


def header_summary(text: str) -> str:
    """Kalimat pertama dari komentar header (KDoc, // atau # di awal berkas, dilewati package/import)."""
    lines = text.splitlines()[:40]
    buf: list[str] = []
    in_block = False
    for raw in lines:
        s = raw.strip()
        if not s:
            if buf and not in_block:
                break
            continue
        if s.startswith("package ") or s.startswith("import ") or s.startswith("#!") or s.startswith("from ") and not buf:
            continue
        if s.startswith("/**") or s.startswith("/*"):
            in_block = True
            s = s.lstrip("/*").strip()
        if in_block:
            end = s.endswith("*/")
            s = s.rstrip("*/").strip().lstrip("*").strip()
            if s:
                buf.append(s)
            if end:
                break
            continue
        if s.startswith("//"):
            buf.append(s.lstrip("/").strip())
            continue
        if s.startswith('"""') or s.startswith("'''"):
            in_block = True
            s = s.strip("\"'").strip()
            if s:
                buf.append(s)
            continue
        if s.startswith("#"):
            buf.append(s.lstrip("#").strip())
            continue
        break
    text_one = " ".join(b for b in buf if b).strip()
    if not text_one:
        return "(tanpa komentar header)"
    m = re.match(r"(.+?[.!?])(\s|$)", text_one)
    sentence = m.group(1) if m else text_one
    if len(sentence) > 150:
        cut = sentence[:150].rsplit(" ", 1)[0]
        sentence = cut + "…"
    return sentence


def declarations(path: Path, text: str) -> list[str]:
    names: list[str] = []
    seen: set[str] = set()
    for line in text.splitlines():
        m = None
        if path.suffix == ".java":
            m = JAVA_TOP.match(line) or JAVA_STATIC.match(line)
            name = m.group(1) if m else None
        else:
            if line[:1] in (" ", "\t", "}", "/", "*", ")", "]", ""):
                # hanya deklarasi di kolom 0; baris kosong dan penutup diabaikan
                if not (line.startswith("fun ") or line.startswith("val ") or line.startswith("var ")):
                    continue
            m = TOP_DECL.match(line)
            name = m.group(2) if m else None
        if name and name not in seen and name not in ("main", "get", "set"):
            seen.add(name)
            names.append(name)
        if len(names) >= 10:
            break
    return names


def collect() -> list[tuple[str, list[tuple[str, int, str, list[str]]]]]:
    out = []
    for title, rel, exts in GROUPS:
        base = ROOT / rel
        rows = []
        if base.is_dir():
            for p in sorted(base.rglob("*")):
                if not p.is_file() or p.suffix not in exts:
                    continue
                if "build" in p.parts or ".gradle" in p.parts:
                    continue
                text = p.read_text(encoding="utf-8", errors="replace")
                lines = text.count("\n") + (0 if text.endswith("\n") or not text else 1)
                if p.suffix in (".kt", ".java"):
                    decls = declarations(p, text)
                else:
                    decls = []
                rows.append((p.relative_to(ROOT).as_posix(), lines, header_summary(text), decls))
        out.append((title, rows))
    return out


def render() -> str:
    parts = [
        "_Bagian ini dibuat otomatis oleh `tools/architecture_map.py`. Jangan diedit tangan: jalankan `--update`._",
        "",
        "Kolom: berkas, jumlah baris, kalimat pertama komentar header, dan deklarasi tingkat atas. "
        "Deklarasi dibaca dari kode, bukan dari komentar.",
        "",
    ]
    total_files = total_lines = 0
    for title, rows in collect():
        parts.append(f"### {title} ({len(rows)} berkas)")
        parts.append("")
        parts.append("| Berkas | Baris | Peran (komentar header) | Deklarasi utama |")
        parts.append("|---|---:|---|---|")
        for rel, lines, summary, decls in rows:
            short = rel.split("/java/com/faris/island/")[-1] if "/java/com/faris/island/" in rel else rel
            names = ", ".join(f"`{d}`" for d in decls) if decls else "—"
            parts.append(f"| `{short}` | {lines} | {summary.replace('|', '/')} | {names} |")
            total_files += 1
            total_lines += lines
        parts.append("")
    parts.append(f"Total: {total_files} berkas, {total_lines} baris (tidak termasuk `build/`, `.gradle/`).")
    return "\n".join(parts) + "\n"


def splice(doc: str, body: str) -> str:
    if BEGIN not in doc or END not in doc:
        raise SystemExit(f"Penanda {BEGIN} / {END} tidak ditemukan di ARCHITECTURE.md")
    head, rest = doc.split(BEGIN, 1)
    _, tail = rest.split(END, 1)
    return f"{head}{BEGIN}\n{body}{END}{tail}"


def main(argv: list[str]) -> int:
    if len(argv) != 2 or argv[1] not in ("--update", "--check"):
        print(__doc__)
        return 2
    doc = DOC.read_text(encoding="utf-8")
    body = render()
    new = splice(doc, body)
    if argv[1] == "--update":
        if new != doc:
            DOC.write_text(new, encoding="utf-8")
            print("ARCHITECTURE.md: bagian otomatis diperbarui.")
        else:
            print("ARCHITECTURE.md: sudah sinkron.")
        return 0
    if new != doc:
        print("ARCHITECTURE.md usang. Jalankan: python3 tools/architecture_map.py --update")
        return 1
    print("ARCHITECTURE.md sinkron dengan kode.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
