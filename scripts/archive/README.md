# 历史脚本与报告归档索引（`scripts/archive/`）

本目录集中归档一次性重构脚本、历史诊断脚本、已合并的独立检查脚本及根目录下遗留的扫描报告。

日常质量检查、架构巡检和冒烟检查请统一使用新脚本：

```bash
python scripts/quality_gate.py            # 全部静态门禁
python scripts/quality_gate.py --help     # 查看子命令与参数
```

> 注：`.github/workflows/ci.yml` 已切换为调用 `python scripts/quality_gate.py jdk8 mini-ui`，原 `check_jdk8.py` 与 `verify_mini_ui.py` 已一并归档至 `legacy_checks/`。

## 归档目录一览

| 目录 | 说明 | 包含内容 |
| :--- | :--- | :--- |
| `legacy_checks/` | 已被 `scripts/quality_gate.py` 整合的独立检查脚本 | `check_jdk8.py`、`verify_mini_ui.py`、`check_api_parity.py`、`check_module_boundary.py`、`check_select_star.py`、`scan_mojibake.py`、`smoke_check.py`、`verify-architecture.ps1`、`verify-mini-ui.ps1` |
| `phase3_package_migration/` | Phase 3 包结构迁移一次性脚本 | `migrate-package.ps1`、`migrate_package.py` |
| `phase4_refactor/` | Phase 4 Entity→VO、魔法值枚举化、XML 清理及收尾检查脚本 | `dump_batch43.py`、`dump_entities.py`、`dump_entity_fields.py`、`find_entity_exposure.py`、`find_service_entity_returns.py`、`fix_controllers_43.py`、`fix_imports_43.py`、`gen_vo_43.py`、`fix_magic_values.py`、`fix_magic_values2.py`、`scan_magic_values.py`、`fix_select_star.py`、`phase4_xml_cleanup.py`、`final_check.py` |
| `mini_diagnostics/` | 微信小程序 UI 重构期间的一次性排查/修复脚本 | `check_pc.py`、`diag-mini.ps1`、`diag2.ps1`、`fix_mini_step4.py`、`scan_mini_emoji.py` |
| `backup_20261127/` | 2026-11-27 早期数据库/护理数据导入备份脚本 | `add_nursing_intro_cards.py`、`batch-fix.sh`、`execute_draft_sql.py`、`execute_sql.py`、`execute_update_fields_sql.py`、`import_nursing_308_json.py`、`init_database.py` |
| `reports/` | 此前散落在仓库根目录的临时扫描报告 | `corrupt_report.txt`、`mojibake_report.txt` |

## 新旧脚本对照表

| 旧脚本 | 新统一命令 |
| :--- | :--- |
| `check_jdk8.py` | `python scripts/quality_gate.py jdk8` |
| `verify_mini_ui.py` / `verify-mini-ui.ps1` | `python scripts/quality_gate.py mini-ui` |
| `check_api_parity.py` | `python scripts/quality_gate.py api-parity` |
| `check_module_boundary.py` | `python scripts/quality_gate.py module-boundary` |
| `check_select_star.py` | `python scripts/quality_gate.py select-star` |
| `scan_mojibake.py` | `python scripts/quality_gate.py mojibake` |
| `final_check.py`（检查部分） | `python scripts/quality_gate.py ops-integrity` |
| `smoke_check.py` | `python scripts/quality_gate.py smoke --base-url http://127.0.0.1:8080` |
