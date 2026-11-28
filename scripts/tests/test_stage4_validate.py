"""Stage 4 测试：硬规则拦截、去重、真实数据集回归（好卡通过率 / 308 脏数据拦截率）。"""

from __future__ import annotations

import json
from pathlib import Path

from book_pipeline.config import PipelineConfig, Settings
from book_pipeline.schemas import FlashCard
from book_pipeline import stage4_validate
from book_pipeline.stage4_validate import (
    check_latex,
    check_markdown_tables,
    exact_dedup,
    garbage_ratio,
    hard_check,
    run_stage4,
    semantic_dedup,
    validate_cards,
)


def _card(front: str, back: str, **kw) -> FlashCard:
    return FlashCard(front_content=front, back_content=back, **kw)


# ---------------- 硬规则 ----------------

def test_garbage_card_rejected():
    card = _card(
        "Ei Bo HF (RL SE A LRA PRT BF TE RIPE TE RE ETS 乱码检测？",
        "~ RF \"SPER AAA BAS CME rey RCI U ies SB Aye, ELAN IRS 这是反面内容包含大量无意义的大写字母片段与乱码，需要被硬规则拦截掉。",
    )
    reasons = hard_check(card)
    assert any("乱码率" in r for r in reasons), reasons
    assert garbage_ratio(card.back_content) > 0.05


def test_vague_question_rejected():
    card = _card(
        "疾病的护理措施是什么？",
        "护理措施包括体位护理、饮食护理、控制液体入量以及用药护理等具体方面的综合管理内容。",
    )
    reasons = hard_check(card)
    assert any("泛化" in r for r in reasons), reasons


def test_unclosed_latex_rejected():
    assert "块级定界符" in "".join(check_latex("公式为 $$ E = mc^2 这里没有闭合"))
    assert "行内定界符" in "".join(check_latex("行内公式 $x + y 未闭合"))
    card = _card(
        "能量守恒公式是什么？",
        "能量守恒的表达式为 $$ E = mc^2，其中 E 表示能量，m 表示质量，c 表示光速常量。",
    )
    reasons = hard_check(card)
    assert any("LaTeX" in r for r in reasons), reasons


def test_markdown_table_column_mismatch_rejected():
    text = "| 特性 | OSI | TCP/IP |\n|------|-----|-------|\n| 层数 | 7层 |\n| 严格性 | 严格 | 灵活 |"
    errs = check_markdown_tables(text)
    assert any("列数不一致" in e for e in errs), errs


def test_ad_word_rejected():
    card = _card(
        "计算机网络的分类有哪些？",
        "分为广域网、城域网与局域网三类。扫码看视频可获取详细讲解，APP下载后免费直播。",
    )
    reasons = hard_check(card)
    assert any("广告残余" in r for r in reasons), reasons


def test_good_card_passes_hard_rules():
    card = _card(
        "计算机网络的功能有哪些？",
        "**计算机网络主要功能：**\n\n1. **数据通信**：实现计算机之间的信息传递。\n\n2. **资源共享**：硬件、软件与数据共享。\n\n3. **分布式处理**：将任务分散到多台计算机协同完成。",
    )
    assert hard_check(card) == []


# ---------------- 去重 ----------------

def test_exact_dedup_normalizes_punctuation_and_width():
    c1 = _card("计算机网络的功能有哪些？", "数据通信、资源共享与分布式处理等功能。")
    c2 = _card("计算机网络的功能有哪些", "数据通信、资源共享与分布式处理等功能。")
    kept, removed, mapping = exact_dedup([c1, c2])
    assert len(kept) == 1 and len(removed) == 1
    assert mapping[c2.card_id] == c1.card_id


def test_semantic_dedup_tfidf_fallback():
    cards = [
        _card("左心衰竭的典型临床表现有哪些？", "呼吸困难、粉红色泡沫痰、两肺底湿啰音。"),
        _card("左心衰竭的典型临床表现是什么？", "呼吸困难、粉红色泡沫痰、两肺底湿啰音等症状。"),
        _card("TCP/IP模型的层次结构是什么？", "网络接口层、网际层、传输层和应用层。"),
    ]
    # TF-IDF 字符 N-gram 降级模式下，同义问句余弦约 0.69，阈值取 0.65 验证降级去重生效
    kept, removed, _ = semantic_dedup(cards, threshold=0.65)
    assert len(removed) >= 1
    assert len(kept) <= 2


def test_semantic_dedup_transitive_keeps_best_only():
    """3 张以上传递相似卡片只保留质量最高的一张，removed 无重复。"""
    cards = [
        _card("左心衰竭的临床表现有哪些？", "呼吸困难。", quality_score=1.0),
        _card("左心衰竭的临床表现是什么？", "呼吸困难、粉红色泡沫痰、两肺底湿啰音，伴心悸与乏力等症状。", quality_score=4.8),
        _card("左心衰竭有哪些临床表现？", "呼吸困难与咳嗽。", quality_score=2.0),
        _card("左心衰竭表现包括哪些？", "呼吸困难、咳粉红色泡沫痰。", quality_score=3.0),
    ]
    # 阈值放到很低以确保四张彼此传递相似连成一簇
    kept, removed, mapping = semantic_dedup(cards, threshold=0.10)
    assert len(kept) == 1, [c.front_content for c in kept]
    assert kept[0].quality_score == 4.8, "应保留质量最高的一张"
    assert len(removed) == 3
    # removed 无重复：按 card_id 去重后数量不变
    removed_ids = [c.card_id for c in removed]
    assert len(set(removed_ids)) == len(removed_ids), "removed 不应含重复卡片"
    # 所有被移除者都映射到唯一保留者
    assert all(mapping[cid] == kept[0].card_id for cid in removed_ids)


def test_hard_check_allows_408_tech_terms():
    """常见 408 英文技术术语（cache/stack/queue/mutex/inode/fork/exec/page）不误杀。"""
    card = _card(
        "操作系统中进程与线程的调度机制是什么？",
        "cache 缓存命中后直接从 stack 取数，queue 中的任务通过 mutex 加锁，"
        "inode 记录文件元数据，fork 创建子进程后 exec 替换映像，page 为内存分页单位；"
        "三者协同完成调度与资源分配。",
    )
    assert hard_check(card) == [], hard_check(card)
    assert garbage_ratio(card.back_content) < 0.05


def test_validate_cards_full_pipeline():
    cards = [
        _card("计算机网络的功能有哪些？", "数据通信、资源共享、分布式处理、提高可靠性四大功能。"),
        _card("计算机网络的功能有哪些", "数据通信、资源共享、分布式处理四大功能。"),  # 重复
        _card("疾病的护理措施是什么？", "体位护理、饮食护理、用药护理等综合管理措施。"),  # 泛化
        _card("什么是OSI参考模型？", "$$ x + y 未闭合的公式会导致渲染失败并且内容也不完整。"),  # LaTeX
    ]
    passed, review, rejected, report = validate_cards(cards, PipelineConfig())
    assert report.total == 4
    assert len(passed) == 1, [c.front_content for c in passed]
    assert len(rejected) == 3
    assert report.dedup_removed >= 1


# ---------------- 真实数据集回归 ----------------

def test_good_dataset_pass_rate_ge_95(good_cards_path):
    """network_第一章_概述.json：硬规则通过率 >= 95%，不误杀好卡。"""
    data = json.loads(good_cards_path.read_text(encoding="utf-8"))
    cards = [FlashCard.from_legacy(x) for x in data]
    passed = [c for c in cards if not hard_check(c)]
    rate = len(passed) / len(cards)
    assert rate >= 0.95, (
        f"好卡通过率仅 {rate:.1%}，被拦截："
        + "; ".join(f"{c.front_content[:20]}→{hard_check(c)}" for c in cards if c not in passed)
    )


def test_dirty_dataset_first_50_intercept_rate(dirty_cards_path, capsys):
    """308 脏数据前 50 条：硬规则 + 去重应高比例拦截乱码/广告/缺主语/重复卡。"""
    data = json.loads(dirty_cards_path.read_text(encoding="utf-8"))[:50]
    cards = [FlashCard.from_legacy(x) for x in data]
    passed, review, rejected, report = validate_cards(cards, PipelineConfig())

    reason_counts: dict[str, int] = {}
    for card in rejected:
        for reason in card.reject_reasons:
            key = reason.split("：")[0].split("（")[0]
            reason_counts[key] = reason_counts.get(key, 0) + 1

    with capsys.disabled():
        print(f"\n[308 脏数据回归] 总输入 {len(cards)}，通过 {len(passed)}，"
              f"拦截 {len(rejected)}（去重移除 {report.dedup_removed}）")
        for key, count in sorted(reason_counts.items(), key=lambda x: -x[1]):
            print(f"  - {key}: {count}")

    # 核心验收：高比例拦截（脏数据中大量乱码/广告/泛化/重复）
    intercept_rate = len(rejected) / len(cards)
    assert intercept_rate >= 0.80, f"脏数据拦截率仅 {intercept_rate:.1%}"

    # 单独验证「重复卡」拦截：直接对原始 50 条做规范化精确去重，
    # 观测脏数据中大量重复正面（疾病护理措施/临床表现等）被合并的数量。
    _, exact_removed, _ = exact_dedup(cards)
    with capsys.disabled():
        print(f"  - 规范化精确去重（对原始50条直接观测）: {len(exact_removed)}")

    # 分类确证：乱码、泛化/缺主语、重复三类至少命中两类
    category_hits = 0
    if any("乱码率" in k for k in reason_counts):
        category_hits += 1
    if any("泛化" in k for k in reason_counts):
        category_hits += 1
    if len(exact_removed) > 0:
        category_hits += 1
    assert category_hits >= 2, reason_counts


def test_run_stage4_embeddings_passed_and_dedup_map_in_report(tmp_path: Path, monkeypatch):
    """配置 EMBEDDING_MODEL 时 embeddings 应传入去重，且 qa_report 输出去重合并记录。"""
    out_dir = tmp_path / "book"
    out_dir.mkdir()
    # 两张卡正面不同（不会被规范化精确去重合并），但向量完全相同 → 由语义去重移除一张
    raw = [
        {"subject_id": 1, "front_content": "计算机网络有哪些主要功能？",
         "back_content": "计算机网络的主要功能包括数据通信、资源共享与分布式处理三个方面。", "quality_score": 1.0},
        {"subject_id": 1, "front_content": "简述计算机网络的核心功能",
         "back_content": "数据通信、资源共享、分布式处理等功能详解与实际应用说明。", "quality_score": 5.0},
    ]
    (out_dir / "03_raw_cards.jsonl").write_text(
        "\n".join(json.dumps(x, ensure_ascii=False) for x in raw) + "\n", encoding="utf-8"
    )
    settings = Settings.load(work_dir=str(tmp_path))
    settings.llm.model_embedding = "text-embedding-test"
    captured: dict = {}

    async def fake_embed(self, texts, model=None):
        captured["texts"] = texts
        # 两张卡的向量完全相同 → 语义去重必须移除一张
        return [[1.0, 0.0] for _ in texts]

    monkeypatch.setattr(stage4_validate.LLMClient, "embed", fake_embed)
    result = run_stage4(tmp_path, "book", settings=settings)

    assert captured.get("texts") == [x["front_content"] for x in raw]
    assert result["dedup_removed"] >= 1
    qa = (out_dir / "qa_report.md").read_text(encoding="utf-8")
    assert "去重合并记录" in qa, qa
