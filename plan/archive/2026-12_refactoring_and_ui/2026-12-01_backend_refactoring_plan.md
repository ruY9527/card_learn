# `card-learn-boot` 后端重构与架构优化详细执行计划

- **日期**：2026-12-01
- **适用模块**：`card-learn-boot/`（Spring Boot 2.7.18 + MyBatis-Plus 3.5.3.1 + MySQL 8 + Redis 7）
- **配套规范**：`CLAUDE.md`、`.claude/rules/backend-java.md`
- **重构目标**：将当前扁平化、强耦合的传统三层结构（274 个 Java 文件 / 约 1.6 万行 / 33 个 XML）重构为边界清晰、高内聚低耦合的**模块化单体（Modular Monolith）**，彻底消除胖 Controller、上帝 Service、跨层调用、SQL 规范违规与冗余依赖。

---

## 一、硬性约束（执行过程中严禁违反）

1. **API 契约 100% 向后兼容（红线）**
   - 所有对外 HTTP 路由（共 169 条，含 `/auth/**`、`/miniprogram/**`、`/card/**`、`/admin/**`、`/system/**`、`/dashboard/**`、`/ai/**`、`/learning/**`、`/incentive/**`、`/report/**`、`/captcha/**`）的 **URL 路径、HTTP Method、请求参数名、响应 JSON 字段名** 必须与重构前完全一致，禁止影响 Vue 管理端（`card-ui/`）、iOS（`card-ios/`）、微信小程序（`card-mini/`）。
2. **运维与构建脚本零破坏**
   - 严禁删除或重命名 `card-learn-boot/conf/application.yml`、`build.sh`、`build-and-run.sh`、`card-learn.sh`（`start-backend.sh` 和 `build-and-run.sh` 显式依赖这些路径）。
3. **JDK 8 / JDK 17 双 Profile 兼容**
   - `pom.xml` 配置了 `jdk8` 与 `jdk17` 双 profile，新增/修改的 Java 代码**禁止**使用 JDK 9+ 专属 API（如 `String.isBlank()`、`List.of()`、`Map.of()`、`var`、`record`、`switch` 表达式）。
4. **分阶段原子验证**
   - 严禁一次性跨多个 Phase 混合修改。每个 Phase 完成后必须执行 `mvn -f card-learn-boot/pom.xml test-compile` 且通过路由基线比对与规范扫描，确认 0 编译错误、0 路由丢失后再进入下一 Phase。
5. **模块间依赖边界**
   - `common/`、`infrastructure/` 禁止反向依赖 `module.*`。
   - 跨业务模块调用**只允许通过目标模块的 `service` 接口**，禁止直接注入其他模块的 `mapper`。

---

## 二、现状审计与当前进度

### 2.1 核心问题基线
- **包结构扁平**：`controller`(28)、`service`(26)+`impl`(26)、`mapper`(35)、`entity`(34)、`dto`(44)、`vo`(59) 全平铺；`CommentStats.java` 错放在 `mapper/` 包下。
- **胖 Controller（3,605 行）与跨层违规**：
  - `MiniProgramController.java`（796 行，12 个 Bean）塞满登录、目录、卡片、进度、统计、推荐、学习历史逻辑。
  - `SysLoginController.java`（264 行）与 `MiniProgramController.login()` 重复实现登录与验证码校验。
  - `AiController.java`、`AdminIncentiveController.java`、`MiniCommentController.java` 直接注入 Mapper 或引用 Mapper 包类；`AiController.batchSave()` 缺失 `@Transactional`。
  - `AdminCardController`、`CaptchaController`、`MiniProgramController`、`SysLoginController` 含手动 `try-catch`。
- **上帝 Service 与空壳 Service 并存**：
  - `IncentiveServiceImpl`（610 行，10 个 Mapper）、`ReportServiceImpl`（511 行，含 N+1 查询）、`LearningServiceImpl`（483 行）。
  - 10+ 个仅 15~50 行的纯透传 ServiceImpl（如 `BizUserProgressServiceImpl` 15 行、`BizMajorServiceImpl` 27 行）。
- **MyBatis 与模型层违规**：
  - `BizCardCommentMapper`（3 处）、`BizCardReplyMapper`（2 处）使用注解 SQL。
  - 17 个 XML 含 `SELECT *`；5 个 XML 含大量 `CASE WHEN` / 日期计算（共 23 处）。
  - 24 处 Controller 接口直接返回数据库 `Entity`。
- **工程债**：73 处 `@Autowired` 字段注入；`pom.xml` 存在冗余依赖。

### 2.2 已完成的前置改动（执行前请先核对，勿重复工作）
以下 Phase 0 与 Phase 1 前置文件已在当前工作区落盘：
- [x] `pom.xml`：已移除 `hutool-all` 与 `fastjson2` 依赖。
- [x] `JwtAuthenticationEntryPoint.java`、`RequestLogAspect.java`、`BizCardDraftServiceImpl.java`：已全部替换为 Jackson `ObjectMapper`，且 `RequestLogAspect` 切点已升级为 `execution(* com.card.learn..controller..*.*(..))`。
- [x] 已新建 `CaptchaService` / `CaptchaServiceImpl`、`AuthService` / `AuthServiceImpl`（尚未接入各 Controller，Phase 1A 直接接入即可）。

---

## 三、目标架构与精确模块映射

### 3.1 目标包结构（单 Maven 模块 + 业务域模块化）

```text
com.card.learn
├── CardLearnApplication.java
├── common/                          # 纯通用层（零业务依赖）
│   ├── constant/                    # AppConstants, AppMessages
│   ├── exception/                   # BusinessException, GlobalExceptionHandler
│   ├── model/                       # Result, ResultCode, PageQueryDTO, PageResultVO
│   └── util/                        # DateTimeParseUtil, IdParseUtil
├── infrastructure/                  # 技术基础设施层
│   ├── config/                      # SecurityConfig, MyBatisPlusConfig, RedisConfig, Knife4jConfig, AsyncThreadPoolConfig, CorsConfig, MailConfig
│   ├── mybatis/                     # MyMetaObjectHandler
│   ├── security/                    # JwtUtil, JwtAuthenticationFilter, JwtAuthenticationEntryPoint, SecurityUtils
│   ├── aop/                         # RequestLogAspect
│   └── mail/                        # IEmailService, EmailServiceImpl
└── module/
    ├── auth/                        # 认证域
    ├── system/                      # 系统管理域
    ├── content/                     # 知识内容与审核域
    ├── learning/                    # 学习、SM-2复习与薄弱点域
    ├── community/                   # 社区评论、笔记与反馈域
    ├── incentive/                   # 激励成长域（经验/等级/成就/目标/连击/排行）
    ├── report/                      # 统计看板与学习报告域
    └── ai/                          # AI 智能制卡域
```

每个 `module/<domain>/` 内部按需建立子包：`controller/`、`service/`、`service/impl/`、`mapper/`、`model/entity/`、`model/dto/`、`model/vo/`（`learning/` 额外含 `algorithm/SM2Algorithm.java`）。

### 3.2 8 大业务域文件归属映射表

| 模块 | Controller | Service（含拆分后） | Entity & Mapper |
| :--- | :--- | :--- | :--- |
| **`auth`** | `SysLoginController`, `CaptchaController`, `MiniAuthController` | `AuthService`, `CaptchaService`, `IEmailAuthService` | （无独立表，通过 `ISysUserService` 等调用） |
| **`system`** | `SysUserController`, `SysRoleController`, `SysMenuController`, `SysConfigController`, `SysOperLogController`, `SysRequestLogController` | `ISysUserService`, `ISysRoleService`, `ISysMenuService`, `ISysConfigService`, `ISysOperLogService`, `ISysRequestLogService` | `SysUser`, `SysRole`, `SysMenu`, `SysUserRole`, `SysRoleMenu`, `SysConfig`, `SysOperLog`, `SysRequestLog` |
| **`content`** | `BizMajorController`, `BizSubjectController`, `BizTagController`, `BizCardController`, `AdminCardController`, `MiniCardController`, `MiniCatalogController` | `IBizMajorService`, `IBizSubjectService`, `IBizTagService`, `IBizCardService`, `IBizCardTagService`, `IBizCardDraftService`, `IBizCardAuditLogService`, `MiniCatalogService` | `BizMajor`, `BizSubject`, `BizTag`, `BizCard`, `BizCardTag`, `BizCardDraft`, `BizCardAuditLog` |
| **`learning`** | `LearningController`, `BizUserProgressController`, `MiniLearningController` | `ILearningService`, `ReviewService`, `DeviceService`, `IBizUserProgressService`, `IBizStudyHistoryService`, `IWeakPointService`, `MiniLearningService` | `BizUserProgress`, `BizReviewPlan`, `BizStudyHistory`, `BizWeakPoint`, `BizUserDevice` |
| **`community`** | `AdminCommentController`, `AdminFeedbackController`, `MiniCommentController`, `MiniReplyController`, `MiniLikeController`, `MiniFeedbackController` | `IBizCardCommentService`, `IBizCardReplyService`, `IBizCommentLikeService`, `IBizFeedbackService` | `BizCardComment`, `BizCardReply`, `BizCommentLike`, `BizFeedback`（+ `CommentStats` 移入 `model/vo/`） |
| **`incentive`** | `IncentiveController`, `AdminIncentiveController` | `IIncentiveService`（门面）, `ExpLevelService`, `AchievementService`, `LearningGoalService`, `StreakService`, `RankingService` | `BizUserLevel`, `BizExpLog`, `BizAchievement`, `BizUserAchievement`, `BizLearningGoal`, `BizGoalRecord`, `BizUserDailyCount`, `BizLearningStreak` |
| **`report`** | `LearningReportController`, `DashboardController` | `IReportService`, `ReportMetricsCalculator`, `ILearningStatsService` | `BizLearningReport`, `BizDailyStatsSnapshot` |
| **`ai`** | `AiController` | `AiCardService` | （通过 `content` 模块 Service 写卡与标签） |

---

## 四、分阶段执行清单（Phase 0 ~ Phase 4）

### Phase 0：安全基线确认与验证（先检后做）
1. 核实 `mvn -f card-learn-boot/pom.xml test-compile` 通过。
2. 导出全量 169 条 API 路由基线文件（见第五章脚本），后续每阶段比对。
3. 核实 `src/main/java` 与 `src/test/java` 中已无任何 `cn.hutool` 或 `com.alibaba.fastjson` 引用。

---

### Phase 1：消除胖 Controller 与跨层违规

> 目标：所有 Controller 行数控制在 **150 行以内**；0 Controller 注入 Mapper；0 Controller 含手动业务 `try-catch`。

#### Task 1.1 接入统一认证与验证码服务
- 修改 `CaptchaController`：移除 `RedisTemplate` 和 `imageToBase64`，直接注入 `CaptchaService`，`generate()` 一行透传。
- 修改 `SysLoginController`：移除 `RedisTemplate`、`PasswordEncoder`、`JwtUtil`、`ISysRoleService`、`ISysMenuService` 和所有私有辅助方法，改由 `AuthService` 与 `IEmailAuthService` 承接；`deleteAccount` / `updateProfile` 从 `SecurityContextHolder` 获取当前 `username` 后交由 `AuthService` 处理。
- 新建 `MiniAuthController`（`@RequestMapping("/miniprogram")`）：提供 `POST /miniprogram/login`，调用 `AuthService.miniLogin(params)`。

#### Task 1.2 拆解 `MiniProgramController.java`（796 行 → 删除）
- 新建 `MiniCatalogService` + `MiniCatalogServiceImpl`：承接 `/majors`、`/subjects`、`/subjects/{subjectId}/stats`、`/cards`、`/cards/{id}` 的查询与 DTO 组装逻辑。
- 新建 `MiniLearningService` + `MiniLearningServiceImpl`：承接 `/progress`（含游客分支与已登录 SM-2 分支）、`/stats`、`/review`、`/recommend`、`/study-history/cards`、`/study-history/card/{cardId}` 逻辑。
  - **顺手优化**：`getStudiedCards` 中原本循环逐条查 `studyCount` 和 `lastRecord`（N+1），可先完整保持原语义或改为批量查询优化。
- 新建 `MiniCatalogController`（`@RequestMapping("/miniprogram")`）：仅做参数接收与调用 `MiniCatalogService` + `ISysConfigService.getSprintConfig()`。
- 新建 `MiniLearningController`（`@RequestMapping("/miniprogram")`）：仅做参数接收与调用 `MiniLearningService`。
- 提取公共工具 `IdParseUtil.parseLongOrNull(String)`（替代 `parseUserId`）。
- 删除原 `MiniProgramController.java`。

#### Task 1.3 修复跨层注入 Mapper 与胖 Controller
- **`AiController`**：新建 `AiCardService` + `AiCardServiceImpl`，下沉 `convert()` 与 `batchSave()`；为 `batchSave()` 添加 `@Transactional(rollbackFor = Exception.class)`，改为通过 `IBizCardService`、`IBizTagService`、`IBizCardTagService` 操作（禁止 Controller 注入 `BizCardTagMapper`），并优化循环查标签为批量查已有标签。
- **`AdminIncentiveController`**：移除直接注入的 `BizAchievementMapper` 和死依赖 `BizUserLevelMapper`；在 `IIncentiveService` 新增 `AchievementStatsVO getAchievementStats()`。
- **`AdminCardController`**：在 `IBizCardDraftService` 新增 `String batchAuditDrafts(List<Long> draftIds, String auditStatus, BatchAuditDTO auditDTO)`，移除 Controller 中的循环与 `try-catch`。
- **`SysUserController`**：在 `ISysUserService` 中新增 `Page<UserVO> pageUserVOs(UserQueryDTO)`、`List<UserVO> listUserVOs()`、`UserDetailVO getUserDetail(Long)`、`void createUser(SysUser)`、`void updateUser(SysUser)`、`void changeStatus(Long, String)`，移除 Controller 中的 `PasswordEncoder` 与 `toUserVO` 拼装。
- **`DashboardController`**：在 `ILearningStatsService` 中新增 `DashboardStatsVO getDashboardStats()`，消除 `DashboardController` 注入 5 个 Service。
- **`MiniCommentController`**：将 `exportNotes()` 中的 Markdown 拼接逻辑下沉至 `IBizCardCommentService.exportMyNotes(NoteQueryDTO)`。

**Phase 1 验收**：`mvn test-compile` 通过；路由对比 169 条 100% 一致；Controller 中 0 `Mapper` 注入、0 `try {`。

---

### Phase 2：拆分上帝 Service 与统一构造器注入

> 目标：所有 ServiceImpl 行数控制在 **400 行以内**；消除 N+1 性能热点；统一构造器注入。

#### Task 2.1 拆分 `IncentiveServiceImpl.java`（610 行，10 个 Mapper）
按职责拆分为 5 个高内聚子服务 + 1 个轻量门面（`IIncentiveService` 对外方法签名 100% 保持不变，避免改动调用方）：
1. `ExpLevelService` + `ExpLevelServiceImpl`：经验发放、等级计算（`LEVEL_EXP`）、经验日志查询、`getUserLevel`。
2. `AchievementService` + `AchievementServiceImpl`：成就列表、成就检查与解锁、成就总数统计。
3. `LearningGoalService` + `LearningGoalServiceImpl`：学习目标设定、当前目标查询、目标进度与达成记录。
4. `StreakService` + `StreakServiceImpl`：连击记录更新、连击统计查询。
5. `RankingService` + `RankingServiceImpl`：总榜、周榜、连击榜分页查询。
6. `IncentiveServiceImpl`：改为轻量门面，仅注入上述 5 个子服务，委托具体方法调用（行数降至 ~100 行）。

#### Task 2.2 拆分 `ReportServiceImpl.java`（511 行）并修复 N+1 查询
1. 拆出 `ReportMetricsCalculator`（`@Component`）：负责周期内多维度统计（概览、科目分析、学习习惯、环比对比、薄弱点汇总、学习建议生成）。
2. `ReportServiceImpl`：仅负责报告周期计算、查/存报告、历史列表与详情封装。
3. **性能修复**：修复 `getHistoryReports()` 循环调用 `reportMapper.selectById(report.getReportId())` 的 N+1 查询问题，改为 `reportMapper.selectBatchIds(reportIds)` 一次性批量加载后按 `Map<Long, BizLearningReport>` 组装。

#### Task 2.3 拆分 `LearningServiceImpl.java`（483 行）
1. 抽取 `DateTimeParseUtil`（`common/util/`），统一解析 `yyyy-MM-dd HH:mm:ss` 及 ISO 8601 日期字符串，消除 `submitReview()` 中多层嵌套 `try-catch`。
2. 拆出 `DeviceService` + `DeviceServiceImpl`：负责用户设备注册、设备查询与注销。
3. 拆出 `ReviewPlanService` + `ReviewPlanServiceImpl`：负责复习计划生成、更新与管理端分页查询。
4. `LearningServiceImpl` 聚焦 SM-2 核心复习提交与编排（行数降至 ~250 行）。

#### Task 2.4 统一构造器注入与异常规范
- 将所有新建和修改的 Controller / ServiceImpl 统一改用 Lombok `@RequiredArgsConstructor` + `private final`，逐步清除 `@Autowired` 字段注入（注意：存在循环依赖时优先通过拆分子服务消除，而非 `@Lazy` 掩盖）。
- 将 Service 中抛出的裸 `new RuntimeException(...)` 统一替换为 `new BusinessException(...)`。

**Phase 2 验收**：`mvn test-compile` 通过；无超过 400 行的 ServiceImpl；`mvn test` 核心逻辑测试全绿。

---

### Phase 3：按业务域重组包结构（模块化单体落地）

> 目标：按第三章的 8 大业务域 + `common/` + `infrastructure/` 完成物理分包迁移。

#### Task 3.1 迁移 `common/` 与 `infrastructure/`
1. 将 `common/` 下类归入 `common.constant`、`common.exception`、`common.model`、`common.util`（含 `GlobalExceptionHandler`、`PageQueryDTO`、`PageResultVO`）。
2. 将 `config/`、`filter/`、`util/`（安全相关）及 `EmailService` 归入 `infrastructure.config`、`infrastructure.mybatis`、`infrastructure.security`、`infrastructure.aop`、`infrastructure.mail`。
3. 核查 `Knife4jConfig` 中的扫描包路径（改为 `com.card.learn.module` 或 `com.card.learn`）和 `RequestLogAspect` 切点（`execution(* com.card.learn..controller..*.*(..))`）。

#### Task 3.2 逐个迁移 8 个业务模块
按依赖顺序依次迁移（每迁移完 1~2 个模块即执行一次 `mvn test-compile`）：
1. `module/system`
2. `module/auth`
3. `module/content`
4. `module/incentive`
5. `module/learning`
6. `module/community`（同步将 `CommentStats.java` 从 `mapper` 移至 `module.community.model.vo`）
7. `module/report`
8. `module/ai`

#### Task 3.3 同步 MyBatis 与 XML 配置
1. 将 `src/main/resources/mapper/*.xml` 按域整理至 `src/main/resources/mapper/{system,content,learning,community,incentive,report}/*.xml`。
2. 同步更新每个 XML 的 `<mapper namespace="com.card.learn.module.<domain>.mapper.XxxMapper">` 以及所有 `resultType` / `resultMap type` 的全限定类名。
3. 更新 `CardLearnApplication.java`：
   ```java
   @MapperScan("com.card.learn.module.*.mapper")
   ```
4. 更新 `src/main/resources/application.yml`、`application-docker.yml`、`conf/application.yml` 中的 MyBatis-Plus 配置：
   ```yaml
   mybatis-plus:
     mapper-locations: classpath*:mapper/**/*.xml
     type-aliases-package: com.card.learn.module.*.model.entity
   ```
5. 清理迁移后残留的空旧目录（`controller/`, `service/`, `mapper/`, `entity/`, `dto/`, `vo/`, `config/`, `filter/`, `util/`）。

**Phase 3 验收**：`mvn clean test` 通过；全局搜索确认无旧包名残留引用；所有 XML `namespace` 与对应 Mapper 类路径 100% 匹配。

---

### Phase 4：MyBatis SQL 规范与模型层深度治理

#### Task 4.1 注解 SQL 全量迁入 XML
- 将 `BizCardCommentMapper`（3 处）与 `BizCardReplyMapper`（2 处）中的 `@Select` / `@Update` 迁入对应的 XML 文件，删除接口上的 SQL 注解。

#### Task 4.2 清理 `SELECT *` 与空 XML
- 为 17 个含 `SELECT *` 的 Mapper XML 补充 `<sql id="Base_Column_List">` 并显式列出全部字段。
- 评估纯空 XML（仅 `<mapper namespace="..."/>` 无任何 `<select>/<insert>/<update>/<delete>/<resultMap>` 的文件，如 `BizLearningGoalMapper.xml` 等），确认无引用后删除或保留空模板保持一致（优先删除无用空 XML 减少噪音）。
- 审查 `BizUserProgressMapper.xml`、`BizGoalRecordMapper.xml`、`BizUserLevelMapper.xml` 中的 `CASE WHEN` / 日期计算，将承载业务规则的逻辑迁移到 Service 层，保留的纯统计聚合补充清晰 SQL 注释与预期索引说明。

#### Task 4.3 消除 Controller 直接暴露 Entity（可选按优先级分批）
- 优先为含敏感或内部管理字段的接口（`SysConfig`、`SysRole`、`SysMenu`、`BizCard`、`BizCardDraft`、`BizFeedback`、`SysOperLog`、`SysRequestLog`）引入对应 VO 与静态 Converter 方法。
- **严格校验**：新建 VO 的字段名必须与原 Entity 序列化出的 JSON 字段名完全一致（对照 `CLAUDE.md` 的 JSON Field Naming 规则），绝不允许破坏前端字段绑定。

#### Task 4.4 魔法值枚举化
- 在各业务域内用枚举替代高频魔法字符串/数字（如 `CardAuditStatus`：`"0"` 待审、`"1"` 通过、`"2"` 拒绝；`UserStatus`：`"0"` 正常、`"1"` 停用；`StudyStatus`：`0` 未学、`1` 模糊、`2` 掌握），同时保留对外接口字符串/数字值不变。

---

## 五、自动化验证命令清单

每个 Phase 完成后运行以下命令进行回归验证：

### 1. 编译与单元测试
```powershell
mvn -f card-learn-boot/pom.xml clean test
```

### 2. API 路由基线比对（确保 169 条路由零丢失、零变更）
```powershell
# 重构前生成 baseline（仅首次），重构后生成 current 并比对
$root = 'card-learn-boot/src/main/java'
$routes = Get-ChildItem $root -Recurse -Filter '*Controller.java' | Sort-Object Name | ForEach-Object {
    $cls = $_.BaseName
    $prefix = ''
    foreach ($line in (Get-Content $_.FullName)) {
        if ($line -match '@RequestMapping\("([^"]+)"\)') { $prefix = $Matches[1] }
        elseif ($line -match '@(Get|Post|Put|Delete|Patch)Mapping(?:\((?:value\s*=\s*)?"([^"]*)"\))?') {
            $m = $Matches[1].ToUpper()
            $sub = if ($Matches[2]) { $Matches[2] } else { '' }
            "$m`t$prefix$sub"
        }
    }
} | Sort-Object
$routes | Measure-Object -Line
```

### 3. 架构规范静态扫描（目标全为 0）
```powershell
$src = 'card-learn-boot/src/main/java'
$xml = 'card-learn-boot/src/main/resources/mapper'

# 1) Controller 直接注入 Mapper（目标: 0）
Get-ChildItem $src -Recurse -Filter '*Controller.java' | Select-String -Pattern 'Mapper\b'

# 2) Controller 手动 try-catch（目标: 0）
Get-ChildItem $src -Recurse -Filter '*Controller.java' | Select-String -Pattern '\btry\s*\{'

# 3) Mapper 接口使用注解 SQL（目标: 0）
Get-ChildItem $src -Recurse -Filter '*Mapper.java' | Select-String -Pattern '@(Select|Update|Insert|Delete)\b'

# 4) XML 存在 SELECT *（目标: 0）
Get-ChildItem $xml -Recurse -Filter '*.xml' | Select-String -Pattern 'SELECT\s+\*'

# 5) 超过 400 行的 ServiceImpl 或超过 180 行的 Controller（目标: 0）
Get-ChildItem $src -Recurse -Filter '*.java' | ForEach-Object {
    $n = (Get-Content $_.FullName).Count
    if (($_.Name -like '*Controller.java' -and $n -gt 180) -or ($_.Name -like '*ServiceImpl.java' -and $n -gt 400)) {
        "$n`t$($_.FullName)"
    }
}
```
