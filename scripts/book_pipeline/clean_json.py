"""clean-json：存量脏 JSON（如 308 数据）清洗：规则过滤 → 可选 LLM 修复 → 去重与质检报告。"""

from __future__ import annotations

import asyncio
import json
import logging
from collections import Counter
from pathlib import Path

from .config import Settings
from .llm_client import LLMClient
from .schemas import FlashCard
from .stage4_validate import hard_check, exact_dedup, semantic_dedup, write_qa_report
from .stage4_validate import ValidationReport

logger = logging.getLogger(__name__)


def load_json_cards(path: str | Path) -> list[FlashCard]:
    p = Path(path)
    data = json.loads(p.read_text(encoding="utf-8"))
    if isinstance(data, dict):
        data = data.get("cards") or data.get("data") or [data]
    return [FlashCard.from_legacy(x) for x in data if isinstance(x, dict)]


async def _repair_one(card: FlashCard, client: LLMClient, prompt_tpl: str) -> FlashCard | None:
    from .llm_client import extract_json
    prompt = prompt_tpl.replace("{front_content}", card.front_content).replace("{back_content}", card.back_content)
    try:
        raw = await client.chat_json(prompt, model=client.config.model_extract, expect=dict)
    except Exception as exc:  # noqa: BLE001
        logger.warning("LLM 修复失败：%s", exc)
        return None
    if not raw.get("repairable", True):
        return None
    return FlashCard.model_validate({
        "subject_id": card.subject_id,
        "front_content": raw.get("front_content", card.front_content),
        "back_content": raw.get("back_content", card.back_content),
        "difficulty_level": raw.get("difficulty_level", card.difficulty_level),
        "audit_status": card.audit_status,
        "tags": raw.get("tags", card.tags),
    })


def clean_json(
    input_path: str | Path,
    out_path: str | Path,
    report_path: str | Path | None = None,
    use_llm: bool = False,
    client: LLMClient | None = None,
    settings: Settings | None = None,
) -> dict:
    settings = settings or Settings.load()
    cards = load_json_cards(input_path)
    total = len(cards)
    reason_counts: Counter = Counter()

    # Step 1: 规则过滤
    filtered: list[FlashCard] = []
    rule_rejected: list[FlashCard] = []
    for card in cards:
        reasons = hard_check(card, settings.pipeline)
        if reasons:
            card.reject_reasons = reasons
            rule_rejected.append(card)
            for r in reasons:
                reason_counts[r.split("：")[0].split("（")[0]] += 1
        else:
            filtered.append(card)

    # Step 2: 可选 LLM 修复（对规则未通过的卡片尝试修复）
    repaired: list[FlashCard] = []
    if use_llm and rule_rejected:
        client = client or LLMClient(settings.llm, model=settings.llm.model_extract)
        prompt_tpl = (Path(__file__).parent / "prompts" / "repair_dirty_card.txt").read_text(encoding="utf-8")

        async def run() -> list[FlashCard | None]:
            sem = asyncio.Semaphore(settings.llm.concurrency)
            results: list[FlashCard | None] = [None] * len(rule_rejected)

            async def one(i: int) -> None:
                async with sem:
                    results[i] = await _repair_one(rule_rejected[i], client, prompt_tpl)  # type: ignore[arg-type]

            await asyncio.gather(*(one(i) for i in range(len(rule_rejected))))
            return results

        results = asyncio.run(run())
        for card in results:
            if card is not None:
                reasons = hard_check(card, settings.pipeline)
                if not reasons:
                    repaired.append(card)
                    reason_counts["LLM修复成功"] += 1
    else:
        reason_counts["规则过滤拦截（未启用LLM修复）"] += len(rule_rejected)

    candidates = filtered + repaired

    # Step 3: 去重
    kept, exact_removed, _ = exact_dedup(candidates)
    kept, sem_removed, dedup_map = semantic_dedup(kept, settings.pipeline.semantic_dedup_threshold)
    reason_counts["重复去重"] += len(exact_removed) + len(sem_removed)

    # 导出
    out = Path(out_path)
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(
        json.dumps([c.to_import_row() for c in kept], ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )

    # rejected 只统计「最终未被保留」的卡片：规则拦截中修复成功者不再计入
    final_rejected = len(rule_rejected) - len(repaired) + len(exact_removed) + len(sem_removed)
    report = ValidationReport(
        total=total, passed=len(kept), review=0, rejected=final_rejected,
        dedup_removed=len(exact_removed) + len(sem_removed), judge_enabled=False,
        reject_reason_counts=dict(reason_counts),
    )
    if report_path:
        write_qa_report(Path(report_path), report, kept, [], rule_rejected, dedup_map=dedup_map)

    return {
        "total": total, "kept": len(kept), "rejected": report.rejected,
        "dedup_removed": report.dedup_removed, "repaired": len(repaired),
        "reason_counts": dict(reason_counts), "out": str(out),
        "token_stats": client.token_stats.as_dict() if client is not None else None,
    }
