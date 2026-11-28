"""Stage 2：噪声过滤 + Markdown 标题树切块 + 面包屑注入 + 安全二次切分。

关键保证：超长段落二次切分以「原子块」为单位，Markdown 表格与 $$ 公式块
永远作为不可分割的整体，绝不会被切断。
"""

from __future__ import annotations

import json
import logging
import re
from dataclasses import dataclass, field
from pathlib import Path

from .config import PipelineConfig
from .schemas import TextChunk

logger = logging.getLogger(__name__)

HEADING_RE = re.compile(r"^(#{1,6})\s+(.*?)\s*#*\s*$")
# Stage 1 按页写入的页码注释，Stage 2 解析它来填充 page_range
_PAGE_MARKER_RE = re.compile(r"<!--\s*page\s+(\d+)\s*-->")
_PAGE_BREAK_RE = re.compile(r"<!--\s*page\s+break\s*-->")


def _split_body_pages(lines: list[str]) -> tuple[list[str], list[int]]:
    """从正文行中抽取页码标记，返回 (去掉标记的正文行, 该正文覆盖的页码升序去重列表)。"""
    cleaned: list[str] = []
    pages: set[int] = set()
    for line in lines:
        for m in _PAGE_MARKER_RE.finditer(line):
            pages.add(int(m.group(1)))
        rest = _PAGE_MARKER_RE.sub("", line)
        if _PAGE_BREAK_RE.search(rest):
            rest = _PAGE_BREAK_RE.sub("", rest)
        if rest.strip() or not line.strip():
            cleaned.append(rest)
    return cleaned, sorted(pages)


def is_skip_chapter(title: str, patterns: list[str] | None = None) -> bool:
    """章节级噪声：标题匹配前言/目录/参考文献等整节跳过。"""
    patterns = patterns or [r"前言", r"序言", r"编写说明", r"备考指南", r"复习计划", r"目录", r"参考文献", r"附录", r"后记"]
    clean = re.sub(r"[\s#＊*]", "", title)
    return any(re.search(p, clean) for p in patterns)


def filter_noise(text: str, config: PipelineConfig | None = None) -> str:
    """块级/行内噪声过滤：真题例题、院校标注、广告行。

    对跨行噪声块（如【真题举例】到下一个标题/空行）整体剥离。
    """
    config = config or PipelineConfig()
    lines = text.split("\n")
    out: list[str] = []
    skip_block = False
    block_patterns = [re.compile(p) for p in config.skip_block_patterns]

    for line in lines:
        stripped = line.strip()
        # 进入噪声块：【真题举例】/【例题】等，直到遇到标题或下一个【考点】标记
        if re.match(r"^\s*【?(真题举例|考题举例|例题|考题)举例?】?\s*$", stripped) or \
           re.match(r"^\s*【(真题举例|考题举例|例题)】", stripped):
            skip_block = True
            continue
        if skip_block:
            # 真题例题块以空行、下一个标题或新考点标记结束
            if not stripped or HEADING_RE.match(stripped) or re.match(r"^\s*【[^】]*(考点|知识点|要点)】", stripped):
                skip_block = False
                if not stripped:
                    continue
            else:
                continue

        if any(p.search(line) for p in block_patterns):
            # 仅含院校标注的行整体丢弃；行内广告词替换为空
            if re.match(r"^\s*\[[^\[\]]*(大学|学院|医学院)[^\[\]]*\]\s*$", stripped):
                continue
            for word in config.ad_words:
                line = line.replace(word, "")
            # 行内院校标注剥离
            line = re.sub(r"\[[^\[\]]{0,40}(大学|学院|医学院)[^\[\]]{0,40}\]", "", line)
        if line.strip() or out:
            out.append(line)
    # 压缩连续空行
    result = "\n".join(out)
    result = re.sub(r"\n{3,}", "\n\n", result)
    return result.strip()


@dataclass
class _AtomicBlock:
    """不可分割文本块（表格 / 公式 / 代码块 / 普通段落）。"""
    text: str
    kind: str = "paragraph"  # paragraph | table | formula | code


def split_atomic_blocks(text: str) -> list[_AtomicBlock]:
    """将 Markdown 切成不可分割的原子块。

    - 表格：连续以 | 开头的行（含分隔行）作为一个块
    - 公式：$$ ... $$ 作为一个块（含多行）
    - 围栏代码块 ``` ... ``` 作为一个块
    - 其他：按空行分段
    """
    lines = text.split("\n")
    blocks: list[_AtomicBlock] = []
    i = 0
    buf: list[str] = []

    def flush() -> None:
        if buf:
            t = "\n".join(buf).strip()
            if t:
                blocks.append(_AtomicBlock(t, "paragraph"))
            buf.clear()

    while i < len(lines):
        line = lines[i]
        stripped = line.strip()

        # 代码块
        if stripped.startswith("```"):
            flush()
            end = i + 1
            while end < len(lines) and not lines[end].strip().startswith("```"):
                end += 1
            end = min(end + 1, len(lines))
            blocks.append(_AtomicBlock("\n".join(lines[i:end]), "code"))
            i = end
            continue

        # 公式块 $$
        if stripped.startswith("$$"):
            flush()
            end = i + 1
            while end < len(lines) and "$$" not in lines[end]:
                end += 1
            end = min(end + 1, len(lines))
            blocks.append(_AtomicBlock("\n".join(lines[i:end]), "formula"))
            i = end
            continue

        # 表格：连续 | 行
        if stripped.startswith("|"):
            flush()
            end = i
            while end < len(lines) and lines[end].strip().startswith("|"):
                end += 1
            blocks.append(_AtomicBlock("\n".join(lines[i:end]), "table"))
            i = end
            continue

        if not stripped:
            flush()
        else:
            buf.append(line)
        i += 1
    flush()
    return blocks


def _tail_sentences(text: str, n: int) -> str:
    """取末尾 n 句作为 overlap 上下文。"""
    if n <= 0 or not text:
        return ""
    sents = re.split(r"(?<=[。！？.!?])", text)
    sents = [s for s in sents if s.strip()]
    return "".join(sents[-n:]).strip()


def split_long_content(
    content: str,
    max_chars: int = 2500,
    overlap_sentences: int = 2,
    config: PipelineConfig | None = None,
) -> list[str]:
    """按原子块贪心打包超长正文，绝不切断表格/公式/代码块。

    单个原子块本身超过 max_chars 时整体保留（不切断），保证语法完整。
    """
    config = config or PipelineConfig()
    max_chars = max_chars or config.max_chunk_chars
    blocks = split_atomic_blocks(content)
    parts: list[str] = []
    cur: list[_AtomicBlock] = []
    cur_len = 0

    for block in blocks:
        need = len(block.text) + (1 if cur else 0)
        if cur and cur_len + need > max_chars:
            parts.append("\n\n".join(b.text for b in cur))
            # overlap 只从末尾的「普通段落」块取句子；表格/公式/代码块整块保留，不做句子级 overlap
            overlap = ""
            if cur[-1].kind == "paragraph":
                overlap = _tail_sentences(cur[-1].text, overlap_sentences)
            nxt: list[_AtomicBlock] = []
            if overlap:
                nxt.append(_AtomicBlock(overlap, "paragraph"))
            nxt.append(block)
            cur = nxt
            cur_len = len("\n\n".join(b.text for b in cur))
        else:
            cur.append(block)
            cur_len += need
    if cur:
        parts.append("\n\n".join(b.text for b in cur))
    return parts or ([content] if content.strip() else [])


@dataclass
class _Section:
    level: int
    title: str
    body: list[str] = field(default_factory=list)
    children: list["_Section"] = field(default_factory=list)


def _parse_heading_tree(text: str, config: PipelineConfig | None = None) -> tuple[list[_Section], str]:
    """解析标题树，返回顶层章节列表与前置内容。

    页码注释 ``<!-- page N -->`` 会随正文前向传播：标记出现在标题之前时，
    其后的正文所在节也会被注入该标记，从而让每个 chunk 的 page_range 准确。
    """
    config = config or PipelineConfig()
    lines = text.split("\n")
    root_sections: list[_Section] = []
    stack: list[_Section] = []
    preamble: list[str] = []
    in_skip = False
    skip_level = 0
    # 已读到但尚未挂到正文的页码：标题前的页码会随之后的第一行正文进入该节
    pending_pages: set[int] = set()
    # 每个正文列表已注入过的页码，避免重复插入标记
    seen_by_target: dict[int, set[int]] = {}

    def attach_pages(target: list[str]) -> None:
        if not pending_pages:
            return
        seen = seen_by_target.setdefault(id(target), set())
        for page in sorted(pending_pages):
            if page not in seen:
                target.append(f"<!-- page {page} -->")
                seen.add(page)
        pending_pages.clear()

    for line in lines:
        pm = _PAGE_MARKER_RE.search(line)
        if pm:
            # 页码标记本身不进入正文，暂存后注入到下一行正文所属节
            pending_pages.add(int(pm.group(1)))
            continue

        m = HEADING_RE.match(line)
        if m:
            level = len(m.group(1))
            title = m.group(2).strip()
            # 章节级噪声：跳过该标题及其子树（使用可配置跳章规则）
            if is_skip_chapter(title, config.skip_chapter_patterns):
                in_skip = True
                skip_level = level
                pending_pages.clear()
                continue
            if in_skip and level <= skip_level:
                in_skip = False
            if in_skip:
                continue
            sec = _Section(level=level, title=title)
            while stack and stack[-1].level >= level:
                stack.pop()
            if stack:
                stack[-1].children.append(sec)
            else:
                root_sections.append(sec)
            stack.append(sec)
            # pending 页码保留，随该节的首行正文注入
            continue

        if in_skip:
            continue
        target = stack[-1].body if stack else preamble
        attach_pages(target)
        target.append(line)
    return root_sections, "\n".join(preamble).strip()


def chunk_markdown(
    md_text: str,
    book_title: str = "",
    subject_id: int | None = None,
    page_no: int = 0,
    max_chars: int = 2500,
    config: PipelineConfig | None = None,
) -> list[TextChunk]:
    """将 Markdown 转为带面包屑的 TextChunk 列表。

    正文中的 ``<!-- page N -->`` 注释会被解析成每个 chunk 的 page_range，
    并从正文中移除；未出现页码注释时回退到显式传入的 page_no。
    """
    config = config or PipelineConfig()
    sections, preamble_lines = _parse_heading_tree(md_text, config)
    chunks: list[TextChunk] = []

    def emit(body_lines: list[str], chapter_path: list[str], breadcrumb_title: str) -> None:
        cleaned_lines, pages = _split_body_pages(body_lines)
        page_range = pages or ([page_no] if page_no else [])
        body = filter_noise("\n".join(cleaned_lines), config)
        if not body:
            return
        for part in split_long_content(body, max_chars, config=config):
            chunks.append(TextChunk(
                chunk_id=f"ch_{len(chunks) + 1:04d}",
                book_title=book_title,
                subject_id=subject_id,
                chapter_path=list(chapter_path),
                page_range=list(page_range),
                content=f"[章节路径] {breadcrumb_title}\n\n{part}",
            ))

    emit(preamble_lines, ["正文"], book_title or "正文")

    for sec in sections:
        path = [sec.title]
        emit(sec.body, path, " > ".join(path))

        def walk(children: list[_Section], parent: list[str]) -> None:
            for child in children:
                cp = parent + [child.title]
                emit(child.body, cp, " > ".join(cp))
                walk(child.children, cp)
        walk(sec.children, path)

    return chunks


def run_stage2(
    work_dir: str | Path,
    book_slug: str,
    max_chars: int = 2500,
    subject_id: int | None = None,
    force: bool = False,
    settings=None,
) -> dict:
    """Stage 2 入口：读 01_parsed.md，写 02_chunks.jsonl。"""
    from .config import Settings
    settings = settings or Settings.load()
    out_dir = Path(work_dir) / book_slug
    parsed_md = out_dir / "01_parsed.md"
    if not parsed_md.exists():
        raise FileNotFoundError(f"未找到 Stage 1 产物：{parsed_md}")
    chunks_path = out_dir / "02_chunks.jsonl"
    if force and chunks_path.exists():
        chunks_path.unlink()

    # 页码注释保留在原文中，由 chunk_markdown 提取为 page_range（正文只做移除）
    md_text = parsed_md.read_text(encoding="utf-8")

    existing_ids: set[str] = set()
    if chunks_path.exists():
        with chunks_path.open("r", encoding="utf-8") as f:
            for line in f:
                if line.strip():
                    try:
                        existing_ids.add(json.loads(line)["chunk_id"])
                    except (KeyError, json.JSONDecodeError):
                        pass

    chunks = chunk_markdown(
        md_text, book_title=book_slug, subject_id=subject_id,
        max_chars=max_chars or settings.pipeline.max_chunk_chars,
        config=settings.pipeline,
    )
    newly = 0
    with chunks_path.open("a", encoding="utf-8") as f:
        for ch in chunks:
            if ch.chunk_id in existing_ids:
                continue
            f.write(ch.to_jsonl() + "\n")
            newly += 1

    total = len(existing_ids) + newly
    return {
        "chunks_path": str(chunks_path),
        "total_chunks": total,
        "new_chunks": newly,
    }
