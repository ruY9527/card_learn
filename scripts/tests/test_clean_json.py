"""clean-json 回归：use_llm=True 不 NameError；kept + rejected == total。"""

from __future__ import annotations

import json
from pathlib import Path
from typing import Any

from book_pipeline.config import Settings
from book_pipeline.llm_client import LLMClient
from book_pipeline.clean_json import clean_json


class FakeUsage:
    prompt_tokens = 10
    completion_tokens = 10
    total_tokens = 20


class FakeMessage:
    def __init__(self, content):
        self.content = content


class FakeChoice:
    def __init__(self, content):
        self.message = FakeMessage(content)


class FakeResponse:
    def __init__(self, content):
        self.choices = [FakeChoice(content)]
        self.usage = FakeUsage()


class FakeCompletions:
    async def create(self, **kwargs: Any):
        # 修复：返回一张干净卡
        body = {
            "repairable": True,
            "front_content": "TCP/IP模型的层次结构是什么？",
            "back_content": "分为网络接口层、网际层、传输层与应用层四个层次，各自承担不同职责。",
            "difficulty_level": 3,
            "tags": ["计算机网络"],
        }
        return FakeResponse(json.dumps(body, ensure_ascii=False))


class FakeClient:
    def __init__(self):
        self.chat = type("C", (), {"completions": FakeCompletions()})()


def test_clean_json_use_llm_no_nameerror_and_counts(tmp_path: Path):
    data = [
        {
            "subject_id": 1,
            "front_content": "Ei Bo HF RL SE A LRA PRT BF TE RIPE TE 乱码正面内容过长测试？",
            "back_content": "~ RF \"SPER AAA BAS CME rey RCI U ies SB Aye ELAN IRS 大量乱码反面内容需要被修复处理。",
            "difficulty_level": 3,
        },
        {
            "subject_id": 1,
            "front_content": "计算机网络的功能有哪些？",
            "back_content": "数据通信、资源共享、分布式处理是计算机网络的三大核心功能。",
            "difficulty_level": 3,
        },
    ]
    inp = tmp_path / "dirty.json"
    inp.write_text(json.dumps(data, ensure_ascii=False), encoding="utf-8")
    out = tmp_path / "clean.json"
    report = tmp_path / "qa.md"

    settings = Settings.load(work_dir=str(tmp_path))
    client = LLMClient(settings.llm, client=FakeClient())

    result = clean_json(
        inp, out, report_path=report, use_llm=True, client=client, settings=settings
    )

    assert result["repaired"] >= 1, "至少一张脏卡通过 LLM 修复"
    assert result["kept"] + result["rejected"] == result["total"], (
        f"统计不一致：{result['kept']}+{result['rejected']} != {result['total']}"
    )
    assert out.exists()
    assert report.exists()
    assert "去重合并记录" in report.read_text(encoding="utf-8") or result["dedup_removed"] == 0
