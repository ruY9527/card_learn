# Card Learn — AGENTS.md

> 本仓库的 AI Coding Agent 与人工开发者统一工程宪章。任何新增功能、缺陷修复或重构前必须先阅读并遵守本文档。

---

## 1. 仓库全景与高频锚点

| 模块 | 目录 | 技术栈 | 关键约束 |
|---|---|---|---|
| **后端服务** | `card-learn-boot/` | Spring Boot 2.7.18 + MyBatis-Plus 3.5 + MySQL 8 + Redis 7 + MapStruct 1.5 | `pom.xml` 用 JDK 17 编译，但**源码必须严格兼容 JDK 8**（`quality_gate.py jdk8` 强制门禁） |
| **Web 前台/管理端** | `card-ui/` | Vue 3.4 + TypeScript 5 (`strict`) + Vite 5 + Element Plus + Pinia | `vue-tsc --noEmit` 0 错误、`npm run test:run` 全绿、`npm run build` 通过 |
| **多端客户端** | `card-mini/`, `card-ios/`, `card-android/`, `card-next/` | 微信小程序 / SwiftUI / Android / HarmonyOS | `/learning/*` 接口与后端 VO 字段逐字一致 |
| **数据库与工具** | `sql/`, `scripts/` | MySQL 8 (`utf8mb4`), Python 3 | 所有 SQL 迁移与种子脚本必须**幂等可重复执行** |

**高频核心文件（修改跨层逻辑前优先定位）：**
- 后端安全与异常：`card-learn-boot/src/main/java/com/card/learn/config/SecurityConfig.java`、`common/exception/GlobalExceptionHandler.java`
- 后端学习平台快捷入口：`module/system/service/impl/LearnPlatformConfigServiceImpl.java`
- 后端防 SSRF 抓取：`module/content/util/SafeUrlFetcher.java`
- 前端请求与路由：`card-ui/src/api/request.ts`、`card-ui/src/router/index.ts`、`card-ui/src/composables/useLearnPlatformConfig.ts`
- 前端安全渲染：`card-ui/src/utils/safeMarkdown.ts`
- 质量门禁与本地启停：`scripts/quality_gate.py`、`start-all.ps1` / `stop-all.ps1`（及 `.sh` / `.bat`）

---

## 2. 高频命令速查（验证与本地运行）

```powershell
# 1. 后端编译与全量单测（改 card-learn-boot 必跑）
mvn -f card-learn-boot/pom.xml test

# 2. 全量静态质量门禁（任何改动必跑，必须 9/9 PASSED）
python scripts/quality_gate.py

# 3. 前端类型检查、单测与生产构建（改 card-ui 必跑）
Set-Location card-ui
npx vue-tsc --noEmit
npm run test:run
npm run build

# 4. 本地一键后台启动 / 停止前后端（勿手动改 application.yml / vite.config.ts）
.\start-all.ps1
.\stop-all.ps1
```

> 若本次改动包含 SQL 迁移或种子脚本，必须在本地数据库**连续执行两次导入验证幂等性**，并抽查表行数与索引。

---

## 3. 不可违背的红线（Hard Rules — 一票否决）

1. **严禁 JDK 9+ 语法**：`card-learn-boot/src/main/java/**` 禁止 `var`、`List.of`/`Set.of`/`Map.of`、`Stream.toList()`、`record`、`switch` 表达式、`String.isBlank()`/`strip()`/`repeat()`、`Optional.isEmpty()`、文本块 `"""`。
   - 替代写法：`Arrays.asList(...)` / `Collections.singletonList(...)`、`Collectors.toList()`、`StringUtils.hasText(...)`、`!opt.isPresent()`。
2. **严禁跨模块注入 Mapper**：`module/<A>` 只能注入 `module/<A>/mapper/*`；访问 `module/<B>` 数据必须通过 `module/<B>/service/I*Service`（`quality_gate.py module-boundary` 强制门禁）。
3. **严禁 MyBatis XML 出现 `SELECT *`**：显式枚举列或引用 `<include refid="Base_Column_List"/>`，`namespace` 与 Mapper FQCN 严格一致。
4. **严禁管理端写接口裸奔**：所有后台 `POST`/`PUT`/`DELETE` 必须**双保险**：路径受 `SecurityConfig` 的 `hasAnyAuthority("ROLE_admin", "ROLE_system_admin")` 保护，**且** Controller 类或方法标注 `@PreAuthorize("hasAnyAuthority('ROLE_admin','ROLE_system_admin')")`。
5. **严禁 Controller 越层或暴露裸实体**：
   - 禁止注入 `*Mapper`；
   - 新增/重构接口禁止用 `Biz*`/`Sys*` 实体作 `@RequestBody` 或 `Result<T>` 返回值，必须使用专用 `DTO` + `VO`；
   - 所有 `@RequestBody` 必须搭配 `@Valid` / `@Validated` 与校验注解。
6. **严禁裸 `v-html`**：前端所有富文本/Markdown/LaTeX 必须经 `renderSafeMarkdown` / `renderClozeMarkdown` 或 `DOMPurify.sanitize()` 清洗。
7. **严禁 `.vue` 直调 `@/api/request`**：所有 HTTP 调用收敛至 `card-ui/src/api/*.ts` 并导出完整 TypeScript 类型。
8. **严禁新增 `any` 与静默空 `catch`**：禁止新增 `: any` / `as any` / `<any>`；前后端均禁止无日志、无处理的空 `catch {}`（可预期降级必须记录日志或显式注释降级原因）。
9. **严禁提交本地机密与环境覆盖**：禁止提交 `card-learn-boot/src/main/resources/application.yml` 本地密码修改、`card-ui/vite.config.ts` 本地代理修改、`.env`、`application-local.yml`、`.workbuddy/` 及任何明文 API Key。本地覆盖统一放 `application-local.yml`（Profile `local`）与 `card-ui/.env.local`。
10. **严禁未经验证宣称完成**：交付前必须按改动范围跑通第 2 节全部验证命令，不得仅凭静态阅读宣称“已修复/已完成”。

---

## 4. 后端规范（`card-learn-boot`）

### 4.1 标准分层与大类拆分模式
业务域按 `com.card.learn.module.<domain>` 组织：
```text
module/<domain>/
├── controller/   # 接参、鉴权、调 Service、封装 Result<VO>
├── service/      # I*Service + impl/*ServiceImpl（门面与核心 CRUD）+ impl/*Helper（子域 DB/事务协作）
├── support/      # 无状态纯逻辑组件（判分、组装、校验、格式化、策略计算）
├── converter/    # MapStruct @Mapper(componentModel = "spring")
├── mapper/       # MyBatis-Plus BaseMapper + resources/mapper/<domain>/*.xml
└── model/        # entity（仅映射表） / dto（入参+校验） / vo（出参与前端对齐）
```
- **类规模红线**：单个 Service 超过 **500 行**时，按“**`ServiceImpl` 门面（≤450 行） + `*Helper`（包内 Spring Bean 承接子域 DB/事务） + `*Support`（无状态纯逻辑）**”拆分，尽量保持对外接口与既有单测构造器兼容。

### 4.2 接口、注入、转换与数据访问
- **路由分层**：管理端 `/content/<domain>/**`、`/admin/<domain>/**`、`/system/<domain>/**`；学习端 `/learning/<domain>/**`；公开只读接口仅在 `SecurityConfig` 中按 `HttpMethod.GET` 最小放行，严禁对写操作 `permitAll()`。
- **统一响应**：返回 `Result<T>`，分页用 `Page<VO>` 或 `PageResultVO<VO>`，禁止返回裸 `Map<String, Object>`。
- **依赖注入与对象转换**：统一 `private final` + `@RequiredArgsConstructor`（禁止新增字段 `@Autowired`）；对象映射优先 **MapStruct**，禁止新增大段手写 setter 拷贝或 `BeanUtils.copyProperties`。
- **异常与日志**：业务错误抛 `BusinessException("清晰中文提示")`；禁止 `e.printStackTrace()`、`System.out.println` 及打印密钥/Token。
- **事务与性能**：多表写/先删后插必须 `@Transactional(rollbackFor = Exception.class)`；禁止在 `for` 循环中逐条查库/写库（改为先收 ID，`selectBatchIds` / `IN (...)` / `saveBatch` + 内存 `Map` 组装）。
- **外部请求安全**：用户可控 URL 抓取统一走 `SafeUrlFetcher`（防 SSRF）；生产环境关闭 Swagger/Knife4j 且禁止 CORS `*` + `allowCredentials=true`。

### 4.3 SQL 迁移与种子脚本
- 结构迁移：`sql/migrations/V<版本>_<YYYYMMDD>_<英文主题>.sql`，建表必带 `CREATE TABLE IF NOT EXISTS`，加列/加索引须做存在性检查，统一 `ENGINE=InnoDB DEFAULT CHARSET=utf8mb4`。
- 种子数据：`sql/seed_<主题>.sql`，使用确定性主键/唯一键配合 `INSERT ... ON DUPLICATE KEY UPDATE` 或 `INSERT IGNORE`，确保幂等。
- 新增管理端页面时，在迁移脚本中幂等写入 `sys_menu` 与 `sys_role_menu`（授权 `admin` 与 `system_admin`）。

---

## 5. 前端与跨端规范（`card-ui` & 移动端）

### 5.1 Web 端（`card-ui`）
- **分层与规模**：`src/api/*.ts` 禁止跨文件重复导出同名 API 函数；`src/views/<domain>/index.vue` 仅做状态编排，复杂弹窗/抽屉/表格/编辑器拆入 `components/*.vue`，**单文件原则 ≤400 行（硬上限 600 行）**；复用副作用抽 `src/composables/use*.ts`，纯函数抽 `src/utils/*.ts`。
- **类型与安全**：满足 `strict`、`noUnusedLocals`、`noUnusedParameters`；所有 `window.addEventListener` / `setInterval` / `setTimeout` / `ResizeObserver` 必须在 `onBeforeUnmount` 中成对释放；禁止残留 `console.log`。
- **主题兼容**：优先使用 Element Plus CSS 变量（`var(--el-bg-color)`、`var(--el-text-color-primary)`、`var(--el-border-color)` 等）或页面语义变量，避免大面积硬编码 `#hex` 破坏暗黑模式与专注模式；复杂样式写进 `<style scoped lang="scss">`。
- **路由与快捷入口对齐**：新增管理端页面同步对齐 `sys_menu.component` 与 `src/router/index.ts`；新增学习端功能页同步在 `LearnPlatformConfigServiceImpl` 与 `useLearnPlatformConfig.ts` 注册快捷入口（并更新对应单测断言）。

### 5.2 跨端与 JSON 契约一致
- **字段逐字对齐**：修改或新增任何 VO 字段时，必须双向核对后端 VO 与前端/移动端模型（严防 `totalDays` vs `totalStudyDays`、`appUserId` vs `userId` 类漂移）。
- **iOS / Swift 约定**：读取外部 SQLite/JSON 文本时处理字面转义（`.replacingOccurrences(of: "\\n", with: "\n")`）；新增本地化字符串须确认已加入 Xcode `Copy Bundle Resources`；跨多 Swift 文件改动后执行构建检查。

---

## 6. 测试基线与历史技术债（童子军原则）

### 6.1 单元测试基线
- **后端**：新增 Service、解析器、判分器或权限逻辑，必须在 `card-learn-boot/src/test/java/com/card/learn/module/<domain>/` 补充 JUnit 5 + Mockito 单测（覆盖正常、边界与异常分支）。
- **前端**：新增 `src/utils/*.ts` 纯函数必须在 `card-ui/tests/*.test.mjs` 补充单测。

### 6.2 已知历史技术债（严禁新增；触及历史文件时顺手治理）

| 级别 | 历史技术债 | 当前现状（2026-12-31 审计基线） | 治理目标 |
|---|---|---|---|
| **P0** | 管理端写接口缺权限校验 | `BizCard`/`BizMajor`/`BizSubject`/`BizTag`/`ExamPaper`/`KnowledgeGraph` 6 个 Controller 缺 `SecurityConfig` 规则与 `@PreAuthorize` | 补齐双保险鉴权 |
| **P0** | Controller 直收裸 Entity | 11 个老 Controller `@RequestBody` 直接绑定 `Biz*`/`Sys*` | 替换为 `*SaveDTO` + `@Valid` |
| **P0** | 公开白名单与生产配置过宽 | `/miniprogram/progress`、`/learning/review/simple` 等 `permitAll()`；CORS `*` + credentials；Swagger 未按 Profile 隔离 | 收敛鉴权并按 `prod` Profile 隔离 |
| **P1** | Controller 直注 Mapper | `AdminStudyGroup`、`MiniComment`、`AdminDeckPlaza`、`AdminLearningActivity` 4 个 Controller | 下沉至 Service 层 |
| **P1** | 缺 `@Valid` 与返回裸实体/Map | 39 个 Controller 缺校验、27 个返回实体或 `Map` | 增量补齐 DTO 校验与强类型 VO |
| **P1** | 前端缺 Lint 与 `request.ts` 泛型失配 | 无 ESLint/Prettier；372 处 `any`；18 个 View 直调 `request` | 引入 Lint、收口 `ApiResult<T>` 与 `src/api/*` |
| **P1** | CI 门禁不完整 | `.github/workflows/ci.yml` 仅跑 `jdk8 mini-ui json-data` | 补齐 `module-boundary select-star mojibake ops-integrity` |
| **P2** | 巨型类与巨型 Vue 文件 | 后端前 4 大 Service 已拆分瘦身，其余 >400 行按需拆分；前端 `focus`/`ai-hub`/`question-bank` 等 45 文件 >400 行 | 拆分为 ≤400 行高内聚模块 |
| **P2** | 循环 N+1 与静默异常 | 13 个 Service 存在循环 DB 读写嫌疑；后端 13 / 前端 27 文件空 `catch`；前端 64 处 `console.*` | 改为批量读写与结构化日志 |
| **P3** | 测试覆盖缺口 | 后端 `auth`/`incentive`/`ops` 0 单测；前端缺 Vitest 组件测试 | 随改动补齐核心链路单测 |

---

## 7. Git 提交与 Agent 协作约定

- **Conventional Commits**：`<type>(<scope>): <concise summary>`（`feat`/`fix`/`refactor`/`perf`/`security`/`test`/`docs`/`chore`）。
- **提交前核查**：严禁对 `main` 执行 `git push --force` 或 `git reset --hard`；提交前必跑 `git status --short`，确认未混入 `application.yml`、`vite.config.ts`、临时日志或密钥文件。
- **Agent 协作准则**：
  - 涉及 3 个以上文件或跨端改动时，先读现有代码与本手册再出方案；
  - 严禁猜测未读取文件的字段名、方法签名、表结构或选择器路径；
  - 遇到与本手册冲突的历史代码，主动提示并按 P0→P3 建议顺手治理，不得照搬坏模式；
  - 验证不止于“能编译”——需同时核对字段名、路由/选择器与核心用户路径的一致性。
