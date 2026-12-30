# 数据库最新基线与升级说明（v6.0 全学段底座）

## 1. 全新部署 / Docker 初始化
`sql/` 根目录现仅保留一份最新合并版全量脚本：

- **[`sql/card_learn_latest.sql`](card_learn_latest.sql)**：已按顺序合并 `dump-card_learn-202605211811.sql` 与 `V_fix_constraints_and_indexes.sql` ~ `V3.0_20261223_ai_tutor_and_ops.sql` 全部幂等迁移（`docker-compose.yml` 已直接挂载此文件）。

```bash
mysql -uroot -p card_learn < sql/card_learn_latest.sql
```

## 2. 存量库按版本增量升级
历史分片 SQL 已全部归档至 [`sql/archive/v1.5_to_v3.0_migrations/`](archive/v1.5_to_v3.0_migrations/)，如需单独补跑某版本迁移，按以下顺序执行：
1. `sql/archive/v1.5_to_v3.0_migrations/V_fix_constraints_and_indexes.sql`
2. `sql/archive/v1.5_to_v3.0_migrations/V1.5_20261215_ai_and_smart_review.sql`
3. `sql/archive/v1.5_to_v3.0_migrations/V1.6_20261215_deep_study_features.sql`
4. `sql/archive/v1.5_to_v3.0_migrations/V1.7_20261216_content_pipeline_and_transfer.sql`
5. `sql/archive/v1.5_to_v3.0_migrations/V1.8_20261216_offline_sync.sql`
6. `sql/archive/v1.5_to_v3.0_migrations/V1.9_20261217_fsrs_and_roadmap.sql`
7. `sql/archive/v1.5_to_v3.0_migrations/V2.0_20261219_exam_graph_rag.sql`
8. `sql/archive/v1.5_to_v3.0_migrations/V2.1_20261219_community_growth.sql`
9. `sql/archive/v1.5_to_v3.0_migrations/V2.9_20261223_focus_session.sql`
10. `sql/archive/v1.5_to_v3.0_migrations/V3.0_20261223_ai_tutor_and_ops.sql`

> **v2.2 ~ v2.8、v3.1 ~ v5.5**：无新增数据库表或字段迁移。
> **v6.0 存量库增量迁移**：执行 `sql/migrations/V6.0_20261229_multi_stage_support.sql`（幂等，自动为 `biz_major` 新增 `stage_code` / `stage_name` / `sort_order` 并初始化示范学段方向）。
> **v6.7 存量库增量迁移**：执行 `sql/migrations/V6.7_20261229_card_resources.sql`（幂等，新增卡片扩展资料表 `biz_card_resource`，支持文章/视频 URL、空降时间戳、摘要与死链巡检）。
> **v6.8 存量库增量迁移**：执行 `sql/migrations/V6.8_20261230_admin_governance_and_learn_config.sql`（幂等，扩容 `sys_config.config_value` 为 `TEXT` 并补齐 10 个管理后台菜单及角色授权；后端启动器 `AdminMenuAndConfigInitializer` 亦提供自动兜底）。
> **v7.0 存量库增量迁移**：执行 `sql/migrations/V7.0_20261230_multi_model_ai_and_discussion.sql`（幂等，新增 `biz_ai_model_profile`、`biz_ai_discussion_session`、`biz_ai_discussion_message`，并为 `biz_ai_tutor_session` 与 `biz_ai_usage_log` 增量加列；后端启动器 `AiV7SchemaInitializer` 亦自动兜底并无缝迁移旧版单模型 `ai.*` 配置）。

## 3. 上线后验证
```bash
python scripts/quality_gate.py smoke --base-url http://127.0.0.1:8080
```
