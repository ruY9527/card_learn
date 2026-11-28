"""Stage 1：多格式文档解析（TXT/MD/EPUB/文字 PDF/扫描 PDF），按页断点续传。"""

from __future__ import annotations

import json
import logging
import re
import subprocess
from pathlib import Path

from .config import Settings
from .llm_client import LLMClient
from .schemas import PageRecord

logger = logging.getLogger(__name__)


def _slugify(name: str) -> str:
    slug = re.sub(r"[^0-9A-Za-z\u4e00-\u9fff]+", "_", Path(name).stem).strip("_")
    return slug or "book"


def _append_jsonl(path: Path, record: PageRecord) -> None:
    with path.open("a", encoding="utf-8") as f:
        f.write(record.to_jsonl() if hasattr(record, "to_jsonl") else json.dumps(
            record.model_dump(mode="json"), ensure_ascii=False
        ))
        f.write("\n")


def _load_done_pages(path: Path) -> set[int]:
    done: set[int] = set()
    if not path.exists():
        return done
    with path.open("r", encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line:
                continue
            try:
                done.add(int(json.loads(line)["page_no"]))
            except (ValueError, KeyError, json.JSONDecodeError):
                continue
    return done


def _normalize_text(text: str) -> str:
    text = text.replace("\r\n", "\n").replace("\r", "\n")
    text = re.sub(r"\n{3,}", "\n\n", text)
    return text.strip()


def _parse_plain(source: Path) -> list[str]:
    """TXT/MD：读取并按 --- 分页符或直接作为单页。"""
    raw = _normalize_text(source.read_text(encoding="utf-8", errors="replace"))
    parts = re.split(r"\n\s*---\s*\n", raw)
    return [p.strip() for p in parts if p.strip()]


def _parse_epub(source: Path) -> list[str]:
    try:
        from ebooklib import epub
        from bs4 import BeautifulSoup
        from markdownify import markdownify as md
    except ImportError as exc:
        raise RuntimeError("EPUB 解析需要：pip install ebooklib beautifulsoup4 markdownify") from exc

    book = epub.read_epub(str(source))
    pages: list[str] = []
    for item in book.get_items():
        if item.get_type() != epub.ITEMS_DOCUMENT:  # type: ignore[attr-defined]
            continue
        soup = BeautifulSoup(item.get_content(), "html.parser")
        for tag in soup(["script", "style"]):
            tag.decompose()
        text = md(str(soup), heading_style="ATX").strip()
        if text:
            pages.append(_normalize_text(text))
    return pages


def _parse_text_pdf(source: Path) -> list[str]:
    try:
        import fitz  # PyMuPDF
    except ImportError as exc:
        raise RuntimeError("PDF 解析需要：pip install pymupdf") from exc
    doc = fitz.open(str(source))
    pages = [_normalize_text(page.get_text("text")) for page in doc]
    doc.close()
    return pages


def _vlm_render_pages(source: Path, dpi: int, cache_dir: Path) -> list[Path]:
    """VLM 模式：按页把 PDF 渲染为 PNG 并缓存。"""
    try:
        import fitz
    except ImportError as exc:
        raise RuntimeError("VLM 模式需要：pip install pymupdf") from exc
    cache_dir.mkdir(parents=True, exist_ok=True)
    out: list[Path] = []
    doc = fitz.open(str(source))
    for idx, page in enumerate(doc):
        png = cache_dir / f"page_{idx + 1:04d}.png"
        if not png.exists():
            pix = page.get_pixmap(dpi=dpi, alpha=False)
            pix.save(str(png))
        out.append(png)
    doc.close()
    return out


def _parse_mineru(source: Path, out_dir: Path) -> list[str]:
    """MinerU 外部命令适配：在 out_dir 生成 full.md / *.md 后读取。"""
    cmd = ["magic-pdf", "-p", str(source), "-o", str(out_dir)]
    logger.info("调用 MinerU：%s", " ".join(cmd))
    result = subprocess.run(cmd, capture_output=True, text=True, check=False)
    if result.returncode != 0:
        raise RuntimeError(f"MinerU 执行失败：{result.stderr[-1000:]}")
    md_files = sorted(out_dir.rglob("*.md"))
    if not md_files:
        raise RuntimeError("MinerU 未产出 Markdown 文件")
    # 优先 full.md
    full = [p for p in md_files if p.name.lower() == "full.md"]
    chosen = full[0] if full else md_files[0]
    return [p for p in _normalize_text(chosen.read_text(encoding="utf-8", errors="replace")).split("\n---\n") if p.strip()]


def parse_book(
    source: str | Path,
    work_dir: str | Path,
    parser: str = "auto",
    book_title: str = "",
    force: bool = False,
    dpi: int = 180,
    settings: Settings | None = None,
    llm_client: LLMClient | None = None,
) -> dict:
    """执行 Stage 1。

    Args:
        parser: auto | text | vlm | mineru
        force: True 时清空已有 pages.jsonl 重新处理
    """
    settings = settings or Settings.load()
    source = Path(source)
    if not source.exists():
        raise FileNotFoundError(f"源文件不存在：{source}")
    slug = book_title or _slugify(source)
    out_dir = Path(work_dir) / slug
    out_dir.mkdir(parents=True, exist_ok=True)
    pages_path = out_dir / "01_pages.jsonl"
    md_path = out_dir / "01_parsed.md"

    if force and pages_path.exists():
        pages_path.unlink()

    done = _load_done_pages(pages_path)
    ext = source.suffix.lower()

    # 选择解析后端
    if parser == "auto":
        if ext in (".md", ".txt", ".markdown"):
            parser = "text"
        elif ext == ".epub":
            parser = "epub"
        elif ext == ".pdf":
            parser = "text"
        else:
            parser = "text"

    pages_content: list[str] = []
    image_paths: list[Path | None] = []

    if parser == "text":
        if ext == ".epub":
            pages_content = _parse_epub(source)
        elif ext == ".pdf":
            pages_content = _parse_text_pdf(source)
        else:
            pages_content = _parse_plain(source)
        image_paths = [None] * len(pages_content)
    elif parser == "epub":
        # auto 模式对 .epub 会解析为 "epub"，显式 --parser epub 也走同一分支
        if ext != ".epub":
            raise ValueError("--parser epub 仅支持 EPUB 输入")
        pages_content = _parse_epub(source)
        image_paths = [None] * len(pages_content)
    elif parser == "vlm":
        if ext != ".pdf":
            raise ValueError("--parser vlm 仅支持 PDF 输入")
        image_paths = _vlm_render_pages(source, dpi, out_dir / "page_images")
        pages_content = [""] * len(image_paths)
    elif parser == "mineru":
        pages_content = _parse_mineru(source, out_dir / "mineru_out")
        image_paths = [None] * len(pages_content)
    else:
        raise ValueError(f"未知 parser：{parser}")

    # 断点续传：只处理未完成页
    vlm_prompt = ""
    if parser == "vlm":
        pt = Path(__file__).parent / "prompts" / "vlm_page_to_md.txt"
        vlm_prompt = pt.read_text(encoding="utf-8")
        if llm_client is None:
            llm_client = LLMClient(settings.llm, model=settings.llm.model_vlm or None)

    import asyncio

    async def _vlm_one(idx: int) -> str:
        return await llm_client.chat_vision(vlm_prompt, str(image_paths[idx]))  # type: ignore[arg-type]

    if parser == "vlm":
        todo = [i for i in range(len(pages_content)) if (i + 1) not in done]

        async def _run_all() -> None:
            sem = asyncio.Semaphore(max(1, settings.llm.concurrency))

            async def one(i: int) -> None:
                async with sem:
                    text = await _vlm_one(i)
                    _append_jsonl(pages_path, PageRecord(
                        page_no=i + 1, source=str(source), content=_normalize_text(text),
                        image_path=str(image_paths[i]),
                    ))

            await asyncio.gather(*(one(i) for i in todo))

        if todo:
            asyncio.run(_run_all())

    else:
        for idx, content in enumerate(pages_content):
            if (idx + 1) in done:
                continue
            _append_jsonl(pages_path, PageRecord(
                page_no=idx + 1, source=str(source), content=content,
            ))

    # 合并为完整 Markdown
    records = []
    with pages_path.open("r", encoding="utf-8") as f:
        for line in f:
            if line.strip():
                records.append(PageRecord.model_validate_json(line))
    records.sort(key=lambda r: r.page_no)
    md_path.write_text(
        "\n\n<!-- page break -->\n\n".join(
            f"<!-- page {r.page_no} -->\n{r.content}" for r in records
        ),
        encoding="utf-8",
    )
    return {
        "parser": parser,
        "page_count": len(records),
        "pages_path": str(pages_path),
        "parsed_md": str(md_path),
        "char_count": sum(r.char_count for r in records),
        "token_stats": llm_client.token_stats.as_dict() if llm_client is not None else None,
    }
