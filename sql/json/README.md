# 知识点 JSON 数据集索引与质量报告（`sql/json/`）

> 已在 **v4.7** 完成 308 护理综合去重清洗合并、408 四科 Schema 统一（全部补齐 `chapter` / `tags`）及 9 个薄弱章节扩充，并由分章节文件重新确定性生成 `all/*_all.json`。

## 目录结构

| 路径 | 说明 | 唯一卡片数 |
| :--- | :--- | ---: |
| `all/cn_all.json` | 408 计算机网络合集（含 `chapter` / `tags`） | 65 |
| `all/co_all.json` | 408 计算机组成原理合集（含 `chapter` / `tags`） | 80 |
| `all/ds_all.json` | 408 数据结构合集（含 `chapter` / `tags` / `id`） | 83 |
| `all/os_all.json` | 408 操作系统合集（含 `chapter` / `tags`） | 77 |
| `all/nursing_all_clean.json` | 308 护理综合去重合并权威版（含 `chapter` / `tags`） | 390 |
| `cn/`、`co/`、`ds/`、`os/` | 408 分章节 JSON（与 `all/` 100% 一致） | 合计 305 |
| `archive/duplicate_merged/` | 早期与 `all/*_all.json` 重复的合并副本 | 4 份 |
| `archive/308_raw_drafts/` | 308 原始/重复/未清洗草稿（含 `nursing_all.json`） | 5 份 |
| `archive/legacy_imports/` | 早期 `import_cards.sql`、`import_data.py`、`import_to_mysql.py`、`import_json.md` | 4 份 |

## 质量门禁
现已接入统一门禁脚本：

```bash
python scripts/quality_gate.py json-data
```

检查规则：JSON 合法性、`front_content`/`back_content`/`difficulty_level`/`chapter`/`tags` 非空、无重复题干、无 `U+FFFD` 乱码、LaTeX `$` 成对闭合。
