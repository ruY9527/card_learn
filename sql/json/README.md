# 知识点 JSON 数据集索引与质量分析（`sql/json/`）

## 目录结构

| 路径 | 说明 | 卡片数 |
| :--- | :--- | ---: |
| `all/cn_all.json` | 408 计算机网络合集（权威无重复） | 58 |
| `all/co_all.json` | 408 计算机组成原理合集（权威无重复） | 53 |
| `all/ds_all.json` | 408 数据结构合集（含 `chapter` / `tags` / `id`） | 76 |
| `all/os_all.json` | 408 操作系统合集（权威无重复） | 57 |
| `all/nursing_all_clean.json` | 308 护理综合清洗版（**仍含重复与缺失，详见下文**） | 260（仅 145 唯一） |
| `cn/`、`co/`、`ds/`、`os/` | 408 各学科分章节原始 JSON | 与 `all/` 完全一致 |
| `archive/duplicate_merged/` | 与 `all/*_all.json` SHA-256 完全一致的重复副本 | 4 份 |
| `archive/308_raw_drafts/` | 308 原始/重复/未清洗草稿（含 `nursing_all.json`） | 5 份 |
| `archive/legacy_imports/` | 早期 `import_cards.sql`、`import_data.py`、`import_to_mysql.py`、`import_json.md` | 4 份 |

---

## 数据完整性与质量分析（2026-12-27 实测）

### 1. 408 计算机四科（质量良好，共 244 张唯一卡片）
- **零空字段、零重复题干、零乱码（`U+FFFD`）、零未闭合 LaTeX（`$` 成对）**
- 各章文件并集与 `all/*_all.json` **100% 一致**（`only_ch = 0, only_all = 0`）
- **存在的不足**：
  1. **Schema 不一致**：仅 `ds` 含有 `chapter`、`tags`、`id` 字段；`cn`、`co`、`os` 缺少 `chapter` 和 `tags`。
  2. **`subject_id` 未映射**：四科所有条目的 `subject_id` 均硬编码为 `1`，入库时需按科目重写。
  3. **部分章节卡片数量偏少（建议后续补充）**：
     - 计算机组成原理：`第六章_总线`（3 张）、`第四章_指令系统`（5 张）、`第五章_CPU`（6 张）、`第三章_存储系统`（7 张）
     - 操作系统：`第五章_文件管理`（3 张）、`第四章_IO管理`（6 张）、`第三章_内存管理`（7 张）
     - 数据结构：`串`（5 张）
     - 计算机网络：`第六章_应用层`（5 张）

### 2. 308 护理综合（存在明显重复与散落缺失）
- **严重重复**：
  - `all/nursing_all_clean.json`：260 条中仅 **145 条唯一**（115 条重复），且有 2 条 `$` 数量为奇数
  - 归档的 `nursing_knowledge_points_clean.json`：545 条中仅 **84 条唯一**（461 条重复），12 条 `$` 数量为奇数
  - 归档的 `nursing_knowledge_points.json`：271 条中仅 **126 条唯一**（145 条重复）
- **跨文件缺失（无单一完整合集）**：
  - 归档的 `nursing_complete.json`（118 条唯一）中有 **67 条**不在 `all/nursing_all_clean.json` 中
  - 归档的 `nursing_final.json`（48 条唯一）中有 **30 条**不在 `all/nursing_all_clean.json` 中
- **其他问题**：`subject_id` 混杂了 `1` 与 `2`。

> 建议后续使用 `scripts/pipeline_cli.py clean-json` 对 308 全部源文件进行去重合并与 LaTeX 校验，并优先补齐 408 计组（总线/指令/CPU）与操作系统（文件管理/IO）高频考点。
