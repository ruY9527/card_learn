"""Stage 1 回归：auto 模式处理 .epub 不再抛「未知 parser：epub」。"""

from __future__ import annotations

from pathlib import Path

import book_pipeline.stage1_parse as stage1


def test_auto_parser_epub_does_not_raise(tmp_path: Path, monkeypatch):
    """auto + .epub 应路由到 _parse_epub，而不是 ValueError。"""
    source = tmp_path / "book.epub"
    source.write_bytes(b"fake epub")

    called = {"count": 0}

    def fake_parse_epub(path: Path) -> list[str]:
        called["count"] += 1
        assert path == source
        return ["EPUB 第一章内容"]

    monkeypatch.setattr(stage1, "_parse_epub", fake_parse_epub)

    result = stage1.parse_book(
        source, tmp_path / "work", parser="auto", book_title="epub_book"
    )
    assert called["count"] == 1
    assert result["page_count"] == 1
    assert Path(result["parsed_md"]).exists()


def test_explicit_epub_parser(tmp_path: Path, monkeypatch):
    """显式 --parser epub 也走 _parse_epub。"""
    source = tmp_path / "book.epub"
    source.write_bytes(b"fake epub")
    monkeypatch.setattr(stage1, "_parse_epub", lambda p: ["第一章", "第二章"])

    result = stage1.parse_book(
        source, tmp_path / "work", parser="epub", book_title="epub_book2"
    )
    assert result["page_count"] == 2
