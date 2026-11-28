"""配置加载：从 scripts/.env 与系统环境变量读取，严禁硬编码密钥或数据库密码。"""

from __future__ import annotations

import os
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any

from dotenv import load_dotenv

# scripts/ 目录（本文件位于 scripts/book_pipeline/config.py）
SCRIPTS_DIR = Path(__file__).resolve().parent.parent
DEFAULT_WORK_DIR = SCRIPTS_DIR / "work_dir"


def _load_env(env_file: str | Path | None = None) -> None:
    """加载 scripts/.env（若存在），系统环境变量优先级更高。"""
    path = Path(env_file) if env_file else SCRIPTS_DIR / ".env"
    if path.exists():
        load_dotenv(path, override=False)


def _get_str(name: str, default: str = "") -> str:
    return os.environ.get(name, default).strip()


def _get_int(name: str, default: int) -> int:
    raw = os.environ.get(name)
    if raw is None or not raw.strip():
        return default
    try:
        return int(raw.strip())
    except ValueError:
        return default


def _get_float(name: str, default: float) -> float:
    raw = os.environ.get(name)
    if raw is None or not raw.strip():
        return default
    try:
        return float(raw.strip())
    except ValueError:
        return default


@dataclass
class LLMConfig:
    base_url: str = ""
    api_key: str = ""
    timeout: int = 60
    model_outline: str = "deepseek-chat"
    model_extract: str = "deepseek-chat"
    model_judge: str = "deepseek-chat"
    model_vlm: str = ""
    model_embedding: str = ""
    concurrency: int = 8
    max_retries: int = 3
    retry_min_wait: float = 1.0
    retry_max_wait: float = 30.0
    json_repair_retries: int = 2

    @classmethod
    def from_env(cls) -> "LLMConfig":
        return cls(
            base_url=_get_str("LLM_BASE_URL"),
            api_key=_get_str("LLM_API_KEY"),
            timeout=_get_int("LLM_TIMEOUT", 60),
            model_outline=_get_str("LLM_MODEL_OUTLINE", "deepseek-chat"),
            model_extract=_get_str("LLM_MODEL_EXTRACT", "deepseek-chat"),
            model_judge=_get_str("LLM_MODEL_JUDGE", "deepseek-chat"),
            model_vlm=_get_str("VLM_MODEL"),
            model_embedding=_get_str("EMBEDDING_MODEL"),
            concurrency=max(1, _get_int("LLM_CONCURRENCY", 8)),
            max_retries=max(1, _get_int("LLM_MAX_RETRIES", 3)),
            retry_min_wait=_get_float("LLM_RETRY_MIN_WAIT", 1.0),
            retry_max_wait=_get_float("LLM_RETRY_MAX_WAIT", 30.0),
            json_repair_retries=max(0, _get_int("LLM_JSON_REPAIR_RETRIES", 2)),
        )


@dataclass
class PipelineConfig:
    max_chunk_chars: int = 2500
    chunk_overlap_sentences: int = 2
    garbage_char_threshold: float = 0.05
    semantic_dedup_threshold: float = 0.88
    judge_score_threshold: float = 4.0
    # 可配置噪声规则
    skip_chapter_patterns: list[str] = field(default_factory=lambda: [
        r"前言", r"序言", r"编写说明", r"备考指南", r"复习计划", r"目录",
        r"参考文献", r"附录", r"后记", r"绪言", r"导读",
    ])
    skip_block_patterns: list[str] = field(default_factory=lambda: [
        r"【?(真题|考题|例题|考题举例|真题举例)举例?】?",
        r"\[[^\[\]]{0,40}(大学|学院|医学院)[^\[\]]{0,40}\]",
        r"(扫码|扫描二维码).{0,10}(看视频|获取|下载)",
        r"免费直播", r"APP下载", r"博傲有课", r"博做金题",
    ])
    ad_words: list[str] = field(default_factory=lambda: [
        "扫码看视频", "免费直播", "APP下载", "博傲有课", "博做金题",
        "高分突破班", "购买本书", "考前冲刺班", "加分宝",
    ])
    # LLM 问题识别：缺主语/泛化提问
    vague_question_patterns: list[str] = field(default_factory=lambda: [
        r"^(疾病|它|该|其|这种|上述|本病|此处).{0,12}(是什么|有哪些|是什么？|有哪些？)",
        r"^(什么是|简述).{0,2}(它|该|其|此)$",
    ])

    @classmethod
    def from_env(cls) -> "PipelineConfig":
        return cls(
            max_chunk_chars=max(200, _get_int("MAX_CHUNK_CHARS", 2500)),
            chunk_overlap_sentences=max(0, _get_int("CHUNK_OVERLAP_SENTENCES", 2)),
            garbage_char_threshold=_get_float("GARBAGE_CHAR_THRESHOLD", 0.05),
            semantic_dedup_threshold=_get_float("SEMANTIC_DEDUP_THRESHOLD", 0.88),
            judge_score_threshold=_get_float("JUDGE_SCORE_THRESHOLD", 4.0),
        )


@dataclass
class DBConfig:
    host: str = "127.0.0.1"
    port: int = 3306
    user: str = ""
    password: str = ""
    database: str = "card_learn"
    charset: str = "utf8mb4"
    batch_save_url: str = "http://127.0.0.1:8080/ai/batchSave"
    batch_save_token: str = ""  # /ai/batchSave 可选 Bearer Token，严禁明文打印

    @classmethod
    def from_env(cls) -> "DBConfig":
        return cls(
            host=_get_str("DB_HOST", "127.0.0.1"),
            port=_get_int("DB_PORT", 3306),
            user=_get_str("DB_USER", "root"),
            password=_get_str("DB_PASSWORD", ""),
            database=_get_str("DB_NAME", "card_learn"),
            charset=_get_str("DB_CHARSET", "utf8mb4"),
            batch_save_url=_get_str("BATCH_SAVE_URL", "http://127.0.0.1:8080/ai/batchSave"),
            batch_save_token=_get_str("BATCH_SAVE_TOKEN", ""),
        )


@dataclass
class Settings:
    llm: LLMConfig = field(default_factory=LLMConfig.from_env)
    pipeline: PipelineConfig = field(default_factory=PipelineConfig.from_env)
    db: DBConfig = field(default_factory=DBConfig.from_env)
    work_dir: Path = DEFAULT_WORK_DIR

    @classmethod
    def load(cls, env_file: str | Path | None = None, work_dir: str | Path | None = None) -> "Settings":
        _load_env(env_file)
        return cls(
            llm=LLMConfig.from_env(),
            pipeline=PipelineConfig.from_env(),
            db=DBConfig.from_env(),
            work_dir=Path(work_dir) if work_dir else DEFAULT_WORK_DIR,
        )

    def book_work_dir(self, book_slug: str) -> Path:
        p = self.work_dir / book_slug
        p.mkdir(parents=True, exist_ok=True)
        return p

    def masked_summary(self) -> dict[str, Any]:
        """用于日志输出的配置摘要（密钥与密码掩码）。"""
        return {
            "llm_base_url": self.llm.base_url,
            "api_key_set": bool(self.llm.api_key),
            "models": {
                "outline": self.llm.model_outline,
                "extract": self.llm.model_extract,
                "judge": self.llm.model_judge,
                "vlm": self.llm.model_vlm,
                "embedding": self.llm.model_embedding,
            },
            "concurrency": self.llm.concurrency,
            "db": {
                "host": self.db.host,
                "port": self.db.port,
                "user": self.db.user,
                "database": self.db.database,
                "password_set": bool(self.db.password),
                "batch_save_url": self.db.batch_save_url,
                "batch_save_token_set": bool(self.db.batch_save_token),  # 仅掩码，禁止明文
            },
            "work_dir": str(self.work_dir),
        }
