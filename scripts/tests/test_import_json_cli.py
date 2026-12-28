"""Unit tests for scripts/import_json_cli.py (v5.0)."""
from __future__ import annotations

import sys
from pathlib import Path

SCRIPTS_DIR = Path(__file__).resolve().parents[1]
if str(SCRIPTS_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPTS_DIR))

import import_json_cli as cli  # noqa: E402


def test_sql_escape_handles_quotes_backslash_and_newlines():
    raw = "a'b\\c\nd\r\ne"
    assert cli.sql_escape(raw) == "a\\'b\\\\c\\nd\\ne"


def test_build_idempotent_sql_contains_not_exists_guard():
    cards = [
        {
            "subject_id": 1,
            "front_content": "What's TCP?",
            "back_content": "Line1\nLine2",
            "difficulty_level": 3,
        }
    ]
    sql = cli.build_idempotent_sql(cards)
    assert "SET NAMES utf8mb4;" in sql
    assert "WHERE NOT EXISTS" in sql
    assert "What\\'s TCP?" in sql
    assert "Line1\\nLine2" in sql


def test_load_all_subjects_dry_run_no_file_write(tmp_path: Path):
    out_file = tmp_path / "should_not_exist.sql"
    rc = cli.main(["--subject", "all", "--target", "sql", "--out", str(out_file), "--dry-run"])
    assert rc == 0
    assert not out_file.exists()


def test_write_sql_output(tmp_path: Path):
    out_file = tmp_path / "cn.sql"
    rc = cli.main(["--subject", "cn", "--target", "sql", "--out", str(out_file)])
    assert rc == 0
    assert out_file.exists()
    content = out_file.read_text(encoding="utf-8")
    assert content.count("INSERT INTO biz_card") == 75
