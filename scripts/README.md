# `scripts/` 工具与流水线说明

## 统一质量门禁脚本（新增）

`scripts/quality_gate.py`（纯标准库、跨平台、零硬编码路径）已整合原分散的静态门禁与冒烟检查脚本：

```bash
python scripts/quality_gate.py                     # 运行全部静态门禁
python scripts/quality_gate.py jdk8 mini-ui        # 仅运行指定项
python scripts/quality_gate.py all --json          # JSON 输出（适合 CI）
python scripts/quality_gate.py smoke --base-url http://127.0.0.1:8080
```

子命令：`jdk8`、`mini-ui`、`api-parity`、`module-boundary`、`select-star`、`mojibake`、`ops-integrity`、`smoke`。

历史重构脚本、诊断脚本、已合并的旧检查脚本及临时扫描报告均已归档至 [`scripts/archive/`](archive/README.md)。

> 注：`.github/workflows/ci.yml` 已切换为调用 `python scripts/quality_gate.py jdk8 mini-ui`，原 `check_jdk8.py` 与 `verify_mini_ui.py` 也已归档至 `scripts/archive/legacy_checks/`。

---

## 书籍与教材知识点抽取及数据清洗流水线（5 阶段离线 Pipeline）

按 `plan/2026-11-27_book_knowledge_extraction_pipeline.md` 实现，将「整本书 → 闪卡入库」拆成 5 个可断点续传、可独立重跑的离线阶段。所有输入只来自本地源文件或历史 JSON，不修改 `card-learn-boot/` 业务代码。

## 目录结构

```text
scripts/
├── pipeline_cli.py          # 统一 CLI（parse/chunk/extract/validate/import/run-all/clean-json）
├── requirements.txt         # 依赖（核心必填 + 可选解析/向量）
├── .env.example             # 环境变量模板（复制为 .env 后填写）
├── book_pipeline/           # 核心包
│   ├── config.py            # .env + 环境变量配置加载（密钥零硬编码）
│   ├── schemas.py           # Pydantic v2 数据契约（PageRecord/TextChunk/FlashCard/...）
│   ├── llm_client.py        # AsyncOpenAI 兼容客户端（限流/重试/JSON纠错/Token统计）
│   ├── prompts/             # 5 个独立提示词模板（含高质量 Few-Shot）
│   ├── stage1_parse.py ~ stage5_import.py
│   └── clean_json.py        # 存量脏 JSON 清洗
├── work_dir/<book_slug>/    # 每本书独立工作目录（中间产物，建议 .gitignore）
└── tests/                   # pytest 单元 / 回归 / E2E
```

## 安装

```bash
cd scripts
python -m venv .venv && source .venv/bin/activate      # Windows: .venv\Scripts\activate
pip install -r requirements.txt
cp .env.example .env                                   # 按实际情况填写 API Key 与 DB 密码

# 按需安装可选依赖：
pip install pymupdf                                    # 文字 PDF / VLM 按页渲染
pip install ebooklib beautifulsoup4 markdownify        # EPUB
pip install pymysql                                    # MySQL 直接写入
```

基础流程与全部测试**不需要** MinerU / GPU / Embedding 模型：语义去重在无 Embedding 时自动降级为 TF-IDF 字符 N-gram 余弦相似度。

## 环境变量说明

见 `.env.example`。要点：

| 变量 | 用途 |
| :--- | :--- |
| `LLM_BASE_URL` / `LLM_API_KEY` | OpenAI 兼容服务（DeepSeek / Qwen / Gemini / Ollama / vLLM） |
| `LLM_MODEL_OUTLINE` / `LLM_MODEL_EXTRACT` / `LLM_MODEL_JUDGE` | 分角色文本模型 |
| `VLM_MODEL` | 扫描版 PDF 按页转 Markdown 的多模态模型 |
| `EMBEDDING_MODEL` | 留空则语义去重用 TF-IDF 降级 |
| `LLM_CONCURRENCY` / `LLM_MAX_RETRIES` | 并发信号量与指数退避重试 |
| `MAX_CHUNK_CHARS` / `SEMANTIC_DEDUP_THRESHOLD` / `GARBAGE_CHAR_THRESHOLD` | 切块与质检阈值 |
| `DB_*` | MySQL 连接配置，密码只在 `.env` 中填写，代码零硬编码 |
| `BATCH_SAVE_URL` | 后端 `/ai/batchSave` 接口地址 |

## 常见场景完整命令示例

```bash
# 1) 端到端跑一本书（默认 Stage 5 只预演，不写库）
python pipeline_cli.py run-all ../sources/network.pdf --book network --parser text

# 2) 扫描版 PDF 用 VLM 按页转录（断点续传；中断后原命令重跑即可）
python pipeline_cli.py parse ../sources/nursing_scan.pdf --book nursing --parser vlm --dpi 200

# 3) 用 MinerU 本地版面恢复（零 API 成本，需已安装 magic-pdf）
python pipeline_cli.py parse ../sources/nursing_scan.pdf --book nursing --parser mineru

# 4) 单阶段重跑（force 忽略断点）
python pipeline_cli.py chunk --book nursing --force
python pipeline_cli.py extract --book nursing --syllabus ../syllabus/308.json
python pipeline_cli.py validate --book nursing --enable-judge

# 5) 从指定阶段续跑
python pipeline_cli.py run-all ../sources/network.pdf --book network \
    --from-stage extract --to-stage import --dry-run

# 6) 标准 JSON 导出 / 写 MySQL / 调后端接口
python pipeline_cli.py import --book network --target json --out ../sql/json/cn/network_pipeline.json
python pipeline_cli.py import --book network --target mysql --grade passed --on-duplicate skip
python pipeline_cli.py import --book network --target api --grade passed --dry-run

# 7) 存量脏 JSON 清洗（308 数据）：规则过滤；加 --use-llm 走 LLM 修复
python pipeline_cli.py clean-json ../sql/json/308/nursing_knowledge_points_clean.json \
    --out ../sql/json/308/nursing_cleaned.json --report ../sql/json/308/qa_report.md
python pipeline_cli.py clean-json ../sql/json/308/nursing_knowledge_points_clean.json \
    --out ../sql/json/308/nursing_cleaned.json --use-llm

# 8) 配置自检（密钥掩码）
python pipeline_cli.py doctor
```

## 中间产物

`work_dir/<book_slug>/` 下：

| 文件 | 阶段 |
| :--- | :--- |
| `01_pages.jsonl` / `01_parsed.md` | Stage 1 分页原文 / 合并 Markdown |
| `02_chunks.jsonl` | Stage 2 带 `[章节路径]` 面包屑的切块 |
| `03_outlines.jsonl` / `03_raw_cards.jsonl` | Stage 3 两阶段抽取（按 `chunk_id` 追加） |
| `04_passed.json` / `04_review.json` / `04_rejected.json` / `qa_report.md` | Stage 4 分档与质检报告 |

每阶段均以 JSONL 追加写入并记录 `page_no` / `chunk_id`，中断重跑自动跳过已完成条目；`--force` 强制重跑。

## 测试

```bash
cd scripts
pytest tests/ -v
```

覆盖：标题树面包屑与噪声剥离、表格/公式不被切断、乱码/泛化问题/LaTeX 未闭合/重复卡拦截、`network_第一章_概述.json` 好卡通过率 ≥ 95%、308 脏数据前 50 条拦截分类统计、Mock LLM 从 Stage 1 到 Stage 5（dry-run）的端到端流程与断点续传。
