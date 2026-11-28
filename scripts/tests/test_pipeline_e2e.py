"""端到端测试：Mock LLM 跑通 Stage1 -> 5，验证断点续传与 BizCard 字段规范。"""

from __future__ import annotations

import json
from pathlib import Path
from typing import Any

from book_pipeline.config import Settings
from book_pipeline.llm_client import LLMClient
from book_pipeline.schemas import FlashCard
from book_pipeline.stage1_parse import parse_book
from book_pipeline.stage2_chunk import run_stage2
from book_pipeline.stage3_extract import run_stage3
from book_pipeline.stage4_validate import run_stage4
from book_pipeline.stage5_import import load_grade_json, run_stage5


class FakeUsage:
    prompt_tokens = 100
    completion_tokens = 50
    total_tokens = 150


class FakeMessage:
    def __init__(self, content: str) -> None:
        self.content = content


class FakeChoice:
    def __init__(self, content: str) -> None:
        self.message = FakeMessage(content)


class FakeResponse:
    def __init__(self, content: str) -> None:
        self.choices = [FakeChoice(content)]
        self.usage = FakeUsage()


class FakeCompletions:
    """按调用顺序返回：Pass1 outline -> Pass2 cards。"""

    def __init__(self) -> None:
        self.calls = 0

    async def create(self, **kwargs: Any) -> FakeResponse:
        self.calls += 1
        messages = kwargs.get("messages", [])
        user_text = messages[-1].get("content", "") if messages else ""
        if "原子考点" in user_text or "知识_points" in user_text or "skip_reason" in user_text and "knowledge_points" in user_text and "严格一一对应" not in user_text:
            body = {
                "chunk_id": "ch_0001",
                "skip_reason": None,
                "knowledge_points": [
                    {
                        "point_id": "p1",
                        "title": "计算机网络的功能",
                        "point_type": "概述",
                        "importance": 3,
                        "key_entities": ["数据通信", "资源共享"],
                    }
                ],
            }
            return FakeResponse(json.dumps(body, ensure_ascii=False))
        cards = [{
            "subject_id": 1,
            "front_content": "计算机网络的功能有哪些？",
            "back_content": "**计算机网络主要功能：**\n\n1. **数据通信**：实现信息传递。\n\n2. **资源共享**：硬件、软件与数据共享。",
            "difficulty_level": 2,
            "audit_status": "0",
            "tags": ["计算机网络", "概述"],
        }]
        return FakeResponse(json.dumps(cards, ensure_ascii=False))


class FakeChat:
    def __init__(self) -> None:
        self.completions = FakeCompletions()


class FakeOpenAIClient:
    def __init__(self) -> None:
        self.chat = FakeChat()


SAMPLE_MD = """# 计算机网络

## 第一章 概述

计算机网络的功能主要包括数据通信、资源共享与分布式处理。

【真题举例】
这是一道不该被抽取的例题内容。

### 计算机网络功能详解

数据通信是计算机网络最基本的功能，实现计算机之间的信息传递。资源共享包括硬件、软件和数据资源的共享。
"""


def test_e2e_pipeline_with_mock_llm(tmp_path: Path):
    settings = Settings.load(work_dir=str(tmp_path))
    settings.llm.json_repair_retries = 1
    client = LLMClient(settings.llm, client=FakeOpenAIClient())
    source = tmp_path / "sample.md"
    source.write_text(SAMPLE_MD, encoding="utf-8")
    slug = "sample_book"

    # Stage 1
    r1 = parse_book(source, settings.work_dir, book_title=slug, settings=settings)
    assert r1["page_count"] >= 1
    assert Path(r1["parsed_md"]).exists()

    # Stage 2
    r2 = run_stage2(settings.work_dir, slug, settings=settings)
    assert r2["total_chunks"] >= 1
    chunks_file = Path(r2["chunks_path"])
    chunk_lines = [json.loads(x) for x in chunks_file.read_text(encoding="utf-8").splitlines() if x.strip()]
    assert all("[章节路径]" in c["content"] for c in chunk_lines)
    assert all("真题举例" not in c["content"] for c in chunk_lines), "真题噪声应被剥离"

    # Stage 3（Mock LLM）
    r3 = run_stage3(settings.work_dir, slug, client=client, settings=settings)
    assert r3["raw_cards"] >= 1
    raw_file = Path(r3["raw_cards_path"])
    assert raw_file.exists()

    # 断点续传：再跑一次不产生重复卡片
    r3b = run_stage3(settings.work_dir, slug, client=client, settings=settings)
    assert r3b["chunks_processed"] == 0, "第二次运行应跳过已完成 chunk"
    lines_after = [x for x in raw_file.read_text(encoding="utf-8").splitlines() if x.strip()]
    assert len(lines_after) == r3["raw_cards"], "断点续传不应重复写入"

    # Stage 4
    r4 = run_stage4(settings.work_dir, slug, settings=settings)
    assert r4["passed"] + r4["review"] + r4["rejected"] == r3["raw_cards"]
    assert Path(r4["qa_report"]).exists()

    # Stage 5 dry-run
    cards = load_grade_json(settings.work_dir / slug / "04_passed.json", "1")
    assert cards, "应有通过卡片进入 Stage 5"
    out = tmp_path / "export.json"
    # dry_run 不写盘，仅返回预计路径
    r5_dry = run_stage5(cards, target="json", out_path=out, dry_run=True, settings=settings)
    assert r5_dry["expected_json"] == str(out)
    assert not out.exists(), "dry_run 不应产生落盘副作用"
    # 非 dry_run 才真正导出
    r5 = run_stage5(cards, target="json", out_path=out, dry_run=False, settings=settings)
    assert Path(r5["exported_json"]).exists()

    # BizCard 字段规范校验
    exported = json.loads(out.read_text(encoding="utf-8"))
    expected = {"subject_id", "front_content", "back_content", "difficulty_level", "audit_status", "tags"}
    assert set(exported[0].keys()) == expected
    card = FlashCard.model_validate(exported[0])
    assert set(card.to_biz_card().keys()) == {
        "subject_id", "front_content", "back_content", "difficulty_level", "audit_status"
    }
    assert isinstance(card.subject_id, int)
    assert 1 <= card.difficulty_level <= 5
    assert card.audit_status in ("0", "1", "2")

    # Token 统计生效
    assert client.token_stats.calls > 0
    assert client.token_stats.total_tokens > 0
