# 知识点 JSON 数据集索引与质量报告（`sql/json/`）

> 已在 **v5.2** 实现 **408 全部 26 个章节 100% ≥ 15 张达标**（共 **401 张**唯一卡片），并在 **v5.3** 完成 308 护理综合数据严格清洗（**390 → 124 张**唯一高质量条目，剔除 91 条答案重复错配与 185 条 OCR 乱码，原始备份与报告见 `archive/308_raw_drafts/` 与 `archive/308_clean_report.json`）。

## 目录结构

| 路径 | 说明 | 唯一卡片数 |
| :--- | :--- | ---: |
| `all/cn_all.json` | 408 计算机网络合集（6 章，每章 ≥ 15 张） | 90 |
| `all/co_all.json` | 408 计算机组成原理合集（7 章，每章 ≥ 15 张） | 105 |
| `all/ds_all.json` | 408 数据结构合集（8 章，每章 ≥ 15 张，含 `id`） | 120 |
| `all/os_all.json` | 408 操作系统合集（5 章，每章 ≥ 15 张） | 86 |
| `all/nursing_all_clean.json` | 308 护理综合严格清洗权威版（零错配、零 OCR 乱码） | 124 |
| `cn/`、`co/`、`ds/`、`os/` | 408 分章节 JSON（与 `all/` 100% 一致） | 合计 401 |
| `archive/duplicate_merged/` | 早期与 `all/*_all.json` 重复的合并副本 | 4 份 |
| `archive/308_raw_drafts/` | 308 原始/重复/未清洗草稿（含 `nursing_all.json`） | 5 份 |
| `archive/legacy_imports/` | 早期 `import_cards.sql`、`import_data.py`、`import_to_mysql.py`、`import_json.md` | 4 份 |

## 质量门禁

```bash
python scripts/quality_gate.py json-data --min-per-chapter 15 --strict-content
```

检查规则：JSON 合法性、`front_content`/`back_content`/`difficulty_level`/`chapter`/`tags` 非空、无重复题干/答案、无 `U+FFFD` 乱码、无 OCR 噪声、LaTeX `$` 成对闭合，以及 408 每章最低卡片数守门。
