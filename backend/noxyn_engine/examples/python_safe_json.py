"""Small safe JSON boundary example; adapt validation to your schema."""
from __future__ import annotations
import json
from pathlib import Path
from typing import Any

def load_object(path: Path) -> dict[str, Any]:
    data = json.loads(path.read_text(encoding="utf-8"))
    if not isinstance(data, dict):
        raise ValueError("Expected a JSON object at the document root")
    return data
