"""Pydantic v2 数据契约：贯穿 5 个阶段的结构化数据模型。"""

from __future__ import annotations

import hashlib
import json
from typing import Any, Literal

from pydantic import BaseModel, ConfigDict, Field, field_validator, model_validator


class _StrictModel(BaseModel):
    """统一基线：允许额外字段（兼容历史脏数据），禁止可变默认值共享。"""
    model_config = ConfigDict(extra="allow", populate_by_name=True)

    def to_jsonl(self) -> str:
        """序列化为单行 JSON（Stage 1~3 的 JSONL 追加写入依赖此方法）。"""
        return json.dumps(self.model_dump(mode="json"), ensure_ascii=False)


class PageRecord(_StrictModel):
    """Stage 1 单页记录。"""
    page_no: int = Field(ge=1)
    source: str = ""                      # 来源文件/解析器
    content: str = ""                     # 该页 Markdown 文本
    image_path: str | None = None         # VLM 模式渲染的页图缓存

    @property
    def char_count(self) -> int:
        return len(self.content)


class KnowledgePoint(_StrictModel):
    """Pass 1 输出的原子考点。"""
    point_id: str
    title: str
    point_type: str = ""
    importance: int = Field(default=3, ge=1, le=5)
    key_entities: list[str] = Field(default_factory=list)


class ChunkOutline(_StrictModel):
    """Pass 1 输出：某 chunk 的考点清单。"""
    chunk_id: str
    skip_reason: str | None = None
    knowledge_points: list[KnowledgePoint] = Field(default_factory=list)


class TextChunk(_StrictModel):
    """Stage 2 切块结果。"""
    chunk_id: str
    book_title: str = ""
    subject_id: int | None = None
    chapter_path: list[str] = Field(default_factory=list)
    page_range: list[int] = Field(default_factory=list)
    content: str = ""
    char_count: int = 0

    @model_validator(mode="after")
    def _sync_char_count(self) -> "TextChunk":
        if not self.char_count:
            self.char_count = len(self.content)
        return self

    @property
    def chapter_path_text(self) -> str:
        return " > ".join(self.chapter_path) if self.chapter_path else "未分类章节"

    def context_block(self) -> str:
        """供 LLM 使用的带面包屑上下文块。"""
        return f"[章节路径] {self.chapter_path_text}\n\n{self.content}"


class FlashCard(_StrictModel):
    """Pass 2 生成 / Stage 4 校验 / Stage 5 入库前的卡片契约。

    字段与后端 BizCard 对齐：subject_id / front_content / back_content /
    difficulty_level / audit_status / tags（tags 为关联字段，非 BizCard 本体列）。
    """
    subject_id: int = 1
    front_content: str
    back_content: str = ""
    difficulty_level: int = Field(default=3, ge=1, le=5)
    audit_status: Literal["0", "1", "2"] = "0"
    tags: list[str] = Field(default_factory=list)
    # 溯源 + 质检辅助字段（Stage 5 导出时可剔除）
    source_chunk_id: str | None = None
    chapter_path: list[str] = Field(default_factory=list)
    point_id: str | None = None
    card_id: str = ""
    quality_score: float | None = None
    reject_reasons: list[str] = Field(default_factory=list)

    @model_validator(mode="after")
    def _fill_card_id(self) -> "FlashCard":
        if not self.card_id:
            basis = f"{self.subject_id}|{self.front_content}|{self.back_content}"
            self.card_id = hashlib.sha1(basis.encode("utf-8")).hexdigest()[:16]
        return self

    def to_biz_card(self) -> dict[str, Any]:
        """严格输出 BizCard 字段规范（不含 tags 等关联字段）。"""
        return {
            "subject_id": self.subject_id,
            "front_content": self.front_content,
            "back_content": self.back_content,
            "difficulty_level": self.difficulty_level,
            "audit_status": self.audit_status,
        }

    def to_import_row(self, include_tags: bool = True) -> dict[str, Any]:
        data = self.to_biz_card()
        if include_tags:
            data["tags"] = list(self.tags)
        return data

    @classmethod
    def from_legacy(cls, raw: dict[str, Any]) -> "FlashCard":
        """兼容历史 JSON（308 数据：subject_id / front_content / back_content / difficulty_level）。"""
        return cls(
            subject_id=int(raw.get("subject_id") or 1),
            front_content=str(raw.get("front_content") or ""),
            back_content=str(raw.get("back_content") or ""),
            difficulty_level=int(raw.get("difficulty_level") or 3),
            audit_status=str(raw.get("audit_status") or "0"),  # type: ignore[arg-type]
            tags=list(raw.get("tags") or []),
        )

    def to_jsonl(self) -> str:
        return json.dumps(self.model_dump(mode="json"), ensure_ascii=False)


class JudgeDimension(_StrictModel):
    faithfulness: int = Field(default=3, ge=1, le=5)
    atomicity: int = Field(default=3, ge=1, le=5)
    formatting: int = Field(default=3, ge=1, le=5)
    memorability: int = Field(default=3, ge=1, le=5)

    @property
    def overall(self) -> float:
        return sum([
            self.faithfulness, self.atomicity, self.formatting, self.memorability
        ]) / 4.0


class QAResult(_StrictModel):
    """Stage 4 Judge 输出。"""
    card_id: str = ""
    scores: JudgeDimension = Field(default_factory=JudgeDimension)
    overall: float = 0.0
    verdict: Literal["pass", "review", "reject"] = "pass"
    comment: str = ""

    @model_validator(mode="after")
    def _sync_overall(self) -> "QAResult":
        if not self.overall:
            self.overall = self.scores.overall
        return self


class ValidationReport(_StrictModel):
    """Stage 4 质检汇总。"""
    total: int = 0
    passed: int = 0
    review: int = 0
    rejected: int = 0
    dedup_removed: int = 0
    dedup_map: dict[str, str] = Field(default_factory=dict)  # 被移除 card_id -> 保留 card_id
    reject_reason_counts: dict[str, int] = Field(default_factory=dict)
    judge_enabled: bool = False
