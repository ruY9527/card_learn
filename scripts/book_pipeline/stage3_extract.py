"""Stage 3：Two-Pass 知识点抽取（原子考点清单 -> 结构化闪卡），断点续传。"""

from __future__ import annotations

import asyncio
import json
import logging
from pathlib import Path

from .config import Settings
from .llm_client import LLMClient
from .schemas import ChunkOutline, FlashCard, TextChunk

logger = logging.getLogger(__name__)

PROMPTS_DIR = Path(__file__).parent / "prompts"


def _load_prompt(name: str) -> str:
    return (PROMPTS_DIR / name).read_text(encoding="utf-8")


def _load_chunks(path: Path) -> list[TextChunk]:
    chunks: list[TextChunk] = []
    if not path.exists():
        return chunks
    with path.open("r", encoding="utf-8") as f:
        for line in f:
            if line.strip():
                try:
                    chunks.append(TextChunk.model_validate_json(line))
                except Exception:  # noqa: BLE001
                    continue
    return chunks


def _load_syllabus(path: str | Path | None) -> list[dict]:
    if not path:
        return []
    p = Path(path)
    if not p.exists():
        raise FileNotFoundError(f"考纲文件不存在：{p}")
    data = json.loads(p.read_text(encoding="utf-8"))
    if isinstance(data, dict):
        data = data.get("syllabus") or data.get("points") or [data]
    return [x for x in data if isinstance(x, dict)]


def _syllabus_hint(syllabus: list[dict], chunk: TextChunk, top_k: int = 3) -> str:
    """简易 BM25 风格关键词匹配：按词面重合挑 Top-K 考纲条目。"""
    if not syllabus:
        return ""
    text = chunk.content
    scored: list[tuple[int, dict]] = []
    for item in syllabus:
        title = str(item.get("title") or item.get("name") or "")
        keys = item.get("keywords") or []
        score = sum(1 for k in keys if str(k) in text)
        if title and title in text:
            score += 3
        scored.append((score, item))
    scored.sort(key=lambda x: -x[0])
    top = [item for score, item in scored[:top_k] if score > 0]
    if not top:
        return ""
    lines = ["考纲相关条目（请优先覆盖）："]
    for item in top:
        lines.append("- " + str(item.get("title") or item.get("name") or item))
    return "\n".join(lines)


async def _extract_one_chunk(
    chunk: TextChunk,
    client: LLMClient,
    outline_prompt: str,
    cards_prompt: str,
    syllabus: list[dict],
    subject_id: int | None,
) -> tuple[ChunkOutline, list[FlashCard]]:
    hint = _syllabus_hint(syllabus, chunk)
    outline_raw = await client.chat_json(
        LLMClient.render_prompt(
            outline_prompt,
            chapter_path=chunk.chapter_path_text,
            content=chunk.content,
            chunk_id=chunk.chunk_id,
            syllabus_hint=hint,
        ),
        model=client.config.model_outline,
        expect=dict,
    )
    outline = ChunkOutline.model_validate({
        "chunk_id": chunk.chunk_id,
        "skip_reason": outline_raw.get("skip_reason"),
        "knowledge_points": outline_raw.get("knowledge_points") or [],
    })
    if outline.skip_reason or not outline.knowledge_points:
        return outline, []

    cards_raw = await client.chat_json(
        LLMClient.render_prompt(
            cards_prompt,
            chapter_path=chunk.chapter_path_text,
            content=chunk.content,
            outline=json.dumps(outline.model_dump(mode="json"), ensure_ascii=False),
            syllabus_hint=hint,
        ),
        model=client.config.model_extract,
        expect=list,
    )
    cards: list[FlashCard] = []
    for raw in cards_raw:
        if not isinstance(raw, dict):
            continue
        raw.setdefault("source_chunk_id", chunk.chunk_id)
        raw.setdefault("chapter_path", chunk.chapter_path)
        raw.setdefault("subject_id", subject_id or chunk.subject_id or 1)
        raw.setdefault("audit_status", "0")
        try:
            cards.append(FlashCard.model_validate(raw))
        except Exception as exc:  # noqa: BLE001
            logger.warning("跳过非法卡片（chunk=%s）：%s", chunk.chunk_id, exc)
    return outline, cards


async def run_stage3_async(
    work_dir: str | Path,
    book_slug: str,
    client: LLMClient,
    syllabus_path: str | Path | None = None,
    force: bool = False,
    settings: Settings | None = None,
) -> dict:
    settings = settings or Settings.load()
    out_dir = Path(work_dir) / book_slug
    chunks_path = out_dir / "02_chunks.jsonl"
    outlines_path = out_dir / "03_outlines.jsonl"
    cards_path = out_dir / "03_raw_cards.jsonl"

    if force:
        for p in (outlines_path, cards_path):
            if p.exists():
                p.unlink()

    chunks = _load_chunks(chunks_path)
    if not chunks:
        raise FileNotFoundError(f"未找到 Stage 2 产物：{chunks_path}，请先运行 chunk")

    done_ids: set[str] = set()
    if outlines_path.exists():
        with outlines_path.open("r", encoding="utf-8") as f:
            for line in f:
                if line.strip():
                    try:
                        done_ids.add(json.loads(line)["chunk_id"])
                    except (KeyError, json.JSONDecodeError):
                        pass

    todo = [c for c in chunks if c.chunk_id not in done_ids]
    syllabus = _load_syllabus(syllabus_path)
    outline_prompt = _load_prompt("pass1_outline.txt")
    cards_prompt = _load_prompt("pass2_cards.txt")

    failed: list[dict[str, str]] = []

    async def one(chunk: TextChunk) -> None:
        try:
            outline, cards = await _extract_one_chunk(
                chunk, client, outline_prompt, cards_prompt, syllabus,
                chunk.subject_id or settings.pipeline.__dict__.get("default_subject_id"),
            )
        except Exception as exc:  # noqa: BLE001
            logger.error("chunk=%s 抽取失败：%s", chunk.chunk_id, exc)
            # 显式记录失败，调用方可从返回值感知，避免静默吞异常
            failed.append({"chunk_id": chunk.chunk_id, "error": str(exc)})
            return
        # 以 chunk_id 为单位追加，保证断点续传幂等
        with outlines_path.open("a", encoding="utf-8") as f:
            f.write(outline.to_jsonl() + "\n")
        with cards_path.open("a", encoding="utf-8") as f:
            for card in cards:
                f.write(card.to_jsonl() + "\n")

    await asyncio.gather(*(one(c) for c in todo))

    card_count = 0
    if cards_path.exists():
        with cards_path.open("r", encoding="utf-8") as f:
            card_count = sum(1 for line in f if line.strip())
    return {
        "outlines_path": str(outlines_path),
        "raw_cards_path": str(cards_path),
        "chunks_total": len(chunks),
        "chunks_processed": len(todo),
        "raw_cards": card_count,
        "failed_chunks": failed,
        "chunks_failed": len(failed),
        "token_stats": client.token_stats.as_dict(),
    }


def run_stage3(
    work_dir: str | Path,
    book_slug: str,
    client: LLMClient | None = None,
    syllabus_path: str | Path | None = None,
    force: bool = False,
    settings: Settings | None = None,
) -> dict:
    settings = settings or Settings.load()
    client = client or LLMClient(settings.llm, model=settings.llm.model_extract)
    return asyncio.run(run_stage3_async(
        work_dir, book_slug, client, syllabus_path=syllabus_path,
        force=force, settings=settings,
    ))
