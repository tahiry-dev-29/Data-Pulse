#!/usr/bin/env python3
"""Enforces DataPulse architectural boundaries and max Kotlin file length (<= 350 lines)."""
from pathlib import Path
import re
import sys

ROOT = Path("app/src/main/java/com/example")
MAX_LINES = 350

IMPORT_RE = re.compile(r"^\s*import\s+([\w\.]+)", re.MULTILINE)


def check() -> list[str]:
    errors: list[str] = []
    if not ROOT.exists():
        return [f"Missing source root: {ROOT}"]

    for kt in sorted(ROOT.rglob("*.kt")):
        rel = kt.relative_to(ROOT).as_posix()
        text = kt.read_text(encoding="utf-8")
        lines = text.splitlines()

        if len(lines) > MAX_LINES:
            errors.append(f"[SIZE] {rel}: {len(lines)} lines (limit {MAX_LINES})")

        imports = IMPORT_RE.findall(text)

        if rel.startswith("domain/"):
            for imp in imports:
                if imp.startswith(("android.", "androidx.", "com.example.data.", "com.example.feature.", "com.example.core.", "com.example.service.")):
                    errors.append(f"[DOMAIN] {rel}: forbidden import '{imp}'")

        if rel.startswith("core/"):
            for imp in imports:
                if imp.startswith(("com.example.feature.", "com.example.data.")):
                    errors.append(f"[CORE] {rel}: forbidden import '{imp}'")

        if rel.startswith("feature/") and rel.endswith("ViewModel.kt"):
            for imp in imports:
                if imp.startswith(("androidx.room.", "com.example.data.local.")):
                    errors.append(f"[VM] {rel}: forbidden direct DB import '{imp}'")

    return errors


if __name__ == "__main__":
    issues = check()
    if issues:
        for issue in issues:
            print(issue)
        sys.exit(1)
    print("Architecture check passed (<= 350 lines, clean boundaries).")
