"""Stage 5 回归：dry-run 分流不写盘、token 鉴权、biz_tag SQL、update 分支。"""

from __future__ import annotations

import json
from pathlib import Path
from types import SimpleNamespace
from typing import Any

from book_pipeline.config import DBConfig, Settings
from book_pipeline.schemas import FlashCard
from book_pipeline.stage5_import import import_to_mysql, run_stage5


def _cards() -> list[FlashCard]:
    return [FlashCard(
        subject_id=1,
        front_content="计算机网络的功能有哪些？",
        back_content="数据通信、资源共享与分布式处理等功能。",
        tags=["计算机网络"],
    )]


def test_api_dry_run_no_disk_and_payload_preview(tmp_path: Path):
    settings = Settings.load(work_dir=str(tmp_path))
    settings.db.batch_save_token = "s3cr3t-token"
    target_file = tmp_path / "should_not_exist.json"

    result = run_stage5(
        _cards(), target="api", out_path=target_file, dry_run=True, settings=settings
    )
    assert result["target"] == "api"
    assert "payload_preview" in result
    assert result["auth_header_set"] is True
    assert result["payload_preview"][0]["headers"]["Authorization"] == "Bearer s3cr3t-token"
    assert not target_file.exists(), "dry_run 不应写磁盘 JSON"


def test_mysql_dry_run_no_disk_and_sql_preview(tmp_path: Path):
    settings = Settings.load(work_dir=str(tmp_path))
    target_file = tmp_path / "should_not_exist.json"

    result = run_stage5(
        _cards(), target="mysql", out_path=target_file, dry_run=True, settings=settings
    )
    assert result["target"] == "mysql"
    assert "sql_preview" in result
    assert not target_file.exists(), "dry_run 不应写磁盘 JSON"


def test_import_to_mysql_tag_sql_and_update_branch(tmp_path: Path, monkeypatch):
    """mock pymysql cursor：验证 biz_tag 无 create_time，且 update 分支被触发。"""
    executed: list[tuple[str, tuple | None]] = []

    class FakeCursor:
        def __enter__(self):
            return self

        def __exit__(self, *a):
            return False

        def execute(self, sql, params=None):
            executed.append((sql, params))
            if sql.startswith("SELECT card_id, subject_id, front_content"):
                self._rows = [(42, 1, "计算机网络的功能有哪些？")]
            elif sql.startswith("SELECT tag_id FROM biz_tag"):
                # 标签不存在，触发 INSERT biz_tag（验证 SQL 不含 create_time）
                self._rows = []

        def fetchall(self):
            return getattr(self, "_rows", [])

        def fetchone(self):
            rows = getattr(self, "_rows", [])
            return rows[0] if rows else None

        @property
        def lastrowid(self):
            return 99

    class FakeConn:
        def cursor(self):
            return FakeCursor()

        def commit(self):
            pass

        def rollback(self):
            pass

        def close(self):
            pass

    fake_module = SimpleNamespace(connect=lambda **kw: FakeConn())
    monkeypatch.setitem(__import__("sys").modules, "pymysql", fake_module)

    # 未安装 pymysql 时用 monkeypatch 注入；若已安装则直接覆盖模块引用
    import builtins
    original_import = builtins.__import__

    def fake_import(name, *args, **kwargs):
        if name == "pymysql":
            return fake_module
        return original_import(name, *args, **kwargs)

    monkeypatch.setattr(builtins, "__import__", fake_import)

    settings = Settings.load(work_dir=str(tmp_path))
    result = import_to_mysql(_cards(), settings, on_duplicate="update", dry_run=False)

    assert result["updated"] == 1, "已存在卡片应走 update 分支"
    assert result["inserted"] == 0
    sqls = [s for s, _ in executed]
    # biz_tag INSERT 不含 create_time
    tag_inserts = [s for s in sqls if s.startswith("INSERT INTO biz_tag")]
    assert tag_inserts and all("create_time" not in s.lower() for s in tag_inserts)
    # 存在真正的 UPDATE 语句且带 card_id 条件
    updates = [s for s in sqls if s.startswith("UPDATE biz_card")]
    assert updates and "WHERE card_id=%s" in updates[0]
    # 标签查询按 subject_id 匹配
    tag_selects = [s for s in sqls if s.startswith("SELECT tag_id FROM biz_tag")]
    assert tag_selects and "subject_id" in tag_selects[0]


def test_bearer_token_masked_in_summary():
    settings = Settings(db=DBConfig(batch_save_token="super-secret"))
    summary = settings.masked_summary()
    assert summary["db"]["batch_save_token_set"] is True
    assert "super-secret" not in json.dumps(summary, ensure_ascii=False)
