# Card Learn — 全学段智能闪卡与备考系统

> 面向 **初中 / 高中 / 大学 / 考研（408 / 308）/ 职业考证 / 通用学习** 的全栈多端记忆学习系统。以 **FSRS-4.5 / SM-2 双引擎间隔重复算法** 为核心，融合 **AI 苏格拉底私教（RAG + 分学段自适应引导）、真题限时模考、知识图谱、离线增量同步与 5 阶段教材自动抽卡流水线**，覆盖 **Web / 微信小程序 / iOS / Android / 鸿蒙 NEXT** 六端协同。
>
> **产品官网（GitHub Pages）**：https://ruy9527.github.io/card_learn/ （源码位于 [`site/`](site/)，由 [`.github/workflows/pages.yml`](.github/workflows/pages.yml) 自动部署）

[![Java](https://img.shields.io/badge/Spring%20Boot-2.7-6DB33F?logo=springboot&logoColor=white)](card-learn-boot/)
[![Vue](https://img.shields.io/badge/Vue-3%20%2B%20Element%20Plus-4FC08D?logo=vuedotjs&logoColor=white)](card-ui/)
[![MiniProgram](https://img.shields.io/badge/Uni--app-WeChat%20MiniProgram-07C160?logo=wechat&logoColor=white)](card-mini/)
[![iOS](https://img.shields.io/badge/iOS-SwiftUI-000000?logo=swift&logoColor=white)](card-ios/)
[![Android](https://img.shields.io/badge/Android-Jetpack%20Compose-3DDC84?logo=android&logoColor=white)](card-android/)
[![HarmonyOS](https://img.shields.io/badge/HarmonyOS%20NEXT-ArkTS-0A59F7)](card-next/)

---

## 核心产品特色

### 1. 下一代双引擎记忆调度（FSRS-4.5 + SM-2）
- 内置 17 维默认权重的 **FSRS-4.5**（Difficulty / Stability / Retrievability）与经典 **SM-2** 双引擎并行，支持历史进度无损平滑迁移
- 支持 **个性化参数校准**、可调目标记忆保留率（80%–95%）、单卡四档预计间隔实时预览与未来 14–30 天复习负荷模拟
- 四维优先级智能复习队列与负荷均衡顺延（Load Balancer），避免复习堆积与「Ease Hell」

### 2. AI 伴学、苏格拉底私教与智能制卡
- **多轮 AI 苏格拉底私教**：基于最近 10 轮对话上下文引导式追问，自动召回关联知识图谱与薄弱预警（RAG 引用溯源）
- **AI 伴学抽屉**：深入讲解、易混卡片对比、费曼自测批改，带 `content_hash` 共享缓存与 Redis 配额限流
- **拍题/文本智能制卡 & 5 阶段教材抽卡流水线**：上传 PDF / EPUB / Markdown / TXT 自动完成「解析 → 切块 → 抽取 → 质检分档 → 入库」，异常自动降级

### 3. 全链路深度备考闭环
- **真题限时模考**：支持单选/多选/简答（AI 采分点批改 + 离线降级）、开考防作弊剥离答案、**断点续考/放弃**、成绩趋势图与错题一键转闪卡回流复习
- **自适应备考路线图**：按考试倒计时与章节树自动拆解周里程碑、多考期切换、偏差预警动态重排、RFC 5545 `.ics` 日历导出
- **考前高危抢救与 A4 打印讲义**：融合 FSRS 遗忘率与连续失败次数输出失分风险榜；支持 **考前高危 / 错题本 / 收藏夹 / 自定义卡组** 四合一 A4 打印自测讲义（可遮挡答案、双栏排版）
- **知识图谱与语义查重**：支持单卡/科目关系图谱可视化、零依赖中文 bigram 语义相似推荐与题库健康度巡检

### 4. 高效交互与知识资产自由
- **多种卡片形态**：Markdown、LaTeX 公式渲染、逐空揭晓 **挖空卡（Cloze）**
- **错题 / 收藏 / 自定义卡组**：自动错题归集、批量清零、备注管理、一键打包专项卡组、**卡组合并**、**硬骨头瘦身（移出已掌握）**、乱序重刷与专项快测直达
- **多格式开放生态**：支持 JSON / Markdown / Anki TSV / ZIP 导入导出，以及 **Obsidian YAML Frontmatter 双向增量同步**
- **通勤语音听背 & 专注番茄钟**：清洗 Markdown/LaTeX 生成 TTS 播单；专注番茄钟联动 Redis 实时研友自习室与加油互动
- **桌面端效率体验**：全局统一搜索（`Ctrl+K` / `Cmd+K` 命令面板，真题严禁泄露答案）、亮/暗色模式、PWA 离线缓存、全套键盘快捷键

### 5. 全端齐平与离线增量同步
- 支持 **Web / 微信小程序 / iOS / Android / 鸿蒙 NEXT** 全端账号体系与数据互通
- 弱网/无网场景支持按科目增量拉取离线卡片包与复习记录批量幂等回放
- 激励与运营体系：成就、等级经验、排行榜、每日备考晨报、阶段战报、运营可观测总览与高成本接口限流

---

## 全端技术架构

| 模块 | 目录 | 技术栈 | 定位 |
| :--- | :--- | :--- | :--- |
| **后端服务** | `card-learn-boot/` | Spring Boot 2.7 (JDK 8/17) · MyBatis-Plus 3.5 · MySQL 8 · Redis 7 · Spring Security + JWT · Knife4j | 统一 API、记忆算法引擎、AI/RAG、模考与管理后台接口 |
| **Web 端（学习 + 管理）** | `card-ui/` | Vue 3 · TypeScript · Element Plus · Vite · ECharts · KaTeX · PWA | 完整桌面学习中心、管理后台、A4 打印与运营看板 |
| **微信小程序** | `card-mini/` | Uni-app (Vue 3 + TS) · UnoCSS · `mp-html` (LaTeX) | 随时随地刷卡、模考、语音听背、私教追问与卡组管理 |
| **iOS 客户端** | `card-ios/` | SwiftUI (iOS 16+) · MVVM | 原生翻转卡片、FSRS 预览、路线图、模考与广场 |
| **Android 客户端** | `card-android/` | Kotlin · Jetpack Compose · Material 3 · Retrofit | 原生全功能，已适配国内主流应用市场规范 |
| **鸿蒙 NEXT** | `card-next/` | ArkTS · ArkUI (API 12) · `@ohos.net.http` | 鸿蒙原生声明式 UI，与 iOS/Android 契约对齐 |

---

## 项目结构

```text
card_learn/
├── card-learn-boot/      # 后端服务 (Spring Boot 2.7，模块边界清晰，0 跨模块 Mapper 注入)
├── card-ui/              # Web 学习端 & 管理后台 (Vue 3 + TS + Element Plus)
├── card-mini/            # 微信小程序 (Uni-app)
├── card-ios/             # iOS 原生客户端 (SwiftUI)
├── card-android/         # Android 原生客户端 (Jetpack Compose)
├── card-next/            # 鸿蒙 NEXT 原生客户端 (ArkTS)
├── sql/                  # 最新合并版 SQL (card_learn_latest.sql) 与 UPGRADE_CHECKLIST.md
│   └── archive/          # 历史 dump、分版本增量迁移及早期 Python 迁移脚本归档
├── scripts/              # 统一质量门禁 (quality_gate.py) 与 5 阶段书籍抽取流水线
│   └── archive/          # 历史一次性重构/诊断脚本、旧检查脚本与扫描报告归档
├── docs/                 # 本地部署指南 (LOCAL_SETUP.md) 与完整版本历史归档 (CHANGELOG_ARCHIVE.md)
├── plan/                 # 路由基线 (routes_baseline.txt) 与规划归档索引 (README.md)
│   └── archive/          # v1.0 ~ v4.6 及早期设计文档归档
└── docker-compose.yml    # 一键编排 MySQL 8 + Redis 7 + 后端 + Web 前端
```

---

## 快速开始

### 方式一：Docker Compose 一键启动（推荐）

```bash
cp .env.example .env      # 按需调整密码与环境变量
docker compose up -d
```

MySQL 会自动挂载最新全量脚本 [`sql/card_learn_latest.sql`](sql/card_learn_latest.sql) 完成初始化。

### 方式二：本地开发启动

1. **初始化数据库（MySQL 8.0）**
   ```bash
   mysql -uroot -p card_learn < sql/card_learn_latest.sql
   ```
   > 存量库按版本补跑迁移说明见 [`sql/UPGRADE_CHECKLIST.md`](sql/UPGRADE_CHECKLIST.md)。

2. **启动后端**
   ```bash
   cd card-learn-boot
   mvn spring-boot:run
   ```
   默认端口 `http://localhost:8080`，Knife4j API 文档：`http://localhost:8080/doc.html`

3. **启动 Web 学习端与管理后台**
   ```bash
   cd card-ui
   npm install
   npm run dev
   ```
   默认地址 `http://localhost:3000`（默认管理员：`admin / admin123`）

4. **启动微信小程序**
   ```bash
   cd card-mini
   npm install
   npm run dev:mp-weixin
   ```
   使用微信开发者工具打开 `dist/dev/mp-weixin`。

5. **原生移动端**
   - **iOS**：使用 Xcode 打开 `card-ios/CardLearn.xcodeproj` 运行
   - **Android**：使用 Android Studio 打开 `card-android/`，Debug 连接 `localhost:8080`，Release 自动切换生产域名
   - **鸿蒙 NEXT**：使用 DevEco Studio 打开 `card-next/`，Debug 连接 `10.0.2.2:8080`，Release 自动切换生产域名

---

## 质量门禁与自动化测试

仓库提供纯标准库、跨平台的统一质量门禁脚本 [`scripts/quality_gate.py`](scripts/quality_gate.py)（CI 已直接接入）：

```bash
# 运行全部静态门禁（JDK8 兼容、小程序 UI、API 契约、模块边界、SELECT *、乱码、运维完整性）
python scripts/quality_gate.py

# JSON 输出（适合 CI）
python scripts/quality_gate.py all --json

# 仅运行 CI 门禁项
python scripts/quality_gate.py jdk8 mini-ui

# 上线后 HTTP 冒烟探测
python scripts/quality_gate.py smoke --base-url http://127.0.0.1:8080

# 后端单元测试
mvn -f card-learn-boot/pom.xml -B test
```

最新实测基线（v6.6）：`quality_gate.py --min-per-chapter 15 --strict-content` **9/9 全绿**（`web-all-api` 90/90 = 100.0% / 小程序及三原生端 89/90 = 98.9% / `ui-wiring` 24/24 = 100% / `module-boundary` 0 违规 / `jdk8` 0 违规 / `mini-ui` 5/5 通过 / `json-data` 37 文件 1112 条 0 问题 / `select-star` 0 / `mojibake` 0 / `ops-integrity` 0），`scripts/tests/` **48 passed**，Web 前端单测 `npm run test:run` **28/28 全绿**，`vue-tsc --noEmit` **0 错误**，`vite build` **零 Sass / 零 Circular chunk 告警**。

---

## 部署运维

后端内置轻量运维脚本（位于 `card-learn-boot/`）：

- `card-learn.sh`：支持 `start` / `stop` / `restart` / `status` / `clean` / `logs [type]` / `tail [type]` / `jvm`（可配置 `JVM_XMS`、`JVM_XMX`、`GC_TYPE`、`LOG_RETENTION_DAYS`）
- `scripts/clean_logs.sh`：可加入 crontab 定时清理过期日志
- `conf/application.yml`：生产环境外置配置示例

---

## 文档与归档索引

- [完整版本历史归档（v1.0 → v4.6）](docs/CHANGELOG_ARCHIVE.md)
- [本地环境搭建指南](docs/LOCAL_SETUP.md)
- [规划与设计文档归档索引（`plan/`）](plan/README.md)
- [历史脚本与报告归档索引（`scripts/archive/`）](scripts/archive/README.md)
- [数据库升级说明与归档索引（`sql/archive/`）](sql/archive/README.md)

## License

MIT
