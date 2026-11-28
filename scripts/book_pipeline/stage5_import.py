"""Stage 5：标准 JSON 导出 + MySQL 幂等写入 + /ai/batchSave 接口对接。

字段严格对齐 BizCard：subject_id / front_content / back_content /
difficulty_level / audit_status，tags 写入 biz_tag（无 create_time 列）
并关联 biz_card_tag。
"""

from __future__ import annotations

import json
import logging
from pathlib import Path
from typing import Any

from .config import Settings
from .schemas import FlashCard

logger = logging.getLogger(__name__)


def load_grade_json(path: str | Path, audit_status: str = "0") -> list[FlashCard]:
    p = Path(path)
    if not p.exists():
        raise FileNotFoundError(f"卡片文件不存在：{p}")
    data = json.loads(p.read_text(encoding="utf-8"))
    if isinstance(data, dict):
        data = data.get("cards") or data.get("data") or [data]
    cards: list[FlashCard] = []
    for raw in data:
        if not isinstance(raw, dict):
            continue
        raw.setdefault("audit_status", audit_status)
        try:
            cards.append(FlashCard.model_validate(raw))
        except Exception as exc:  # noqa: BLE001
            logger.warning("跳过非法卡片：%s", exc)
    return cards


def export_standard_json(cards: list[FlashCard], out_path: str | Path, include_tags: bool = True) -> str:
    """导出可直接归档到 sql/json/ 的标准 JSON（BizCard 字段 + tags）。"""
    p = Path(out_path)
    p.parent.mkdir(parents=True, exist_ok=True)
    rows = [c.to_import_row(include_tags=include_tags) for c in cards]
    p.write_text(json.dumps(rows, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return str(p)


def deduplicate_against_existing(
    cards: list[FlashCard],
    existing_map: dict[tuple[int, str], Any],
) -> tuple[list[FlashCard], int]:
    """按 (subject_id, front_content.strip()) 幂等查重。

    existing_map: (subject_id, front_content.strip()) -> card_id。
    跨科目同名卡片互不干扰。
    """
    unique: list[FlashCard] = []
    skipped = 0
    seen: set[tuple[int, str]] = set()
    for card in cards:
        key = (card.subject_id, card.front_content.strip())
        if key in seen or key in existing_map:
            skipped += 1
            continue
        seen.add(key)
        unique.append(card)
    return unique, skipped


# ---------------- MySQL ----------------

def import_to_mysql(
    cards: list[FlashCard],
    settings: Settings,
    on_duplicate: str = "skip",
    dry_run: bool = False,
) -> dict:
    """事务写入 biz_card / biz_tag / biz_card_tag。

    on_duplicate="skip"：已存在 (subject_id, front_content) 的卡片跳过；
    on_duplicate="update"：按 card_id 更新反面/难度/审核状态，并复用该 card_id 关联标签。
    """
    if not dry_run:
        try:
            import pymysql
        except ImportError as exc:
            raise RuntimeError("MySQL 写入需要：pip install pymysql") from exc

    db = settings.db
    summary: dict[str, Any] = {
        "mode": "dry-run" if dry_run else "mysql",
        "target": "mysql",
        "total": len(cards), "inserted": 0, "updated": 0, "skipped": 0,
        "tags_created": 0, "tag_links": 0,
        "sql_preview": [],
    }
    if dry_run:
        for card in cards[:5]:
            summary["sql_preview"].append(
                "INSERT INTO biz_card (subject_id, front_content, back_content, difficulty_level, audit_status) "
                f"VALUES ({card.subject_id}, '{card.front_content[:30]}...', "
                f"'{card.back_content[:30]}...', {card.difficulty_level}, '{card.audit_status}')"
            )
            summary["sql_preview"].append(
                "INSERT INTO biz_tag (tag_name, subject_id) VALUES (%s, %s)  -- 无 create_time 列"
            )
        return summary

    conn = pymysql.connect(
        host=db.host, port=db.port, user=db.user, password=db.password,
        database=db.database, charset=db.charset,
    )
    try:
        with conn.cursor() as cur:
            # (subject_id, front_content.strip()) -> card_id，跨科目单独判定
            cur.execute("SELECT card_id, subject_id, front_content FROM biz_card")
            existing_map: dict[tuple[int, str], Any] = {}
            for row in cur.fetchall():
                card_id, subject_id, front = row[0], row[1], row[2]
                if subject_id is None:
                    continue
                existing_map[(int(subject_id), (front or "").strip())] = card_id

            for card in cards:
                key = (card.subject_id, card.front_content.strip())
                existing_card_id = existing_map.get(key)

                if existing_card_id is not None and on_duplicate == "update":
                    cur.execute(
                        "UPDATE biz_card SET back_content=%s, difficulty_level=%s, audit_status=%s, "
                        "update_time=NOW() WHERE card_id=%s",
                        (card.back_content, card.difficulty_level, card.audit_status, existing_card_id),
                    )
                    card_id = existing_card_id
                    summary["updated"] += 1
                elif existing_card_id is not None:
                    summary["skipped"] += 1
                    continue
                else:
                    cur.execute(
                        "INSERT INTO biz_card (subject_id, front_content, back_content, difficulty_level, "
                        "audit_status, create_time) VALUES (%s, %s, %s, %s, %s, NOW())",
                        (card.subject_id, card.front_content, card.back_content,
                         card.difficulty_level, card.audit_status),
                    )
                    card_id = cur.lastrowid
                    summary["inserted"] += 1

                for tag_name in card.tags:
                    # biz_tag 无 create_time 列；优先科目专属标签，其次通用标签（subject_id IS NULL）
                    cur.execute(
                        "SELECT tag_id FROM biz_tag WHERE tag_name=%s AND (subject_id=%s OR subject_id IS NULL) "
                        "ORDER BY (subject_id=%s) DESC LIMIT 1",
                        (tag_name, card.subject_id, card.subject_id),
                    )
                    row = cur.fetchone()
                    if row:
                        tag_id = row[0]
                    else:
                        cur.execute(
                            "INSERT INTO biz_tag (tag_name, subject_id) VALUES (%s, %s)",
                            (tag_name, card.subject_id),
                        )
                        tag_id = cur.lastrowid
                        summary["tags_created"] += 1
                    cur.execute(
                        "INSERT IGNORE INTO biz_card_tag (card_id, tag_id) VALUES (%s, %s)",
                        (card_id, tag_id),
                    )
                    summary["tag_links"] += 1
        conn.commit()
    except Exception:
        conn.rollback()
        raise
    finally:
        conn.close()
    return summary


# ---------------- /ai/batchSave ----------------

def import_via_api(
    cards: list[FlashCard],
    settings: Settings,
    dry_run: bool = False,
) -> dict:
    """调用后端 /ai/batchSave（subjectId 作为 query 参数）。"""
    url = settings.db.batch_save_url
    token = settings.db.batch_save_token
    headers: dict[str, str] = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"

    # 按 subject_id 分组，接口签名：POST /ai/batchSave?subjectId=xx
    grouped: dict[int, list[dict[str, Any]]] = {}
    for card in cards:
        grouped.setdefault(card.subject_id, []).append({
            "frontContent": card.front_content,
            "backContent": card.back_content,
            "difficultyLevel": card.difficulty_level,
            "tags": card.tags,
        })
    summary: dict[str, Any] = {
        "mode": "dry-run" if dry_run else "api",
        "target": "api",
        "url": url, "total": len(cards), "batches": len(grouped), "succeeded": 0, "failed": [],
        "auth_header_set": bool(token),
    }
    if dry_run:
        summary["payload_preview"] = [
            {"subjectId": sid, "count": len(items), "headers": dict(headers)} for sid, items in grouped.items()
        ]
        return summary

    import httpx

    with httpx.Client(timeout=30.0) as client:
        for sid, items in grouped.items():
            try:
                resp = client.post(
                    url,
                    params={"subjectId": sid},
                    json=items,
                    headers=headers,
                )
                resp.raise_for_status()
                body = resp.json() if resp.content else {}
                if body.get("code") in (0, 200, None) or body.get("success") is True:
                    summary["succeeded"] += len(items)
                else:
                    summary["failed"].append({"subject_id": sid, "error": str(body)})
            except Exception as exc:  # noqa: BLE001
                summary["failed"].append({"subject_id": sid, "error": str(exc)})
    return summary


def run_stage5(
    cards: list[FlashCard],
    target: str = "json",
    out_path: str | Path | None = None,
    dry_run: bool = False,
    on_duplicate: str = "skip",
    settings: Settings | None = None,
) -> dict:
    """按 target 明确分流；任何 dry_run 均不产生落盘副作用。"""
    settings = settings or Settings.load()
    if target == "json":
        path = out_path or "sql/json/cn/pipeline_export.json"
        if dry_run:
            return {
                "mode": "dry-run", "target": "json",
                "expected_json": str(path), "total": len(cards),
            }
        return {
            "mode": "json", "target": "json",
            "exported_json": export_standard_json(cards, path), "total": len(cards),
        }
    if target == "mysql":
        return import_to_mysql(cards, settings, on_duplicate=on_duplicate, dry_run=dry_run)
    if target == "api":
        return import_via_api(cards, settings, dry_run=dry_run)
    raise ValueError(f"未知入库目标：{target}（可选 json/mysql/api）")
