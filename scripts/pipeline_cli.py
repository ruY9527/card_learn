#!/usr/bin/env python3
"""统一 CLI：书籍与教材知识点抽取及数据清洗流水线（5 阶段）。"""

from __future__ import annotations

import json
import logging
import sys
from pathlib import Path

import typer

# 保证从 scripts/ 直接执行时包可导入
sys.path.insert(0, str(Path(__file__).resolve().parent))

from book_pipeline.clean_json import clean_json  # noqa: E402
from book_pipeline.config import Settings  # noqa: E402
from book_pipeline.llm_client import LLMClient  # noqa: E402
from book_pipeline.schemas import FlashCard  # noqa: E402
from book_pipeline.stage1_parse import parse_book  # noqa: E402
from book_pipeline.stage2_chunk import run_stage2  # noqa: E402
from book_pipeline.stage3_extract import run_stage3  # noqa: E402
from book_pipeline.stage4_validate import run_stage4  # noqa: E402
from book_pipeline.stage5_import import load_grade_json, run_stage5  # noqa: E402

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
)
logger = logging.getLogger("pipeline")

app = typer.Typer(
    name="book-pipeline",
    help="书籍与教材知识点抽取及数据清洗流水线（5 阶段离线 Pipeline）",
    no_args_is_help=True,
)

STAGES = ["parse", "chunk", "extract", "validate", "import"]


def _settings(work_dir: str | None) -> Settings:
    return Settings.load(work_dir=work_dir) if work_dir else Settings.load()


def _echo_result(title: str, data: dict) -> None:
    typer.echo(f"\n=== {title} ===")
    typer.echo(json.dumps(data, ensure_ascii=False, indent=2))


@app.command()
def parse(
    source: str = typer.Argument(..., help="源文件路径（.md/.txt/.epub/.pdf）"),
    work_dir: str | None = typer.Option(None, help="运行时工作目录，默认 scripts/work_dir"),
    book: str | None = typer.Option(None, help="书籍 slug（工作子目录名），默认取文件名"),
    parser: str = typer.Option("auto", help="解析后端：auto/text/epub/vlm/mineru"),
    dpi: int = typer.Option(180, help="VLM 模式 PDF 渲染 DPI"),
    force: bool = typer.Option(False, help="强制重跑，忽略断点"),
) -> None:
    """Stage 1：文档解析为 01_parsed.md + 01_pages.jsonl。"""
    settings = _settings(work_dir)
    slug = book or Path(source).stem
    result = parse_book(source, settings.work_dir, parser=parser, book_title=slug,
                        force=force, dpi=dpi, settings=settings)
    _echo_result("Stage 1 文档解析完成", result)


@app.command()
def chunk(
    work_dir: str | None = typer.Option(None, help="运行时工作目录"),
    book: str = typer.Option(..., help="书籍 slug"),
    max_chars: int = typer.Option(0, help="单块最大字符数，0=用配置默认 2500"),
    subject_id: int | None = typer.Option(None, help="科目 ID"),
    force: bool = typer.Option(False, help="强制重跑"),
) -> None:
    """Stage 2：噪声过滤 + 标题树切块 + 面包屑注入。"""
    settings = _settings(work_dir)
    result = run_stage2(settings.work_dir, book, max_chars=max_chars,
                        subject_id=subject_id, force=force, settings=settings)
    _echo_result("Stage 2 切块完成", result)


@app.command()
def extract(
    work_dir: str | None = typer.Option(None, help="运行时工作目录"),
    book: str = typer.Option(..., help="书籍 slug"),
    syllabus: str | None = typer.Option(None, help="考纲 JSON 路径（可选）"),
    force: bool = typer.Option(False, help="强制重跑"),
) -> None:
    """Stage 3：Two-Pass 知识点抽取。"""
    settings = _settings(work_dir)
    result = run_stage3(settings.work_dir, book, syllabus_path=syllabus,
                        force=force, settings=settings)
    _echo_result("Stage 3 抽取完成", result)


@app.command()
def validate(
    work_dir: str | None = typer.Option(None, help="运行时工作目录"),
    book: str = typer.Option(..., help="书籍 slug"),
    enable_judge: bool = typer.Option(False, help="启用 LLM-as-a-Judge 打分"),
) -> None:
    """Stage 4：硬规则 + 去重 + 可选 Judge，输出分档 JSON 与质检报告。"""
    settings = _settings(work_dir)
    result = run_stage4(settings.work_dir, book, enable_judge=enable_judge, settings=settings)
    _echo_result("Stage 4 质检完成", result)


@app.command("import")
def import_cmd(
    work_dir: str | None = typer.Option(None, help="运行时工作目录"),
    book: str = typer.Option(..., help="书籍 slug"),
    grade: str = typer.Option("passed", help="分档：passed/review/rejected"),
    target: str = typer.Option("json", help="入库目标：json/mysql/api"),
    out: str | None = typer.Option(None, help="导出 JSON 路径"),
    dry_run: bool = typer.Option(False, help="预演，不写库"),
    on_duplicate: str = typer.Option("skip", help="重复策略：skip/update"),
) -> None:
    """Stage 5：标准 JSON 导出 / MySQL 幂等写入 / /ai/batchSave 接口。"""
    settings = _settings(work_dir)
    out_dir = settings.work_dir / book
    grade_file = out_dir / f"04_{grade}.json"
    cards = load_grade_json(grade_file, audit_status="0" if grade == "review" else "1")
    result = run_stage5(cards, target=target, out_path=out, dry_run=dry_run,
                        on_duplicate=on_duplicate, settings=settings)
    _echo_result("Stage 5 入库完成", result)


@app.command("run-all")
def run_all(
    source: str = typer.Argument(..., help="源文件路径"),
    work_dir: str | None = typer.Option(None, help="运行时工作目录"),
    book: str | None = typer.Option(None, help="书籍 slug"),
    from_stage: str = typer.Option("parse", help="起始阶段：parse/chunk/extract/validate/import"),
    to_stage: str = typer.Option("import", help="结束阶段"),
    parser: str = typer.Option("auto", help="Stage 1 解析后端"),
    syllabus: str | None = typer.Option(None, help="考纲 JSON"),
    enable_judge: bool = typer.Option(False, help="启用 LLM Judge"),
    target: str = typer.Option("json", help="Stage 5 目标"),
    dry_run: bool = typer.Option(True, help="Stage 5 默认预演"),
    force: bool = typer.Option(False, help="强制重跑所有阶段"),
) -> None:
    """串联 Stage 1~5，支持 --from-stage / --to-stage / --force。"""
    settings = _settings(work_dir)
    slug = book or Path(source).stem
    if from_stage not in STAGES or to_stage not in STAGES:
        raise typer.BadParameter(f"阶段必须是 {STAGES} 之一")
    start, end = STAGES.index(from_stage), STAGES.index(to_stage)
    if start > end:
        raise typer.BadParameter("--from-stage 不能在 --to-stage 之后")
    results: dict[str, dict] = {}
    if start <= 0 <= end:
        results["parse"] = parse_book(source, settings.work_dir, parser=parser, book_title=slug,
                                      force=force, settings=settings)
    if start <= 1 <= end:
        results["chunk"] = run_stage2(settings.work_dir, slug, force=force, settings=settings)
    if start <= 2 <= end:
        results["extract"] = run_stage3(settings.work_dir, slug, syllabus_path=syllabus,
                                        force=force, settings=settings)
    if start <= 3 <= end:
        results["validate"] = run_stage4(settings.work_dir, slug, enable_judge=enable_judge, settings=settings)
    if start <= 4 <= end:
        grade_file = settings.work_dir / slug / "04_passed.json"
        cards = load_grade_json(grade_file, "1")
        results["import"] = run_stage5(cards, target=target, dry_run=dry_run, settings=settings)
    _echo_result("run-all 完成", results)


@app.command("clean-json")
def clean_json_cmd(
    input_path: str = typer.Argument(..., help="存量脏 JSON 路径"),
    out: str = typer.Option(..., help="清洗后 JSON 输出路径"),
    report: str | None = typer.Option(None, help="质检报告 Markdown 路径"),
    use_llm: bool = typer.Option(False, help="对可修复脏卡调用 LLM 修复"),
) -> None:
    """存量脏 JSON 清洗：规则过滤 → 可选 LLM 修复 → 去重与质检报告。"""
    settings = _settings(None)
    client: LLMClient | None = None
    if use_llm:
        client = LLMClient(settings.llm, model=settings.llm.model_extract)
    result = clean_json(input_path, out, report_path=report, use_llm=use_llm,
                        client=client, settings=settings)
    _echo_result("clean-json 清洗完成", result)


@app.command("doctor")
def doctor() -> None:
    """打印配置摘要（密钥与数据库密码掩码）。"""
    settings = Settings.load()
    _echo_result("配置摘要", settings.masked_summary())


if __name__ == "__main__":
    app()
