# 408知识点学习卡片系统

一个专注于408计算机考研知识点学习的多平台卡片系统，采用卡片式学习方法，结合SM-2间隔重复算法，帮助用户高效掌握知识点。

## 项目结构

```
card_learn/
├── card-learn-boot/     # 后端项目 (Spring Boot)
├── card-ios/            # iOS 客户端 (SwiftUI)
├── card-android/        # Android 客户端 (Kotlin + Jetpack Compose)
├── card-next/           # 鸿蒙 NEXT 客户端 (ArkTS + ArkUI)
├── card-mini/           # 小程序项目 (Uni-app Vue3 + TS)
├── card-ui/             # 管理后台 (Vue 3 + Element Plus)
├── sql/                 # 数据库脚本
└── plans/               # 项目规划文档
```

## 技术栈

### 后端 (card-learn-boot)
- Spring Boot 2.7.x (JDK 8 / JDK 17)
- MyBatis Plus 3.5.x
- MySQL 8.0
- Redis
- Spring Security + JWT
- Knife4j (API文档)
- SM-2 间隔重复算法

### iOS 客户端 (card-ios)
- SwiftUI
- iOS 16+
- MVVM 架构
- 翻转卡片交互

### Android 客户端 (card-android)
- Kotlin + Jetpack Compose
- Material 3
- Retrofit + OkHttp 网络请求
- ViewModel 状态管理
- SM-2 间隔重复算法
- 支持国内应用市场发布（华为、小米、OPPO、vivo、应用宝、360、百度）

### 鸿蒙 NEXT 客户端 (card-next)
- ArkTS + ArkUI (HarmonyOS NEXT API 12)
- @ohos.net.http 网络请求
- 声明式 UI 开发
- SM-2 间隔重复算法
- DevEco Studio 开发

### 小程序 (card-mini)
- Uni-app (Vue 3 + TypeScript)
- UnoCSS (样式适配)
- mp-html (支持LaTeX渲染)

### 管理后台 (card-ui)
- Vue 3 + TypeScript
- Element Plus
- Vite
- Axios

## 快速开始

### 1. 初始化数据库

```bash
# 执行SQL脚本
mysql -u root -p < sql/card_learn.sql
```

### 2. 启动后端

```bash
cd card-learn-boot
mvn clean install
mvn spring-boot:run
```

后端默认运行在 http://localhost:8080

API文档地址: http://localhost:8080/doc.html

### 3. 启动管理后台

```bash
cd card-ui
npm install
npm run dev
```

管理后台运行在 http://localhost:3000

默认账号: admin / admin123

### 4. 启动小程序

```bash
cd card-mini
npm install
npm run dev:mp-weixin
```

使用微信开发者工具打开 `dist/dev/mp-weixin` 目录

### 5. 运行 Android 客户端

使用 Android Studio 打开 `card-android` 目录，等待 Gradle 同步完成后运行。

- Debug 模式自动连接 `localhost:8080`（需启动后端）
- Release 打包自动切换到生产域名 `learn.thisforyou.cn`

### 6. 运行鸿蒙 NEXT 客户端

使用 DevEco Studio 打开 `card-next` 目录，等待 Hvigor 同步完成后运行。

- Debug 模式自动连接 `10.0.2.2:8080`（模拟器访问宿主机）
- Release 打包自动切换到生产域名 `learn.thisforyou.cn`

## 功能模块

### 管理后台
- 专业管理
- 科目管理
- 知识点卡片管理 (支持Markdown/LaTeX)
- 标签管理
- 用户管理
- 卡片审批（用户提交卡片需审批后上线）
- 复习计划管理
- 激励仪表盘、成就管理、排行榜
- 学习报告与数据统计
- 邮箱配置（激活开关、激活链接地址）
- 冲刺配置（考试倒计时）

### iOS / Android / 鸿蒙客户端
三个原生客户端功能一致：
- 首页: 专业分类、科目列表、卡片学习、冲刺倒计时
- 学习: 翻转卡片、学习状态标记（不熟/模糊/掌握）
- 复习计划: SM-2算法生成的复习计划、按日期分组展示
- 学习统计: 连续学习天数、今日学习/掌握数量、科目进度
- 今日学习/掌握: 点击查看当日学习的卡片详情
- 学习历史: 每张卡片的学习记录追踪
- 评论系统: 卡片评论、回复、点赞/踩（三态切换）
- 笔记管理: 查看个人笔记列表
- 用户反馈: 可关联卡片提交反馈
- 添加卡片: 用户自主创建知识点卡片
- 我的卡片: 查看个人提交的卡片及审批状态
- 激励中心: 等级经验、成就列表、排行榜
- 学习报告: 趋势分析、薄弱知识点、学习习惯
- 邮箱注册/登录、忘记密码

Android 额外支持：
- 国内应用市场兼容（隐私政策弹窗、权限适配、混淆签名）
- Debug/Release 环境自动切换

### 小程序
- 首页: 专业分类、科目列表、推荐卡片
- 学习: 按科目学习卡片、进度跟踪
- 卡片详情: 翻转式卡片、学习状态标记
- 评论列表: 查看卡片评论及回复
- 笔记列表: 查看个人学习笔记
- 个人中心: 学习统计、设置

## 数据库表结构

| 表名 | 说明 |
|------|------|
| sys_user | 用户表（管理员+小程序用户） |
| sys_role | 角色表 |
| sys_menu | 菜单权限表 |
| biz_major | 专业表 |
| biz_subject | 科目表 |
| biz_card | 知识点卡片表(核心) |
| biz_tag | 标签表 |
| biz_card_tag | 卡片标签关联表 |
| biz_user_progress | 用户学习进度表 |
| biz_review_plan | 复习计划表 |
| biz_study_history | 学习历史记录表 |
| biz_feedback | 用户反馈表 |
| biz_learning_streak | 学习连续记录表 |
| biz_card_reply | 评论回复表 |
| biz_comment_like | 评论点赞/踩记录表 |
| biz_card_draft | 用户投稿卡片草稿表 |
| sys_config | 系统配置表 |
| biz_achievement | 成就定义表 |
| biz_user_achievement | 用户成就记录表 |
| biz_user_level | 用户等级经验表 |
| biz_exp_log | 经验变动日志表 |
| biz_learning_goal | 学习目标表 |
| biz_goal_record | 目标完成记录表 |
| biz_user_daily_count | 用户每日学习统计表 |
| biz_daily_stats_snapshot | 每日统计快照表 |
| biz_learning_report | 学习报告表 |
| biz_weak_point | 薄弱知识点表 |

## 开发计划

- [x] 项目初始化
- [x] 后端完整API实现
- [x] 管理后台完整页面
- [x] 小程序完整功能
- [x] LaTeX公式渲染支持
- [x] SM-2间隔重复算法
- [x] 复习计划系统
- [x] iOS客户端
- [x] Android客户端 (Kotlin + Jetpack Compose)
- [x] 鸿蒙 NEXT 客户端 (ArkTS + ArkUI)
- [x] 学习统计与连续记录
- [x] 卡片审批流程
- [x] 用户反馈系统
- [x] 评论回复与点赞/踩系统
- [x] 笔记管理功能
- [x] 邮箱注册/登录与忘记密码
- [x] 邮箱激活可配置化
- [x] 激励系统（成就、等级、经验、排行榜、目标）
- [x] 学习报告（趋势分析、薄弱知识点、学习习惯）
- [x] SQL脚本整合归档
- [ ] AI辅助录入功能

## 版本历史

### v4.6 (2026-12-25)

**卡组硬骨头瘦身、专项快测直达、乱序重刷与小程序卡组闭环（零新增表）**
- Phase 1 卡组瘦身 API 与跨端齐平：扩展 `IUserDeckService` / `UserDeckServiceImpl` / `UserDeckController` 新增 `POST /learning/deck/{deckId}/prune-mastered`（严格校验本人归属防 IDOR，单事务移出 `status = MASTERED` 关联，不删卡片本体与学习进度）；同步至 Web `deepStudy.ts`、小程序 `v2.js` 与三原生端 `V2ApiService`（四端均达成 **`48/87`**）；新增 `DeckPruneMasteredTest.java`（3 用例）
- Phase 2 卡组乱序重刷与快测直达/快捷键：`views/learn/study/deck.vue` 新增「乱序」开关（Fisher-Yates）与结算页「只重刷不熟/模糊」按钮；`views/learn/quiz/index.vue` 支持读取 `?mode=&deckId=&subjectId=&chapterId=&count=` 自动回填并新增 `Space` / `1/2/3` / `ArrowLeft` / `ArrowRight` 快捷键；`DeckTabPanel.vue` 与收藏夹 Tab 新增「快测」「收藏快测」「瘦身」入口
- Phase 3 首页卡组快捷进度区：新增 `HomeDeckProgressStrip.vue` 挂载于 `views/learn/index.vue`（展示前 4 个卡组掌握度进度条，点击直达卡组开刷）
- Phase 4 小程序卡组闭环：`card-mini/pages/deck/deck.*` 接通 v4.5「合并」与 v4.6「瘦身」按钮并保持 UI 门禁 5/5 全绿
- Phase 5 基线与门禁：`plan/routes_baseline.txt` 322 → **323 条**；6 项检查（架构/JDK8/小程序 UI/API 契约 `48/87`/Web 构建/**268 个后端单测**）全部通过

### v4.5 (2026-12-25)

**自定义卡组沉浸式刷卡与一键合并、错题收藏速览抽屉及今日备考目标进度条（零新增表）**
- Phase 1 卡组合并 API 与跨端齐平：扩展 `IUserDeckService` / `UserDeckServiceImpl` / `UserDeckController` 新增 `POST /learning/deck/{targetDeckId}/merge-from/{sourceDeckId}`（严格校验双卡组归属防 IDOR、禁止自合并、自动去重与 500 上限拦截）；同步至 Web `deepStudy.ts`、小程序 `v2.js` 与 iOS / Android / 鸿蒙 NEXT `V2ApiService`（四端均达成 **`47/86`**）；新增 `DeckMergeTest.java`（4 用例）
- Phase 2 Web 卡组专项刷卡与管理闭环：新增 `views/learn/study/deck.vue`（路由 `/learn/study/deck/:deckId`，支持 Safe Markdown + LaTeX、`Space` 翻转 / `1/2/3` 评分、提交 `submitSimpleReview` 与本轮掌握统计）；`DeckTabPanel.vue` 与 `wrong-book/index.vue` 接通「开刷」「编辑」「合并」与卡组内卡片多选批量移出
- Phase 3 原地翻转速览抽屉：新增 `CardQuickPreviewDrawer.vue`，错题本与收藏夹操作列新增「速览」按钮（支持 `J/K` + `Enter` 打开高亮行），抽屉内支持显示/遮挡答案、上一张/下一张切换、直接移出错题或编辑备注
- Phase 4 今日备考目标进度条：新增 `TodayGoalProgressCard.vue` 挂载于 `views/learn/index.vue`，复用 `briefing` 与 `/learning/focus/summary` 展示到期复习压力、路线图今日新卡与今日专注时长三条进度
- Phase 5 基线与门禁：`plan/routes_baseline.txt` 321 → **322 条**；6 项检查（架构/JDK8/小程序 UI/API 契约 `47/86`/Web 构建/**265 个后端单测**）全部通过

### v4.4 (2026-12-25)

**自定义卡组 A4 打印讲义、后端红线最前排解压、Web 双页拆分与纯逻辑单测（零新增表、零新增路由）**
- Phase 1 自定义卡组 A4 打印：扩展 `views/learn/wrong-book/print.vue` 支持 `?mode=deck&deckId=&deckName=`（复用 `getDeckCards`），`DeckTabPanel.vue` 增加「打印」按钮，完成 **考前高危 / 错题本 / 收藏夹 / 自定义卡组** 四合一 A4 打印闭环
- Phase 2 后端红线最前排解压：`SysConfigController.java` 166 → 117 行（全仓路由/签名零变更）；抽出 `PipelineJobFileSupport`（`BizPipelineJobServiceImpl` 348 → 289 行）与纯静态辅助类 `TutorFormatSupport`（`AiTutorServiceImpl` 339 → 254 行，兼容既有 `V3TutorAndPresenceTest` 构造签名）
- Phase 3 Web 前两大 `.vue` 拆分：`views/learn/review/index.vue` 484 → 216 行（拆出 `FsrsSettingsCard`、`ReviewProfileDialog`）；`views/feedback/card-audit/index.vue` 478 → 207 行（拆出 `CardAuditDetailDialog`）
- Phase 4 单测与门禁：新增 `LearningStatsCalculatorTest.java`（5 用例）；路由保持 **321 条**零差异，6 项检查（架构/JDK8/小程序 UI/API 契约 `46/85`/Web 构建/**261 个后端单测**）全部通过

### v4.3 (2026-12-25)

**小程序收藏科目筛选、全仓 Vue 清零 >500 行、核心服务解压与 `mini-v2` 契约完全齐平（零新增表、零新增路由）**
- Phase 1 小程序闭环与契约齐平：`card-mini/utils/api/v2.js` 补齐 `deleteRoadmap`（`DELETE /learning/roadmap/{roadmapId}`），`check_api_parity.py` 实测 `mini-v2` 与三原生端全部达成 **`46/85 (54.1%)`**；`pages/favorite/favorite.*` 新增科目筛选芯片栏（`全部` + 科目列表），切换自动重载列表并联动「打包为专项卡组」「导出Markdown复盘」透传 `subjectId`
- Phase 2 全仓最后一个 >500 行 Vue 拆分：`views/learn/heatmap/index.vue` 562 → 195 行（抽离 `HeatmapDayDrawer.vue`），**全仓所有 `.vue` 文件均 ≤ 483 行**
- Phase 3 后端核心服务解压：抽出纯静态辅助类 `RoadmapAssembleSupport`（`StudyRoadmapServiceImpl` 367 → 273 行）与 `LearningStatsCalculator`（`LearningServiceImpl` 351 → 189 行），外部契约与构造签名零回归
- Phase 4 质量门禁：路由保持 **321 条**零差异，6 项检查（架构/JDK8/小程序 UI/API 契约/Web 构建/256 个后端单测）全部通过

### v4.2 (2026-12-25)

**错题/收藏 A4 打印自测讲义、AI 临界服务解压、Web 双页拆分与跨端 API 契约巡检（零新增表、零新增路由）**
- Phase 1 错题/收藏 A4 打印讲义：新增 `views/learn/wrong-book/print.vue` 并注册路由 `/learn/wrong-book/print`（支持 `?mode=wrong|favorite&subjectId=&limit=`，含模式切换、遮挡答案自测、单/双栏紧凑、连续失败/个人备注附注与 `window.print()`）；`wrong-book/index.vue` 双 Tab 新增「A4 打印讲义」按钮，`CommandPalette` 新增「打印错题讲义 (A4)」「打印收藏讲义 (A4)」快捷动作
- Phase 2 后端 AI 服务解压：抽出 `AiCardPersistSupport`（`AiCardServiceImpl` 376 → 259 行）与纯静态辅助类 `AiCompanionFormatSupport`（`AiCompanionServiceImpl` 376 → 270 行，构造签名保持不变），外部契约与单测零回归
- Phase 3 Web 双页瘦身：`views/learn/index.vue` 583 → 212 行（拆出 `LearnStatsSection`、`LearnRecommendSection`、`LearnProfileDialog`）；`views/learn/wrong-book/index.vue` 537 → 354 行（拆出 `WrongWeeklyDigestCard`、`DeckTabPanel`），全仓最大 `.vue` 文件降至 562 行
- Phase 4 跨端巡检与门禁：新增只读巡检脚本 `scripts/check_api_parity.py`（实测三原生端 `V2ApiService` 均为 `46/85`，小程序 `45/85`）；路由保持 **321 条**零差异，5 项既有质量门禁全部通过（256 个后端单测 `Failures: 0, Errors: 0`）

### v4.1 (2026-12-25)

**收藏夹 Markdown 导出、小程序收藏闭环、临界服务解压与卡片管理页拆分（零新增表）**
- Phase 1 收藏夹 Markdown 导出：新增 `FavoriteExportVO` 与 `FavoriteMarkdownBuilder`（对称错题本 `WrongBookMarkdownBuilder`），扩展 `IFavoriteService` / `FavoriteServiceImpl` / `FavoriteController` 新增 `GET /learning/favorite/export?subjectId=`（严格取自 `SecurityUtils.getCurrentUserId()`，含题干、参考答案、个人备注与收藏时间，空列表优雅兜底）；Web `card-ui/src/api/deepStudy.ts` 新增 `exportFavorites`，收藏夹 Tab 新增「导出收藏 Markdown」按钮（复用 `downloadTextFile`）；iOS / Android / 鸿蒙 NEXT `V2ApiService` 同步 `exportFavorites`（Android 无前导 `/`，iOS 保留前导 `/`）
- Phase 2 小程序收藏夹闭环：`card-mini/utils/api/v2.js` 补齐 `updateFavoriteRemark` 与新增 `exportFavorites`；`pages/favorite/favorite.*` 接通顶部「打包为专项卡组」「导出Markdown复盘」与每卡「编辑备注」操作（`catchtap` 防冒泡，长度 ≤ 200 字符校验）
- Phase 3 后端临界服务解压：抽出 `EmailAuthCodeSupport`（`EmailAuthServiceImpl` 390 → 221 行）与 `MiniLearningStatsSupport`（`MiniLearningServiceImpl` 383 → 270 行），外部接口契约与行为零回归
- Phase 4 Web 卡片管理页拆分：`views/content/card/index.vue` 595 → 377 行，拆出 `CardFilterToolbar.vue`、`CardEditDialog.vue`、`CardTagDialog.vue` 三个高内聚子组件，筛选、增删改查、挖空预览与标签配置零回归
- Phase 5 单测、基线与门禁：新增 `FavoriteExportTest.java`（4 用例）；`plan/routes_baseline.txt` 320 → 321 条；五项质量门禁全部通过（256 个后端单测 `Failures: 0, Errors: 0`）

### v4.0 (2026-12-25)

**收藏夹一键打包卡组、小程序错题打包闭环、临界文件解压与学习页拆分（零新增表）**
- Phase 1 收藏打包卡组与小程序闭环：新增 `UserDeckPackSupport` 统一承载 limit 钳位 `[1,500]`、卡片去重、空列表拦截、卡组额度校验与私密卡组落库，将 `UserDeckServiceImpl` 从 381 行压至 279 行；新增 `POST /learning/deck/from-favorites`（`DeckFromFavoritesDTO`），Web 收藏夹 Tab 新增「打包为专项卡组」按钮（`ElMessageBox.prompt` + `createDeckFromFavorites`）；小程序 `utils/api/v2.js` 同步 `createDeckFromFavorites`，错题本页接通 v3.9 已有 `createDeckFromWrongBook` 的「打包为专项卡组」确认弹窗
- Phase 2 后端临界服务解压：抽出 `CardTransferExportSupport`（`CardTransferServiceImpl` 401 → 233 行）与 `ExamQuerySupport`（`ExamServiceImpl` 392 → 304 行），外部接口契约与行为零回归
- Phase 3 学习主页面拆分：`views/learn/study/index.vue` 638 → 394 行，拆出 `StudySmartReviewBanner`、`StudyProgressHeader`、`StudyProfileDialog`、`StudyShortcutHelpDialog`、`StudySmartFilterDrawer` 五个高内聚子组件，样式、快捷键与翻转/评分交互零回归
- Phase 4 三端原生对齐、单测与基线：iOS / Android / 鸿蒙 NEXT `V2ApiService` 同步 `createDeckFromFavorites`（Android 无前导 `/`，iOS 保留前导 `/`，静态校验）；新增 `DeckFromFavoritesTest.java`（4 用例）；`plan/routes_baseline.txt` 319 → 320 条，五项自动化质量门禁全部通过

### v3.9 (2026-12-25)

**错题一键打包专项卡组、登录页拆分瘦身及三端原生 API 对齐（零新增表）**
- Phase 1 错题打包卡组：后端 `UserDeckController` 新增 `POST /learning/deck/from-wrong-book`（支持 `subjectId` / `deckName` / `limit`，上限 `[1, 500]`、自动去重、校验卡组额度上限并默认私密卡组 `isPublic = 0`）；Web `card-ui` 错题本批量操作栏新增「打包为专项卡组」按钮，小程序 `card-mini/utils/api/v2.js` 同步 `createDeckFromWrongBook`
- Phase 2 三端原生 API 对齐：iOS (`V2ApiService.swift`)、Android (`V2ApiService.kt`)、鸿蒙 NEXT (`V2ApiService.ets`) 同步补齐 v3.8 + v3.9 共 4 个接口：`batchDismissWrongCards`、`exportWrongBook`、`updateFavoriteRemark`、`createDeckFromWrongBook`
- Phase 3 Web 登录页拆分：将 `card-ui/src/views/login/index.vue`（706 行）拆分为 `LoginBrandPanel.vue` 与 `RegisterFormPanel.vue`，主文件精简至 415 行（≤ 420 行），全仓 `.vue` 文件均 ≤ 640 行
- Phase 4 质量门禁与测试：新增单元测试 `DeckFromWrongBookTest.java`，`plan/routes_baseline.txt` 路由基线更新至 319 条，5 项自动化质量门禁全部通过

### v3.8 (2026-12-24)

**错题本批量清零与 Markdown 导出、收藏备注更新及门户页瘦身（零新增表）**
- Phase 1 错题本批量移出与导出：新增 `WrongBookBatchSupport` 与 `WrongBookMarkdownBuilder`，扩展 `WrongBookController` 新增 `POST /learning/wrong-book/batch-dismiss`（单次上限 100、自动去重、单事务幂等移出并重置 `fail_streak`）与 `GET /learning/wrong-book/export?subjectId=`（导出当前用户错题本 Markdown 复盘清单，含题干、参考答案与连续不熟次数）；Web 错题表格开启多选并新增「批量移出错题本」与「导出错题 Markdown」按钮；小程序 `utils/api/v2.js` 补齐 `batchDismissWrongCards` / `exportWrongBook`，错题本页新增批量移出与导出复制入口
- Phase 2 收藏夹备注更新：扩展 `FavoriteController` 新增 `PUT /learning/favorite/{cardId}/remark`，严格校验归属用户与备注长度 ≤ 200 字符；Web 收藏夹 Tab 增加行内「编辑备注」与弹窗
- Phase 3 门户页瘦身：拆出 `views/portal/components/PortalHeroSection.vue` 与 `PortalFeatureGrid.vue`，主文件 933 → 287 行（≤500），视觉与跳转行为零回归
- Phase 4 单元测试与基线：新增 `WrongBookBatchTest.java`（覆盖去重、空列表、>100 抛 `BusinessException`、Markdown 完整性、收藏备注 200 字边界与非本人拦截）；路由 315 → 318 条，五门禁全绿

### v3.7 (2026-12-24)

**模考会话放弃、成绩趋势图、三原生端续考对齐与管理端试卷页拆分（零新增表）**
- Phase 1 模考会话放弃/删除：新增 `ExamAttemptDiscardSupport` 辅助组件（保持 `ExamServiceImpl` 392 行 ≤ 400），扩展 `IExamService`/`ExamServiceImpl`/`ExamController` 新增 `DELETE /learning/exam/attempts/{attemptId}`，统一从 `SecurityUtils.getCurrentUserId()` 取身份并严格校验 `attempt.userId == currentUserId` 防 IDOR，仅允许删除 `IN_PROGRESS` 会话（已交卷 `SUBMITTED` 抛 `BusinessException`），单事务内先删 `biz_exam_answer` 明细再删 `biz_exam_attempt` 主记录；Web `examGraph.ts` 新增 `discardExamAttempt`，`views/learn/exam/index.vue` 在「继续未完成模考」横幅与答题页操作栏增加「放弃本次模考」按钮及 `ElMessageBox.confirm` 二次确认；小程序 `utils/api/v2.js` 与 `pages/exam/exam.*` 同步接入放弃确认弹窗
- Phase 2 模考成绩趋势：新增 `views/learn/exam/components/ExamScoreTrendChart.vue`（ECharts 按时间正序展示已交卷记录得分率 % 与总分变化，≥2 条记录时渲染，支持窗口 resize 与卸载 `dispose`），在「模考历史」区块顶部引入
- Phase 3 三原生端契约同步：iOS / Android / 鸿蒙 NEXT `V2ApiService` 补齐 `listInProgressAttempts`、`resumeExamAttempt`、`discardExamAttempt` 与 `V2ExamStartVO.remainingSeconds`（Android Retrofit 路径无前导 `/`，iOS `project.pbxproj` 无缺漏）
- Phase 4 管理端试卷页瘦身与回归：拆出 `views/content/exam/components/ExamImportDialog.vue` 与 `ExamQuestionDialog.vue`，主文件 810 → 324 行（≤450），视觉与交互零回归；扩充 `ExamResumeTest`（本人放弃级联删明细顺序、拒绝删除已交卷、越权删除抛 `BusinessException`）；路由 314 → 315 条，五门禁全绿

### v3.6 (2026-12-24)

**模考断点续考、小程序统一搜索与学习首页瘦身（零新增表）**
- Phase 1 模考断点续考：新增 `ExamAttemptResumeSupport` 辅助组件（保持 `ExamServiceImpl` ≤ 400 行），扩展 `IExamService`/`ExamServiceImpl`/`ExamController` 两条 GET 路由 `GET /learning/exam/attempts/{attemptId}` 与 `GET /learning/exam/attempts/in-progress`，严格校验 `attempt.userId == currentUserId` 防 IDOR，`IN_PROGRESS` 会话强制剥离 `answer`/`analysis`/判分结果并回显 `userAnswer` 与实时 `remainingSeconds`（最小钳位 0），已交卷拒绝按进行中态恢复；Web `examGraph.ts` 新增 `resumeExamAttempt`/`listInProgressAttempts`，`views/learn/exam/index.vue` 增加「继续未完成模考」横幅、精确倒计时与卸载清理定时器；小程序 `utils/api/v2.js` 与 `pages/exam/exam.*` 同步接入断点续考
- Phase 2 小程序统一搜索：新增 `card-mini/pages/search/search`（.json/.wxml/.wxss/.js），复用 `unifiedSearch`/`getWeakTags`，空关键词展示跨章节薄弱标签榜（点击标签直接检索），≥2 字符分组展示知识点卡片/章节/真题（无答案解析）；登记 `app.json` 并在首页增加轻量搜索入口条
- Phase 3 Web 学习首页瘦身：拆出 `views/learn/components/DailyBriefingCard.vue` 与 `LearnShortcutsGrid.vue`，`learn/index.vue` 由 964 行降至 583 行，视觉与交互零回归
- Phase 4 回归与文档：新增 `ExamResumeTest`（答案解析剥离、userAnswer 回显、remainingSeconds 钳位、越权与已交卷拒绝）；路由 312 → 314 条，五门禁全绿

### v3.5 (2026-12-24)

**全局统一搜索、A4 考前打印讲义与全端契约对齐（零新增表）**
- Phase 1 全局统一搜索：新增纯计算组件 `UnifiedSearchService` 与 `UnifiedSearchController`（`GET /learning/search?q=&subjectId=&limit=10`，登录态鉴权），关键词限制 2–64 字符、仅 MyBatis-Plus 参数化 LIKE 查询，分类聚合已审核卡片（Top-8）、章节（Top-5）、已发布真题题干（Top-5，查询字段与投影 VO 双重剥离 `answer`/`analysis`）；Web `components/CommandPalette/index.vue` 输入 ≥2 字符防抖调用并分组展示「页面跳转 / 知识点卡片 / 章节 / 真题」，支持回车直达
- Phase 2 A4 考前打印讲义：新增 `views/learn/sprint/print.vue`（路由 `/learn/sprint/print`），复用 `GET /learning/sprint/risk-report?topK=50`，提供 `.no-print` 控制栏（显示答案/遮挡自测、单栏/双栏紧凑、全部/仅 HIGH、一键 `window.print()`），完善 `@media print` 与 `break-inside: avoid`；`views/learn/sprint/index.vue` 增加「A4 打印排版」入口
- Phase 3 跨端契约与回归：将 `/learning/stats/weak-tags` 与 `/learning/search` 同步至小程序 `utils/api/v2.js` 及 iOS / Android / 鸿蒙 NEXT `V2ApiService`；新增 `UnifiedSearchTest`（关键词长度边界、空查询兜底、分组上限钳位、真题答案剥离安全断言）；路由 311 → 312 条，五门禁全绿

### v3.4 (2026-12-24)

**薄弱标签诊断、Obsidian 双向增量同步与考试周快捷键效率（零新增表）**
- Phase 1 薄弱标签诊断：新增纯计算组件 `TagMasteryAnalyzer`（跨章节聚合每个标签的 `totalCards`/`learnedCards`/`masteredCards`/`weakCards`/`masteryRatePercent`/`avgRetrievabilityPercent`，复用 `Sm2ToFsrsMigrator.snapshotWithFsrs` 与 `FsrsAlgorithm.retrievability`，按薄弱程度降序）与 `WeakTagSupport`、`WeakTagController`（`GET /learning/stats/weak-tags`，登录态鉴权，可选 `subjectId`/`limit` 默认 20）；Web `views/learn/stats/index.vue` 新增「跨章节薄弱标签榜」卡片，点击一键跳转刷题
- Phase 2 Obsidian 增量同步：新增纯 JDK 行解析编解码组件 `ObsidianMarkdownCodec`（导出带标准 YAML Frontmatter：`cardId`/`subjectId`/`chapter`/`cardType`/`tags`/`contentHash`，解析并基于 `contentHash` 精确分类 `CREATE`/`UPDATE`/`UNCHANGED`/`INVALID`，无第三方 YAML 库）与 `ObsidianSyncSupport`；扩展 `CardTransferController`：`GET /content/transfer/obsidian/export`、`POST /content/transfer/obsidian/sync`（`{ markdownText, dryRun }`），SecurityConfig 为两条路由放行登录态，普通用户仅写入自身待审草稿 `biz_card_draft`、管理员可直改主库卡片；Web `views/content/transfer/index.vue` 新增「Obsidian 增量同步」区块
- Phase 3 效率与冒烟增强：`views/learn/exam/index.vue` 与 `wrong-book/index.vue` 增加 `J/K` 切题/切行、`Esc` 关闭弹窗快捷键（忽略输入框聚焦态）；`scripts/smoke_check.py` 新增可选 `--token <jwt>` 参数，携带 Bearer Token 时额外探测 `/learning/briefing/today`、`/learning/stats/weak-tags`、`/learning/roadmap/active` 返回 200
- Phase 4 回归与文档：新增 `TagMasteryAnalyzerTest`、`ObsidianMarkdownCodecTest`；路由 308 → 311 条，五门禁全绿

### v3.3 (2026-12-24)

**每日备考晨报、多维动态筛卡与 PWA Service Worker 离线增强（零新增表）**
- Phase 1 每日备考晨报：新增纯聚合组件 `DailyBriefingBuilder`（聚合距考试天数、今日到期复习数、路线图待新学卡数、考前高危 Top-3、近 7 天错题数、连续打卡天数与行动建议文案优先级）与 `DailyBriefingSupport`、`DailyBriefingController`（`GET /learning/briefing/today`），身份取自 `SecurityUtils.getCurrentUserId()`；Web `views/learn/index.vue` 与小程序 `pages/index/index` 顶部接入「今日备考晨报」行动卡与「一键开刷」入口
- Phase 2 多维动态筛卡：新增 `SmartFilterCardSupport` + `SmartFilterCardMatcher` + `SmartFilterCardController`（`GET /learning/cards/smart-filter`，支持 `subjectId`/`chapterId`/`minDifficulty`/`cardType`/`statusFilter`/`limit` 安全组合过滤，卡片维度以 MyBatis-Plus 参数化 LambdaQueryWrapper 下推，严禁 SQL 拼接）；Web 刷卡页新增「多维筛卡抽屉」，支持保存/加载常用筛选预设至 `localStorage`
- Phase 3 Web PWA 离线增强：新增轻量原生 `public/sw.js`（静态资源 Cache-First + 版本号自动清理旧缓存；HTML 导航 Network-First + 离线提示；严禁缓存带 `Authorization` 的请求与 `/api/*` 敏感响应）；`main.ts` 仅 `import.meta.env.PROD` 注册 `/sw.js`；`views/learn/layout.vue` 监听 `online`/`offline` 显示轻量黄色断网提示条
- Phase 4 跨端契约对齐与回归：同步 v3.2 + v3.3 共 6 个用户端接口至小程序 `utils/api/v2.js` 与 iOS/Android/鸿蒙 NEXT `V2ApiService`；新增 `DailyBriefingBuilderTest`、`SmartFilterCardTest`；路由 306 → 308 条，五门禁全绿

### v3.2 (2026-12-24)

**多考期切换、RFC 5545 学习日历导出、错题周报与 Web 暗色模式（零新增表）**
- Phase 1 多考期路线图：扩展 `StudyRoadmapController` 新增 `GET /learning/roadmap/list`、`POST /learning/roadmap/{roadmapId}/activate`，独立 `RoadmapMultiTermSupport` 校验归属防 IDOR 并单事务完成「旧 ACTIVE 置 PAUSED + 目标置 ACTIVE」；Web `views/learn/roadmap/index.vue` 顶部增加路线图切换选择器
- Phase 2 iCalendar 导出：新增纯 Java 组件 `IcsCalendarExporter`（导出周里程碑 VEVENT、考前冲刺留白开始日与考试日事件，严格转义 `\`, `;`, `,`, `\n` 防 CRLF 注入）与 `GET /learning/roadmap/export-ics`；Web 增加「导出日历 (.ics)」按钮（复用 `downloadTextFile`，MIME `text/calendar;charset=utf-8`）
- Phase 3 错题复盘周报：新增纯计算组件 `WrongWeeklyDigestBuilder`（聚合近 7 天错题分布、重复失败 Top-5、按科目占比与下周建议每日攻克张数，空数据兜底）与 `GET /learning/wrong-book/weekly-digest`；Web `views/learn/wrong-book/index.vue` 新增「本周错题复盘摘要」卡片
- Phase 4 桌面体验与回归：新增 `composables/useThemeMode.ts`（`classList.toggle('dark')` + `localStorage` 持久化）并在 `main.ts` 引入 `element-plus/theme-chalk/dark/css-vars.css`；`CommandPalette` 新增亮/暗色切换、导出备考日历、直达本周错题周报三项快捷动作；新增 `IcsCalendarExporterTest`、`WrongWeeklyDigestBuilderTest`；路由 302 → 306 条，五门禁全绿

### v3.1 (2026-12-24)

**真题试卷导入导出、桌面端命令面板与生产限流加固（零新增表）**
- Phase 1 真题试卷批量导入导出中心：新增纯组件 `ExamPaperFileCodec`（JSON 试卷包与结构化 Markdown 真题双向解析/导出，严格校验题型 SINGLE/MULTIPLE/ESSAY、选项与答案完整性并返回逐题错误明细）；扩展 `ExamPaperController` 新增 `POST /content/exam/import/preview`、`POST /content/exam/import/commit`、`GET /content/exam/papers/{paperId}/export?format=json|markdown`，预演缓存操作人隔离键 + 15 分钟 TTL，落库单事务回填总分/题数，管理接口严格校验 `securityUtils.isAdmin()`；Web `views/content/exam/index.vue` 增加「批量导入试卷（预演→确认）」弹窗与「导出 JSON / MD」按钮（复用 `downloadTextFile`）
- Phase 2 Web 桌面化：新增 `components/CommandPalette/index.vue` 在 `learn/layout.vue` 全局挂载，支持 `Ctrl+K`/`Cmd+K` 唤起、`Esc` 关闭、方向键选择、`Enter` 模糊检索直达 16 个学习端页面；新增 `public/manifest.json`（主题色 `#4F63F0`）并在 `index.html` 引入
- Phase 3 高成本接口频控与慢接口可观测：新增 `RateLimitSupport` + `RateLimitAspect`，对 `/ai/tutor/sessions/*/messages`、`/ai/ocr/extract-to-drafts`、`/learning/exam/attempts/*/grade-essay` 施加每用户每分钟上限（默认 20 次/分，可由 `sys_config` 的 `rate_limit_per_minute` 覆盖，Redis 异常 fail-open 放行并计数）；扩展 `OpsOverviewController` 新增 `GET /admin/ops/slow-apis?limit=10`（基于既有 `sys_request_log` 聚合近 24h 最慢 Top-N、平均耗时与错误率）与 `GET /admin/ops/rate-limit-status`；Web `/admin/ops` 新增慢接口表格与频控状态卡
- Phase 4 回归加固：新增 `ExamPaperFileCodecTest`、`RateLimitSupportTest`；路由 297 → 302 条，五门禁全绿

### v3.0 (2026-12-23)

**多轮 AI 苏格拉底私教、实时自习室与生产级 GA 焕新**
- 幂等迁移 `sql/V3.0_20261223_ai_tutor_and_ops.sql`：仅新增 `biz_ai_tutor_session` 与 `biz_ai_tutor_message` 两张表，同步更新 `sql/UPGRADE_CHECKLIST.md`
- Phase 1 多轮 AI 私教：新增 `module/ai/tutor` 与 `AiTutorController`（`/ai/tutor/sessions` GET/POST、`/ai/tutor/sessions/{sessionId}/messages` GET/POST、`DELETE /ai/tutor/sessions/{sessionId}`），复用 `RagContextRetriever` 注入关联图谱与薄弱预警，仅保留最近 10 轮上下文，严格校验会话归属防 IDOR，未配置/配额耗尽/超时优雅降级；Web `AiCompanionDrawer.vue` 新增「多轮追问」Tab（含 `TutorChatPanel.vue` 与引用角标跳转原卡），小程序新增 `pages/tutor/tutor` 并登记 `app.json` 与首页/个人中心入口
- Phase 2 研友自习室实时伴学：新增 `StudyGroupPresenceSupport` 与 `GET /community/groups/{groupId}/presence`、`POST /community/groups/{groupId}/cheer`，联动专注会话 `start/finish` 维护 Redis 7 TTL 在线键（90 分钟），加油 1 小时内同对同目标仅计 1 次，仅暴露昵称/头像/专注状态/剩余分钟数，Redis 异常优雅降级；Web 自习室与小程序 `pages/plaza/plaza` 展示实时专注成员与一键加油，离开页面清除轮询定时器
- Phase 3 运营可观测总览：新增 `OpsOverviewController`（`GET /admin/ops/overview`，仅管理员）聚合 DAU/今日刷卡/今日番茄钟、SM-2 vs FSRS 占比与校准人数、近 7 天 AI 调用与失败降级占比、待审草稿/图谱边/反馈积压；Web 新增 `/admin/ops`（`views/stats/ops/index.vue`，ECharts 双图与待办快捷跳转）
- Phase 4 GA 加固：`card-ui/vite.config.ts` 配置 `manualChunks` 拆分 `element-plus`/`echarts`/`katex`/`marked` 等 vendor chunk；新增 `V3TutorAndPresenceTest`（防越权、10 轮截断、Redis 降级、运营统计聚合）；三原生端 `V2ApiService` 增量对齐 7 个端点契约；路由 289 → 297 条

### v2.9 (2026-12-23)

**专注番茄钟、备考就绪度指数与阶段战报**
- 幂等迁移 `sql/V2.9_20261223_focus_session.sql`：仅 `CREATE TABLE IF NOT EXISTS biz_focus_session`，同步更新 `sql/UPGRADE_CHECKLIST.md`
- 专注会话闭环：新增 `FocusSessionController`（`/learning/focus/start`、`/learning/focus/{sessionId}/finish`、`/learning/focus/summary`），身份取自 `SecurityUtils`，经验奖励须实际时长 ≥ 10 分钟且每日最多 4 次有效番茄钟
- 备考就绪度引擎：纯计算组件 `ExamReadinessCalculator`（FSRS 保留率 35% + 路线图按期度 25% + 模考趋势 25% + 近 7 天专注一致性 15%）与 `GET /learning/readiness`，输出总分、分项得分与提分优先级建议
- 阶段战报：`GET /learning/report/milestone-card` 支持 `30d` / `100d` / `year`，输出学习天数、最长连胜、掌握总数、累计专注小时、高产时段、主打科目称号与击败研友百分位
- 全端接入：Web 新增 `/learn/focus` 并在 `/learn/stats` 新增就绪度仪表盘与战报卡片弹窗；小程序新增 `pages/focus/focus` 与首页/个人中心入口；三原生端 `V2ApiService` 增量对齐 5 个端点契约
- 新增 `ExamReadinessCalculatorTest`、`FocusSessionServiceTest`；路由 284 → 289 条

### v2.8 (2026-12-23)

**AI 简答真实批改、记忆资产备份恢复与拍题制卡桥接**
- 真题简答批改闭环：`ExamEssayGrader` 接入 `AiConfigService` / `AiQuotaService` / `OpenAiCompatibleClient`，`AiPromptTemplates` 新增采分点批改 Prompt，复用 `EssayGradeParser.parseOrFallback` 分数钳位 `[0, fullScore]`，未配置 / 超限 / 异常自动降级至离线关键词评分并标记 `gradeMode: LLM | LEXICAL_FALLBACK`
- 个人记忆资产备份：新增 `MemoryArchiveSupport` 与 `MemoryBackupController`（`GET /learning/backup/export`、`POST /learning/backup/restore`），支持 `dryRun` 预演与单事务幂等恢复，身份严格取自 `SecurityUtils`；Web 学习统计页接入一键导出与上传预演
- 拍题快速制卡：新增 `OcrDraftController`（`POST /ai/ocr/extract-to-drafts`），支持图片 Base64（≤4MB）或原始文本透传 `AiCardService.convertV2`，Web 错题本与卡片管理页接入「快速拍题/文本制卡」弹窗
- Web 刷卡页收官拆分：提取 `components/FlashcardStage.vue` 与 `components/AiCompanionDrawer.vue`（含 `ragSources` 引用标签），`study/index.vue` 主文件降至 465 行
- 新增 `ExamEssayGraderTest`、`MemoryArchiveSupportTest`；路由 281 → 284 条，零新增数据库表

### v2.7 (2026-12-23)

**三原生端齐平（iOS / Android / 鸿蒙 NEXT）与小程序能力收口**
- Phase 4 小程序 100% 齐平：新增 `pages/audio/audio`（语音听背播放队列、清洗朗读文本、思考停顿倒计时）与 `pages/sprint/sprint`（考前高危风险分级、保留率/连续不熟次数、一键复制 Markdown 速查讲义），登记 `app.json` 并补齐首页/个人中心入口；29 个 `.wxss` 全部覆盖 `safe-area-inset-bottom`，零旧色值、零 UI Emoji、事件绑定全部真实存在
- Phase 1 三原生端 API 契约齐平：新增 iOS `V2ApiService.swift`（含 v1.9–v2.3 Codable 模型与 `#if DEBUG` 环境切换，并在 `APIService.swift` 门面暴露）、Android `V2ApiService.kt`（Retrofit 路径无前导 `/`，附 data class 并在 `RetrofitClient` 暴露）、鸿蒙 NEXT `V2ApiService.ets`（复用 `HttpService.ets` 与 ArkTS 接口类型）
- Phase 2 iOS 核心新页面：新增 `RoadmapView.swift`（今日任务/周里程碑/一键重排）、`ExamView.swift`（试卷列表/答题/诊断报告/错题转卡）、`PlazaView.swift`（卡组广场订阅评分/自习室加入打卡周榜），同步登记 `project.pbxproj` 并在 `HomeView`/`ProfileView` 加入口，`CardDetailView`/`ReviewListView` 接入 FSRS 保留率与四档间隔预览
- Phase 3 Android 与鸿蒙 NEXT 核心页面：Android 新增 `RoadmapScreen`/`ExamScreen`/`PlazaScreen`，鸿蒙 NEXT 新增 `RoadmapPage`/`ExamPage`/`PlazaPage`，均在首页与个人中心补齐导航入口
- 零新增数据库表、零破坏既有 281 条 API 路由

### v2.6 (2026-12-23)

**管理后台闭环、小程序入口打通与 FSRS 交互深化**
- 小程序入口打通：`pages/index/index` 与 `pages/profile/profile` 补齐 `/pages/roadmap/roadmap`、`/pages/exam/exam`、`/pages/plaza/plaza` 三个核心页面入口，遵循零旧色值、零 UI Emoji、安全区覆盖与真实事件绑定规范
- Web 管理后台闭环：新增 `/admin/exam`（真题试卷与单选/多选/简答题目批量导入）、`/admin/contribution`（待审知识图谱边审核发奖与纠错反馈采纳发奖），题库健康度页新增「语义重复预警」Tab
- Web 学习端 FSRS 深化：刷卡页实时展示记忆保留率与四档预计下次间隔，并抽离 `RatingActionBar.vue`；智能复习页新增记忆算法设置与未来 14 天负荷模拟面板（SM-2 / FSRS 迁移、目标保留率 80%–95%、个性化校准）
- 工程卫生：`.gitignore` 追加 `__pycache__/` 与 `*.py[cod]`；零新增数据库表、零破坏既有 281 条 API 路由

### v2.5 (2026-12-20)

**体验打通与发布级工程门禁**
- Web 学习中心导航打通：`learn/index.vue` 快捷入口完整接入 `/learn/roadmap`、`/learn/exam`、`/learn/sprint`、`/learn/graph`、`/learn/audio`、`/learn/plaza` 六大功能页
- 小程序 v2.x 页面补齐：新增 `pages/exam/exam`（真题模考/交卷诊断/错题回流）与 `pages/plaza/plaza`（卡组广场订阅/自习室打卡），同步登记 `app.json`
- CI/CD 门禁升级：`.github/workflows/ci.yml` 新增 `vue-tsc --noEmit`、`quality-gates`（`check_jdk8.py` + `verify_mini_ui.py`）与 `card-mini/` 变更监听
- 上线支撑：新增 `sql/UPGRADE_CHECKLIST.md` 幂等升级顺序清单与 `scripts/smoke_check.py` 冒烟探测脚本

### v2.4 (2026-12-19)

**架构优化：全栈架构瘦身与巨石拆分**
- 后端：从 `BookPipelineRunner.java` 抽离 `BookPipelineCommandBuilder.java`（参数数组构造），达成**全库 638 个 Java 文件零超 400 行**
- 后端 DRY：统一 6 处重复 `STATUS_MASTERED` 魔法常量为 `StudyStatus.MASTERED.getCode()`，收敛 `Preconditions`、`TextFormatUtil`、`Sm2ToFsrsMigrator.snapshotWithFsrs`
- 小程序：将 `utils/request.js` 按业务域拆分出 `utils/api/v2.js` 与 `utils/api/deepStudy.js`（累计瘦身 ~180 行，所有页面零改动兼容）
- Web：建立 `src/views/learn/study/composables/` 目录并抽离 `useStudyFormatters.ts`

### v2.3 (2026-12-19)

**新功能：考前高危遗忘预测与速查讲义导出**
- `ExamRiskPredictor` 融合 FSRS 遗忘风险（0–50）、连续失败风险（0–30）与难度权重（0–20）计算 0–100 失分风险分与 `HIGH`/`MEDIUM`/`LOW` 分级
- `GET /learning/sprint/risk-report` 输出考前 Top-K 高危抢救清单，`GET /learning/sprint/cheat-sheet` 一键导出可打印/可导入 Obsidian 的 Markdown 速查讲义
- Web 新增 `/learn/sprint` 页面，小程序 `utils/request.js` 同步补齐 v2.3 API 封装

### v2.2 (2026-12-19)

**新功能：AI 简答批改、语义图谱联动与语音听背**
- Phase 1 简答题智能批改：`EssayGradeParser` 与 `ExamEssayGrader`（支持 JSON 评分解析钳位与离线关键词覆盖率降级评分），`POST /learning/exam/attempts/{attemptId}/grade-essay` 自动重算模考总分与对错数
- Phase 2 语义重复巡检与图谱候选边推荐：`SemanticDuplicateDetector` 复用词法余弦相似度，`GET /content/graph/suggest-edges/{subjectId}` 与 `GET /content/quality/semantic-duplicates` 输出潜在重复或易混卡片对
- Phase 3 通勤语音听背（TTS）：`TtsTextSanitizer` 清洗 Markdown / Cloze / LaTeX，`GET /learning/audio-playlist` 输出结构化播单，Web 新增 `/learn/audio` 原生 Web Speech API 播放器（倍速、停顿倒计时、顺序播放）

### v2.1 (2026-12-19)

**新功能：社区共享生态与留存增长**
- Phase 1 共享卡组广场与订阅增量同步：`biz_user_deck` 扩展科目/评分/订阅数/版本号，新建 `biz_deck_subscription`，`DeckPlazaScorer` 实现综合热度排序与均分重算，`/learning/plaza/*` 支持分类检索、订阅切换、1–5 星评分与版本增量同步
- Phase 2 研友小组 / 轻量自习室：新建 `biz_study_group` / `biz_study_group_member` / `biz_study_group_checkin`，`GroupCheckinRanker` 计算本周打卡天数/累计卡数排行与今日打卡率，`/community/groups/*` 支持创建、邀请码加入、每日幂等打卡与周榜
- Phase 3 众包纠错与图谱边共创激励：新建 `biz_contribution_reward` 幂等奖励表，`/community/contributions/*` 打通用户投稿图谱边与卡片纠错审核采纳 → 幂等发放经验值闭环
- Phase 4 可插拔推送通道与全端接入：`PushReminderChannel` 升级支持 `PushProvider`（`WechatSubscribePushAdapter` + `WebhookPushAdapter`）；Web 新增 `/learn/plaza`，小程序 `utils/request.js` 同步补齐 v2.1 API 封装
- 数据库迁移：`sql/V2.1_20261219_community_growth.sql`

### v2.0 (2026-12-19)

**新功能：真题模考、知识图谱与 RAG 伴学增强**
- Phase 1 FSRS 个性化校准：`FsrsCalibrator` 基于历史复习记录进行一维网格搜索校准稳定性缩放系数，`POST /learning/fsrs/calibrate` 支持样本阈值保护与 `biz_user_learning_profile` 持久化
- Phase 2 真题试卷与限时模考：`ExamPaperScorer` 支持单选/多选规范化判分与简答待评，`/content/exam/*` 提供管理端试卷/题目维护，`/learning/exam/*` 提供开考剥离答案防作弊、答题暂存、交卷诊断报告及错题一键转闪卡草稿/回流复习调度
- Phase 3 知识图谱与语义向量检索：纯 Java `VectorSimilarityUtil`、`LexicalFallbackEmbedder`（零依赖中文 bigram + 英文词频降级）与环路安全的 `KnowledgeGraphBuilder`，`/content/graph/*` 提供单卡/科目图谱、关系边管理、相似卡检索与增量向量重建
- Phase 4 AI 伴学 RAG 增强与全端接入：`RagContextRetriever` 自动召回用户笔记、图谱邻接点与语义相似卡并输出 `ragSources` 引用溯源；Web 新增 `/learn/exam` 与 `/learn/graph`，小程序 `utils/request.js` 同步补齐 v2.0 API 契约
- 数据库迁移：`sql/V2.0_20261219_exam_graph_rag.sql` 幂等扩展 `biz_user_learning_profile`、`sys_config` 并新建 6 张表（`biz_exam_paper`/`biz_exam_question`/`biz_exam_attempt`/`biz_exam_answer`/`biz_knowledge_edge`/`biz_card_embedding`）

### v1.9 (2026-12-17)

**新功能：FSRS-4.5 下一代记忆算法与自适应备考路线图**
- Phase 1 FSRS-4.5 记忆算法引擎：实现 17 维默认权重的 FSRS-4.5（Difficulty / Stability / Retrievability 三要素 + 均值回归防 Ease Hell），通过 `MemorySchedulerDispatcher` 与既有 SM-2 并行共存，提供 `Sm2ToFsrsMigrator` 历史进度无损平滑迁移
- Phase 2 单卡预览与负荷模拟：`/learning/fsrs/preview/{cardId}`、`/retention-forecast`、`/migrate`、`/settings` 支持四档预计下次间隔实时预览、可调目标记忆保留率（80%–95%）与未来 7–30 天负荷模拟
- Phase 3 自适应备考路线图：`AdaptiveRoadmapPlanner` 按目标考试日期、考前冲刺留白与章节目录树自动拆解周里程碑，`/learning/roadmap/*` 提供活跃路线图、进度偏差预警（`ON_TRACK`/`BEHIND`）、一键动态重排及「今日新学 + 今日复习」统一执行清单
- Phase 4 全端接入：Web 新增 `/learn/roadmap` 页面与 API 封装；微信小程序新增 `pages/roadmap`；Android / 鸿蒙 NEXT / iOS 同步内置 17 维一致的 `FsrsAlgorithm` 数学引擎
- 数据库迁移：`sql/V1.9_20261217_fsrs_and_roadmap.sql` 幂等扩展 `biz_user_progress` 4 字段、`biz_user_learning_profile` 2 字段，并新建 `biz_study_roadmap` 与 `biz_roadmap_milestone`

### v1.8 (2026-12-16)

**新功能：全端齐平与极致学习体验**
- Phase 1 离线增量同步引擎：新增 `biz_offline_sync_log` 幂等去重表与 `/learning/sync/pack`、`/push`、`/status` 三个接口，支持按科目/卡组增量拉取离线卡片包与弱网/无网复习记录批量幂等回放（时钟偏移钳位 + 单条异常隔离）
- Phase 2 Web 学习端 PC 体验升级：新增 `useStudyShortcuts.ts` 全套键盘快捷键（Space/Enter 翻转与揭晓 Cloze、1/2/3 评分、←/→/K/J 切卡、F 收藏、A 伴学、? 帮助浮层），补齐 `/learn/review`（智能复习与防堆积分散）、`/learn/history`（学习历史与笔记）、`/learn/stats`（学习报告与激励总览）
- Phase 3 微信小程序四大模块齐平：按新 Design Token 与无 Emoji 规范新增 `review-plan`（智能复习计划）、`incentive`（激励中心）、`report`（学习报告与薄弱点）、`email-auth`（邮箱登录/注册/找回密码）
- Phase 4 三原生端统一与离线同步：Android `Color.kt` 与鸿蒙 NEXT `ThemeTokens.ets` 对齐 Indigo Design Token，并在 Android / 鸿蒙 NEXT / iOS 同步补齐离线同步模型、API Service 与本地缓存队列

### v1.7 (2026-12-16)

**新功能：多学科内容生产与导入导出闭环**
- Phase 1 教材异步抽卡引擎：隔离线程池 `pipelineAsyncExecutor` + `BookPipelineRunner` 安全子进程（参数数组防注入、路径穿越校验、环境变量透传 LLM Key），`/content/pipeline/jobs*` 支持上传 PDF/EPUB/Markdown/TXT、分阶段进度追踪、断点续跑与任务取消
- Phase 2 质检分档审阅与审批/章节打通：`/content/pipeline/jobs/{jobId}/cards` 与 `/commit` 支持可视化审阅 `passed`/`review`/`rejected` 候选卡与 `qa_report.md`，公共组件 `CardBatchImportSupport` 支持正面指纹去重（SKIP/UPDATE）、按章节面包屑自动建树并支持直发或推送至 `biz_card_draft` 审批流
- Phase 3 多格式批量导入导出中心：`CardFileParser`（JSON / 标题式与 QA 式 Markdown / Anki TSV，自动识别 Cloze）与 `CardFileExporter`（JSON / 按章节分组 Markdown 讲义 / Anki 2.1+ 标准头 TSV / 纯 JDK ZIP 打包），`/content/transfer/*` 支持 Dry-Run 预演缓存 → 确认落库与流式下载，学习端 `/learning/deck/{deckId}/export` 支持个人卡组导出（归属校验 + Redis 每日频控）
- Phase 4 存量题库健康度巡检：`CardHealthScanner` 毫秒级扫描乱码、正反面长度、LaTeX 闭合、Cloze 语法、同科目重复标题与未归章节，`/content/quality/*` 提供报告、问题分页与事务合并重复卡；`card-ui` 新增「教材抽卡流水线」「导入导出中心」「题库健康度」管理页，并在「我的卡组」增加导出入口
- 数据库迁移：`sql/V1.7_20261216_content_pipeline_and_transfer.sql` 幂等新增 `pipeline.*` 7 项配置及 `biz_pipeline_job` / `biz_pipeline_stage_log` / `biz_transfer_log` 三张表

### v1.6 (2026-12-15)

**新功能：深度备考内容增强（章节树 + 挖空卡 + 收藏/错题/卡组 + 冲刺快测）**
- Phase 1 章节目录树：`/chapter/*` 多级章节 CRUD/树形查询/批量归类/标签自动匹配(dryRun)；登录态聚合每章 `totalCards`/`masteredCards`/`dueCards`/`masteryRate`（父节点汇总子节点）；`biz_card` 扩展 `chapter_id`，查卡接口支持按章节（含子章节）过滤；card-ui 新增章节管理与学习端章节视图，card-mini 新增按章节学习页
- Phase 2 挖空卡片：`CardType`(QA/CLOZE) 枚举与 `ClozeSyntaxUtil`（`{{c1::答案::提示}}`/`{{答案}}`，跳过 LaTeX 单大括号）；卡片新增/编辑/审批/草稿全流程 `cardType` 校验；Web `renderClozeMarkdown` 与小程序 markdown-render 逐空揭晓交互；编辑器「一键设为挖空」与双态实时预览
- Phase 3 收藏夹/自动错题本/自定义卡组：`/learning/favorite/*` 幂等收藏；`/learning/wrong-book/*` 动态归集（不熟/连续失败/薄弱点）与掌握后自动移出；`/learning/deck/*` 卡组 CRUD（单用户≤30、单组≤500）、8 位分享码预览与一键克隆（仅公开卡组且仅已审核卡片）；全部接口身份取自 `SecurityUtils`，改删严格校验归属防 IDOR
- Phase 4 冲刺快测：`QuizMode` 枚举与 `SprintQuizGenerator`（WEAK_FIRST/CHAPTER/DECK/RANDOM 四种组卷、题池不足降级）；`/learning/quiz/*` 开考落表→单题自评→交卷诊断报告（综合得分/分章节科目正确率/最慢 Top3/错题列表），支持 `syncToSm2=true` 错题回流 SM-2 复习计划；Web/小程序快测页与历史成绩趋势，iOS/Android/鸿蒙同步补齐 API Service/Model 契约
- 数据库迁移：`sql/V1.6_20261215_deep_study_features.sql` 幂等扩展 `biz_card` 2 字段并新建 6 张表（`biz_chapter`/`biz_user_favorite`/`biz_user_deck`/`biz_user_deck_card`/`biz_quiz_session`/`biz_quiz_item`）

**质量门禁：** 后端 `mvn clean test` 全绿，`check_jdk8.py`/`verify-architecture.ps1`（7 项全 0）/`npm run build`/`verify_mini_ui.py`（5 项全绿）均通过；新增 `ClozeSyntaxUtilTest`/`BizChapterServiceTest`/`UserDeckServiceTest`/`WrongBookServiceTest`/`SprintQuizGeneratorTest` 五个单元测试。

### v1.5 (2026-12-15)

**新功能：**
- AI 伴学与智能制卡：管理后台「系统管理 > AI 配置」动态配置模型/开关/配额与连通性测试；`/ai/convert/v2` 两阶段（考点提纲 + 结构化闪卡）生成、规则质检评分与可编辑预览批量入库（发布/审批）；`/ai/usage/stats` Token 消耗统计
- AI 伴学助教：`/ai/companion/*` 提供深入讲解、易混对比（共享标签关联卡片）、费曼自测批改与历史记录、配额查询；卡片共享缓存（`content_hash` 变更自动失效）、Redis 每日配额限流与调用审计；Web 学习端、微信小程序及 iOS/Android/鸿蒙 API 层接入
- 智能复习引擎：四维优先级评分（遗忘超期/薄弱连续重来/难度/冲刺紧迫度）、SM-2 进度联动维护 `fail_streak`/`last_quality`/`predicted_forget_date`/`last_review_interval`、`/learning/smart-review/*` 今日队列/上限/一键顺延分散（Load Balancer）/学习画像与提醒偏好，活跃时段画像定时聚合
- 多通道复习提醒：站内通知中心 `/notification/*`、HTML 复习摘要邮件、推送通道预留；`ReviewReminderScheduler` 按用户偏好小时触发，支持免打扰时段与按日按渠道幂等防重
- 数据库迁移：`sql/V1.5_20261215_ai_and_smart_review.sql` 幂等新增 6 张表、9 项 `sys_config`、`biz_user_progress` 4 个扩展字段与「AI 配置」菜单

### v1.4 (2026-05-25)

**新功能：**
- Android 客户端：使用 Kotlin + Jetpack Compose 完整实现，功能与 iOS 一致
- 鸿蒙 NEXT 客户端：使用 ArkTS + ArkUI 完整实现，功能与 iOS 一致
- 两个新客户端均支持 SM-2 间隔重复算法、52个 API 端点、全部功能模块
- Android 支持国内应用市场发布（华为、小米、OPPO、vivo、应用宝、360、百度）

**优化：**
- Android 客户端适配：隐私政策弹窗、POST_NOTIFICATIONS 权限、网络安全配置、签名框架、ProGuard 混淆
- 鸿蒙客户端使用 `BuildProfile.isDebugMode()` 自动切换 Debug/Release 环境
- 更新 .gitignore 支持 Android 和鸿蒙 NEXT 项目

### v1.3 (2026-05-06)

**新功能：**
- 激励系统：成就系统、用户等级与经验值、排行榜、学习目标管理，三端同步实现
- 学习报告：统计快照、趋势分析、薄弱知识点识别、学习习惯分析、科目深度分析，三端同步实现
- 邮箱注册/登录：支持邮箱验证码注册、邮箱+密码登录，三端同步实现
- 忘记密码：通过邮箱验证码重置密码，三端同步实现
- 邮箱激活可配置化：管理员可在「系统管理 > 邮箱配置」中开关激活流程及配置激活链接地址
- 登录页面全新UI：左右分栏布局、Tab切换登录/注册、渐变按钮、响应式适配
- iOS新增页面：激励中心、成就列表、排行榜、经验日志、目标设置、学习报告、连续学习详情、薄弱知识点
- Web管理后台新增：激励仪表盘、成就管理、排行榜、学习报告页面

**优化：**
- SQL脚本整合归档：按日期目录组织，合并生成完整数据库初始化脚本
- 修复用户管理分配角色时Content-Type不正确的问题
- 修复iOS端EmailAuthApiService和ForgotPasswordView未加入Xcode项目的编译错误
- sys_config表新增激励系统、学习报告、邮箱配置等配置项

### v1.2 (2026-05-05)

**新功能：**
- 评论点赞/踩系统：支持三态切换（喜欢/不喜欢/取消）
- 评论回复功能：支持对评论进行回复
- 笔记管理：Web端笔记管理改为按用户名搜索，使用子查询优化
- 小程序新增评论列表、笔记列表页面

**优化：**
- iOS端重构APIService为模块化架构（7个子服务+门面模式）
- 评论列表按喜欢数>回复数>时间降序排序
- Web端专业/评论/笔记/反馈管理列表按ID升序排序
- 修复回复提交时缺少card_id的SQL错误
- 修复回复用户名显示为匿名用户的问题

### v1.1 (2026-05-04)

**新功能：**
- 学习功能完善与SM2算法支持
- 数据统计功能增强
- 今日学习/今日掌握卡片点击跳转
- 用户反馈系统与卡片审批流程

**优化：**
- 统计查询去重与日期边界修复
- iOS反馈、卡片选择、分页字段名等多项修复

### v1.0 (2026-04)

**初始版本：**
- 后端Spring Boot完整API实现
- 管理后台Vue 3 + Element Plus
- 小程序Uni-app完整功能
- iOS SwiftUI客户端
- SM-2间隔重复算法
- 复习计划系统
- Docker部署支持

## 部署脚本
文件清单

    1. 主管理脚本 card-learn.sh

    使用方法：

     1 ./card-learn.sh <命令> [参数]

    支持命令：

    ┌─────────────┬───────────────┐
    │ 命令        │ 功能          │
    ├─────────────┼───────────────┤
    │ start       │ 启动服务      │
    ├─────────────┼───────────────┤
    │ stop        │ 停止服务      │
    ├─────────────┼───────────────┤
    │ restart     │ 重启服务      │
    ├─────────────┼───────────────┤
    │ status      │ 查看运行状态  │
    ├─────────────┼───────────────┤
    │ clean       │ 清理日志      │
    ├─────────────┼───────────────┤
    │ logs [type] │ 查看日志      │
    ├─────────────┼───────────────┤
    │ tail [type] │ 实时查看日志  │
    ├─────────────┼───────────────┤
    │ jvm         │ 显示 JVM 配置 │
    └─────────────┴───────────────┘


    环境变量配置：

     1 export JVM_XMS=512m        # 初始堆内存
     2 export JVM_XMX=1024m       # 最大堆内存
     3 export GC_TYPE=G1          # GC 类型 (G1/CMS/Parallel)
     4 export LOG_RETENTION_DAYS=7  # 日志保留天数

    2. 日志清理脚本 scripts/clean_logs.sh

    定时任务配置（crontab）：

     1 # 每天凌晨3点执行日志清理
     2 0 3 * * * /path/to/card-learn-boot/scripts/clean_logs.sh >> logs/clean.log 2>&1

    3. 配置文件 conf/application.yml
     - 生产环境配置示例
     - 放在 jar 同级目录的 conf/ 下

    4. Logback 配置 src/main/resources/logback-spring.xml
     - 按日期和大小滚动
     - 自动清理过期日志
     - 区分开发和生产环境

    目录结构

      1 card-learn-boot/
      2   ├── card-learn.jar          # jar 文件
      3   ├── card-learn.sh           # 管理脚本
      4   ├── conf/
      5   │   └── application.yml     # 配置文件
      6   ├── logs/
      7   │   ├── console.log         # 控制台日志
      8   │   ├── gc.log              # GC 日志
      9   │   ├── card-learn.log      # 应用日志
     10   │   └── card-learn-error.log # 错误日志
     11   ├── scripts/
     12   │   └── clean_logs.sh       # 日志清理脚本
     13   └── card-learn-boot.pid     # PID 文件

    JVM 配置说明

    脚本默认配置：
     - 内存: -Xms256m -Xmx512m
     - GC: G1GC，带详细日志输出
     - OOM处理: 自动生成 heap dump
     - 错误日志: JVM crash 日志自动保存


## License

MIT