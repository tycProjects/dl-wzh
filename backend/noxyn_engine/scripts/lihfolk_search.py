#!/usr/bin/env python3
"""Optional bridge to a separately installed LihFolk Vault V2 repository."""
import os
import pathlib
import subprocess
import sys

vault_root = os.environ.get("LIHFOLK_VAULT_PATH")
if not vault_root:
    print("LihFolk Vault V2 is not configured. Set LIHFOLK_VAULT_PATH to its local repository root.")
    sys.exit(2)

root = pathlib.Path(vault_root).expanduser().resolve()
search_tool = root / "LihFolk Vault V2" / "_tools" / "vault.py"
if not search_tool.is_file():
    print(f"Could not find vault search utility: {search_tool}")
    print("Check LIHFOLK_VAULT_PATH and the installed repository layout.")
    sys.exit(2)

if len(sys.argv) < 2:
    print('Usage: python scripts/lihfolk_search.py "describe the Roblox task or bug"')
    sys.exit(2)

cmd = [sys.executable, str(search_tool), " ".join(sys.argv[1:])]
try:
    completed = subprocess.run(cmd, cwd=root, check=False)
except OSError as exc:
    print(f"Could not launch LihFolk search: {exc}")
    sys.exit(2)

sys.exit(completed.returncode)
