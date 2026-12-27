#!/usr/bin/env python3
"""Read-only cross-platform API parity checker for /learning/* endpoints.

Usage:
    python scripts/check_api_parity.py
"""
from __future__ import annotations

import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BASELINE = ROOT / "plan" / "routes_baseline.txt"

CLIENTS = {
    "web-deepStudy": ROOT / "card-ui" / "src" / "api" / "deepStudy.ts",
    "mini-v2": ROOT / "card-mini" / "utils" / "api" / "v2.js",
    "ios-V2Api": ROOT / "card-ios" / "CardLearn" / "Services" / "V2ApiService.swift",
    "android-V2Api": ROOT / "card-android" / "app" / "src" / "main" / "java" / "com" / "card" / "learn" / "android" / "network" / "V2ApiService.kt",
    "harmony-V2Api": ROOT / "card-next" / "entry" / "src" / "main" / "ets" / "services" / "V2ApiService.ets",
}


def normalize_route(route: str) -> str:
    """Normalize path parameters ({id}, ${id}, \\(id)) to {}."""
    s = route.strip().split("?", 1)[0].lstrip("/")
    s = re.sub(r"\\\(\s*[^)]+\s*\)", "{}", s)
    s = re.sub(r"\$\{[^}]+\}", "{}", s)
    s = re.sub(r"\{[^}]+\}", "{}", s)
    return s


def load_learning_routes() -> list[str]:
    routes: set[str] = set()
    for line in BASELINE.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line:
            continue
        parts = line.split("\t")
        if len(parts) != 2:
            continue
        path = parts[1].strip()
        if path.startswith("/learning/"):
            routes.add(normalize_route(path))
    return sorted(routes)


def extract_client_learning_paths(file_path: Path) -> set[str]:
    if not file_path.exists():
        return set()
    text = file_path.read_text(encoding="utf-8", errors="ignore")
    found: set[str] = set()
    for m in re.finditer(r"['\"`](/learning/[^'\"`]+)['\"`]", text):
        found.add(normalize_route(m.group(1)))
    for m in re.finditer(r'["\'](learning/[^"\']+)["\']', text):
        found.add(normalize_route(m.group(1)))
    return found


def main() -> None:
    backend_routes = load_learning_routes()
    print(f"Backend /learning/* baseline routes: {len(backend_routes)}")
    print("-" * 60)
    for name, path in CLIENTS.items():
        client_routes = extract_client_learning_paths(path)
        covered = sorted(r for r in backend_routes if r in client_routes)
        missing = sorted(r for r in backend_routes if r not in client_routes)
        pct = (len(covered) * 100.0 / len(backend_routes)) if backend_routes else 0.0
        print(f"{name:16s} covered {len(covered):2d}/{len(backend_routes)} ({pct:5.1f}%) | missing {len(missing)}")
        if missing and len(missing) <= 15:
            for item in missing:
                print(f"    - /{item}")
    print("-" * 60)
    print("NOTE: Read-only audit. Some /learning/* endpoints live in separate API modules (e.g. examGraph.ts, briefing.ts).")


if __name__ == "__main__":
    main()
