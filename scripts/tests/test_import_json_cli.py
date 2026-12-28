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


def test_check_schema_passes_against_latest_sql():
    assert cli.verify_schema_columns() == []


def test_diff_filters_existing_sql_entries(tmp_path: Path):
    full_sql = tmp_path / "cn_full.sql"
    diff_sql = tmp_path / "cn_diff.sql"
    assert cli.main(["--subject", "cn", "--target", "sql", "--out", str(full_sql)]) == 0
    assert cli.main(["--subject", "cn", "--diff", str(full_sql), "--target", "sql", "--out", str(diff_sql)]) == 0
    assert diff_sql.read_text(encoding="utf-8").count("INSERT INTO biz_card") == 0


def test_diff_filters_existing_json_entries(tmp_path: Path):
    import json
    base = tmp_path / "base.json"
    cn_cards = cli.load_subject_cards("cn")
    base.write_text(json.dumps([cn_cards[0]], ensure_ascii=False), encoding="utf-8")
    diff_sql = tmp_path / "cn_diff.sql"
    assert cli.main(["--subject", "cn", "--diff", str(base), "--target", "sql", "--out", str(diff_sql)]) == 0
    assert diff_sql.read_text(encoding="utf-8").count("INSERT INTO biz_card") == len(cn_cards) - 1

