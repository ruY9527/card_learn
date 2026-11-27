# `card_learn` 全栈项目深度审计与迭代评估报告

> **审计日期**：2026-11-27  
> **覆盖范围**：后端 (`card-learn-boot`)、Web 管理后台 (`card-ui`)、iOS (`card-ios`)、Android (`card-android`)、鸿蒙 NEXT (`card-next`)、微信小程序 (`card-mini`)、数据库与 Docker 部署 (`sql/`, `docker-compose.yml`)、`plan/` 规划文档。
>
> **总体结论**：项目功能覆盖面广、业务模型较完整，但当前处于**「功能快速堆砌期」**，存在**多项致命级（Critical）安全漏洞、核心业务逻辑 Bug、多端接口契约不一致，以及大量 UI 界面与交互缺陷**。建议先集中完成 **P0 级安全加固与核心稳定性修复**，再推进智能化功能迭代。

---

## 一、各端健康度总览

| 模块 | 技术栈 | 健康度 | 核心问题概览 |
|---|---|---|---|
| **后端 (`card-learn-boot`)** | Spring Boot 2.7 + MyBatis-Plus | 🔴 **高危** | 零 RBAC 鉴权（普通用户可调用所有管理接口）、请求日志明文记录密码与 JWT、大量接口 `permitAll` 导致未登录越权、已注销邮箱重新注册静默失败、学习报告序列化崩溃、等级进度负数、累计成就无法解锁 |
| **管理后台 (`card-ui`)** | Vue 3 + Element Plus | 🔴 **高危** | 存储型 XSS、Nginx/Vite 代理与 SPA 路由 `/admin/*` 和 `/auth/activate` 冲突、登录/注册表单校验完全失效、菜单树子菜单被清空、请求日志卡在第 1 页、Token 过期不跳登录 |
| **iOS 客户端 (`card-ios`)** | SwiftUI | 🟡 **中等** | 完成度最高的移动端；存在周榜/连击榜永远第 0 名、通知深链占位页、SM-2 取整偏差、缺少块级 Markdown/LaTeX 渲染、明文 HTTP |
| **Android 客户端 (`card-android`)** | Kotlin + Jetpack Compose | 🔴 **高危** | Release 包 100% 接口 404（Retrofit 前导 `/` 吞掉 `/api`）、大量入口为 `/* TODO */` 空壳、注册/发验证码失败仍提示成功、删除账号密码错误也会强退、生产环境开启 BODY 日志泄露密码 |
| **鸿蒙 NEXT (`card-next`)** | ArkTS + ArkUI | 🔴 **不可用** | 系统性接口/模型字段不匹配（几乎全线字段名与后端不符）、非 UI 类非法调用 `getContext(this)`、3D 翻转动画缺 `angle` 失效、Tab 切换无效 |
| **微信小程序 (`card-mini`)** | 原生 WXML/JS | 🔴 **高危** | 点赞/删除笔记/编辑笔记/删除回复全部 400 报错、评论嵌套循环变量遮蔽、Markdown/LaTeX 实际未渲染（仅纯文本）、WXML 内非法调用 `.substring()`、生产配置为明文 HTTP:180 |
| **数据库与部署 (`sql/`, Docker)** | MySQL 8 + Redis + Docker | 🔴 **高危** | `sys_user` 缺 `username` 唯一索引且 `email` 默认 `''` 与唯一索引冲突、`biz_user_progress` 缺联合唯一索引、Docker 初始化挂载两份全量 SQL、前端健康检查缺 `curl` 永久 `unhealthy` |

---

## 二、后端核心逻辑与安全 Bug (`card-learn-boot`)

### 2.1 安全与认证漏洞

#### [CRITICAL] 2.1.1 完全缺失 RBAC / 管理员角色拦截
- **位置**：
  - `card-learn-boot/src/main/java/com/card/learn/config/SecurityConfig.java:22, 63-112`
  - `card-learn-boot/src/main/java/com/card/learn/filter/JwtAuthenticationFilter.java:69-71`
  - `card-learn-boot/src/main/java/com/card/learn/controller/SysUserController.java:28-137`（及全部 `Admin*Controller`、`Sys*Controller`、`Biz*Controller`、`AiController`）
- **根因**：`JwtAuthenticationFilter` 硬编码给每个用户赋予 `ROLE_USER`，未从 `SysRole`/`SysMenu` 加载角色与权限；`SecurityConfig` 未启用 `@EnableGlobalMethodSecurity(prePostEnabled = true)`，也未对 `/system/**`、`/admin/**`、`/card/audit/**` 等管理路径设置角色限制。
- **后果**：任意普通注册用户可直接重置管理员密码、分配角色、删除用户、审批卡片。
- **修复建议**：在 `JwtAuthenticationFilter` 加载真实角色/权限；开启方法级安全或配置 URL 角色匹配（如 `hasRole("ADMIN")` / `@PreAuthorize`）；并自定义 `AuthenticationEntryPoint` 返回 HTTP 401（而非默认 403）。

#### [CRITICAL] 2.1.2 请求日志将明文密码与签发 JWT 写入数据库与控制台
- **位置**：`card-learn-boot/src/main/java/com/card/learn/config/RequestLogAspect.java:48, 101-132, 160-166, 176`
- **根因**：拦截所有非 GET 方法后直接 `JSON.toJSONString()` 序列化参数和返回值写入 `sys_request_log` 与日志，未对敏感字段脱敏。
- **修复建议**：对 `password`、`oldPassword`、`newPassword`、`confirmPassword`、`token`、`accessToken`、`refreshToken`、`code`、`captcha` 等字段进行脱敏替换（`******`），或跳过记录登录/改密/注销接口的敏感载荷。

#### [CRITICAL] 2.1.3 大量接口 `permitAll` 导致未登录越权读写（IDOR）
- **位置**：
  - `card-learn-boot/src/main/java/com/card/learn/config/SecurityConfig.java:84-109`
  - `card-learn-boot/src/main/java/com/card/learn/controller/LearningController.java:30-78`（含管理接口 `GET /learning/admin/review-plan`）
  - `card-learn-boot/src/main/java/com/card/learn/controller/IncentiveController.java:30-131`
  - `card-learn-boot/src/main/java/com/card/learn/controller/LearningReportController.java:33-88`
  - `card-learn-boot/src/main/java/com/card/learn/controller/DashboardController.java:46-93`
  - `card-learn-boot/src/main/java/com/card/learn/controller/MiniCommentController.java:33-114`
  - `card-learn-boot/src/main/java/com/card/learn/controller/MiniReplyController.java:31-72`
  - `card-learn-boot/src/main/java/com/card/learn/controller/MiniLikeController.java:26-47`
  - `card-learn-boot/src/main/java/com/card/learn/controller/MiniFeedbackController.java:29-66`
  - `card-learn-boot/src/main/java/com/card/learn/controller/MiniProgramController.java:474-512, 655-792`
- **根因**：将大量需要用户身份的接口设为 `.permitAll()`，且直接信任前端传参 `userId` 而非从 `SecurityContextHolder` 获取当前登录用户 ID。
- **修复建议**：收紧 `permitAll` 仅保留公开只读数据（专业、科目、公开卡片列表、冲刺倒计时、登录注册验证码）；所有写操作、私有笔记、学习报告、个人进度、反馈详情和 `/learning/admin/**`、`/dashboard/**` 必须鉴权并校验资源归属（从 JWT Principal 获取 `userId`）。

#### [HIGH] 2.1.4 邮箱验证码与图形验证码无防爆破，禁用/登出不吊销 Token
- **位置**：
  - `card-learn-boot/src/main/java/com/card/learn/service/impl/EmailAuthServiceImpl.java:137-147, 290-300, 312-316`
  - `card-learn-boot/src/main/java/com/card/learn/controller/SysLoginController.java:76-84, 186-190`
  - `card-learn-boot/src/main/java/com/card/learn/filter/JwtAuthenticationFilter.java:60-74`
- **根因**：6 位邮箱验证码用 `new Random()` 生成，校验失败时不计次/不失效，300s 内可暴力枚举重置密码；图形验证码校验失败也不失效；`JwtAuthenticationFilter` 未校验 `user.getStatus()`，登出 `/auth/logout` 为空实现。
- **修复建议**：改用 `SecureRandom`；验证码增加错误次数上限（如 5 次失败即作废 key）；`JwtAuthenticationFilter` 校验账号状态与 Redis Token 黑名单/版本号（改密、禁用、登出时失效旧 Token）。

#### [HIGH] 2.1.5 默认 JWT 密钥与数据库/Redis 密码硬编码
- **位置**：`card-learn-boot/conf/application.yml:20, 33, 86`、`card-learn-boot/src/main/resources/application.yml:13, 17, 57`、`card-learn-boot/src/main/resources/application-docker.yml:55`
- **修复建议**：生产配置强制从环境变量注入 `JWT_SECRET`（启动时若为弱默认密钥则拒绝启动），统一开发与容器配置。

#### [MEDIUM] 2.1.6 评论提交存在 Mass Assignment 风险
- **位置**：`card-learn-boot/src/main/java/com/card/learn/controller/MiniCommentController.java:35`、`BizCardCommentServiceImpl.java:63-68`
- **根因**：直接绑定实体 `BizCardComment`，未清空 `likeCount`/`dislikeCount`/`replyCount`/`adminReply`/`feedbackId`。
- **修复建议**：使用专用 DTO 接收评论内容，服务端强制初始化计数字段为 0、管理回复字段为 null。

---

### 2.2 核心业务逻辑 Bug

#### [CRITICAL] 2.2.1 已注销邮箱重新注册静默更新 0 行（`@TableLogic` 陷阱）
- **位置**：`EmailAuthServiceImpl.java:154-164`、`SysUser.java:36-37`
- **根因**：`SysUser.delFlag` 标有 `@TableLogic`，`userService.updateById(user)` 自动附加 `AND del_flag = '0'`，无法将 `del_flag = '2'` 的已注销账号恢复为 `'0'`，且未清理 Redis 中的 `user:deleted:<username>`。
- **修复建议**：在 `SysUserMapper` 中编写自定义 SQL（绕过 `@TableLogic`）显式 `UPDATE sys_user SET del_flag = '0', ... WHERE user_id = #{userId}`，并删除 Redis 注销标记。

#### [HIGH] 2.2.2 学习报告序列化/反序列化必然崩溃
- **位置**：`card-learn-boot/src/main/java/com/card/learn/service/impl/ReportServiceImpl.java:56, 135, 468`
- **根因**：手动 `new ObjectMapper()` 未注册 `JavaTimeModule`，处理含 `LocalDate` 的 `ReportDetailVO` 时抛 `InvalidDefinitionException`。
- **修复建议**：改为 `@Autowired private ObjectMapper objectMapper;` 注入 Spring 管理的实例。

#### [HIGH] 2.2.3 等级进度计算越界出现负数（`-50.0%`）
- **位置**：`card-learn-boot/src/main/java/com/card/learn/service/impl/IncentiveServiceImpl.java:34, 187-205, 349-366`
- **根因**：`LEVEL_EXP = {0, 100, 300, ...}` 下标 0 为 0 XP，新用户 `level = 1, totalExp = 0`，但 `getLevelInfo()` 取 `LEVEL_EXP[1] = 100` 作为当前级起点，导致 `progressExp = -100`、`progressPercent = -50.0%`。
- **修复建议**：统一 1-indexed 约定（`LEVEL_EXP` 改为 `{0, 0, 100, 300, ...}` 或统一使用 `LEVEL_EXP[level - 1]`），并将 `progressPercent` 钳位在 `[0.0, 100.0]`。

#### [HIGH] 2.2.4 累计型成就只查今日数量（永远无法解锁）& 刷分漏洞
- **位置**：`IncentiveServiceImpl.java:127-175, 424-491`、`LearningServiceImpl.java:251-255`
- **根因**：
  1. `getDailyCountSum()` 只查 `LocalDate.now()` 一天，导致 50/1000 张累计成就无法解锁。
  2. `checkAndUnlockAchievement()` 从未更新 `leveledUp = true`。
  3. `checkSocialAchievement()` 仅凭入参 `actionType` 就发成就，不校验真实评论/投稿记录。
  4. `submitSimpleReview()` 无去重/冷却，反复点击同一卡片可无限刷经验。
  5. `updateGoalProgress()` 新增记录硬编码 `completed = 0`，当 `targetCount <= 1` 时未标记完成。
- **修复建议**：新增 SQL `SUM(learn_count)` / `SUM(master_count)` 查历史总计；按 `(userId, cardId, date, action)` 对发经验做幂等去重；社交成就改为校验真实表数据；修正 `leveledUp` 与 `completed` 判断。

#### [HIGH] 2.2.5 SM-2 算法、复习计划与连击逻辑多处矛盾
- **位置**：`LearningServiceImpl.java:85-154, 158-281, 353-363, 432-468`、`BizReviewPlanMapper.xml:85-90`、`MiniProgramController.java:474-512`
- **根因**：
  1. `submitReview()` 解析 `ZonedDateTime` 后直接 `.toLocalDateTime()` 丢失时区转换（应先 `.withZoneSameInstant(ZoneId.systemDefault())`）。
  2. 三条学习路径行为割裂：`submitReview` 跳过薄弱点/经验/成就；`submitSimpleReview` 将「模糊 (`status=1`)」映射为 `quality=3`（SM-2 视为成功并拉长间隔至 6 天/15 天）；`MiniProgramController.updateProgress` 硬编码 `+3/+7` 天并绕过所有复习计划/连击/激励逻辑。
  3. `getLearningStats()` 未检查 `lastStudyDate` 是否已断签（早于昨天），断签后仍返回旧 `currentStreak`。
  4. `selectPendingByUserAndCard` 带 `LIMIT 1`，若并发产生重复待复习计划，旧计划将永久滞留为 `status = '0'`。
- **修复建议**：统一三条学习路径调用同一套服务端 SM-2 核心方法；合理区分「模糊」映射（如 `quality = 2` 或缩短间隔）；`getLearningStats()` 校验 `lastStudyDate`；完成复习时批量更新该 `(userId, cardId)` 下全部 pending 计划并增加数据库唯一约束/锁。

#### [MEDIUM] 2.2.6 其他后端逻辑与性能 Bug
- **薄弱点不重新激活**：`WeakPointServiceImpl.java:40-44` 再次答错已 `REVIEWED` 的薄弱点时，需重置 `status = WEAK_POINT_ACTIVE`。
- **草稿审核标签查错表 & 并发重复审批**：`BizCardDraftServiceImpl.java:89-97, 116-150, 209-211` 查 `BizCardTag` 应改为查 `BizTag`；审批应改为条件更新 `WHERE draft_id = ? AND audit_status = '0'` 防重；更新草稿允许清空 `tagIds`。
- **回复重复删除扣减计数 & 计数并发丢失**：`BizCardReplyServiceImpl.java:78-92`、`BizCommentLikeServiceImpl.java:34-174` 需校验 `status` 幂等性，改用 SQL 原子更新 `SET like_count = like_count + 1` 并校验 `likeType` 只能为 `1` 或 `2`。
- **排行榜 SQL Bug**：`BizUserLevelMapper.xml:99-100` 标量子查询无行返回 `NULL`，应在外层包裹 `COALESCE((SELECT ...), 0)`；`countWeekRank`/`countStreakRank` 需与列表查询范围一致。
- **报告历史掌握率与 `peakHour` Bug**：`ReportServiceImpl.java:211-233, 309, 387-413` 中 `peakHour + 2` 需 `% 24`（避免 `"23:00-25:00"`）；历史趋势应基于 `biz_daily_stats_snapshot` 或 `biz_study_history` 计算，避免被 `update_time` 覆盖且消除逐日循环查询。
- **分页与 N+1 问题**：`MiniProgramController.java:280-416` 应将状态/日期过滤下推到 SQL 层；`LearningServiceImpl.java:428` 修复 `total` 被当前页大小覆盖；`GlobalExceptionHandler.java:99-103` 不应直接暴露 `RuntimeException.getMessage()`；为 `pageNum`/`pageSize` 增加上下限校验；修复 `SysUserController.java:101, 132` 缺空指针判断及 `BizUserProgressMapper.xml:15-18` `learnedRate` 分母错误。

---

## 三、Web 管理后台 UI 与逻辑 Bug (`card-ui`)

| 严重度 | 文件与行号 | 问题详情与修复要求 |
|---|---|---|
| **CRITICAL** | `card-ui/src/views/feedback/card-audit/index.vue:36, 41, 118, 121, 245-269`<br>`card-ui/src/views/learn/study/index.vue:64, 71`<br>`card-ui/src/components/MarkdownEditor/index.vue:24, 67` | **存储型 XSS**：引入 `dompurify`，所有 `v-html` 渲染前强制 `DOMPurify.sanitize(...)`；`learn/study/index.vue` 改用统一的 Markdown+KaTeX 安全渲染器。 |
| **CRITICAL** | `card-ui/nginx.conf:18`, `nginx.prod.conf:26`, `vite.config.ts:31-34, 63-66` vs `src/router/index.ts:27, 69` | **SPA 路由与反向代理冲突**：后端 API 统一前缀 `/api`（或 Nginx/Vite 仅代理 `/api/`，移除裸 `/admin`、`/auth` 代理），确保 `/admin/*` 刷新和 `/auth/activate` 激活链接正常命中 `index.html`。 |
| **CRITICAL** | `card-ui/src/views/login/index.vue:59-95, 114-165`<br>`card-ui/src/views/forgot-password/index.vue:23-74` | **表单校验完全失效**：将 `<div class="input-group">` 替换为带对应 `prop` 的 `<el-form-item prop="...">`，使 Element Plus `validate()` 生效。 |
| **CRITICAL** | `card-ui/src/views/system/menu/index.vue:115-145` | **菜单树清空子菜单**：后端已返回树结构，移除二次 `buildMenuTree()` 覆盖 `menu.children = []` 的逻辑。 |
| **CRITICAL** | `card-ui/src/views/system/log/index.vue:152, 289-292` | **请求日志无法翻页**：分页 `@current-change` 改为绑定 `fetchLogList`（或单独分页回调），不再调用会重置 `pageNum = 1` 的 `handleQuery`。 |
| **CRITICAL** | `card-ui/src/views/comment/index.vue:228-231`<br>`card-ui/src/views/note/index.vue:99-107, 151-153` | **接口契约不匹配**：评论页改用 `api/content.ts` 已定义好的 `PUT /feedback/{id}/process`；后端补充管理员笔记导出接口（支持按筛选条件导出而非强依赖 `userId`）。 |
| **CRITICAL** | `card-ui/src/api/request.ts:37-41` | **Token 过期不跳转**：配合后端返回 401，同时在拦截器中增加防并发重复弹窗锁，清理 `userStore`、动态路由与 `menuLoaded` 状态后跳转 `/login`。 |
| **HIGH** | `card-ui/src/views/content/tag/index.vue:29, 137`<br>`card-ui/src/views/system/role/index.vue:218, 228`<br>`card-ui/src/views/system/user/index.vue:301-305`<br>`card-ui/src/views/stats/study-history/index.vue:23-33, 136-156`<br>`card-ui/src/views/comment/index.vue:201` | 1. 通用标签筛选改为专门参数而非 `value="null"`；<br>2. 角色保存合并 `getCheckedKeys()` 与 `getHalfCheckedKeys()`，回显时仅勾选叶子节点；<br>3. 分配用户角色前调用 `GET /system/user/detail/{id}` 回显已有角色；<br>4. `study-history` 将 `searchKeyword` 传入查询或前端过滤；<br>5. 评论回复传 JSON 对象或显式 `Content-Type: text/plain`。 |
| **HIGH** | `card-ui/src/router/index.ts:83-155`, `views/layout/index.vue:161-170`, `views/learn/index.vue:230-233` | 登出时重置 `menuLoaded = false` 并调用 `/auth/logout`；给 `/admin/*` 增加管理员角色守卫与 404 兜底路由；`JSON.parse(localStorage...)` 包裹 `try/catch`。 |
| **MEDIUM** | 多处列表页、图表与暗黑模式样式 | 1. 10 个列表页（card/tag/feedback/card-audit/comment/note/user/role/rank/review-plan）搜索或切 Tab 时重置 `pageNum = 1`；<br>2. 为所有 `ElMessageBox.confirm` 增加 `.catch(() => {})`；<br>3. `card/index.vue:256-265` 消除 N+1 `getCardTags` 请求风暴（后端列表直接返回 tags）；<br>4. `layout/index.vue:180` 侧边栏 `.el-menu` 增加 `overflow-y: auto`；<br>5. `stats/learning/index.vue` 修复 ECharts `resize()` 与空数据未清空旧图问题；<br>6. 清理暗黑模式下硬编码的 `#303133`/`#606266` 颜色与非法 `<el-tag type="">`；<br>7. 修复 `useTheme.ts` 和各页 `setInterval` 卸载未清理泄漏；<br>8. 修复 `dashboard/index.vue` 中 `0 \|\| '--'` 误隐藏 `0` 及 `.stat-info` 布局；修复弹窗复用未 `clearValidate()`；去掉与 `request.ts` 重复的 `ElMessage.error`。 |

---

## 四、移动客户端 UI 与逻辑 Bug (`card-android`, `card-ios`, `card-next`)

### 4.1 Android (`card-android`)
1. **[CRITICAL] 生产环境 100% 404**：`app/build.gradle.kts:45` 与 `ApiService.kt:10-369`——移除 `ApiService.kt` 中所有 `@GET`/`@POST`/`@PUT`/`@DELETE` 路径的前导 `/`，确保 Retrofit 保留 `BASE_URL` 中的 `/api/` 前缀。
2. **[HIGH] HTTP 方法与序列化错误**：`ApiService.kt:223, 231` 将 `getMyCards`/`getMyCardStats` 改为 `@GET`；`ApiService.kt:180-185` `editNote` 改用 `RequestBody` (`text/plain`) 或统一 JSON DTO 避免 Gson 给字符串套双引号。
3. **[HIGH] 认证与注销逻辑漏洞**：`LoginDialog.kt:114-157` 校验 `response.code == 200`；`ProfileScreen.kt:361-368` 删除账号仅在 `response.code == 200` 时才 `logout()` 并提示错误信息；`RetrofitClient.kt:11-13` 仅在 `BuildConfig.DEBUG` 下开启 `Level.BODY` 日志。
4. **[HIGH] 补齐空壳功能（`/* TODO */`）**：打通 `CardDetailScreenWrapper.kt:210-211`（评论/反馈）、`StatsScreen.kt:180`（学习报告）、`ProfileScreen.kt:224-531`（激励中心、提醒开关、添加卡片、我的卡片、我的笔记、我的反馈）以及已存在但未挂载的 `ProgressCardsScreen.kt`。
5. **[MEDIUM] UI 与状态修复**：
   - `AppViewModel.kt:122-139` 修复 `prevStatus == 0 && newStatus == 2` 时 `mastered` 不增加，并改用 `stats = stats.copy(...)` 触发 Compose 重组。
   - `StatsScreen.kt:229-236` 为下拉触发器添加 `Modifier.menuAnchor()`。
   - `ReviewScreen.kt:339-446` 将 `ReviewCardDetailScreen` 改为可滚动容器，防止长内容遮挡按钮；修复返回刷新与游客提示；消除嵌套 `Scaffold` 双重 Padding；`HomeScreen.kt:429` 改用 `firstOrNull()` 防空串崩溃；引入 Markdown + LaTeX 渲染；修复 `SM2Algorithm.kt:67` 改用 `roundToInt()` 与后端一致。

### 4.2 iOS (`card-ios`)
1. **[HIGH] 通知深链占位页**：`MainTabView.swift:57-87` 实现真实拉取卡片并跳转 `CardDetailView`。
2. **[MEDIUM] 接口、状态与交互修复**：
   - `Models.swift:583-591` & `RankListView.swift:79-85`：与后端对齐周榜/连击榜个人排名（后端按 `rankType` 返回或扩展字段）。
   - `CardDetailView.swift:40-44, 282-336`：左上角返回按钮直接退出页面而非 `goToPrev()`；修复 `prevStatus == 0 && newStatus == 2`；确保 `@Published` 在 `@MainActor` 更新；游客不传 `userId = 0`。
   - `SM2Algorithm.swift:105`：改用 `Int((Double(result.interval) * newEF).rounded())` 与后端一致。
   - `ProfileView.swift:242-252`：注销失败向用户展示错误提示且在主线程退出。
   - `HomeView.swift:168-170`：`.refreshable` 改为 `await` 异步等待请求结束。
   - Token 迁移至 Keychain，补充全局 401 处理；升级 `MarkdownText` 支持代码块/表格/LaTeX；生产环境升级为 HTTPS。

### 4.3 鸿蒙 NEXT (`card-next`)
1. **[CRITICAL] 全面对齐后端 API 契约**：重写 `Models.ets` 与 `ApiService.ets`，逐一对齐后端字段名（`captchaKey`/`captcha`、`records`/`current`/`size`、`majorId`/`majorName`、`subjectId`/`subjectName`、`cardId`/`frontContent`/`backContent`/`difficultyLevel`、`examDate`、`SM2ReviewDTO` 全部字段、所有接口必填 `userId`、点赞 Query 参数 `likeType=1|2`、反馈枚举值等）。
2. **[HIGH] 修复 Context 与启动竞态**：在 `EntryAbility` 中初始化保存 `UIAbilityContext` 供 `HttpService`/`AppState` 使用，移除非 UI 类中的 `getContext(this)`；使用 `AppStorage`/`@Observed` 驱动首页与个人页响应式更新；清理 `LoginPage.ets:73-76` 定时器。
3. **[MEDIUM] 修复 UI 与算法**：`CardDetailPage.ets:65, 79` 为 `.rotate()` 补充 `angle` 属性；修复 `IncentivePage.ets:47-59` Tab 切换；`SM2Algorithm.ets:68` 使用更新后的 `newEaseFactor`。

---

## 五、微信小程序 Bug (`card-mini`)

1. **[CRITICAL] 修复 400 接口契约**：`utils/request.js:424-469` 中 `toggleCommentLike`/`toggleReplyLike` 改为 Query Param 传 `userId` 与 `likeType`（`1`/`2`），前端按三态 `0/1/2` 处理；`deleteNote`/`editNote`/`deleteReply` 将 `userId` 拼到 URL Query String，`editNote` 正确传递内容；`getCardComments` 传入 `userId`。
2. **[CRITICAL] 实现真正的 Markdown + LaTeX 渲染**：在 `components/markdown-render/` 接入 `mp-html`（含 LaTeX 插件）或 `towxml`，替换当前纯 `<text>` 输出。
3. **[CRITICAL] 生产环境切换 HTTPS**：`config/env.js:11, 23` 区分环境并配置合规的 `https://` 生产域名（443 端口）。
4. **[CRITICAL/HIGH] 修复 WXML 与页面逻辑 Bug**：
   - `pages/comment-list/comment-list.wxml:48-65`：内层循环补充 `wx:for-index="replyIndex"`。
   - `pages/progress-cards/progress-cards.wxml:39`：移除 WXML 中的 `.substring(0, 100)`，改为 JS 预处理或 WXS。
   - `pages/card/card.js:233-238, 269`：先记录 `prevStatus` 再更新 `currentCard.status`；切卡时刷新评论数；修复 `card.wxml:229` 用 `<checkbox-group>` 包裹 `<checkbox>`。
   - `pages/study/study.js:108, 143`：用累计长度 `cardList.length < total` 判断 `hasMore`；`unlearnedCount` 改为 `total - learned`；补充 `onShow` 刷新。
   - `pages/add-card/add-card.js:161`：改用 `wx.switchTab` 跳转个人中心。
   - `custom-tab-bar/index.wxml` & `index.js`：统一数字类型比较并在 tab 页 `onShow` 同步 `selected`。
   - `pages/profile/profile.js:133-142, 424-426`：调用 `getProgressStats(userId)` 拉取云端统计；清理缓存改用 `wx.clearStorageSync()` 防止竞态清掉登录态。
   - `pages/feedback/feedback.js:273`：先上传图片到后端再提交 URL（或禁用图片提交）；`progress-cards.js:145, 176` 日期字符串替换 `-` 为 `/` 兼容 iOS 微信；移除 `request.js:155` 明文密码日志；删除孤立乱码文件 `pages/profile/add-card/add-card.js`。

---

## 六、数据库与 Docker 部署修复清单

1. **数据库约束与索引**（新增迁移脚本 `V_fix_constraints_and_indexes.sql`）：
   - `sys_user`：新增 `UNIQUE KEY uk_username (username)`；将 `email` 改为 `VARCHAR(100) DEFAULT NULL`（将已有 `''` 更新为 `NULL`）以修复 `uk_email` 冲突。
   - `biz_user_progress`：去重后将 `idx_user_card (user_id, card_id)` 升级为 `UNIQUE KEY uk_user_card (user_id, card_id)`；补充 `(user_id, next_review_time)`、`(user_id, status)` 索引。
   - 补充高频复合索引：`biz_study_history(user_id, create_time)`、`biz_card_draft(create_by, audit_status)`、`biz_card_comment(user_id, is_note)`、`biz_learning_report` 唯一索引 `(user_id, report_type, period_start, period_end)`、`sys_role(role_key)` 唯一索引、`sys_oper_log(oper_time)`。
2. **Docker 与配置清理**：
   - `docker-compose.yml:17`：仅挂载单一干净的初始化建表脚本（不含真实用户数据），从仓库历史/部署目录移除敏感用户 dump。
   - `card-ui/Dockerfile`：在 `nginx:alpine` 安装 `curl` 或将 healthcheck 改为 `wget -qO- http://localhost:80`。
   - `card-learn-boot`：引入 `spring-boot-starter-actuator`，将后端 healthcheck 从 `/doc.html` 改为 `/actuator/health`，使生产环境可以安全关闭 Knife4j（`knife4j.enable: ${KNIFE4J_ENABLE:false}`）。
   - 对齐 `.env.example` 与 `docker-compose.yml` 变量名（统一 `FRONTEND_PORT`，补充 `JWT_SECRET`、`MAIL_*`、`ACTIVATE_BASE_URL`），后端容器使用非 root 用户运行。

---

## 七、后续功能扩展与迭代路线图

| 阶段 | 优先级 | 重点目标 |
|---|---|---|
| **阶段 1：安全加固与核心止血** | **P0** | 完成上述后端 RBAC/脱敏/越权/SM-2/激励/报告修复、Web 后台 XSS/路由/表单修复、DB 唯一索引与 Docker 修正，以及 iOS/Android/小程序阻断性 Bug 修复。 |
| **阶段 2：智能复习引擎落地** | **P1** | 实现 `plan/2026-05-06-智能复习提醒系统设计.md`（当前 0% 实现）：遗忘指数优先级调度、每日复习负荷上限与平滑分摊、多端推送闭环（APNs / Android / 微信订阅消息），以及全端统一 Markdown + LaTeX 渲染。 |
| **阶段 3：测 + 练 + 记闭环** | **P1** | 将 `AiController` 从 Mock 升级为真实 LLM 能力（AI 一键生成 408 卡片、基于薄弱点生成自测题/费曼追问）；薄弱点专项刷题与自定义收藏夹；移动端 SQLite/Room 离线学习与增量同步。 |
| **阶段 4：内容效率与工程治理** | **P2** | 后台支持 Markdown / Excel / Anki (`.apkg`) 批量导入导出；考研打卡小组与长图分享；为核心算法与鉴权补充单元测试/集成测试，用 OpenAPI 规范统一约束六端字段模型（并在此基础上对齐重写 `card-next` 鸿蒙端）。 |
