# 书籍与教材知识点抽取及数据清洗流水线设计方案

> **日期**：2026-11-27  
> **适用项目**：`card_learn`（408 计算机考研 / 308 护理综合等多学科知识点闪卡学习系统）  
> **实施目录**：`scripts/`（原历史脚本已归档至 `scripts/backup_20261127/`）

---

## 1. 背景与现状问题诊断

在 `card_learn` 项目中，核心数据资产是结构化的知识点闪卡（对应后端实体 `BizCard` 及数据库表 `biz_card`、`biz_tag`、`biz_card_tag`）。

通过对比项目中已有的两类卡片数据——高质量的 `sql/json/cn/network_第一章_概述.json` 与早期抽取的 `sql/json/308/nursing_knowledge_points_clean.json`，可以定位之前“直接丢给 AI 清洗/抽卡”效果不佳的四大根因：

| 问题维度 | 历史脏数据表现（以 `308` 数据为例） | 根本原因 |
| :--- | :--- | :--- |
| **1. 源头 OCR/解析极脏** | 正文充斥乱码（`Ei Bo HF...`、`~ RF "SPER AAA...`）、错别字（`水钠注留`、`粉红色泡沫羔`、`叶塞米`）、表格扁平化错位、双栏跨栏拼接错乱 | 扫描版 PDF 使用传统 OCR 或简单文本提取，缺乏版面分析（Layout Analysis），Garbage in, garbage out |
| **2. 上下文丢失与张冠李戴** | 左/右心衰竭临床表现被标成“高血压的临床表现”；NYHA 心功能分级被标成“肝硬化的临床表现”；大量泛化提问（“疾病的护理措施是什么？”） | 切块时丢弃了书籍目录树与章节标题层级，模型不知道当前段落归属哪个主体 |
| **3. 非正文噪声未前置过滤** | 书的前言、备考规划、教辅 APP 广告、`【真题举例】`、院校标注直接被抽成知识点卡片 | 未在制卡前按结构/规则剥离非考点内容 |
| **4. 单步 Prompt 过载** | 大段照搬原文、同一段触发多次关键词导致连续生成 3~4 张高度重复的卡片、缺乏排版与重点提炼 | 一次性要求模型同时完成“OCR 纠错 + 去噪 + 切分 + 出题 + 排版”，任务耦合过重 |

**高质量目标卡片的特征（对标 `network_第一章_概述.json`）**：
- **原子性**：一卡一考点，反面控制在 50~300 字，提炼结构化要点而非粘贴原文。
- **自包含提问**：正面问题必须包含完整主语与限定范围（如“左心衰竭的典型临床表现有哪些？”而非“疾病的临床表现是什么？”）。
- **结构化渲染**：支持 Markdown 分级列表、加粗关键词、对比类用 Markdown 表格、数学/计算机公式使用标准 `$...$` / `$$...$$` LaTeX（兼容管理后台、小程序 `mp-html` 及原生端）。
- **元数据完整**：准确关联 `subject_id`、`difficulty_level`（1~5）及 `tags`（章节名/高频考点等）。

---

## 2. 总体架构与目录规划

### 2.1 五阶段离线流水线架构

将“整本书 → 闪卡入库”拆解为 **5 个解耦、可断点续传、可独立重跑** 的离线处理阶段：

```text
[原始书籍: PDF(扫描/文字) / EPUB / Markdown / 历史脏JSON]
        │
        ▼
┌──────────────────────────────────────────────────────────┐
│ Stage 1: 文档解析层 (stage1_parse.py)                     │
│  • EPUB/MD 直接转规范 Markdown                            │
│  • 文字 PDF 用 PyMuPDF/MarkItDown 提取                    │
│  • 扫描/复杂排版 PDF 用 MinerU 或 VLM(按页转图) 还原版面   │
└──────────────────────────────────────────────────────────┘
        │  产出: 01_parsed.md + 01_pages.jsonl
        ▼
┌──────────────────────────────────────────────────────────┐
│ Stage 2: 噪声过滤与目录树切分 (stage2_chunk.py)            │
│  • 剥离前言/目录/广告/参考文献/真题例题块                  │
│  • 按 Markdown 标题树 (#/##/###) 语义切块                 │
│  • 为每个 Chunk 注入 [章节路径] 面包屑元数据               │
└──────────────────────────────────────────────────────────┘
        │  产出: 02_chunks.jsonl
        ▼
┌──────────────────────────────────────────────────────────┐
│ Stage 3: 两阶段 AI 知识点抽取 (stage3_extract.py)         │
│  • Pass 1: 抽取本节「原子考点清单」(防漏点、防重复)        │
│  • Pass 2: 逐点生成结构化闪卡 (JSON Schema + Few-Shot)    │
│  • 扩展模式: 支持「考纲/目录树驱动 + 原文检索」            │
└──────────────────────────────────────────────────────────┘
        │  产出: 03_outlines.jsonl + 03_raw_cards.jsonl
        ▼
┌──────────────────────────────────────────────────────────┐
│ Stage 4: 自动化质检与语义去重 (stage4_validate.py)        │
│  • 硬规则校验: 乱码率 / 缺主语 / 长度 / LaTeX与表格语法    │
│  • 去重引擎: 规范化文本去重 + Embedding/TF-IDF 语义聚类    │
│  • LLM-as-a-Judge: 对照原文忠实度与质量打分 (1~5分)        │
└──────────────────────────────────────────────────────────┘
        │  产出: 04_passed.json / 04_review.json / 04_rejected.json / qa_report.md
        ▼
┌──────────────────────────────────────────────────────────┐
│ Stage 5: 入库与审核流对接 (stage5_import.py)              │
│  • 导出标准 JSON (兼容 sql/json/all/*.json)               │
│  • 幂等写入 MySQL (biz_card / biz_tag / biz_card_tag)     │
│  • 高分卡按策略入库，存疑卡以 audit_status='0' 进后台审批  │
└──────────────────────────────────────────────────────────┘
```

### 2.2 `scripts/` 目录规划

原有历史脚本已统一迁移至 `scripts/backup_20261127/`，新的数据清洗与书籍抽取脚本统一组织在 `scripts/` 下：

```text
scripts/
├── backup_20261127/               # 历史脚本日期备份（已迁移）
├── pipeline_cli.py                # 统一命令行入口（支持 run-all / 单阶段重跑 / clean-json）
├── requirements.txt               # Python 依赖清单
├── .env.example                   # 脚本专用环境变量模板（API Key / 模型 / DB 配置）
├── README.md                      # 使用说明与常见场景命令示例
├── book_pipeline/                 # 核心流水线包
│   ├── __init__.py
│   ├── config.py                  # 配置加载与模型/并发/阈值参数
│   ├── schemas.py                 # Pydantic 数据模型（Chunk / Outline / Card / QAResult）
│   ├── llm_client.py              # OpenAI 兼容异步客户端（限流、重试、JSON Schema、Token统计）
│   ├── prompts/                   # 提示词模板目录（与代码解耦，便于迭代调优）
│   │   ├── vlm_page_to_md.txt     # 扫描页转纯净 Markdown 提示词
│   │   ├── pass1_outline.txt      # 阶段 3.1：原子考点清单抽取提示词
│   │   ├── pass2_cards.txt        # 阶段 3.2：结构化闪卡生成提示词（含 Few-Shot）
│   │   ├── judge_card.txt         # 阶段 4：LLM 质检打分提示词
│   │   └── repair_dirty_card.txt  # 存量脏 JSON（如 308）清洗修复提示词
│   ├── stage1_parse.py            # 阶段 1：多格式文档解析（PDF/EPUB/MD/VLM）
│   ├── stage2_chunk.py            # 阶段 2：噪声过滤与目录树切分
│   ├── stage3_extract.py          # 阶段 3：两阶段 AI 抽取（支持断点续传）
│   ├── stage4_validate.py         # 阶段 4：规则质检 + 语义去重 + LLM 打分
│   └── stage5_import.py           # 阶段 5：JSON 导出与 MySQL/API 幂等入库
├── work_dir/                      # 运行时中间产物目录（建议加入 .gitignore）
│   └── <book_slug>/               # 每本书独立工作目录，支持断点续传
└── tests/                         # 单元测试与回归测试
    ├── test_stage2_chunk.py
    ├── test_stage4_validate.py    # 含针对 308 脏数据的拦截回归测试
    └── test_schemas.py
```

---

## 3. 五阶段详细设计

### 3.1 Stage 1：文档解析层（`stage1_parse.py`）

根据源文件类型自动路由解析器，目标是将任意教材还原为**保留标题层级、表格结构、LaTeX 公式且无跨栏错乱**的纯净 Markdown：

1. **Markdown / TXT**：直接规范化编码（UTF-8）与换行符。
2. **EPUB**：使用 `ebooklib` + `BeautifulSoup` + `markdownify` 解析章节 HTML，天然保留目录树（TOC）与标题层级。
3. **文字版 PDF**：先抽样检测文字层质量（乱码率 < 2% 且无明显双栏拼接错乱），使用 `PyMuPDF (fitz)` / `pymupdf4llm` 提取 Markdown。
4. **扫描版 / 复杂排版 PDF（核心难点）**：提供两种可切换后端：
   - **本地开源版面恢复模式（`--parser mineru`）**：调用 MinerU (`magic-pdf`) 进行版面分析、表格识别、公式转 LaTeX，适合大批量零 API 成本处理。
   - **视觉大模型模式（`--parser vlm`）**：通过 `PyMuPDF` 将 PDF 按页渲染为高分辨率 PNG（DPI 150~200），并发调用多模态模型（如 `Qwen-VL` / `Gemini` / 支持视觉的 OpenAI 兼容接口）逐页转录为 Markdown。提示词明确要求：
     - 严格按阅读顺序（先左栏后右栏）转录；
     - 表格还原为标准 Markdown 表格；
     - 公式还原为 LaTeX（`$...$` / `$$...$$`）；
     - 自动忽略页眉、页脚、页码、水印、二维码与教辅广告。

**输出产物**：`01_parsed.md`（合并后的完整 Markdown）及 `01_pages.jsonl`（每页原文与页码映射，支持按页断点续传）。

---

### 3.2 Stage 2：噪声过滤与目录树切分（`stage2_chunk.py`）

1. **前置噪声过滤（可配置正则规则集）**：
   - **章节级过滤**：跳过标题匹配 `前言|序言|编写说明|备考指南|目录|参考文献|附录|后记` 的整节内容。
   - **块级/行内过滤**：可选剥离 `【真题举例】`、`【考题举例】`、`【例题】`、院校考频括号标注（如 `\[[^]]*大学[^]]*\]`）、教辅广告关键词行。
2. **按标题树切块 + 面包屑注入**：
   - 解析 Markdown 的 `# / ## / ### / ####` 层级栈，生成每个小节的唯一路径，例如：
     `内科护理学 > 第二章 循环系统疾病 > 第二节 心力衰竭 > 一、慢性心力衰竭 > (三) 临床表现`
   - 每个 Chunk 携带结构化字段：`chunk_id`、`book_title`、`subject_id`、`chapter_path`（列表与字符串）、`page_range`、`content`、`char_count`。
3. **超长小节二次切分**：
   - 若单个小节正文超过 `MAX_CHUNK_CHARS`（默认 `2500` 字），按段落边界切分，严禁在 Markdown 表格或公式块中间切断；
   - 每个子块保留相同的 `chapter_path` 与前一块末尾 1~2 句上下文摘要（`overlap`），避免断章取义。

**输出产物**：`02_chunks.jsonl`。

---

### 3.3 Stage 3：两阶段 AI 知识点抽取（`stage3_extract.py`）

采用 **Two-Pass（先列大纲，再逐点制卡）** + **Structured Output（JSON Schema 强约束）**：

#### Pass 1：原子考点清单抽取（Outline Extraction）
- **输入**：`chapter_path` + `content`（单 Chunk）。
- **要求**：只识别本段中值得制作记忆闪卡的**独立原子考点**，不写详细答案。
- **输出 JSON**：
  ```json
  {
    "chunk_id": "ch02_sec02_003",
    "skip_reason": null,
    "knowledge_points": [
      {
        "point_id": "p1",
        "title": "左心衰竭的典型临床表现",
        "point_type": "临床表现",
        "importance": 5,
        "key_entities": ["肺循环淤血", "呼吸困难", "粉红色泡沫痰", "两肺底湿啰音"]
      },
      {
        "point_id": "p2",
        "title": "右心衰竭的典型临床表现",
        "point_type": "临床表现",
        "importance": 5,
        "key_entities": ["体循环淤血", "水肿", "颈静脉怒张", "肝颈静脉回流征阳性"]
      }
    ]
  }
  ```
- 若当前 Chunk 纯属过渡段/废话/广告，允许输出 `"skip_reason": "非考点内容"` 与空列表，从源头杜绝废卡。

#### Pass 2：逐点结构化制卡（Card Generation）
- **输入**：`chapter_path` + `content` + Pass 1 的 `knowledge_points` + Few-Shot 高质量示例（参考 `network_第一章_概述.json`）。
- **核心提示词约束**：
  1. **严格一一对应**：仅针对清单中的考点生成卡片，禁止发散编造原文不存在的事实。
  2. **自包含提问（`front_content`）**：必须结合 `chapter_path` 补全主语与限定条件，严禁出现“它”、“该病”、“上述方法”等模糊指代。
  3. **精炼结构化答案（`back_content`）**：控制在 50~350 字；多要点用加粗分级列表；对比类必须使用 Markdown 表格；公式使用 `$...$` / `$$...$$`；结合上下文修正残余 OCR 错别字。
  4. **难度与标签**：评估 `difficulty_level`（1=基础概念，3=中等应用/多要点，5=高频难点/易混计算），生成 2~4 个精准 `tags`（含一级章节名 + 考点类型）。
  5. **溯源字段**：保留 `source_chunk_id` 与 `chapter_path`，方便后续质检回溯原文。

#### 扩展模式：存量脏 JSON 清洗修复（`clean-json`）
针对项目中已有的 `sql/json/308/nursing_knowledge_points_clean.json` 这类历史脏数据，CLI 额外提供 `clean-json` 子命令：先过 Stage 4 规则过滤筛掉明显废卡/广告卡，再对有价值的脏卡调用 `repair_dirty_card.txt` 进行去噪、术语纠错、补全主语与 Markdown 重排，最后重跑去重与质检。

#### 进阶模式：考纲/目录树驱动（Syllabus-Driven）
对于 408 / 308 等有标准考纲的科目，支持传入 `syllabus.json`（考点树），先用 BM25/Embedding 从 `02_chunks.jsonl` 中检索与每个考点最相关的 Top-K 原文片段作为 Ground Truth，再喂给 Pass 2 生成卡片，确保知识体系完整、不遗漏考纲要求。

---

### 3.4 Stage 4：自动化质检与语义去重（`stage4_validate.py`）

入库前经过三道关卡，输出分档结果与可读质检报告：

#### 关卡 A：确定性硬规则校验（零成本、极速）
1. **乱码率检测**：统计非中文、非合法英文单词、非合法 Markdown/LaTeX 符号的异常字符或连续无意义大写字母片段占比，超过阈值（如 `> 5%`）直接判失败。
2. **问题质量检测**：
   - 正则拦截泛化/缺主语问题（如 `^(疾病|它|该|下列|其|这种).*?(是什么|有哪些)`）；
   - 长度检查（正面 `6 ~ 120` 字，反面 `20 ~ 1200` 字）。
3. **渲染语法校验**：
   - LaTeX 定界符配对检查（行内 `$` 数量为偶数，块级 `$$` 成对闭合，避免小程序 `mp-html` 与 iOS 渲染崩溃）；
   - Markdown 表格列数一致性检查；
   - 广告/非考点残余词检查（如 `扫码看视频`、`免费直播`、`APP下载`）。

#### 关卡 B：两级去重引擎
1. **精确/规范化去重**：去除标点、空白与全半角差异后对 `front_content` 做哈希去重。
2. **语义相似度去重**：
   - 优先支持调用 Embedding API（或本地 `sentence-transformers` / BGE 模型）计算 `front_content` 向量，余弦相似度 `>= 0.88` 归入同一簇；
   - 无 Embedding 环境时自动降级为 `TF-IDF + 字符 N-gram 余弦相似度`（零外部模型依赖，立即可用）；
   - 同簇内保留质量分更高、信息更完整的卡片（或触发一次 LLM 合并），并记录被合并卡片 ID 到质检报告。

#### 关卡 C：LLM-as-a-Judge 忠实度与质量抽检（可开关）
- 对通过硬规则的卡片，对照其 `source_chunk_id` 原文，由 Judge 模型按 4 个维度打分（1~5 分）：
  - **忠实度（Faithfulness）**：是否忠于原文，无医学/计算机专业事实幻觉；
  - **原子性与清晰度（Atomicity）**：是否聚焦单一考点，问题无歧义；
  - **排版可读性（Formatting）**：Markdown/表格/LaTeX 是否规范美观；
  - **背诵价值（Memorability）**：是否适合作为间隔重复闪卡。
- **分档策略**：
  - 综合分 `>= 4.0` 且无硬伤 → `04_passed.json`（高置信度）
  - 综合分 `3.0 ~ 3.9` 或触发软告警 → `04_review.json`（建议人工复核）
  - 综合分 `< 3.0` 或硬规则不通过 → `04_rejected.json`（记录详细 `reject_reasons`）

---

### 3.5 Stage 5：入库与审核流对接（`stage5_import.py`）

严格对齐后端 `BizCard`（`card-learn-boot/src/main/java/com/card/learn/entity/BizCard.java`）与数据库表结构：

| 字段 | 映射说明 |
| :--- | :--- |
| `subject_id` | 所属科目 ID（由命令行参数指定，或按章节/关键词映射） |
| `front_content` | 卡片正面（支持 Markdown/LaTeX） |
| `back_content` | 卡片反面（支持 Markdown/LaTeX） |
| `difficulty_level` | 难度系数 `1~5` |
| `audit_status` | 高置信度卡可配 `'1'`（已通过）或 `'0'`（待审批）；`04_review.json` 强制为 `'0'` 进入管理后台审批流 |
| `tags` | 写入 `biz_tag`（不存在则创建）并关联 `biz_card_tag` |

**安全与幂等保障**：
- 支持 `--dry-run` 预演模式（仅打印统计与 SQL/变更摘要，不写库）；
- 入库前按 `(subject_id, front_content)` 查重，已存在则跳过（或通过 `--on-duplicate update` 更新）；
- 支持两种输出模式：
  1. **导出标准 JSON**：生成可直接归档到 `sql/json/` 的干净 JSON 文件；
  2. **直接写入 MySQL / 调用后端 `/ai/batchSave` 接口**：支持批量事务提交。

---

## 4. 工程基础设施设计

1. **统一 OpenAI 兼容客户端（`llm_client.py`）**：
   - 使用标准 `openai` Python SDK（`AsyncOpenAI`），通过 `base_url` 与 `api_key` 无缝切换 **DeepSeek**、**通义千问（Qwen）**、**Gemini** 或本地 Ollama/vLLM；
   - 支持分角色模型配置：`LLM_MODEL_OUTLINE`、`LLM_MODEL_EXTRACT`、`LLM_MODEL_JUDGE`、`VLM_MODEL`、`EMBEDDING_MODEL`，实现质量与成本最优平衡；
   - 内置 `asyncio.Semaphore` 并发控制 + `tenacity` 指数退避重试 + JSON 解析失败自动修复重试（最多 2 次）；
   - 自动累计 Prompt/Completion Token 消耗并输出预估成本。
2. **断点续传与幂等性**：
   - 每个阶段均以 `JSONL` 追加写入，并记录已完成 `page_no` / `chunk_id`；
   - 任务中断后重新运行同一命令，自动跳过已完成条目，只处理未完成部分；使用 `--force` 可强制重跑指定阶段。
3. **配置隔离**：
   - 数据库连接、API Key 全部从 `scripts/.env`（或系统环境变量）读取，严禁硬编码密码或密钥。

---

## 5. 验收标准与测试计划

1. **单元测试（`pytest`）**：
   - `test_stage2_chunk.py`：验证标题树面包屑拼接、噪声剥离、超长段落不切断表格/公式。
   - `test_stage4_validate.py`：
     - 验证乱码检测、泛化问题拦截、未闭合 LaTeX 检测、去重合并；
     - **真实脏数据回归测试**：读取 `sql/json/308/nursing_knowledge_points_clean.json` 前 50 条样本，验证硬规则 + 去重能成功拦截其中的乱码卡、前言广告卡、重复卡与缺主语卡（拦截率应显著高且误杀率低，同时对 `sql/json/cn/network_第一章_概述.json` 的通过率应 `>= 95%`）。
2. **端到端冒烟测试**：
   - 使用 1 份小型示例 Markdown 教材跑通 `stage1 -> stage2 -> stage3(可mock或真实API) -> stage4 -> stage5(--dry-run)` 全流程，确认中间产物、`qa_report.md` 和最终 JSON 结构完全符合 `BizCard` 契约。
