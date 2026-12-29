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
JSON_STAGES_DIR = REPO_ROOT / "sql" / "json" / "stages"
SCHEMA_SQL_FILE = REPO_ROOT / "sql" / "card_learn_latest.sql"
GENERATED_COLUMNS = ("subject_id", "front_content", "back_content", "difficulty_level", "audit_status", "del_flag")

SUBJECT_FILES: Dict[str, Tuple[str, int]] = {
    "cn": ("cn_all.json", 1),
    "co": ("co_all.json", 2),
    "ds": ("ds_all.json", 3),
    "os": ("os_all.json", 4),
    "308": ("nursing_all_clean.json", 5),
}

STAGE_PACK_FILES: Dict[str, str] = {
    "middle": "middle_core.json",
    "high": "high_stem.json",
    "cet": "college_cet.json",
    "math": "college_math.json",
    "cert": "cert_general.json",
    "general": "general_skills.json",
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
    if subject in STAGE_PACK_FILES:
        path = JSON_STAGES_DIR / STAGE_PACK_FILES[subject]
        default_sid = None
    elif subject in SUBJECT_FILES:
        filename, default_sid = SUBJECT_FILES[subject]
        path = JSON_ALL_DIR / filename
    else:
        valid = sorted(list(SUBJECT_FILES.keys()) + list(STAGE_PACK_FILES.keys()))
        raise ValueError(f"Unsupported subject '{subject}'. Choose from: {', '.join(valid)}")
    if not path.exists():
        raise FileNotFoundError(f"Dataset missing: {path}")
    raw_items = json.loads(path.read_text(encoding="utf-8-sig"))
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
        item_sid = int(item["subject_id"]) if (subject in STAGE_PACK_FILES and item.get("subject_id") is not None) else default_sid
        sid = subject_id_override if subject_id_override is not None else item_sid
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


def extract_existing_fronts(path: Path) -> set[str]:
    """Load normalized front_content set from an existing JSON or SQL file for --diff."""
    if not path.exists():
        raise FileNotFoundError(f"Diff baseline file missing: {path}")
    text = path.read_text(encoding="utf-8-sig", errors="replace")
    fronts: set[str] = set()
    if path.suffix.lower() == ".json":
        data = json.loads(text)
        items = data if isinstance(data, list) else data.get("cards", [])
        for item in items:
            q = str(item.get("front_content") or "").strip()
            if q:
                fronts.add(normalize_question(q))
        return fronts
    # SQL fallback: match SELECT <sid>, '<front>' or front_content = '<front>'
    for m in re.finditer(r"front_content\s*=\s*'((?:\\'|[^'])*)'", text):
        raw = m.group(1).replace("\\n", "\n").replace("\\'", "'").replace("\\\\", "\\")
        fronts.add(normalize_question(raw))
    return fronts


def filter_diff(cards: Sequence[dict], existing_fronts: set[str]) -> Tuple[List[dict], int]:
    kept: List[dict] = []
    skipped = 0
    for c in cards:
        if normalize_question(c["front_content"]) in existing_fronts:
            skipped += 1
        else:
            kept.append(c)
    return kept, skipped


def verify_schema_columns(schema_path: Path = SCHEMA_SQL_FILE) -> List[str]:
    """Verify generated biz_card columns exist in sql/card_learn_latest.sql."""
    if not schema_path.exists():
        return [f"Schema SQL missing: {schema_path}"]
    text = schema_path.read_text(encoding="utf-8", errors="replace")
    m = re.search(r"CREATE\s+TABLE\s+(?:IF\s+NOT\s+EXISTS\s+)?`?biz_card`?\s*\((.*?)\)\s*ENGINE", text, re.S | re.I)
    if not m:
        return [f"CREATE TABLE biz_card not found in {schema_path}"]
    body = m.group(1)
    cols = set(re.findall(r"^\s*`?([a-zA-Z0-9_]+)`?\s+(?:bigint|int|varchar|text|mediumtext|longtext|char|tinyint|datetime|decimal)", body, re.M | re.I))
    missing = [col for col in GENERATED_COLUMNS if col not in cols]
    return [f"Missing column in biz_card: {col}" for col in missing]


def build_parser() -> argparse.ArgumentParser:
    p = argparse.ArgumentParser(description="Card Learn JSON dataset dry-run & idempotent SQL generator")
    all_keys = sorted(list(SUBJECT_FILES.keys()) + list(STAGE_PACK_FILES.keys()))
    p.add_argument("--subject", default="all", choices=sorted(all_keys + ["all", "stages"]))
    p.add_argument("--subject-id", type=int, default=None, help="Override subject_id when importing a single subject")
    p.add_argument("--target", default="dry-run", choices=["dry-run", "sql"])
    p.add_argument("--out", default=None, help="Output SQL path when --target sql")
    p.add_argument("--diff", default=None, help="Exclude cards already present in given JSON or SQL file")
    p.add_argument("--check-schema", action="store_true", help="Verify biz_card columns against sql/card_learn_latest.sql")
    p.add_argument("--dry-run", action="store_true", help="Force preview mode without writing any file")
    return p


def main(argv: Sequence[str] | None = None) -> int:
    args = build_parser().parse_args(argv)
    if args.check_schema:
        schema_errors = verify_schema_columns()
        if schema_errors:
            for err in schema_errors:
                print(f"ERROR: {err}", file=sys.stderr)
            return 1
        print(f"Schema check OK: biz_card covers {', '.join(GENERATED_COLUMNS)}")

    if args.subject == "all":
        subjects = sorted(SUBJECT_FILES.keys())
    elif args.subject == "stages":
        subjects = sorted(STAGE_PACK_FILES.keys())
    else:
        subjects = [args.subject]
    if args.subject in ("all", "stages") and args.subject_id is not None:
        print("ERROR: --subject-id can only be used with a single --subject", file=sys.stderr)
        return 2

    all_cards: List[dict] = []
    for subj in subjects:
        all_cards.extend(load_subject_cards(subj, args.subject_id))

    if args.diff:
        existing = extract_existing_fronts(Path(args.diff))
        all_cards, skipped = filter_diff(all_cards, existing)
        print(f"Diff baseline: {args.diff} (skipped {skipped} existing, {len(all_cards)} new)")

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
