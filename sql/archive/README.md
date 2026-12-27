# 历史 SQL 与迁移脚本归档索引（`sql/archive/`）

本目录集中归档已被新基线替代的历史全量 dump、早期 V1~V19 增量 SQL 及一次性 Python 迁移执行脚本。

- **当前权威基线 dump**：`sql/dump-card_learn-202605211811.sql`（被 `docker-compose.yml` 挂载初始化）
- **现行 v1.5 → v3.0 增量升级顺序**：见 [`sql/UPGRADE_CHECKLIST.md`](../UPGRADE_CHECKLIST.md)

## 归档目录一览

| 目录 | 说明 | 内容 |
| :--- | :--- | :--- |
| `dumps/` | 已被 `dump-card_learn-202605211811.sql` 替代的早期全量 SQL | `card_learn_20260505.sql`、`V1_20260422/` |
| `20260505/` | 2026-04 ~ 2026-05 早期 V2~V19 迁移脚本及模拟数据 | 原 `sql/20260505/` 全部文件 |
| `migration_runners/` | 早期一次性 Python 迁移执行脚本 | `run_migration.py`、`run_v11_migration.py`、`run_v17_migration.py`、`run_v18_migration.py`、`run_v19_migration.py` |
