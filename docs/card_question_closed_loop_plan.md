# Card ↔ Question 深度闭环改造架构与实施文档（v7.4）

> 本文档系统梳理 `card_learn` 当前“知识卡片”与“统一题库”之间存在的 **6 大维度、12 处核心断层**，并给出完整落地的后端 + Web 端闭环方案与多端演进路线。

---

## 一、现状断层全景诊断

经全仓代码审计，除 `module/question` 自身外，此前其他业务模块（`learning`、`report`、`incentive`、`content`、`ai`）对 `IQuestionBankService` 的调用数为 **0**；学习流仅打通了表层跳转，核心引擎仍彼此割裂：

| 维度 | 编号 | 核心断层现象 | 根因定位 |
|---|---|---|---|
| **底层算法与复习调度** | G1 | FSRS / SM-2 复习调度完全不感知刷题结果，做错题只弹窗提示手动降级，做对题不正向巩固卡片 | `QuestionDrillHelper.submitAttempt()` 未反向联动 `BizUserProgress` / 复习调度 |
| **底层算法与复习调度** | G2 | `BizQuestionCardRel` 已存 `optionKey` 与 4 种语义角色（`PRIMARY`/`SECONDARY`/`PREREQUISITE`/`DISTRACTOR`），判分时未做精准归因 | 判分返回未按用户错选选项匹配干扰卡，也未分离前置补基卡 |
| **底层算法与复习调度** | G3 | 备考就绪度/风险预测/薄弱点诊断未纳入题库做错率 | `ReadinessServiceImpl` 等未接入题库正确率与错题加权 |
| **高频学习流** | G4 | 刷卡标「掌握」缺少高频真题快检触发；题库「去刷此卡」带 `?cardId=xxx` 跳转在卡片超出前 200 条队列时会落空 | `learn/study/index.vue` 未兜底单卡拉取，且评分后无真题验真微闭环 |
| **高频学习流** | G5 | 错题本、按章节学习、学习首页全部遗漏“题目”维度 | `learn/wrong-book`、`learn/chapter`、`learn/index.vue` 仅对接卡片接口 |
| **高频学习流** | G6 | 真题模考（`biz_exam_question`）与统一题库（`biz_question`）为两套独立数据源，模考错题不回流题库 | `ExamServiceImpl` 交卷未同步写入题库统计 |
| **打卡与正反馈** | G7 | 刷题不计入每日打卡、热力图、学习报告与经验值（EXP） | `QuestionDrillHelper` 未调用 `IIncentiveService` / `StreakService` |
| **AI 与知识沉淀** | G8 | 题库无法一键带题干+错选+关联卡进入 AI 伴学深挖 | `QuestionStageCard` 缺少 AI 伴学上下文直达 |
| **AI 与知识沉淀** | G9 | 卡片个人笔记（`CardNoteDrawer`）与题目解题心得（`personal_note`）互相隔离 | 刷卡笔记抽屉未聚合展示关联真题的解题心得 |
| **半成品字段治理** | G10 | `stageCode`（学段）、`scoringRubricJson`（主观题采分点）、`sourceUrl`（原题链接）、`examFrequency` 已落库但前端未消费 | `QuestionStageCard` 与 `QuestionFilterBar` 未渲染/联动这些字段 |
| **数据健康治理** | G11 | 缺少题库健康度巡检（未关联卡、无解析、孤儿关联）与一键清理 | 管理端仅巡检卡片，未提供题库健康诊断与孤儿关联清理 |
| **多端与同步** | G12 | 小程序 / iOS / Android / 鸿蒙 4 端与离线备份尚未接入题库接口 | 规划为 Phase 3 多端对齐任务 |

---

## 二、v7.4 闭环实施蓝图（后端 + Web 全栈落地）

### 1. 刷题 → 卡片进度、精准干扰项归因与激励打卡闭环（解决 G1、G2、G7）
- **精准选项级错因溯源（`QuestionAttemptResultVO` 扩展）**：
  - 判分错误时，按用户选择的 `userAnswer` 匹配 `biz_question_card_rel.option_key` 及 `relation_role = 'DISTRACTOR'`，输出 `matchedDistractorCards`（精准命中“你为什么错选了这个干扰项”）；
  - 同步提取 `relation_role = 'PREREQUISITE'` 作为 `prerequisiteCards`（优先补基卡）。
- **卡片进度双向自动联动（`QuestionDrillHelper.submitAttempt`）**：
  - 新增入参 `autoDemoteOnWrong`（布尔，支持刷题页与抽屉持久化开关）：答错时自动将假会卡片降级为 `status = 1`（模糊/待巩固）并提前 `nextReviewTime = now`，返回 `autoDemotedCardIds`；
  - 答对时自动对关联的 `PRIMARY` 卡片做轻量正向巩固（更新 `lastReviewTime`、`reviewCount + 1`，若此前已掌握则适度拉长 `nextReviewTime`），返回 `reinforcedCardTitles`。
- **每日打卡与 EXP 激励打通**：
  - 在 `QuestionDrillHelper.submitAttempt` 中通过 `IIncentiveService` 与 `StreakService`（跨模块严格走 Service 接口，遵守 `module-boundary` 门禁）：
    - 自动记录当日学习连续打卡（`streakService.recordStudy(userId)`）；
    - 按题幂等发放刷题经验（做对 +5 EXP，提交作答 +2 EXP，防重复刷分）并返回 `expAwarded`。

### 2. 章节题库统计、首页今日刷题看板与笔记互通 API（解决 G5、G9、G10）
- **`GET /learning/questions/today-summary`**：返回用户今日刷题数、今日答对数、待攻克错题总数、已收藏题数、近 7 天正确率，供学习首页（`learn/index.vue`）直接展示与一键跳转。
- **`GET /learning/questions/chapter-summary?subjectId=...`**：按 `chapter_id` 聚合每章总题数、真题数、用户已做数与正确数，供按章节学习页（`learn/chapter/index.vue`）展示每章真题徽标并支持「刷本章题」直达 `/learn/question-bank?subjectId=...&chapterId=...`。
- **`GET /learning/questions/card-notes-bridge?cardId=...`**：聚合返回某张卡片关联的所有题目中用户写过的 `personalNote`（含题干摘要、题源徽标、最近对错状态），供 `CardNoteDrawer` 展示「关联真题解题心得」。
- **`GET /learning/questions/drill` 增强**：完整支持 `chapterId`、`stageCode` 筛选参数，并在前端支持从路由 `?chapterId=...&userFilter=WRONG` 直接落地筛选。

### 3. 管理端题库健康度诊断与孤儿关联一键清理（解决 G11）
- **`GET /content/question-bank/health`**：返回题库健康报告（总题数、未关联卡片题数、缺失文字解析题数、重复内容哈希组数、指向已删除卡片的孤儿关联数）。
- **`POST /content/question-bank/health/clean-orphans`**：一键清理指向已逻辑删除/不存在卡片的 `biz_question_card_rel` 孤儿记录，保障双向关联数据纯净。

### 4. 前端全链路闭环改造（解决 G4、G5、G8、G9、G10、G11）
1. **刷卡页（[learn/study/index.vue](file:///d:/coding/github_self/card_learn/card-ui/src/views/learn/study/index.vue)）**：
   - 修复 `?cardId=xxx` 精准定位：若目标卡不在默认队列中，通过单卡接口兜底拉取并置顶展示，彻底杜绝跳卡落空；
   - 新增「掌握 → 1 题真题验真」微闭环：当用户给关联了题目的卡片点击「掌握」时，弹出轻量提示条支持一键打开 `CardQuestionDrawer` 立刻做题防假会。
2. **卡片笔记抽屉（[CardNoteDrawer.vue](file:///d:/coding/github_self/card_learn/card-ui/src/views/learn/study/components/CardNoteDrawer.vue)）**：
   - 底部新增「关联真题解题心得」联动区，展示用户在题库里为关联题目写下的避坑口诀与错因，并支持一键跳转对应题目。
3. **学习端题库页（[QuestionStageCard.vue](file:///d:/coding/github_self/card_learn/card-ui/src/views/learn/question-bank/components/QuestionStageCard.vue) & [learn/question-bank/index.vue](file:///d:/coding/github_self/card_learn/card-ui/src/views/learn/question-bank/index.vue)）**：
   - 展示**选项级精准干扰卡预警**（`matchedDistractorCards`）与**前置补基卡**（`prerequisiteCards`）以及正向巩固提示（`reinforcedCardTitles`）与获得 EXP 提示；
   - 主观题/代码题解析 `scoringRubricJson`，提供**采分点逐条勾选自评**；
   - 展示可点击的 `sourceUrl` 原题外部溯源链接；
   - 提供**「🤖 带本题去 AI 伴学深挖」**按钮（将题干、错选、解析与关联卡摘要直接传入 `/learn/ai-hub`）；
   - 支持 `chapterId`、`userFilter` URL 参数初始化，以及「错题自动降级假会卡」持久化开关。
4. **统一错题本（[learn/wrong-book/index.vue](file:///d:/coding/github_self/card_learn/card-ui/src/views/learn/wrong-book/index.vue)）**：
   - 新增**「错题真题」Tab**（带待攻克错题数量徽标），支持按科目/错因筛选错题、查看关联知识卡一键回刷、一键进入题库错题专练。
5. **学习首页（[learn/index.vue](file:///d:/coding/github_self/card_learn/card-ui/src/views/learn/index.vue)）**：
   - 在今日目标与状态区接入「今日刷题 / 待攻克错题」实时进度条与直达按钮。
6. **按章节学习（[learn/chapter/index.vue](file:///d:/coding/github_self/card_learn/card-ui/src/views/learn/chapter/index.vue)）**：
   - 每章展示「关联真题 N 题 · 正确率 XX%」标签，并在「开始本章刷卡」旁新增「刷本章题」直达按钮。
7. **管理端题库管理（[content/question-bank/index.vue](file:///d:/coding/github_self/card_learn/card-ui/src/views/content/question-bank/index.vue)）**：
   - 顶部增加「题库健康巡检」诊断条与一键清理孤儿关联按钮。

---

## 三、多端与后续演进路线（Phase 3，记录备忘）
- **G6 深度融合**：将 `ExamServiceImpl` 老模考卷与 `biz_question` 全面统一数据流（交卷自动回流 `biz_question_attempt`）；
- **G3 算法深度加权**：在 `ReadinessServiceImpl`、`StudyRoadmapServiceImpl` 与 `FsrsServiceImpl` 中引入题库错题惩罚因子与考频权重；
- **G12 多端覆盖**：在 `card-mini`、`card-ios`、`card-android`、`card-next` 同步补齐 `/learning/questions/*` 刷题与卡片双向抽屉。

---

## 四、验收标准（Definition of Done）
1. 后端：`mvn -f card-learn-boot/pom.xml test` 全绿（新增闭环单测覆盖精准干扰项、自动降级/正向巩固、打卡 EXP、章节汇总、健康巡检）。
2. 前端：`npx vue-tsc --noEmit` 0 错误、`npm run test:run` 全绿、`npm run build` 通过。
3. 门禁：`python scripts/quality_gate.py` 9/9 PASSED（`jdk8`、`module-boundary`、`select-star`、`mojibake` 全部 0 违规）。
