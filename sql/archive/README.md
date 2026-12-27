# 历史 SQL 与迁移脚本归档索引（`sql/archive/`）

`sql/` 根目录现仅保留唯一最新合并版全量脚本：**`sql/card_learn_latest.sql`**（v3.0 基线，`docker-compose.yml` 已挂载）。其余所有历史全量 dump、分版本增量迁移及早期 Python 迁移脚本均归档在此。

## 归档目录一览

| 目录 | 说明 | 内容 |
| :--- | :--- | :--- |
| `dumps/` | 历史全量 SQL dump（已合并进 `card_learn_latest.sql`） | `dump-card_learn-202605211811.sql`、`card_learn_20260505.sql`、`V1_20260422/` |
| `v1.5_to_v3.0_migrations/` | 已合并进 `card_learn_latest.sql` 的 v1.5 ~ v3.0 分版本幂等迁移 | `V_fix_constraints_and_indexes.sql`、`V1.5_*.sql` ~ `V3.0_*.sql`（共 10 份） |
| `20260505/` | 2026-04 ~ 2026-05 早期 V2~V19 迁移脚本及模拟数据 | 原 `sql/20260505/` 全部 28 份文件 |
| `migration_runners/` | 早期一次性 Python 迁移执行脚本 | `run_migration.py`、`run_v11_migration.py`、`run_v17_migration.py`、`run_v18_migration.py`、`run_v19_migration.py` |
