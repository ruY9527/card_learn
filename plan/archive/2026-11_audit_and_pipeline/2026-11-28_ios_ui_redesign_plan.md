# Card Learn iOS 客户端（`card-ios`）UI/UX 全面重构方案（P0 + P1）

- **日期**：2026-11-28
- **适用范围**：`card-ios/CardLearn/`（SwiftUI, iOS 16+）
- **目标**：建立统一的现代 iOS 原生设计系统（支持浅色/深色模式自适应），修复导航栏与 TabBar 架构缺陷，全面重塑 7 个核心高频页面（首页、科目学习、刷卡详情、复习计划、学习统计、个人中心、登录/注册），彻底消除视觉割裂、Emoji 混搭、色彩打架与首屏拥挤问题。

---

## 1. 严格工程约束与兼容性红线（执行前必读）

> **所有修改必须严格遵守以下规则，确保不破坏现有 Xcode 工程构建与任何业务功能：**

1. **禁止新建未注册到 `CardLearn.xcodeproj/project.pbxproj` 的 `.swift` 文件**
   - 本次重构的所有新增设计系统 Token（颜色、间距、圆角、字体、阴影修饰器）直接写在已注册的 `card-ios/CardLearn/Config/AppConstants.swift` 中。
   - 本次重构的所有新增通用 UI 组件直接写在已注册的 `card-ios/CardLearn/Views/SharedComponents.swift` 中。
   - 不删除 `CardFlipView.swift`（避免 `project.pbxproj` 出现悬空引用），但核心页面统一使用 `SharedComponents.swift` 中的新翻转卡片组件（也可顺带更新 `CardFlipView.swift` 保持风格一致）。
2. **100% 向后兼容已有公共符号**
   - `card-ios` 中还有约 15 个二级页面（`AchievementView`、`AddCardView`、`CommentSheetView`、`ExpLogView`、`FeedbackListView`、`FeedbackView`、`ForgotPasswordView`、`GoalSettingView`、`MyCardsView`、`NoteListView`、`ProgressCardsView`、`RankListView`、`StreakDetailView`、`TodayCardsView`、`WeakPointListView` 等）依赖 `AppColor` 与 `SharedComponents.swift` 的既有符号。
   - **严禁删除或重命名** `AppColor` 中的任何现有静态属性（`primary`、`primaryGradientEnd`、`textPrimary`、`textMedium`、`textSecondary`、`disabledText`、`backgroundLight`、`backgroundGray`、`border`、`divider`、`neutralGray`、`inactive`、`info`、`success`、`warning`、`error`、`danger`、`orange`、`green`、`gold`、`amber`、`accentGreen`、`accentGreenEnd`、`infoLight`、`errorLight`、`warningLight`、`successLight`、`orangeLight`、`dangerLight`、`amberLight`、`greenLight`、`blueLight`）。请将其底层值更新/映射至新设计系统的动态色或语义色。
   - **严禁删除或修改以下跨文件复用组件的对外签名**：
     - `MainTabView.swift` 中的 `View.cornerRadius(_ radius: CGFloat, corners: UIRectCorner)` 与 `RoundedCorner`（或移至 `SharedComponents.swift` 保持同签名）
     - `SharedComponents.swift` 中的 `LoadMoreButton(action:)`、`AllLoadedText(total:)`、`LoadingSection()`
     - `CardDetailView.swift` 中的 `MarkdownText(_ content: String, fontSize: CGFloat = 16, textColor: Color = AppColor.textPrimary)` 与 `BadgeView(text:color:)`
     - `StudyView.swift` 中的 `CardListItem(card:)`、`DifficultyBadge(level:)`、`StatusBadge(status:)`
3. **零业务逻辑破坏**
   - 不修改任何 API 请求路径、参数、JSON 字段名、Model 定义、`AppState` 状态逻辑、`SM2Algorithm`、本地存储 Key (`AppKey`)、通知深链 (`OpenCardDetail` / `pendingNavigationCardId`)。
   - 保留 `HomeView` 中 `refreshData()` 的 `async` 写法（不要回退成内部另起 `Task`）。
   - 保留 `CardDetailView` 中 `handleStatus(_:)` 对 `prevStatus` 的捕获逻辑及 `@MainActor` 状态更新。
   - 保留 `ProfileView` 中 `performDeleteAccount()` 的错误处理及 `#if DEBUG` 环境切换逻辑。
   - 保留 `CardDetailView` / `NotificationCardNavigationView` 中游客不传 `userId = 0`（传 `nil`）的修复逻辑。
4. **iOS 16+ 语法兼容性**
   - 目标最低版本为 iOS 16+：
     - 使用 `.onChange(of: value) { newValue in ... }`（单参数写法，兼容 iOS 16，不要使用 iOS 17 才引入的双参数/无参数 `onChange`）。
     - 使用 `.foregroundColor(...)` 或 `.foregroundStyle(...)`（仅用 iOS 16 支持的 API）。
     - 不使用 iOS 17+ 专属 API（如 `@Observable`、`ContentUnavailableView`、`UnevenRoundedRectangle`）。

---

## 2. Phase 0：统一设计系统（Design System）

### 2.1 色彩系统与设计 Token（`card-ios/CardLearn/Config/AppConstants.swift`）

#### 设计原则
- **单一品牌主色**：收敛为沉稳、具学术与科技感的**靛蓝色（Indigo Blue）**，彻底摒弃 ElementUI 蓝（`#409EFF`）与荧光绿（`#43e97b`）混搭造成的视觉割裂。
- **浅色 / 深色模式全自适应**：使用 `Color(UIColor { trait in ... })` 封装动态色彩 helper `Color.dynamic(light:dark:)`，让浅色模式下白卡片在柔和冷灰底色上清晰浮起，深色模式下自然切换为深炭灰层级，无刺眼白块。

#### 具体色板定义

在 `AppConstants.swift` 中新增 `Color.dynamic(light:dark:)` 辅助方法，并重构 `AppColor`：

| Token 名称 | 浅色模式 (Light) | 深色模式 (Dark) | 用途说明 |
| :--- | :--- | :--- | :--- |
| `primary` | `#4F63F0` | `#6B7CFF` | 全局唯一品牌主色（主按钮、TabBar 选中、高亮图标、进度条） |
| `primaryGradientEnd` | `#7456E8` | `#8C70FF` | 品牌渐变终点（仅用于 Hero 卡片，克制使用） |
| `primarySoft` | `#EEF1FF` | `#4F63F0` @ 20% | 主色浅底（选中胶囊、图标底托） |
| `pageBackground` | `UIColor.systemGroupedBackground` (`#F4F6FA`) | `UIColor.systemGroupedBackground` (`#000000` / `#0F1117`) | 页面主滚动背景底色 |
| `cardBackground` | `UIColor.secondarySystemGroupedBackground` (`#FFFFFF`) | `UIColor.secondarySystemGroupedBackground` (`#1C1C1E`) | 所有卡片容器背景 |
| `subtleBackground` | `UIColor.tertiarySystemFill` (`#F2F4F8`) | `UIColor.tertiarySystemFill` | 输入框内底、次级标签底、进度条轨道 |
| `textPrimary` | `UIColor.label` (`#1A1D26`) | `UIColor.label` | 主标题、卡片正文 |
| `textMedium` | `UIColor.secondaryLabel` (`#525866`) | `UIColor.secondaryLabel` | 次级正文、分组标题 |
| `textSecondary` | `UIColor.tertiaryLabel` (`#8C93A3`) | `UIColor.tertiaryLabel` | 辅助说明、时间戳、占位符 |
| `disabledText` | `UIColor.quaternaryLabel` (`#C2C8D6`) | `UIColor.quaternaryLabel` | 禁用态、右箭头 `chevron.right` |
| `divider` | `UIColor.separator` | `UIColor.separator` | 分割线 |
| `border` | `UIColor.opaqueSeparator` | `UIColor.opaqueSeparator` | 输入框/描边边框 |
| `success` | `#22A861` | `#34C77B` | 掌握、完成、正向趋势 |
| `warning` | `#F59E0B` | `#FBBF24` | 模糊、待复习、提醒 |
| `error` | `#EF4444` | `#F87171` | 不熟、错误、注销账号、错误提示 |
| `info` | `#3B82F6` | `#60A5FA` | 信息类标识（不再用于 TabBar 或主按钮） |
| `successLight` | `#22A861` @ 12% | `#34C77B` @ 18% | 掌握状态胶囊背景 |
| `warningLight` | `#F59E0B` @ 12% | `#FBBF24` @ 18% | 模糊状态胶囊背景 |
| `errorLight` | `#EF4444` @ 12% | `#F87171` @ 18% | 不熟状态胶囊背景 |
| `infoLight` | `#4F63F0` @ 12% | `#6B7CFF` @ 18% | 学科标签/信息胶囊背景 |

**旧属性向后兼容映射（务必全部保留）**：
- `backgroundLight` → 映射到 `subtleBackground`
- `backgroundGray` → 映射到 `pageBackground`
- `neutralGray` / `inactive` → 映射到 `textSecondary`
- `danger` → 映射到 `error`；`dangerLight` → 映射到 `errorLight`
- `orange` / `amber` → 映射到 `warning`；`orangeLight` / `amberLight` → 映射到 `warningLight`
- `green` → 映射到 `success`；`greenLight` → 映射到 `successLight`
- `gold` → `#F5B400`（用于奖杯、星级）
- `accentGreen` → `#22A861`；`accentGreenEnd` → `#14B8A6`（降低刺眼荧光感）
- `blueLight` → 映射到 `infoLight`

#### 间距、圆角与排版规范（新增至 `AppConstants.swift`）

```swift
enum AppSpacing {
    static let xs: CGFloat = 4
    static let sm: CGFloat = 8
    static let md: CGFloat = 12
    static let lg: CGFloat = 16
    static let xl: CGFloat = 20
    static let xxl: CGFloat = 24
}

enum AppRadius {
    static let sm: CGFloat = 8      // 标签、小胶囊
    static let md: CGFloat = 12     // 输入框、按钮、常规列表卡
    static let lg: CGFloat = 16     // 首页/统计/分组主卡片
    static let xl: CGFloat = 20     // Hero 卡片、3D 翻转主卡片
}
```

---

### 2.2 通用组件库（`card-ios/CardLearn/Views/SharedComponents.swift`）

在保留原有 `LoadMoreButton`、`AllLoadedText`、`LoadingSection`（升级其视觉样式）的基础上，新增以下高复用组件，确保全 App 质感完全一致：

1. **卡片容器修饰器 `View.appCardStyle(radius: CGFloat = AppRadius.lg, padding: CGFloat = AppSpacing.lg)`**
   - 统一背景：`AppColor.cardBackground`
   - 统一圆角：`RoundedRectangle(cornerRadius: radius, style: .continuous)`（使用 `.continuous` 苹果超椭圆圆角，视觉明显比普通圆角更柔和高级）
   - 统一极轻阴影：`shadow(color: Color.black.opacity(0.04), radius: 8, x: 0, y: 3)` + 极细 0.5pt 半透明描边（暗黑模式下提供清晰边界）

2. **分组标题 `AppSectionHeader`**
   - 参数：`title: String`, `subtitle: String? = nil`, `trailing: AnyView? = nil`
   - 样式：左侧 `17pt Semibold` (`AppColor.textPrimary`)，可选右侧副标题或操作按钮，水平边距 `16pt`。

3. **iOS Inset Grouped 分组列表行 `AppMenuRow`**
   - 用于 `ProfileView`、入口卡片等。
   - 结构：`HStack(spacing: 12)`
     - 左侧：`32x32` 圆角 `8pt` 柔和色底托（`iconColor.opacity(0.14)`）+ 居中 `15pt` SF Symbol（`iconColor`）。
     - 中间：`VStack(alignment: .leading, spacing: 2)` 放主标题（`15pt Medium`，`textPrimary`）和可选副标题（`12pt`，`textSecondary`）。
     - 右侧：可选状态文字/角标 + `Image(systemName: "chevron.right")`（`13pt Semibold`，`disabledText`）。
   - 行高自然舒适（垂直 padding `13pt`，水平 `14pt`），点击热区覆盖整行（`.contentShape(Rectangle())`）。

4. **科目视觉主题映射 `SubjectVisualTheme`**
   - 解决首页 408 科目全部蓝圆圈+“计”字撞车的问题。
   - 静态方法 `static func theme(for subjectName: String) -> (icon: String, color: Color)`：
     - 包含“数据结构” → `("point.3.connected.trianglepath.dotted", Color(hex: "4F63F0"))`（靛蓝）
     - 包含“组成原理”或“体系结构” → `("cpu.fill", Color(hex: "7C3AED"))`（紫罗兰）
     - 包含“操作系统” → `("gearshape.2.fill", Color(hex: "0EA5E9"))`（天青蓝）
     - 包含“网络” → `("network", Color(hex: "10B981"))`（翡翠绿）
     - 包含“政治”或“马原”或“毛中特” → `("flag.fill", Color(hex: "EF4444"))`
     - 包含“英语” → `("textformat.abc", Color(hex: "F59E0B"))`
     - 包含“数学”或“高数”或“线代”或“概率” → `("function", Color(hex: "EC4899"))`
     - 其他科目 → 按 `abs(subjectName.hashValue)` 从 6 种精选柔和色板中稳定取色，图标用 `book.closed.fill`。

5. **统一进度条 `AppProgressBar`**
   - 参数：`progress: Double`（自动钳位到 `0...1`），`height: CGFloat = 6`，`foregroundColor: Color = AppColor.primary`，`trackColor: Color = AppColor.subtleBackground`。
   - 使用 `Capsule()` 形状 + `.animation(.easeInOut(duration: 0.25), value: progress)`。

6. **统一空状态组件 `AppEmptyStateView`**
   - 参数：`icon: String`（SF Symbol）、`iconColor: Color = AppColor.primary`、`title: String`、`subtitle: String? = nil`、`actionTitle: String? = nil`、`action: (() -> Void)? = nil`。
   - 圆形柔和浅底图标托盘（`64x64`）+ 清晰主副标题 + 可选胶囊操作按钮，彻底替换所有 Emoji 空状态（如 `📚`）。

7. **统一 3D 翻转刷卡组件 `UnifiedFlashcardView` 与掌握度操作栏 `MasteryRatingBar`**
   - 被 `CardDetailView` 与 `ReviewCardDetailView` 共同复用，彻底消除两套刷卡 UI 的割裂感。
   - 详细规格见下文 **4.3 节**。

---

## 3. Phase 1：底部导航与根容器重构（`MainTabView.swift`）

### 当前问题
1. 自定义 `CustomTabBar` 盖在 `NavigationStack` 外层，导致二级页面（`StudyView`、`CardDetailView`）底部仍压着 TabBar。
2. 底部未适配全面屏 Home Indicator 安全区，且与子页面重复叠了 `80pt` 空白。

### 重构规格（`card-ios/CardLearn/Views/MainTabView.swift`）
1. **改用原生 `TabView(selection: $selectedTab)`**：
   - 4 个 Tab 依次为：
     - `.home`：`HomeView()`，`.tabItem { Label("首页", systemImage: "house.fill") }`
     - `.review`：`ReviewListView()`，`.tabItem { Label("复习", systemImage: "clock.arrow.circlepath") }`
     - `.stats`：`StatsView()`，`.tabItem { Label("统计", systemImage: "chart.bar.fill") }`
     - `.profile`：`ProfileView()`，`.tabItem { Label("我的", systemImage: "person.fill") }`
   - 在 `TabView` 上设置 `.tint(AppColor.primary)`。
   - iOS 原生 `TabView` 自动提供毛玻璃材质（Blur Material）、Home Indicator 安全区适配以及流畅的 Tab 切换体验。
2. **二级/沉浸式页面自动隐藏 TabBar**：
   - 在 `StudyView`、`CardDetailView`、`IncentiveCenterView`、`ReportView` 等通过 push 进入的子视图最外层（或顶层内容视图）添加 `.toolbar(.hidden, for: .tabBar)`。
   - 移除 `MainTabView` 中原有的 `.safeAreaInset(edge: .bottom) { Color.clear.frame(height: 80) }`，并同步移除 `StudyView` 和 `ProfileView` 中多余的 `.padding(.bottom, 80)`（改为正常的 `.padding(.bottom, 24)`）。
3. **保留兼容符号**：
   - 保留 `RoundedCorner` 和 `View.cornerRadius(_:corners:)` 扩展，避免其他文件引用报错。
   - 保留 `NotificationCardNavigationView` 及其深链逻辑，将错误态/加载态美化为使用 `AppEmptyStateView` / `LoadingSection`。

---

## 4. Phase 2：7 个核心页面逐页详细重构规范

### 4.1 首页（`card-ios/CardLearn/Views/HomeView.swift`）

#### 布局结构（自上而下，整体 `ScrollView` 背景铺 `AppColor.pageBackground`）
1. **导航栏**：
   - `.navigationTitle("408 卡片")`（或动态显示当前已选专业简称，默认 `"知识卡片"`），采用 `.navigationBarTitleDisplayMode(.large)`，呈现干净利落的原生 iOS 大标题风格，不再使用拥挤的 `"考研知识点学习卡片"`。
   - 右上角 Toolbar 可放置「专业切换」紧凑胶囊按钮（或保留在倒计时卡下方，见下条）。
2. **Hero 考研倒计时卡片 (`CountdownBar`)**：
   - **改为独立圆角卡片**：水平外边距 `16pt`，圆角 `AppRadius.xl (20pt)`（`.continuous`），内部 padding `20pt`。
   - **背景**：沉稳靛蓝渐变 `LinearGradient(colors: [AppColor.primary, AppColor.primaryGradientEnd], startPoint: .topLeading, endPoint: .bottomTrailing)`，叠一层极轻的装饰圆光晕（右侧半透明白色圆 `Circle().fill(.white.opacity(0.08))`）增加层次感。
   - **内容排版**：
     - 左侧：顶部半透明白胶囊显示阶段文案（如 `"考前冲刺"`，`11pt Medium`），下方显示考试名称（`17pt Bold`，白色）与激励副文案（`"每天进步一点点，坚持就是胜利"`，`12pt`，白色 75%）。
     - 右侧：大号数字 `\(days)`（`40pt Bold`，`.monospacedDigit()`，白色）+ 基线对齐的 `"天"`（`14pt Medium`，白色 85%）。
3. **专业选择区**：
   - 不再单独占一个大标题 + 大白条。改为与「科目列表」融合在同一区域头部：
     - 左侧标题 `"我的科目"`（`18pt Bold`），右侧放**专业切换胶囊 Menu**（带 `graduationcap.fill` 图标 + 当前专业名 + `chevron.up.chevron.down`，背景 `AppColor.primarySoft`，文字 `AppColor.primary`，圆角胶囊）。
   - 如果专业列表为空，显示紧凑提示。
4. **科目网格（从 4 列小圆点 → 2 列大卡片）**：
   - `LazyVGrid(columns: [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)], spacing: 12)`。
   - 每张 `SubjectItem` 卡片采用 `.appCardStyle(radius: AppRadius.lg, padding: 14)`：
     - 左上角：`38x38` 圆角 `10pt` 浅色底托（`theme.color.opacity(0.14)`）+ `SubjectVisualTheme` 专属 SF Symbol（`18pt Semibold`，`theme.color`）。
     - 右上角：轻量箭头 `Image(systemName: "arrow.up.right")`（`12pt`，`AppColor.disabledText`）。
     - 下方：科目名称（`15pt Semibold`，`AppColor.textPrimary`，`lineLimit(2)`，左对齐）+ 底部极简提示 `"进入学习"`（`11pt`，`AppColor.textSecondary`）。
     - 使用 `Button` 配合自定义轻量缩放按压反馈，替代裸 `.onTapGesture`，提升触控质感。
5. **今日推荐区 (`RecommendCardItem`)**：
   - 分组头：`AppSectionHeader(title: "今日推荐", subtitle: "精选高频考点")`。
   - 每张推荐卡片采用 `.appCardStyle(radius: AppRadius.lg, padding: 16)`：
     - 顶部 `HStack`：学科浅色胶囊（用 `SubjectVisualTheme` 对应颜色）+ `Spacer()` + 难度标签（用小圆点或柔和 `DifficultyBadge`）。
     - 中间：问题文本 `card.frontContent`（`15pt Medium`，`lineSpacing(4)`，`lineLimit(3)`，`AppColor.textPrimary`）。
     - 底部 `HStack`：极细分割线或清晰留白后，左侧显示标签/提示，右侧显示 `"查看答案"` + `Image(systemName: "chevron.right")`（`12pt Medium`，`AppColor.primary`）。
   - 空状态改用 `AppEmptyStateView(icon: "sparkles", title: "暂无推荐卡片", subtitle: "切换专业或下拉刷新试试")`。

---

### 4.2 科目学习页（`card-ios/CardLearn/Views/StudyView.swift`）

#### 架构修复
- **删除第 32 行多余的嵌套 `NavigationStack`**！`StudyView` 是被 `HomeView` 的 `NavigationStack` push 进来的，自身不需要再套一层 `NavigationStack`。
- 添加 `.toolbar(.hidden, for: .tabBar)` 隐藏底部 TabBar。
- 页面背景铺 `AppColor.pageBackground`，删除 `HeaderSection` 的 `.padding(.bottom, -20)` 负边距 hack。

#### 布局结构（解决首屏拥挤，让卡片列表迅速露面）
1. **原生搜索栏**：
   - 移除自定义 `SearchSection`（带大蓝方块按钮的那一行），改用 SwiftUI 原生 `.searchable(text: $searchKeyword, placement: .navigationBarDrawer(displayMode: .always), prompt: "搜索知识点卡片")` 配合 `.onSubmit(of: .search)` 与监听 `searchKeyword` 清空时自动重新加载。
2. **紧凑头部统计与快速开始合并卡**：
   - 不再是 `140pt` 高的紫蓝通栏 + 独立的荧光绿大块。
   - 合并为一张精炼的圆角白卡（或浅靛蓝渐变顶卡，高度约 `120pt`，水平外边距 `16pt`，圆角 `AppRadius.lg`）：
     - 上半部分：左侧显示掌握率（如 `"掌握进度 65%"` + 细长 `AppProgressBar`），右侧放一个高辨识度的**胶囊主按钮 `"开始刷卡"`**（`play.fill` 图标 + 文字，主色 `AppColor.primary` 填充，仅在 `!cardList.isEmpty` 时高亮可用）。
     - 下半部分：4 列紧凑统计项（已学习 / 已掌握 / 待复习 / 总卡片），每项可点击进入 `ProgressCardsView`，数字采用 `17pt Bold .monospacedDigit()`，标签 `11pt` + 微小右箭头，配色克制统一（主色 / 绿 / 琥珀 / 灰）。
3. **等宽三段式筛选器 (`FilterTabs`)**：
   - 使用等宽 3 格胶囊容器（背景 `AppColor.subtleBackground`，圆角 `12pt`，内边距 `4pt`），3 个选项 `frame(maxWidth: .infinity)` 均分宽度：
     - `"全部 \(total)"` / `"已学 \(learned)"` / `"未学 \(max(0, total - learned))"`
     - 选中项为 `AppColor.cardBackground` 白色圆角胶囊 + 微阴影 + `AppColor.primary` 加粗文字（经典 iOS 分段控制器质感），不再使用刺眼的紫蓝渐变块。
4. **卡片列表项 (`CardListItem`)**：
   - `.appCardStyle(radius: AppRadius.md, padding: 14)`。
   - 顶部 `HStack`：`DifficultyBadge` + `StatusBadge` 居左，右侧放简洁的 `chevron.right`（移除视觉噪音 `#cardId` 和冗余文字 `"点击查看 →"`）。
   - 中间：`card.frontContent`（`15pt Medium`，`lineSpacing(4)`，`lineLimit(3)`，`AppColor.textPrimary`）。
   - 底部（若有 `tags`）：单行水平滚动 `ScrollView(.horizontal, showsIndicators: false)` 展示柔和浅灰胶囊标签（防止标签过多撑爆换行或被截断）。
5. **状态标签美化**：
   - `StatusBadge` 改用 SF Symbols：`checkmark.circle.fill`（掌握）、`clock.fill`（模糊）、`circle`（未学），去掉 `"✓" / "~" / "✗"` 字符。
   - `EmptyState` 改用 `AppEmptyStateView`，去掉 `📚` Emoji。

---

### 4.3 刷卡详情页（`card-ios/CardLearn/Views/CardDetailView.swift` & `SharedComponents.swift`）

#### 核心理念：沉浸式、零冗余、大阅读面积、手势不打架

1. **顶部专注导航栏（一栏搞定，删除圆点阵和底部进度条）**：
   - 添加 `.navigationBarHidden(true)` 与 `.toolbar(.hidden, for: .tabBar)`。
   - 单行顶栏（高度 `48pt`，水平 padding `16pt`）：
     - 左侧：圆形浅灰底关闭/返回按钮（`36x36`，`chevron.left` 或 `xmark`，扩大触控热区，点击 `dismiss()`）。
     - 中间：`VStack(spacing: 4)` 显示科目名（`14pt Semibold`，`lineLimit(1)`）+ 细长 `AppProgressBar(progress: Double(currentCardIndex + 1) / Double(max(totalCount, 1)), height: 5)`。
     - 右侧：等宽数字计数 `"\(currentCardIndex + 1)/\(totalCount)"`（`13pt Semibold .monospacedDigit()`，`AppColor.textSecondary`）。
   - **彻底移除**：顶部最多 10 个的圆点阵、重复的 `"1 / 50"` 单独行、以及页面最底部的白底进度条区（释放超过 `120pt` 的宝贵纵向空间给卡片阅读！）。

2. **统一 3D 翻转卡片 (`UnifiedFlashcardView`，置于 `SharedComponents.swift`)**：
   - 正面 (`CardFrontFace`) 与背面 (`CardBackFace`)：
     - 卡片容器：`AppColor.cardBackground`，圆角 `AppRadius.xl (20pt)`（`.continuous`），柔和立体阴影 `shadow(color: .black.opacity(0.08), radius: 16, x: 0, y: 8)`，外加极细边框。
     - 顶部装饰条：正面顶部可加 `4pt` 高的靛蓝细条（`AppColor.primary`），背面顶部加 `4pt` 高的翡翠绿细条（`AppColor.success`），正反面一眼可辨！
     - 卡片顶栏：左侧胶囊徽章（正面：`questionmark.circle.fill` + `"问题"`，主色浅底；背面：`lightbulb.fill` + `"参考答案"`，绿色浅底）；右侧：5 颗 `star.fill` SF Symbol 星级（`11pt`，实星 `AppColor.gold`，空星 `AppColor.divider`）。
     - 中间内容区：`ScrollView` 包裹 `MarkdownText(content, fontSize: 16.5)`，`lineSpacing(7)`，充足内边距（水平 `20pt`，垂直 `12pt`）。
     - 卡片底栏：
       - 正面底部：居中柔和提示 `HStack { Image(systemName: "hand.tap"); Text("点击翻转查看答案") }`（`12pt`，`AppColor.textSecondary`）。
       - 背面底部：清爽操作栏（仅在传入回调时展示）：左侧可放 `"翻转回问题"` 轻量按钮，右侧放带未读数角标的「评论」胶囊按钮与「纠错」轻量按钮（使用 `AppColor.subtleBackground`，视觉平衡对齐，去掉硬编码 `Color.clear.frame(width: 60)` hack）。
   - 卡片翻转动画：`.spring(response: 0.42, dampingFraction: 0.78)` 配合 `rotation3DEffect(..., perspective: 0.5)`，比生硬的 `easeInOut` 更有真实物理纸卡质感。

3. **手势冲突修复**：
   - 外层 `DragGesture(minimumDistance: 24, coordinateSpace: .local)`：
     - 在 `.onChanged` 中仅当 `abs(value.translation.width) > abs(value.translation.height) * 1.4` 时才更新 `dragOffset`，防止上下滚动长答案时卡片跟着左右乱晃。
     - 拖动时叠加轻微旋转（`.rotationEffect(.degrees(Double(dragOffset / 28)))`）并在左右边缘平滑浮现半透明「上一张 / 下一张」胶囊提示。
     - 底部可保留小巧的左右切卡微按钮（在未翻转时方便单手点按），避免右上角 `>` 按钮带来的直觉困惑。

4. **标签与底部操作区 (`MasteryRatingBar`，置于 `SharedComponents.swift`)**：
   - 标签行：单行水平滚动浅色小胶囊，紧凑贴在卡片下方。
   - **未翻转状态**：底部显示全宽主色胶囊按钮 `"查看答案"`（点击触发翻转，同时点击卡片本身也可翻转，降低操作门槛）。
   - **已翻转状态**：平滑过渡（`.transition(.move(edge: .bottom).combined(with: .opacity))`）出现 3 列等宽掌握度按钮：
     - **不熟** (`xmark.circle.fill`, `AppColor.error`, `AppColor.errorLight`) → `status = 0`
     - **模糊** (`exclamationmark.circle.fill`, `AppColor.warning`, `AppColor.warningLight`) → `status = 1`
     - **掌握** (`checkmark.circle.fill`, `AppColor.success`, `AppColor.successLight`) → `status = 2`
     - 每个按钮做成圆角 `14pt` 柔和浅底卡片样式（图标 + 粗体标签 + 1pt 极细对应色描边），点击时触发轻量触觉反馈 `UIImpactFeedbackGenerator(style: .medium).impactOccurred()`。

---

### 4.4 复习计划页（`card-ios/CardLearn/Views/ReviewListView.swift`）

1. **页面底色与空状态**：
   - 背景铺 `AppColor.pageBackground`，导航标题 `"复习计划"`（`.large`）。
   - 空状态改用 `AppEmptyStateView(icon: "checkmark.seal.fill", iconColor: AppColor.success, title: "今日复习已清空", subtitle: "所有到期卡片都已复习完毕，继续保持！")`。
2. **顶部概览 Hero 卡片 (`overviewCard`)**：
   - 改为现代双指标卡片（`.appCardStyle(radius: AppRadius.lg, padding: 18)`）：
     - 左侧显示「今日待复习」大号醒目数字（`AppColor.warning`）+「全部计划」次级数字（`AppColor.primary`），中间细 `Divider`。
     - 若存在今日/待复习卡片，卡片底部直接提供一个全宽主色胶囊按钮 `"开始复习（共 N 张）"`，点击可直接打开第一张待复习卡片进入复习流程。
3. **日期分组与 `ReviewPlanCard`**：
   - `dateHeader`：左侧日期（今天加高亮主色小圆点，其余用 `textPrimary`），右侧数量胶囊（`AppColor.subtleBackground`）。
   - `ReviewPlanCard`：采用 `.appCardStyle(radius: AppRadius.md, padding: 14)`，左侧保留 `4pt` 宽圆角难度色条（高度自适应内容而非写死 `50`），内容区 `frontContent`（`15pt Medium`），下方学科胶囊 + 学习次数胶囊按钮（改用 `clock.arrow.circlepath` 小图标 + `"学习 N 次"`，去掉丑陋的 `.underline()`）。
4. **彻底统一 `ReviewCardDetailView`**：
   - **废弃原本上下两张卡片堆叠的简陋样式**。
   - 直接复用 `SharedComponents.swift` 中的 `UnifiedFlashcardView` 和 `MasteryRatingBar`！
   - 顶部保留原生导航栏（标题 `"复习卡片"`，左上角 `"关闭"` 按钮），中间展示 `UnifiedFlashcardView`，下方展示 `"查看答案"` / `MasteryRatingBar`，提交成功后展示精致的成功完成卡片与 `"关闭"` 按钮。

---

### 4.5 学习统计页（`card-ios/CardLearn/Views/StatsView.swift`）

1. **页面底色与标题**：
   - `ScrollView` 背景铺 `AppColor.pageBackground`，导航标题 `"学习统计"`（`.large`）。
2. **连续学习 Hero 卡 (`streakCard`)**：
   - 靛蓝渐变圆角卡片（`AppRadius.xl`），与首页倒计时卡片形成视觉家族感。
   - 顶部标题左侧加 `flame.fill` 徽章，右侧加 `"点击各项查看详情"` 极轻提示（`11pt`，白色 65%）。
   - 三项数据（当前连续 / 最长连续 / 累计天数）各自加 `.contentShape(Rectangle())` 扩大点击热区，数字使用 `28pt Bold .monospacedDigit()`。
3. **今日学习双卡 (`todayCard`)**：
   - 修复两者共用 `book.fill` 图标的问题：
     - **今日学习**：图标 `book.closed.fill`，底托 `AppColor.primarySoft`，图标色 `AppColor.primary`。
     - **今日掌握**：图标 `checkmark.seal.fill`，底托 `AppColor.successLight`，图标色 `AppColor.success`。
   - 排版改为左对齐：左侧 `40x40` 圆角图标底托 + 中间大数字与标签 + 右上角微弱 `chevron.right` 提示可点击跳转 `TodayCardsView`。
4. **学习报告入口 (`reportEntry`)**：
   - 改用 `AppMenuRow` 风格包裹在 `.appCardStyle()` 中，左侧 `doc.text.magnifyingglass` + `AppColor.primarySoft` 底托，文字清晰，点击进入 `ReportView`（在 `ReportView` 顺带确认添加 `.toolbar(.hidden, for: .tabBar)`）。
5. **科目掌握进度 (`SubjectProgressCard`)**：
   - 分组头左侧 `"科目进度"`，右侧专业筛选胶囊 Menu。
   - 每张进度卡采用 `.appCardStyle(radius: AppRadius.lg, padding: 14)`：
     - 顶部结合 `SubjectVisualTheme` 显示 `28x28` 学科小图标 + 科目名称（`15pt Semibold`）+ 右侧等宽百分比（`15pt Bold .monospacedDigit()`，按掌握率着色）。
     - 中间使用 `AppProgressBar(progress: subject.masteryRate / 100.0, height: 7, foregroundColor: masteryColor)`。
     - 底部展示 `"已学 X / Y"` 与 `"已掌握 Z"`，信息清爽易读。

---

### 4.6 个人中心页（`card-ios/CardLearn/Views/ProfileView.swift`）

1. **信息架构精简**：
   - **移除顶部的 `SprintCard`**（与首页倒计时完全重复，释放顶部空间）。
   - `ScrollView` 铺 `AppColor.pageBackground`，导航标题 `"我的"`（`.large`）。
2. **顶部用户信息卡 (`UserCard`)**：
   - `.appCardStyle(radius: AppRadius.xl, padding: 18)`：
     - 左侧：`60x60` 渐变圆形头像（未登录用柔和灰底 + `person.fill` SF Symbol，不再显示生硬的 `"游"` 字；已登录用靛蓝渐变 + 昵称首字）。
     - 中间：昵称（`19pt Bold`）+ 副标题（已登录显示邮箱/用户名或 `"已同步云端进度"`；未登录显示 `"登录以同步学习进度与激励数据"`）。
     - 右侧：未登录时显示一个主色小胶囊 `"去登录"`；已登录时显示轻量 `chevron.right` 或认证徽章。
3. **全面改造为 iOS 标准 Inset Grouped 分组卡片**：
   - 每个分组不再是分散的多张小卡片，而是 **一个白色大卡片容器（`.appCardStyle(radius: AppRadius.lg, padding: 0)`）内包含多个 `AppMenuRow`，行与行之间用 `.padding(.leading, 58)` 的内缩 `Divider()` 分隔**。
   - 彻底清除所有 Emoji（`✏️`、`📚`、`📝`、`📋`）与字符 `"→"`，统一使用 SF Symbols + 柔和色底托：
     - **分组 1：学习与成长**
       - 激励中心：`trophy.fill`（金色 `#F5B400`）
       - 添加卡片：`plus.square.fill`（绿色 `AppColor.success`）— 右侧辅助文案 `"贡献知识"`
       - 我的卡片（已登录）：`rectangle.stack.fill`（靛蓝 `AppColor.primary`）
       - 我的笔记（已登录）：`note.text`（天青蓝 `AppColor.info`）
     - **分组 2：偏好设置**
       - 学习提醒：`bell.badge.fill`（橙色 `AppColor.warning`）+ 右侧 `Toggle`（`.tint(AppColor.primary)`）
       - 音效：`speaker.wave.2.fill`（紫色 `#7C3AED`）+ 右侧 `Toggle`（`.tint(AppColor.primary)`）
       - 环境切换（`#if DEBUG`）：`server.rack`（灰色）+ 右侧 `.segmented` Picker
       - 清除缓存：`trash`（灰色）+ 右侧 `"0 KB"`
     - **分组 3：帮助与反馈**
       - 提交反馈：`bubble.left.and.exclamationmark.bubble.right.fill`（靛蓝 `AppColor.primary`）
       - 我的反馈记录（已登录）：`list.bullet.clipboard.fill`（天青蓝 `AppColor.info`）
     - **分组 4：账号管理（仅已登录展示）**
       - 退出登录：`rectangle.portrait.and.arrow.right`（中性灰）
       - 注销账号：`person.crop.circle.badge.minus`（红色 `AppColor.error`，标题也用 `AppColor.error`）

---

### 4.7 登录与注册弹窗（`card-ios/CardLearn/Views/LoginModal.swift`）

1. **页面视觉与顶部品牌区**：
   - 背景铺 `AppColor.pageBackground`，右上角关闭按钮改为 SF Symbol `xmark.circle.fill`（`22pt`，`AppColor.disabledText`）。
   - 去掉 `🔐` Emoji，替换为 `64x64` 圆角 `18pt` 靛蓝渐变品牌徽章 + 居中白色 `graduationcap.fill`（`28pt`）+ 柔和投影。
   - 标题 `"欢迎回来"` / `"创建账号"`（`24pt Bold`），副标题 `14pt`，`AppColor.textSecondary`。
2. **圆角分段 Tab 切换**：
   - 替换原底边下划线 `TabButton` 为现代圆角胶囊分段器（与 `StudyView` 的 `FilterTabs` 风格统一：浅灰轨道 + 白色悬浮选中胶囊 + 主色加粗文字）。
3. **重构输入框 `InputField`**：
   - 全部改用 SF Symbols（移除 `icon.contains(".")` 这种 hack 和所有 Emoji `👤 / 🔑 / 📧 / 🔒 / 🙈 / 👁️ / 🔄`）：
     - 账号：`person`
     - 邮箱：`envelope`
     - 密码：`lock`
     - 确认密码：`lock.shield`
     - 验证码：`checkmark.shield`
   - 统一高度 `48pt`，圆角 `AppRadius.md (12pt)`，背景 `AppColor.cardBackground`，极细 `1pt` 边框（`AppColor.border.opacity(0.6)`）。
   - **密码可见性切换内置到输入框右侧**：当 `isPasswordField == true` 时，直接在输入框尾部渲染 `eye` / `eye.slash` 按钮，删除原来单独占一行的 `"👁️ 显示密码"` 文本行。
   - 非密码框在有内容时右侧显示 `xmark.circle.fill` 清除按钮。
4. **验证码行高度对齐**：
   - 图形验证码图片容器高度从 `40pt` 统一为 `48pt`（与左侧 `InputField` 严丝合缝对齐），圆角 `12pt`，去掉下方单独的 `"🔄 点击刷新验证码"` 行，改为在验证码图上叠加极轻提示或在点击图片时直接刷新并附带轻量提示文案。
   - 邮箱“获取验证码”按钮高度同样统一为 `48pt`，圆角 `12pt`，宽度 `110pt`。
5. **反馈提示条与主按钮**：
   - 错误/成功消息改为带 SF Symbol（`exclamationmark.triangle.fill` / `checkmark.circle.fill`）的浅底圆角提示条（`errorLight` / `successLight`），左对齐，易读性更强。
   - 登录/注册主按钮高度 `50pt`，圆角 `14pt`，有效时主色渐变 + 柔和投影，禁用时 `AppColor.subtleBackground` + `AppColor.disabledText`。

---

## 5. 执行顺序与验收清单

### 推荐执行顺序
1. **Step 1**：更新 `card-ios/CardLearn/Config/AppConstants.swift`（动态色板、向后兼容别名、`AppSpacing`、`AppRadius`）。
2. **Step 2**：扩展 `card-ios/CardLearn/Views/SharedComponents.swift`（`appCardStyle`、`AppSectionHeader`、`AppMenuRow`、`SubjectVisualTheme`、`AppProgressBar`、`AppEmptyStateView`、`UnifiedFlashcardView`、`MasteryRatingBar`，并美化已有 3 个组件）。
3. **Step 3**：重构 `card-ios/CardLearn/Views/MainTabView.swift`（原生 `TabView` + `.tint(AppColor.primary)` + 保留 `RoundedCorner` 兼容扩展）。
4. **Step 4**：依次重构 `HomeView.swift`、`StudyView.swift`、`CardDetailView.swift`、`ReviewListView.swift`。
5. **Step 5**：依次重构 `StatsView.swift`、`ProfileView.swift`、`LoginModal.swift`，并给 `IncentiveCenterView.swift`、`ReportView.swift` 补上 `.toolbar(.hidden, for: .tabBar)`。
6. **Step 6**：全局静态检查与回归核对。

### 验收标准（Checklist）
- [ ] **零新增未注册 `.swift` 文件**：`git status` 中无任何未写入 `project.pbxproj` 的新 `.swift` 文件。
- [ ] **零编译破坏风险**：
  - `AppColor` 所有旧静态属性名全部保留，全仓库无缺失符号引用；
  - `LoadMoreButton`、`AllLoadedText`、`LoadingSection`、`RoundedCorner`、`cornerRadius(_:corners:)`、`MarkdownText`、`BadgeView`、`CardListItem`、`DifficultyBadge`、`StatusBadge` 签名完整兼容；
  - 未使用 iOS 17+ 专属 API（如双参数 `onChange`、`ContentUnavailableView`、`@Observable`）。
- [ ] **导航与布局正确性**：
  - `StudyView` 中不再存在嵌套 `NavigationStack`；
  - 进入 `StudyView`、`CardDetailView`、`IncentiveCenterView`、`ReportView` 时底部 TabBar 自动隐藏；
  - 全部 7 个重构页面的 `ScrollView` 均铺设 `AppColor.pageBackground`，浅色/深色模式均可正常显示，无硬编码 `Color.white` 导致深色模式白块。
- [ ] **视觉一致性**：
  - 7 个核心页面内彻底清除所有 UI 装饰性 Emoji（`📖 / 📚 / ✏️ / 📝 / 📋 / 🔐 / 👤 / 🔑 / 📧 / 🔒 / 👁️ / 🙈 / 🔄`）和纯字符箭头/符号（`"→" / "✗" / "~" / "✓"`），全部替换为 SF Symbols。
  - `CardDetailView` 与 `ReviewCardDetailView` 共享同一套 3D 翻转卡片与掌握度按钮，刷卡体验完全统一。
- [ ] **业务逻辑零回归**：所有 API 调用、字段名、登录/注册/注销、SM-2 提交、下拉刷新、通知深链均保持原有逻辑不变。
