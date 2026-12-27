# 数据库升级顺序清单（v1.5 → v3.0）

所有脚本均按**幂等**原则设计（`CREATE TABLE IF NOT EXISTS` / 存储过程检查列存在），请按以下顺序在 MySQL 8.0 执行：

## 存量库升级顺序
1. `sql/V_fix_constraints_and_indexes.sql`（若未执行）
2. `sql/V1.5_20261215_ai_and_smart_review.sql`
3. `sql/V1.6_20261215_deep_study_features.sql`
4. `sql/V1.7_20261216_content_pipeline_and_transfer.sql`
5. `sql/V1.8_20261216_offline_sync.sql`
6. `sql/V1.9_20261217_fsrs_and_roadmap.sql`
7. `sql/V2.0_20261219_exam_graph_rag.sql`
8. `sql/V2.1_20261219_community_growth.sql`
9. `sql/V2.9_20261223_focus_session.sql`（v2.9 新增 `biz_focus_session` 专注番茄钟会话表）
10. `sql/V3.0_20261223_ai_tutor_and_ops.sql`（v3.0 新增 `biz_ai_tutor_session` 私教会话表与 `biz_ai_tutor_message` 私教消息明细表）

> **v2.2 / v2.3 / v2.4 / v2.5 / v2.6 / v2.7 / v2.8**：无新增数据库表或字段迁移，升级应用包即可直接使用。

## 上线后验证
```bash
python scripts/quality_gate.py smoke --base-url http://127.0.0.1:8080
```
