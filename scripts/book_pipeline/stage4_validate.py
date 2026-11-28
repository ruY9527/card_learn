"""Stage 4：三道关卡质检（硬规则 + 两级去重 + 可选 LLM Judge）。"""

from __future__ import annotations

import asyncio
import json
import logging
import math
import re
import unicodedata
from collections import Counter, defaultdict
from pathlib import Path

from .config import PipelineConfig, Settings
from .llm_client import LLMClient
from .schemas import FlashCard, JudgeDimension, QAResult, ValidationReport

logger = logging.getLogger(__name__)


# ---------------- 关卡 A：硬规则 ----------------

# 允许字符集：中文、英文字母/数字、常见标点、Markdown/LaTeX 符号、空白
_ALLOWED_CHAR_RE = re.compile(
    r"[\u4e00-\u9fff"          # 中文
    r"A-Za-z0-9"               # 英文数字
    r"\s"                      # 空白
    r"\u3000-\u303f"           # 中文标点
    r"\uff00-\uffef"           # 全角标点
    r".,;:!?()\[\]{}<>/\\|@#$%^&*+=~`\"'_\-—…·"
    r"°℃→←↑↓√×÷≠≤≥≈"
    r"]"
)
# 连续无意义大写字母片段（OCR 乱码典型：Ei Bo HF、SPER AAA、RCI U ies）
_GIBBERISH_UPPER_RE = re.compile(r"\b(?:[A-Z]{2,6}\s+){2,}[A-Z]{1,6}\b")
# 由无意义小写英文单词连续拼成的 OCR 乱码串（如 "bem um AH ee wek. wok"、"otis oD E LAC LI LI"）
_OCR_NOISE_RUN_RE = re.compile(
    r"(?:^|(?<=[\s|]))"
    r"(?:[a-z]{1,5}\s+){3,}[a-z]{1,5}"
    r"(?=[\s|.,;:]|$)"
)
# 已知乱码标记（大小写不敏感，短串避免误伤正常英文）
_NOISE_MARKERS = [
    "sune", "lange", "ntrp", "baobbs", "bem um", "ee wek", "lata prb",
    "ema tesia", "rrl sy", "mrn na", "rb fe", "xi sh",
    "ipr eat", "f ate", "eai eaa", "eam:", "ai s ea", "ers k",
    "el an", "r as hy", "p asu", "tft hs", "rr on", "f asb",
    "强 itt", "wy,", "bter, bt", "_w胺",
]
# 通用 OCR 乱码特征（不依赖任何英文词表，避免误伤 cache/stack/queue/mutex 等 408 术语）：
# 无元音辅音簇——随机辅音串（RRL、TFT、SSS）几乎不可能是正常英文单词或技术缩写。
_NO_VOWEL_TOKEN_RE = re.compile(r"\b[A-Za-z]{3,8}\b")


def _consonant_cluster_chars(text: str) -> int:
    """统计完全不含元音、且不是常见合法缩写的多字符 token 长度。"""
    bad = 0
    for m in _NO_VOWEL_TOKEN_RE.finditer(text):
        token = m.group(0)
        low = token.lower()
        if re.search(r"[aeiou]", low):
            continue
        # 全大写 token 是正常技术缩写（WWW/FTP/SMTP/DNS/HTTP...），由大写乱码规则单独判断，
        # 这里不重复惩罚，避免误杀 408/网络教材里的合法缩写。
        if token.isupper():
            continue
        bad += len(token)
    return bad

# 常见 OCR 乱码串（显式黑名单，兜底正则漏检）
_GIBBERISH_WORDS = [
    "Ei Bo", "SPER AAA", "RF \"SPER", "AAA BAS", "BAS CME", "RCI U", "ELAN IRS",
    "LRA PRT", "RIPE TE", "Ny8", "Sune", "BE Ae", "RRL Sy", "otis oD",
]


def garbage_ratio(text: str) -> float:
    """异常字符占比：非中文/合法英文/合法符号的字符比例 + 连续大写乱码加权。"""
    if not text:
        return 0.0
    bad = sum(1 for ch in text if not _ALLOWED_CHAR_RE.match(ch))
    # 连续无意义大写片段：按片段长度加权计入异常
    upper_noise = 0
    for m in _GIBBERISH_UPPER_RE.finditer(text):
        upper_noise += len(m.group(0)) // 2
    bad += upper_noise
    explicit = sum(text.count(w) * len(w) // 2 for w in _GIBBERISH_WORDS)
    bad += explicit
    # 连续无意义小写 OCR 串：整段计为异常字符
    for m in _OCR_NOISE_RUN_RE.finditer(text):
        bad += len(m.group(0))
    # 表格单元格中的孤立大写乱码词（如 "RRON"、"W胺"）：整词计异常，合法技术缩写不罚
    legal_upper = {
        "TCP", "IP", "OSI", "WAN", "LAN", "MAN", "HTTP", "CPU", "SQL", "API",
        "APP", "NYHA", "VLAN", "CIDR", "ARP", "ICMP", "UDP", "DNS", "GPU",
        "RAM", "ROM", "SSH", "FTP", "SMTP", "MKDIR", "MUTEX", "FORK", "EXEC",
        "WWW", "POP", "IMAP", "HDLC", "PPP", "NAT", "DHCP", "SNMP", "MIME",
    }
    for m in re.finditer(r"(?<=[\s|])[A-Z]{3,8}(?![\u4e00-\u9fff])", text):
        if m.group(0) not in legal_upper:
            bad += len(m.group(0))
    low = text.lower()
    for marker in _NOISE_MARKERS:
        if marker.lower() in low:
            bad += min(len(text), len(marker) * 8)
    bad += _consonant_cluster_chars(text)
    return min(1.0, bad / len(text))


def check_latex(text: str) -> list[str]:
    """LaTeX 定界符配对检查。"""
    errors: list[str] = []
    # $$ 块必须成对（按非转义 $$ 计数）
    block_count = len(re.findall(r"(?<!\\)\$\$", text))
    if block_count % 2 != 0:
        errors.append("LaTeX 块级定界符 $$ 未闭合")
    # 去掉 $$ 块后，行内 $ 必须偶数
    stripped = re.sub(r"(?<!\\)\$\$.*?(?<!\\)\$\$", "", text, flags=re.DOTALL)
    inline_count = len(re.findall(r"(?<!\\)\$", stripped))
    if inline_count % 2 != 0:
        errors.append("LaTeX 行内定界符 $ 未闭合")
    return errors


def check_markdown_tables(text: str) -> list[str]:
    """Markdown 表格列数一致性检查。"""
    errors: list[str] = []
    lines = text.split("\n")
    i = 0
    table_no = 0
    while i < len(lines):
        if lines[i].strip().startswith("|") and i + 1 < len(lines) and \
           re.match(r"^\s*\|[\s:\-|]+\|\s*$", lines[i + 1]):
            table_no += 1
            header_cols = lines[i].count("|")
            j = i + 2
            while j < len(lines) and lines[j].strip().startswith("|"):
                if lines[j].count("|") != header_cols:
                    errors.append(f"Markdown 表格#{table_no} 第{j + 1}行列数不一致")
                    break
                j += 1
            i = j
        else:
            i += 1
    return errors


def hard_check(card: FlashCard, config: PipelineConfig | None = None) -> list[str]:
    """关卡 A：返回 reject_reasons（空列表=通过）。"""
    config = config or PipelineConfig()
    reasons: list[str] = []

    front = (card.front_content or "").strip()
    back = (card.back_content or "").strip()

    # 1. 长度
    if len(front) < 6 or len(front) > 120:
        reasons.append(f"正面长度异常（{len(front)}字，要求6~120）")
    if len(back) < 20 or len(back) > 1200:
        reasons.append(f"反面长度异常（{len(back)}字，要求20~1200）")

    # 2. 乱码率
    for field_name, text in (("正面", front), ("反面", back)):
        ratio = garbage_ratio(text)
        if ratio > config.garbage_char_threshold:
            reasons.append(f"{field_name}乱码率过高（{ratio:.1%} > {config.garbage_char_threshold:.0%}）")

    # 3. 泛化/缺主语
    for pattern in config.vague_question_patterns:
        if re.search(pattern, front):
            reasons.append(f"泛化或缺主语问题：{front[:30]}")
            break

    # 4. LaTeX / 表格语法
    reasons.extend(check_latex(back))
    reasons.extend(check_markdown_tables(back))

    # 5. 广告残余
    for word in config.ad_words:
        if word in front or word in back:
            reasons.append(f"广告残余词：{word}")

    return reasons


# ---------------- 关卡 B：两级去重 ----------------

def normalize_for_dedup(text: str) -> str:
    """规范化：NFKC + 去标点空白 + 统一大小写。"""
    text = unicodedata.normalize("NFKC", text).lower()
    text = re.sub(r"[\s\W_]+", "", text, flags=re.UNICODE)
    return text


def exact_dedup(cards: list[FlashCard]) -> tuple[list[FlashCard], list[FlashCard], dict[str, str]]:
    """规范化精确去重。返回 (保留, 被移除, 被移除者->保留者card_id)。"""
    seen: dict[str, FlashCard] = {}
    kept: list[FlashCard] = []
    removed: list[FlashCard] = []
    removed_map: dict[str, str] = {}
    for card in cards:
        key = normalize_for_dedup(card.front_content)
        if key in seen:
            removed.append(card)
            removed_map[card.card_id] = seen[key].card_id
        else:
            seen[key] = card
            kept.append(card)
    return kept, removed, removed_map


def _tfidf_similarity(texts: list[str]) -> list[list[float]]:
    """TF-IDF 字符 N-gram 余弦相似度矩阵（无外部模型依赖）。"""
    try:
        from sklearn.feature_extraction.text import TfidfVectorizer
        from sklearn.metrics.pairwise import cosine_similarity
    except ImportError:  # pragma: no cover
        # 极简纯 Python 降级：字符 bigram Jaccard 近似
        n = len(texts)
        matrices = [set(t[i:i + 2] for i in range(len(t) - 1)) for t in texts]
        sim = [[0.0] * n for _ in range(n)]
        for i in range(n):
            for j in range(i + 1, n):
                if not matrices[i] or not matrices[j]:
                    continue
                s = len(matrices[i] & matrices[j]) / len(matrices[i] | matrices[j])
                sim[i][j] = sim[j][i] = s
        return sim
    vec = TfidfVectorizer(analyzer="char", ngram_range=(1, 3), min_df=1)
    try:
        mat = vec.fit_transform(texts)
    except ValueError:
        return [[1.0 if i == j else 0.0 for j in range(len(texts))] for i in range(len(texts))]
    return cosine_similarity(mat).tolist()


def semantic_dedup(
    cards: list[FlashCard],
    threshold: float = 0.88,
    embeddings: list[list[float]] | None = None,
) -> tuple[list[FlashCard], list[FlashCard], dict[str, str]]:
    """语义去重。优先使用传入的 Embedding 向量，否则降级 TF-IDF 字符 N-gram。"""
    if len(cards) < 2:
        return cards, [], {}
    texts = [normalize_for_dedup(c.front_content) for c in cards]
    if embeddings and len(embeddings) == len(cards):
        try:
            import numpy as np
            mat = np.asarray(embeddings, dtype=float)
            norm = np.linalg.norm(mat, axis=1, keepdims=True)
            norm[norm == 0] = 1
            sim = (mat / norm) @ (mat / norm).T
            matrix = sim.tolist()
        except Exception as exc:  # noqa: BLE001
            logger.warning("Embedding 相似度计算失败，降级 TF-IDF：%s", exc)
            matrix = _tfidf_similarity(texts)
    else:
        matrix = _tfidf_similarity(texts)

    parent = list(range(len(cards)))

    def find(x: int) -> int:
        while parent[x] != x:
            parent[x] = parent[parent[x]]
            x = parent[x]
        return x

    # 合并簇：比较两个「根节点」的质量（根始终是其簇内最优者），把较差根挂到较优根下。
    for i in range(len(cards)):
        for j in range(i + 1, len(cards)):
            if matrix[i][j] >= threshold:
                ri, rj = find(i), find(j)
                if ri != rj:
                    # 比较根节点而非原始 i/j，避免把已下沉的次优卡重新当成候选
                    better_root, worse_root = (
                        (ri, rj) if _quality_key(cards[ri]) >= _quality_key(cards[rj]) else (rj, ri)
                    )
                    parent[worse_root] = better_root

    # 合并完成后统一计算：每簇仅保留根节点（最优卡），其余全部移除且不重复。
    clusters: dict[int, list[int]] = defaultdict(list)
    for i in range(len(cards)):
        clusters[find(i)].append(i)

    kept: list[FlashCard] = []
    removed: list[FlashCard] = []
    removed_map: dict[str, str] = {}
    for root in sorted(clusters):
        members = clusters[root]
        kept.append(cards[root])
        for idx in members:
            if idx == root:
                continue
            removed.append(cards[idx])
            removed_map[cards[idx].card_id] = cards[root].card_id
    return kept, removed, removed_map


def _quality_key(card: FlashCard) -> tuple[float, int]:
    return (card.quality_score or 0.0, len(card.back_content))


# ---------------- 关卡 C：LLM-as-a-Judge ----------------

async def judge_cards(
    cards: list[FlashCard],
    client: LLMClient,
    chunk_content_map: dict[str, str],
    judge_prompt: str,
    settings: Settings,
) -> list[QAResult]:
    async def one(card: FlashCard) -> QAResult:
        content = chunk_content_map.get(card.source_chunk_id or "", "")[:4000]
        prompt = LLMClient.render_prompt(
            judge_prompt,
            chapter_path=" > ".join(card.chapter_path),
            content=content,
            front_content=card.front_content,
            back_content=card.back_content,
        )
        try:
            raw = await client.chat_json(prompt, model=client.config.model_judge, expect=dict)
            scores = JudgeDimension.model_validate(raw)
            comment = str(raw.get("comment") or "")
        except Exception as exc:  # noqa: BLE001
            logger.warning("Judge 失败（card=%s）：%s", card.card_id, exc)
            scores = JudgeDimension(faithfulness=3, atomicity=3, formatting=3, memorability=3)
            comment = f"Judge 异常降级为中性分：{exc}"
        overall = scores.overall
        verdict = "pass" if overall >= settings.pipeline.judge_score_threshold else (
            "review" if overall >= 3.0 else "reject"
        )
        return QAResult(card_id=card.card_id, scores=scores, overall=overall, verdict=verdict, comment=comment)

    return await asyncio.gather(*(one(c) for c in cards))


# ---------------- Stage 4 主流程 ----------------

def load_cards_jsonl(path: Path) -> list[FlashCard]:
    cards: list[FlashCard] = []
    if not path.exists():
        return cards
    with path.open("r", encoding="utf-8") as f:
        for line in f:
            if line.strip():
                try:
                    cards.append(FlashCard.model_validate_json(line))
                except Exception:  # noqa: BLE001
                    continue
    return cards


def validate_cards(
    cards: list[FlashCard],
    config: PipelineConfig | None = None,
    enable_judge: bool = False,
    judge_results: dict[str, QAResult] | None = None,
    embeddings: list[list[float]] | None = None,
) -> tuple[list[FlashCard], list[FlashCard], list[FlashCard], ValidationReport]:
    """执行关卡 A + B +（可选）C 分档。

    返回 (passed, review, rejected, report)。
    """
    config = config or PipelineConfig()
    report = ValidationReport(total=len(cards), judge_enabled=enable_judge)
    judge_results = judge_results or {}

    # 关卡 A
    rejected: list[FlashCard] = []
    stage_a: list[FlashCard] = []
    for card in cards:
        reasons = hard_check(card, config)
        if reasons:
            card.reject_reasons = reasons
            rejected.append(card)
            for r in reasons:
                key = r.split("：")[0].split("（")[0]
                report.reject_reason_counts[key] = report.reject_reason_counts.get(key, 0) + 1
        else:
            stage_a.append(card)

    # 关卡 B：精确 -> 语义
    unique, exact_removed, exact_map = exact_dedup(stage_a)
    unique, sem_removed, sem_map = semantic_dedup(unique, config.semantic_dedup_threshold, embeddings)
    report.dedup_removed = len(exact_removed) + len(sem_removed)
    for card in exact_removed + sem_removed:
        card.reject_reasons = ["重复卡片（已去重）"]
        card.quality_score = 0.0
        rejected.append(card)
    removed_ids = {**exact_map, **sem_map}
    report.dedup_map = removed_ids

    # 关卡 C（可选）
    passed: list[FlashCard] = []
    review: list[FlashCard] = []
    for card in unique:
        jr = judge_results.get(card.card_id)
        if enable_judge and jr:
            card.quality_score = jr.overall
            if jr.verdict == "reject":
                card.reject_reasons = [f"Judge评分过低（{jr.overall:.2f}）：{jr.comment}"]
                rejected.append(card)
                continue
            if jr.verdict == "review":
                card.audit_status = "0"
                review.append(card)
                continue
        card.audit_status = "1"
        passed.append(card)

    report.passed, report.review, report.rejected = len(passed), len(review), len(rejected)
    return passed, review, rejected, report


def write_qa_report(
    path: Path,
    report: ValidationReport,
    passed: list[FlashCard],
    review: list[FlashCard],
    rejected: list[FlashCard],
    dedup_map: dict[str, str] | None = None,
) -> None:
    lines = [
        "# 数据质检报告（Stage 4）", "",
        f"- 总输入：{report.total}",
        f"- 通过（高置信度）：{report.passed}",
        f"- 待人工复核：{report.review}",
        f"- 拒绝：{report.rejected}",
        f"- 去重移除：{report.dedup_removed}",
        f"- LLM Judge：{'启用' if report.judge_enabled else '未启用'}", "",
        "## 拦截原因分类统计", "",
        "| 原因 | 数量 |", "|------|------|",
    ]
    for reason, count in sorted(report.reject_reason_counts.items(), key=lambda x: -x[1]):
        lines.append(f"| {reason} | {count} |")
    lines += ["", "## 被拒绝卡片样例（前 20 条）", ""]
    for card in rejected[:20]:
        lines.append(f"- [{card.card_id}] {card.front_content[:60]} → {'; '.join(card.reject_reasons)}")
    if dedup_map:
        lines += ["", "## 去重合并记录（前 20 条）", ""]
        for removed, kept in list(dedup_map.items())[:20]:
            lines.append(f"- {removed} → {kept}")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")


def run_stage4(
    work_dir: str | Path,
    book_slug: str,
    enable_judge: bool = False,
    client: LLMClient | None = None,
    settings: Settings | None = None,
) -> dict:
    settings = settings or Settings.load()
    out_dir = Path(work_dir) / book_slug
    cards_path = out_dir / "03_raw_cards.jsonl"
    cards = load_cards_jsonl(cards_path)
    if not cards:
        raise FileNotFoundError(f"未找到 Stage 3 产物：{cards_path}")

    # Embedding 去重：配置 EMBEDDING_MODEL 时批量取向量，失败自动降级 TF-IDF
    embeddings: list[list[float]] | None = None
    if settings.llm.model_embedding:
        try:
            client = client or LLMClient(settings.llm, model=settings.llm.model_judge)
            embeddings = asyncio.run(client.embed([c.front_content for c in cards]))
        except Exception as exc:  # noqa: BLE001
            logger.warning("Embedding 获取失败，语义去重降级为 TF-IDF：%s", exc)
            embeddings = None

    judge_results: dict[str, QAResult] = {}
    if enable_judge:
        client = client or LLMClient(settings.llm, model=settings.llm.model_judge)
        chunks = {}
        cp = out_dir / "02_chunks.jsonl"
        if cp.exists():
            with cp.open("r", encoding="utf-8") as f:
                for line in f:
                    if line.strip():
                        try:
                            d = json.loads(line)
                            chunks[d["chunk_id"]] = d.get("content", "")
                        except (KeyError, json.JSONDecodeError):
                            pass
        prompt = (Path(__file__).parent / "prompts" / "judge_card.txt").read_text(encoding="utf-8")
        results = asyncio.run(judge_cards(cards, client, chunks, prompt, settings))
        judge_results = {r.card_id: r for r in results}

    passed, review, rejected, report = validate_cards(
        cards, settings.pipeline, enable_judge=enable_judge, judge_results=judge_results,
        embeddings=embeddings,
    )

    def dump(name: str, data: list[FlashCard]) -> None:
        p = out_dir / name
        p.write_text(
            "[\n" + ",\n".join("  " + json.dumps(c.to_import_row(), ensure_ascii=False) for c in data) + "\n]\n"
            if data else "[]\n",
            encoding="utf-8",
        )

    dump("04_passed.json", passed)
    dump("04_review.json", review)
    dump("04_rejected.json", rejected)
    write_qa_report(out_dir / "qa_report.md", report, passed, review, rejected,
                    dedup_map=report.dedup_map or None)

    return {
        "passed": len(passed), "review": len(review), "rejected": len(rejected),
        "dedup_removed": report.dedup_removed,
        "qa_report": str(out_dir / "qa_report.md"),
        "token_stats": client.token_stats.as_dict() if client is not None else None,
    }
