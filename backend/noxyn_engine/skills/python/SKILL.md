---
name: python
description: "Writes clear, tested, secure Python with type hints, explicit boundaries, safe I/O, and maintainable packaging. Use when writing, reviewing, or debugging Python scripts, services, data code, CLIs, async code, or tests, and when choosing libraries or fixing packaging and environment issues."
license: Apache-2.0
compatibility: Any agent that supports the Agent Skills format (SKILL.md). No special tools required; scripts and MCP are optional.
metadata:
  version: "5.1.0"
  tier: deep
  domain: "Languages & Platforms"
---

# Python

## Core moves
- Target the project's Python version; use type hints and run `mypy`/`pyright`; format and lint with `ruff`.
- `pathlib.Path` for paths; context managers (`with`) for files, locks, connections.
- Validate at boundaries (dataclasses/pydantic for external data); keep core logic pure and testable.
- Subprocess: `subprocess.run([...], check=True, capture_output=True, text=True, timeout=...)`; never `shell=True` with untrusted strings.
- Atomic file writes: write to a temp file in the same directory, then `os.replace`.
- Money: `decimal.Decimal` or integer minor units. Time: timezone-aware `datetime` (UTC internally).
- Logging via `logging`, not `print`, in libraries and services.
- Dependencies pinned via lockfile; isolated venv; `pyproject.toml` for packaging.
- Tests with `pytest`: fixtures, `parametrize`, `tmp_path`, `monkeypatch`.

## Gotchas
- Mutable default arguments (`def f(x=[])`), late-binding closures in loops, bare `except:`.
- `yaml.safe_load` only; never `pickle`/`eval`/`exec` on untrusted data.
- `asyncio`: do not call blocking code in the event loop (use `asyncio.to_thread`); keep references to tasks; handle cancellation; prefer `TaskGroup` (3.11+) or `gather(..., return_exceptions=True)` deliberately.
- Floating-point equality; integer division and rounding (banker's rounding in `round`).
- Import-time side effects and circular imports; keep `if __name__ == "__main__":` entry points.
- Reading whole large files into memory; stream or chunk.

## Verify
Run tests, type checker, and linter; run the script on a sample input and on an edge-case input; state what was and was not run.
