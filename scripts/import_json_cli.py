#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""sql/json/all/*.json 一键预演与幂等 SQL 生成 CLI（v5.0，纯标准库、零硬编码密钥）。

用法示例:
    python scripts/import_json_cli.py --subject all --dry-run
    python scripts/import_json_cli.py --subject cn --target sql --out work_dir/cn_import.sql
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from collections import Counter
from pathlib import Path
from typing import Dict, List, Sequence, Tuple

if hasattr(sys.stdout, "reconfigure"):
    try:
        sys.stdout.reconfigure(encoding="utf-8")
    except Exception:  # noqa: BLE001
        pass

REPO_ROOT = Path(__file__).resolve().parent.parent
JSON_ALL_DIR = REPO_ROOT / "sql" / "json" / "all"

SUBJECT_FILES: Dict[str, Tuple[str, int]] = {
    "cn": ("cn_all.json", 1),
    "co": ("co_all.json", 2),
    "ds": ("ds_all.json", 3),
    "os": ("os_all.json", 4),
    "308": ("nursing_all_clean.json", 5),
}


def sql_escape(value: str) -> str:
    """Escape string literal safely for MySQL single-quoted values."""
    s = value.replace("\\", "\\\\")
    s = s.replace("'", "\\'")
    s = s.replace("\r\n", "\\n").replace("\r", "\\n").replace("\n", "\\n")
    return s


def normalize_question(raw: str) -> str:
    return re.sub(r"\s+", "", raw.strip().lower())


def load_subject_cards(subject: str, subject_id_override: int | None = None) -> List[dict]:
    if subject not in SUBJECT_FILES:
        raise ValueError(f"Unsupported subject '{subject}'. Choose from: {', '.join(sorted(SUBJECT_FILES))}")
    filename, default_sid = SUBJECT_FILES[subject]
    path = JSON_ALL_DIR / filename
    if not path.exists():
        raise FileNotFoundError(f"Dataset missing: {path}")
    raw_items = json.loads(path.read_text(encoding="utf-8-sig"))
    sid = subject_id_override if subject_id_override is not None else default_sid
    seen = set()
    cleaned: List[dict] = []
    for item in raw_items:
        q = str(item.get("front_content") or "").strip()
        a = str(item.get("back_content") or "").strip()
        if not q or not a:
            continue
        norm = normalize_question(q)
        if norm in seen:
            continue
        seen.add(norm)
        try:
            diff = max(1, min(5, int(item.get("difficulty_level") or 3)))
        except (TypeError, ValueError):
            diff = 3
        cleaned.append({
            "subject": subject,
            "subject_id": sid,
            "chapter": str(item.get("chapter") or "").strip(),
            "tags": item.get("tags") if isinstance(item.get("tags"), list) else [],
            "front_content": q,
            "back_content": a,
            "difficulty_level": diff,
        })
    return cleaned


def build_idempotent_sql(cards: Sequence[dict]) -> str:
    lines = [
        "-- Auto-generated idempotent import SQL by scripts/import_json_cli.py",
        "SET NAMES utf8mb4;",
        "",
    ]
    for c in cards:
        sid = int(c["subject_id"])
        diff = int(c["difficulty_level"])
        front = sql_escape(c["front_content"])
        back = sql_escape(c["back_content"])
        lines.append(
            "INSERT INTO biz_card (subject_id, front_content, back_content, difficulty_level, audit_status, del_flag) "
            f"SELECT {sid}, '{front}', '{back}', {diff}, '1', '0' "
            f"WHERE NOT EXISTS (SELECT 1 FROM biz_card WHERE subject_id = {sid} AND front_content = '{front}' AND del_flag = '0');"
        )
    return "\n".join(lines) + "\n"


def summarize(cards: Sequence[dict]) -> str:
    by_subj = Counter(c["subject"] for c in cards)
    by_diff = Counter(c["difficulty_level"] for c in cards)
    parts = [f"Total unique cards: {len(cards)}"]
    parts.append("By subject: " + ", ".join(f"{k}={v}" for k, v in sorted(by_subj.items())))
    parts.append("By difficulty: " + ", ".join(f"L{k}={v}" for k, v in sorted(by_diff.items())))
    return "\n".join(parts)


def build_parser() -> argparse.ArgumentParser:
    p = argparse.ArgumentParser(description="Card Learn JSON dataset dry-run & idempotent SQL generator")
    p.add_argument("--subject", default="all", choices=sorted(list(SUBJECT_FILES.keys()) + ["all"]))
    p.add_argument("--subject-id", type=int, default=None, help="Override subject_id when importing a single subject")
    p.add_argument("--target", default="dry-run", choices=["dry-run", "sql"])
    p.add_argument("--out", default=None, help="Output SQL path when --target sql")
    p.add_argument("--dry-run", action="store_true", help="Force preview mode without writing any file")
    return p


def main(argv: Sequence[str] | None = None) -> int:
    args = build_parser().parse_args(argv)
    subjects = sorted(SUBJECT_FILES.keys()) if args.subject == "all" else [args.subject]
    if args.subject == "all" and args.subject_id is not None:
        print("ERROR: --subject-id can only be used with a single --subject", file=sys.stderr)
        return 2

    all_cards: List[dict] = []
    for subj in subjects:
        all_cards.extend(load_subject_cards(subj, args.subject_id))

    print(summarize(all_cards))
    sql_text = build_idempotent_sql(all_cards)

    if args.dry_run or args.target == "dry-run":
        preview_lines = sql_text.splitlines()[:8]
        print("--- SQL preview ---")
        for line in preview_lines:
            print(line)
        return 0

    if not args.out:
        print("ERROR: --out is required when --target sql (without --dry-run)", file=sys.stderr)
        return 2
    out_path = Path(args.out)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(sql_text, encoding="utf-8", newline="\n")
    print(f"Wrote idempotent SQL: {out_path} ({len(all_cards)} statements)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
