# Card Learn 完整版本历史归档（v1.0 → v4.6）

> 本文档从根目录 `README.md` 归档迁移而来，完整保留各版本迭代明细。产品介绍与当前架构概览请见 [`README.md`](../README.md)，各版本规划文档见 [`plan/README.md`](../plan/README.md)。

## 版本概览

| 版本阶段 | 日期 | 核心主题 |
| :--- | :--- | :--- |
| **v6.6** | 2026-12-29 | Web 剩余 7 个核心学习组件/视图暗色与窄屏清零、三原生端接入 `learningStages()`、`README.md` 与官网基线刷新至 `v6.6` |
| **v6.5** | 2026-12-29 | Web 核心页暗色模式全面对齐、番茄钟标题倒计时/Web Audio 提示音/学段时长预设、卡组 Zen Mode 与续学记忆、听背倍速记忆、重页窄屏响应式 & 单测扩至 28 项 |
| **v6.4** | 2026-12-29 | 小程序首页学段切换栏 UI 落地、AI 私教全链路动态 `stageCode` 透传（零 DB 迁移）、Web 战报文案动态化与官网刷新至 `v6.4` |
| **v6.3** | 2026-12-29 | A4 打印讲义自定义封面与预计页数、统计页学段概览卡片、`Ctrl+K` 命令面板学段切换与 25m 专注、后台示范卡包导入引导 |
| **v6.2** | 2026-12-29 | Web 全学段工作台焕新：门户页学段切换预览与统计更新、学习首页 `StageSwitcherBar`、续学恢复条、刷卡 Zen Mode（`F`/`Esc`）与单测扩至 23 项 |
| **v6.1** | 2026-12-29 | 补齐 `CERT`/`GENERAL` 示范卡包实现六大学段满贯、`import_json_cli` 支持跨学段导入、全端学段 API 对齐、Web 零 `Circular chunk` 告警 & 官网 SEO |
| **v6.0** | 2026-12-29 | 全学段学习平台底座（初中/高中/大学/考研/考证/通用）：`biz_major` 学段字段与增量迁移、`/miniprogram/stages`、AI 分学段 Prompt、Web/小程序筛选与 4 份示范卡包（60 张） |
| **v5.5** | 2026-12-29 | 308 存量 124 条错配归档清零并重建六科权威版（220 张）、Web Sass 降噪与单测扩至 12 项、原生 TODO 收口与 `V2Models` 拆分 |
| **v5.4** | 2026-12-29 | 全端 UI 接线清零（`ui-wiring` 24/24）、小程序 AI 特训闭环、308 数据重建（124→264）、Web 零依赖单测与 CI 集成 |
| **v5.3** | 2026-12-28 | 308 护理数据集 OCR/错配清洗（390→124）、`json-data --strict-content` 门禁、移动端与小程序 API 契约冲刺 89/90（98.9%） |
| **v5.2** | 2026-12-28 | 408 全 26 章升级至 ≥15 张/章（401 张）、`api-parity` 全目录扫描修正、Web 文件上传预览表 & 小程序文本导入入口 |
| **v5.1** | 2026-12-28 | 卡组文本一键入库（`import-text`）、`import_json_cli --diff/--check-schema`、Web API 100% 收口（90/90） |
| **ops** | 2026-12-28 | Shell 脚本加固与 LF 统一、Dockerfile 升至 JDK 17 + `exec java` 优雅停机、Logback `local` profile 与 CI shellcheck |
| **v5.0** | 2026-12-28 | 一键入库 CLI、卡组文本导入预演与 CI 数据质量守门 |
| **v4.9** | 2026-12-28 | AI 特训闭环、Web API 收口（>90%）与考前 30 分钟高危突击 |
| **v4.8** | 2026-12-28 | 408 全章节 ≥12 张达标、小程序模考成组闭环与 AI 薄弱标签特训 |
| **v4.7** | 2026-12-27 | 308/408 数据清洗补强、`json-data` 门禁与模考错题打包卡组 |
| **v4.6** | 2026-12-25 | 卡组硬骨头瘦身、专项快测直达、乱序重刷与小程序卡组闭环 |
| **v4.5** | 2026-12-25 | 卡组沉浸式刷卡与一键合并、速览抽屉及今日目标进度条 |
| **v4.4** | 2026-12-25 | 卡组 A4 打印讲义、后端红线最前排解压与纯逻辑单测 |
| **v4.3** | 2026-12-25 | 小程序收藏科目筛选、全仓 Vue 清零 >500 行、核心服务解压 |
| **v4.2** | 2026-12-25 | 错题/收藏 A4 打印自测讲义、AI 服务解压与跨端契约巡检 |
| **v4.1** | 2026-12-25 | 收藏夹 Markdown 导出、小程序收藏闭环与卡片管理页拆分 |
| **v4.0** | 2026-12-25 | 收藏夹一键打包卡组、临界文件解压与学习主页面拆分 |
| **v3.9** | 2026-12-25 | 错题一键打包专项卡组、登录页拆分及三原生端对齐 |
| **v3.8** | 2026-12-24 | 错题本批量清零与 Markdown 导出、收藏备注及门户页瘦身 |
| **v3.7** | 2026-12-24 | 模考放弃、成绩趋势图、三原生端续考对齐与试卷页拆分 |
| **v3.6** | 2026-12-24 | 模考断点续考、小程序统一搜索与学习首页瘦身 |
| **v3.5** | 2026-12-24 | 全局统一搜索、A4 考前打印讲义与全端契约对齐 |
| **v3.4** | 2026-12-24 | 薄弱标签诊断、Obsidian 双向增量同步与快捷键效率 |
| **v3.3** | 2026-12-24 | 每日备考晨报、多维动态筛卡与 PWA Service Worker 离线增强 |
| **v3.2** | 2026-12-24 | 多考期切换、RFC 5545 日历导出、错题周报与 Web 暗色模式 |
| **v3.1** | 2026-12-24 | 真题试卷批量导入导出、命令面板与生产限流加固 |
| **v3.0** | 2026-12-23 | 多轮 AI 苏格拉底私教、实时自习室与运营可观测总览 |
| **v2.9** | 2026-12-23 | 专注番茄钟、备考就绪度指数与阶段战报 |
| **v2.8** | 2026-12-23 | AI 简答真实批改、记忆资产备份恢复与拍题制卡桥接 |
| **v2.7** | 2026-12-23 | 三原生端齐平（iOS / Android / 鸿蒙 NEXT）与小程序收口 |
| **v2.6** | 2026-12-23 | 管理后台闭环、小程序入口打通与 FSRS 交互深化 |
| **v2.5** | 2026-12-20 | 体验打通与发布级工程门禁 |
| **v2.4** | 2026-12-19 | 全栈架构瘦身与巨石拆分 |
| **v2.3** | 2026-12-19 | 考前高危遗忘预测与速查讲义导出 |
| **v2.2** | 2026-12-19 | AI 简答批改、语义图谱联动与语音听背 |
| **v2.1** | 2026-12-19 | 社区共享生态与留存增长 |
| **v2.0** | 2026-12-19 | 真题模考、知识图谱与 RAG 伴学增强 |
| **v1.9** | 2026-12-17 | FSRS-4.5 下一代记忆算法与自适应备考路线图 |
| **v1.8** | 2026-12-16 | 全端齐平与离线增量同步 |
| **v1.7** | 2026-12-16 | 多学科内容生产与导入导出闭环 |
| **v1.6** | 2026-12-15 | 章节树、挖空卡、收藏/错题/卡组与冲刺快测 |
| **v1.5** | 2026-12-15 | AI 伴学、智能制卡、智能复习引擎与多通道提醒 |
| **v1.4** | 2026-05-25 | Android 与鸿蒙 NEXT 原生客户端完整上线 |
| **v1.3** | 2026-05-06 | 激励系统、学习报告与邮箱注册登录 |
| **v1.2** | 2026-05-05 | 评论点赞/踩、回复与笔记管理优化 |
| **v1.1** | 2026-05-04 | SM-2 学习完善、统计增强与卡片审批 |
| **v1.0** | 2026-04 | 初始版本（Spring Boot + Vue 3 + Uni-app + iOS） |

---

## 详细版本记录

### v6.0 (2026-12-29)
- **全学段数据库底座与后端 API**：新增幂等迁移 `sql/migrations/V6.0_20261229_multi_stage_support.sql` 并同步 `sql/card_learn_latest.sql`，为 `biz_major` 增加 `stage_code`/`stage_name`/`sort_order`；新增 `LearningStage` 枚举（`MIDDLE`/`HIGH`/`COLLEGE`/`POSTGRAD`/`CERT`/`GENERAL`）、`LearningStageVO`、`GET /miniprogram/stages` 及 `GET /miniprogram/majors?stageCode=...`（100% 向后兼容）。
- **AI 私教分学段自适应 Prompt**：`TutorContextBuilder` 新增 `buildStageInstruction(String stageCode)`，并附 `LearningStageTest` 与 `StageTutorPromptTest` 单元测试。
- **Web & 小程序多学段能力**：Web 新增 `card-ui/src/utils/learningStage.ts`、`card-ui/tests/learningStage.test.mjs`、`getLearningStages` / `getMajorList(stageCode?)` 并刷新 `index.html` 全学段标题；小程序 `utils/request.js` 同步新增 `getLearningStages` 与 `getMajorList(stageCode)`。
- **首批跨学段示范数据集**：在 `sql/json/stages/` 下新增 `middle_core.json`、`high_stem.json`、`college_cet.json`、`college_math.json`（各 15 张，共 60 张唯一高质量卡片）。

### v5.5 (2026-12-29)
- **308 护理数据集存量错配清零与六科重构**：将存量 124 条存在题干/答案张冠李戴隐患的 `护理综合核心考点` 归档至 `sql/json/archive/308_raw_drafts/nursing_legacy_124_pre_v55.json`；新增妇产科（25）、儿科（25）、内科（+10）、外科（+10）、护理学导论（+5）、基础护理学（+5）共 80 张权威卡片，建成 **220 张**六科全覆盖、零错配权威版 `nursing_all_clean.json`（全库 31 文件共 **1022 条**通过 `--strict-content`）。
- **Web 构建降噪与单测扩容**：`card-ui/vite.config.ts` 启用 Sass `modern-compiler` 消除 `legacy-js-api` 弃用告警；`card-ui/tests/utils.test.mjs` 扩充至 **12 个**测试用例（覆盖 `flattenTree`、`getDifficultyTagType`、`hasCloze`、`escapeInline` 边界）。
- **原生端 TODO 收口 & `V2Models` 拆分**：核验清理 iOS 3 处 `TODO(审计)` 并转为明确 `NOTE` 决策记录；Android `StatsScreen.kt` / `CardDetailScreenWrapper.kt` 为占位点击补上清晰 `Toast` 提示；将 `V2ApiService.kt`（1118→527 行）与 `V2ApiService.ets`（1049→518 行）的 VO 模型分别拆出至 `V2Models.kt` 与 `V2Models.ets`（100% 兼容原有调用）。

### v5.4 (2026-12-29)
- **小程序 AI 特训闭环**：`pages/search/search.js` 点击薄弱标签支持选择「搜索相关内容」或「AI 私教特训」；`pages/tutor/tutor.*` 支持 `weakTag` 参数并自动预填苏格拉底诊断引导语。
- **三原生端端到端 UI 接线（24/24）**：iOS（`ExamView.swift` / `StatsView.swift`）、Android（`ExamScreen.kt` / `DeckQuickToolsSection.kt` / `StatsScreen.kt`）、鸿蒙 NEXT（`ExamPage.ets` / `DeckQuickToolsCard.ets` / `StatsPage.ets`）全面接通 `createDeckFromExamAttempt`、`weakTags`、`pruneMasteredFromDeck`、`mergeDecks`、`previewDeckImport` 与 `importDeckText`。
- **308 护理数据集结构化重建**：在零重复、零 OCR 噪声前提下新增 140 张核心考点卡片（涵盖护理学导论 25 / 基础护理学 40 / 内科护理学 40 / 外科护理学 35），`sql/json/all/nursing_all_clean.json` 由 124 张扩充至 **264 张**（全库 31 文件共 **1066 条**通过 `--strict-content`）。
- **Web 零依赖单测 & CI 门禁**：新增 `card-ui/tests/utils.test.mjs`（基于 `node --test` + Vite 内置 `esbuild`）覆盖 `flattenTree`、`getDifficultyTagType`、`hasCloze`，接入 `card-ui/package.json` `test:run` 与 `.github/workflows/ci.yml`。
- **`ui-wiring` 诊断门禁 & 文档归档**：`scripts/quality_gate.py` 新增只读报告检查 `ui-wiring`（并附 `scripts/tests/test_ui_wiring.py`），归档 `v5.3` 规划至 `plan/archive/v5.3/`，刷新 `sql/UPGRADE_CHECKLIST.md`。

### v5.0 (2026-12-28)
- **`sql/json/` 一键预演与幂等导入 CLI**：新增纯标准库 `scripts/import_json_cli.py`（支持 `--subject cn|co|ds|os|308|all`、`--dry-run` 预览与 `--target sql --out` 生成幂等 `INSERT ... SELECT ... WHERE NOT EXISTS` SQL）及 4 项 `pytest` 单测。
- **个人卡组文本导入预演**：复用 `CardFileParser`，新增 `POST /learning/deck/parse-preview`（JSON / Markdown / Anki TSV）、`DeckParsePreviewTest`（3 用例），Web `DeckTabPanel.vue` 接入「文本导入预演」弹窗，四端契约同步至 **`50/89`**。
- **CI 数据质量守门升级**：`.github/workflows/ci.yml` 监听 `sql/json/` 变更并执行 `quality_gate.py jdk8 mini-ui json-data --min-per-chapter 12`。

### v4.9 (2026-12-28)
- **AI 特训端到端体验闭环**：`views/learn/study/index.vue` 读取 `route.query.weakTag` 并展示特训提示条，支持一键打开 `AiCompanionDrawer` 或退出特训。
- **Web API 层收口**：在 `card-ui/src/api/deepStudy.ts` 集中补齐 `getAudioPlaylist`、`getSprintRiskReport`、`getSprintCheatSheet`、`getWeakTags`、`unifiedSearch`、`gradeExamEssay`，`web-all-api` 覆盖率跃升至 **`80/88 (90.9%)`**。
- **考前 30 分钟高危突击（Sprint × Focus）**：`ExamRiskPredictor.estimateSprintPackSize` 纯函数与单测；`/learn/sprint` 新增「一键 30 分钟高危突击」联动 `/learn/focus?minutes=30&mode=sprint`。

### v4.8 (2026-12-28)
- **408 全章节 ≥ 12 张达标收官**：补齐剩余 9 个低于 12 张的章节（计网物理层/传输层、计组 I/O、数据结构树/图/查找/线性表/排序/栈和队列），实现 **26/26 章节 100% ≥ 12 张**（408 合计 **333 张**，全库 `all/` 合计 **723 张**）；`quality_gate.py json-data` 新增 `--min-per-chapter` 守门参数。
- **小程序模考→卡组闭环**：`card-mini/pages/exam/exam.*` 接通「错题打包为专项卡组」并支持一键跳转卡组开刷。
- **AI 薄弱标签特训**：`TutorContextBuilder` 新增 `buildWeakTagStarterMessage` 纯函数与 4 项单测；Web `/learn/stats` 薄弱标签榜新增「AI 特训」入口。

### v4.7 (2026-12-27)
- **数据资产清洗与门禁升级**：308 护理综合合并去重产出 390 张唯一卡片；408 四科 Schema 统一并扩充 9 个薄弱章；`scripts/quality_gate.py` 新增 `json-data` 检查并升级 `api-parity` 为多文件聚合扫描。
- **模考错题一键打包专项卡组**：新增 `POST /learning/deck/from-exam/{attemptId}` 与 `DeckFromExamTest`（4 用例），Web 模考报告页接入按钮并完成小程序及三原生端契约对齐。

### v4.6 (2026-12-25)
- **卡组瘦身与专项快测直达**：新增 `POST /learning/deck/{deckId}/prune-mastered`（单事务移出已掌握关联，不删卡片本体）；Web `deck.vue` 支持「乱序」重刷与「只重刷不熟/模糊」；`quiz/index.vue` 支持 URL 参数自动回填与快捷键；新增 `HomeDeckProgressStrip.vue`；小程序 `pages/deck/deck.*` 接通「合并」「瘦身」。
- **基线与门禁**：路由基线 323 条，API 契约四端 `48/87`，268 个后端单测全绿。

### v4.5 (2026-12-25)
- **卡组合并、沉浸式刷卡与速览抽屉**：新增 `POST /learning/deck/{targetDeckId}/merge-from/{sourceDeckId}`；Web 新增 `/learn/study/deck/:deckId` 与 `CardQuickPreviewDrawer.vue`；新增 `TodayGoalProgressCard.vue` 展示到期复习压力、今日新卡与今日专注时长。

### v4.4 (2026-12-25)
- **卡组 A4 打印与红线解压**：完成考前高危 / 错题本 / 收藏夹 / 自定义卡组四合一 A4 打印讲义；拆解 `SysConfigController`、`BizPipelineJobServiceImpl`、`AiTutorServiceImpl`、`review/index.vue`、`card-audit/index.vue`。

### v4.3 (2026-12-25)
- **全仓 Vue 清零 >500 行与小程序收藏筛选**：拆解 `heatmap/index.vue`，全仓 `.vue` 文件均 ≤ 483 行；小程序 `mini-v2` 补齐 `deleteRoadmap`；抽出 `RoadmapAssembleSupport` 与 `LearningStatsCalculator`。

### v4.2 (2026-12-25)
- **错题/收藏 A4 打印讲义与跨端巡检**：新增 `/learn/wrong-book/print`；AI 临界服务解压；Web 学习首页与错题页瘦身；引入 `check_api_parity.py`（现已整合进 `scripts/quality_gate.py api-parity`）。

### v4.1 (2026-12-25)
- **收藏夹 Markdown 导出与小程序闭环**：新增 `GET /learning/favorite/export`；小程序接通收藏备注编辑、打包卡组与导出 Markdown；拆分卡片管理页。

### v4.0 (2026-12-25)
- **收藏夹打包卡组与学习页拆分**：新增 `POST /learning/deck/from-favorites` 与 `UserDeckPackSupport`；拆解 `study/index.vue` 为 5 个子组件。

### v3.9 (2026-12-25)
- **错题一键打包专项卡组与三原生端对齐**：新增 `POST /learning/deck/from-wrong-book`；iOS / Android / 鸿蒙 NEXT 同步补齐 v3.8–v3.9 端点；拆分登录页。

### v3.8 (2026-12-24)
- **错题本批量清零/导出、收藏备注与门户页瘦身**：新增 `POST /learning/wrong-book/batch-dismiss`、`GET /learning/wrong-book/export`、`PUT /learning/favorite/{cardId}/remark`；拆分门户页。

### v3.7 (2026-12-24)
- **模考放弃、成绩趋势图与试卷页拆分**：新增 `DELETE /learning/exam/attempts/{attemptId}` 与 `ExamScoreTrendChart.vue`；三原生端对齐续考接口；拆分管理端试卷页。

### v3.6 (2026-12-24)
- **模考断点续考与小程序统一搜索**：新增 `GET /learning/exam/attempts/{attemptId}` 与 `in-progress`；小程序新增 `pages/search/search`；拆解 Web 学习首页。

### v3.5 (2026-12-24)
- **全局统一搜索与 A4 考前打印讲义**：新增 `GET /learning/search` 与 `CommandPalette` 联查；新增 `/learn/sprint/print` A4 打印排版页。

### v3.4 (2026-12-24)
- **薄弱标签诊断与 Obsidian 双向增量同步**：新增 `GET /learning/stats/weak-tags`；新增 `GET /content/transfer/obsidian/export` 与 `POST /content/transfer/obsidian/sync`；增强冒烟脚本与快捷键。

### v3.3 (2026-12-24)
- **每日备考晨报、多维动态筛卡与 PWA**：新增 `GET /learning/briefing/today`、`GET /learning/cards/smart-filter`；Web 新增原生 Service Worker `public/sw.js` 与断网提示。

### v3.2 (2026-12-24)
- **多考期切换、ICS 日历导出、错题周报与暗色模式**：新增多考期路线图切换、RFC 5545 `.ics` 导出、`GET /learning/wrong-book/weekly-digest` 与 `useThemeMode`。

### v3.1 (2026-12-24)
- **真题批量导入导出、命令面板与限流加固**：支持 JSON/Markdown 试卷预演导入导出；挂载 `Ctrl+K`/`Cmd+K` 命令面板；新增 `RateLimitAspect` 与慢接口可观测看板。

### v3.0 (2026-12-23)
- **多轮 AI 苏格拉底私教、实时自习室与运营总览**：新增 `biz_ai_tutor_session` / `biz_ai_tutor_message`、Redis 在线伴学与加油、`/admin/ops` 运营可观测总览。

### v2.9 (2026-12-23)
- **专注番茄钟、备考就绪度指数与阶段战报**：新增 `biz_focus_session`、`ExamReadinessCalculator`、`GET /learning/report/milestone-card`。

### v2.8 (2026-12-23)
- **AI 简答真实批改、记忆资产备份与拍题制卡**：接入 LLM 采分点批改（含离线降级）；新增记忆备份导入导出与 `POST /ai/ocr/extract-to-drafts`。

### v2.7 (2026-12-23)
- **三原生端齐平与小程序收口**：iOS / Android / 鸿蒙 NEXT 新增 `V2ApiService` 与 `Roadmap` / `Exam` / `Plaza` 页面；小程序补齐语音听背与考前高危页面。

### v2.6 (2026-12-23)
- **管理后台闭环与 FSRS 交互深化**：新增 `/admin/exam`、`/admin/contribution`；刷卡页展示保留率与四档预计间隔，复习页新增 14 天负荷模拟。

### v2.5 (2026-12-20)
- **体验打通与工程门禁升级**：打通 Web 学习中心六大新页面与小程序模考/广场页；CI 接入 `vue-tsc`、`jdk8` 与 `mini-ui` 门禁。

### v2.4 (2026-12-19)
- **全栈架构瘦身与巨石拆分**：全库 Java 文件 ≤ 400 行，收敛公共常量与工具，拆分小程序 API 与 Web 刷卡页 composables。

### v2.3 (2026-12-19)
- **考前高危遗忘预测与速查讲义**：新增 `ExamRiskPredictor`、`GET /learning/sprint/risk-report` 与 Markdown 速查讲义导出。

### v2.2 (2026-12-19)
- **AI 简答批改、语义图谱推荐与语音听背**：新增 `EssayGradeParser`、`SemanticDuplicateDetector`、`/learning/audio-playlist` 与 Web TTS 播放器。

### v2.1 (2026-12-19)
- **社区共享生态与留存增长**：新增共享卡组广场、研友自习室打卡周榜、共创纠错发奖与可插拔推送通道。

### v2.0 (2026-12-19)
- **真题模考、知识图谱与 RAG 伴学增强**：新增 FSRS 个性化校准、真题试卷/限时模考、知识图谱与语义向量检索、AI 伴学引用溯源。

### v1.9 (2026-12-17)
- **FSRS-4.5 记忆算法与自适应备考路线图**：双引擎（SM-2 / FSRS-4.5）共存与无损迁移，自动拆解周里程碑与动态重排。

### v1.8 (2026-12-16)
- **全端齐平与离线增量同步**：新增离线卡片包与幂等复习回放；Web 补齐键盘快捷键与学习报告页；小程序补齐四大核心模块。

### v1.7 (2026-12-16)
- **多学科内容生产与导入导出闭环**：教材异步抽卡引擎、质检分档审阅、JSON/Markdown/Anki TSV/ZIP 导入导出与题库健康度巡检。

### v1.6 (2026-12-15)
- **深度备考内容增强**：多级章节目录树、挖空卡片（Cloze）、收藏夹/自动错题本/自定义卡组与冲刺快测。

### v1.5 (2026-12-15)
- **AI 伴学与智能复习引擎**：两阶段 AI 智能制卡、AI 伴学讲解/易混对比/费曼批改、四维优先级智能复习与多通道提醒。

### v1.4 (2026-05-25)
- Android (Kotlin + Jetpack Compose) 与鸿蒙 NEXT (ArkTS + ArkUI) 客户端完整上线，支持国内应用市场发布。

### v1.3 (2026-05-06)
- 激励系统（成就、等级、经验、排行榜、目标）、学习报告、邮箱注册/登录/忘记密码及可配置激活流程。

### v1.2 (2026-05-05)
- 评论点赞/踩三态切换、回复、笔记管理优化与 iOS API 模块化重构。

### v1.1 (2026-05-04)
- SM-2 算法完善、统计去重与边界修复、用户反馈与卡片审批流程。

### v1.0 (2026-04)
- 初始版本：Spring Boot 后端、Vue 3 管理后台、Uni-app 小程序、iOS SwiftUI 客户端与 Docker 部署。
