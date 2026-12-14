#!/usr/bin/env python3
"""Pemeriksaan statis yang bisa dijalankan tanpa Android SDK.

  python3 tools/check_project.py

Memeriksa (gagal = exit 1):
  1. Setiap berkas XML di app/src terurai dengan benar.
  2. Setiap berkas Kotlin/Java terurai tanpa error sintaks (parser tree-sitter; dilewati dengan peringatan
     bila paket tree-sitter-language-pack belum terpasang: pip install tree-sitter-language-pack).
  3. ARCHITECTURE.md sinkron dengan kode (tools/architecture_map.py --check).
  4. Tidak ada referensi ke paket lama com.android.island di sumber aplikasi.

Ini BUKAN pengganti kompilasi Gradle dan uji di perangkat. Pemeriksaan ini hanya menangkap kesalahan
struktur yang jelas. Keputusan build tetap di Android Studio.
"""
from __future__ import annotations

import re
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app" / "src"

def main() -> int:
    errors: list[str] = []
    checked = 0

    for xml in SRC.rglob("*.xml"):
        checked += 1
        try:
            ET.parse(xml)
        except ET.ParseError as e:
            errors.append(f"XML tidak valid: {xml.relative_to(ROOT)}: {e}")

    try:
        from tree_sitter import Parser
        from tree_sitter_language_pack import get_language
        parsers = {"kotlin": Parser(get_language("kotlin")), "java": Parser(get_language("java"))}
    except Exception as e:  # paket belum terpasang: lewati dengan jelas, jangan gagal diam-diam
        parsers = None
        print(f"PERINGATAN: pemeriksaan sintaks dilewati ({e}). Pasang: pip install tree-sitter-language-pack")

    for f in list(SRC.rglob("*.kt")) + list(SRC.rglob("*.java")):
        checked += 1
        if parsers:
            lang = "kotlin" if f.suffix == ".kt" else "java"
            tree = parsers[lang].parse(f.read_bytes())
            if tree.root_node.has_error:
                errors.append(f"Error sintaks ({lang}): {f.relative_to(ROOT)}")
        if "com.android.island" in f.read_text(encoding="utf-8", errors="replace"):
            errors.append(f"Referensi paket lama com.android.island: {f.relative_to(ROOT)}")

    res = subprocess.run(
        [sys.executable, str(ROOT / "tools" / "architecture_map.py"), "--check"],
        capture_output=True, text=True,
    )
    checked += 1
    if res.returncode != 0:
        errors.append(res.stdout.strip() or "ARCHITECTURE.md tidak sinkron")

    if errors:
        print("FAIL")
        for e in errors:
            print(" - " + e)
        print(f"{checked} pemeriksaan; {len(errors)} gagal")
        return 1
    print(f"OK: {checked} pemeriksaan lulus.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
