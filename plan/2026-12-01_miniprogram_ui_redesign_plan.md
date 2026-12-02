# `card-mini` 微信小程序 UI 与布局全面美学重构方案

- **日期**：2026-12-01
- **适用范围**：`card-mini/`（原生微信小程序 WXML / WXSS / JS）
- **品牌对齐**：与 `plan/2026-11-28_ios_ui_redesign_plan.md`（iOS 客户端设计系统）保持 100% 品牌视觉统一，打造**克制、清透、高质感、适合长时间考研刷题**的现代教育类小程序体验。

---

## 一、硬性工程约束与红线（执行前必读）

1. **零业务逻辑破坏**
   - 严禁修改 `utils/request.js`、`config/env.js` 中的任何 API 路径、请求参数、字段映射、Token 逻辑。
   - 严禁删除或重命名任何 WXML 上已绑定的事件处理函数名（`bindtap`、`catchtap`、`bindinput`、`bindchange`、`bindtouchstart/move/end` 等）与 `data-*` 属性名，确保与现有 `.js` 文件 100% 匹配。
   - 如确需微调 `.js`（例如给 `custom-tab-bar` 或页面补充轻交互状态），仅允许增量辅助字段，不得破坏原有数据流、分页、登录、SM-2 刷卡、评论、反馈、添加卡片等任何功能。
2. **原生微信小程序兼容性**
   - 仅使用原生 WXML / WXSS 特性，**不引入** Vant / TDesign / npm 第三方 UI 库（避免增加构建步骤和包体积）。
   - 所有全局设计 Token 使用标准 CSS Custom Properties（定义在 `app.wxss` 的 `page { ... }` 选择器下，兼容微信基础库 2.11+）。
   - 全面兼容 iPhone 全面屏底部安全区：所有底部固定栏与页面底部滚动留白均使用 `env(safe-area-inset-bottom)`。
3. **杜绝 Emoji 充当 UI 图标**
   - 彻底清理导航栏、TabBar、搜索框、菜单行、操作按钮、状态提示中的原生 Emoji（`🏠👤🔍📖⚠️📚👆📝💬👍👎✏️📋📒🔐🔑🔢🔄`）。
   - 统一采用 **轻量化纯 CSS 图标 / 内联单色 SVG Data URI（`background-image: url("data:image/svg+xml,...")` 或 `<image src="data:image/svg+xml,...">`）**，2px 线性描边风格，保证 iOS / Android / 微信开发者工具三端像素级一致。
4. **视觉克制原则（高级感的核心）**
   - **大面积留白 + 低饱和冷灰底（`#F4F6FA`）+ 纯白浮卡（`#FFFFFF`）**，彻底摒弃全屏高饱和紫蓝渐变（如旧刷卡页）和过时的 ElementUI 蓝（`#409EFF`）。
   - 品牌渐变（`#4F63F0 → #7456E8`）**仅克制用于**首页冲刺倒计时 Hero 卡片、核心主操作按钮（CTA）与登录头部点缀，其余界面以纯净白卡与柔和灰阶为主。

---

## 二、Phase 0：全局设计系统（Design System）

### 2.1 更新 `card-mini/app.json`
将全局导航栏与底色统一为柔和冷雾灰，消除页面顶部与内容区的色差割裂：
```json
"window": {
  "navigationBarTextStyle": "black",
  "navigationBarTitleText": "考研卡片",
  "navigationBarBackgroundColor": "#F4F6FA",
  "backgroundColor": "#F4F6FA",
  "backgroundTextStyle": "dark"
},
"tabBar": {
  "custom": true,
  "color": "#8C93A3",
  "selectedColor": "#4F63F0",
  "borderStyle": "white",
  "backgroundColor": "#FFFFFF",
  "list": [
    { "pagePath": "pages/index/index", "text": "首页" },
    { "pagePath": "pages/profile/profile", "text": "我的" }
  ]
}
```

### 2.2 重构 `card-mini/app.wxss`（建立完整 CSS 变量与基础组件类）

在 `app.wxss` 的 `page` 中定义全局 Design Tokens（与 iOS 端色板完全对齐），同时保留旧工具类（`.primary`、`.bg-primary`、`.card`、`.flex` 等）并将其颜色平滑映射到新 Token：

| Token | 色值 / 参数 | 语义与使用场景 |
| :--- | :--- | :--- |
| `--color-primary` | `#4F63F0` | 品牌靛蓝：主按钮、TabBar 选中、进度条、高亮图标 |
| `--color-primary-end` | `#7456E8` | 品牌渐变终点（仅 Hero 卡 / 主按钮） |
| `--color-primary-soft` | `#EEF1FF` | 主色浅底：选中胶囊、学科标签、图标底托 |
| `--color-bg-page` | `#F4F6FA` | 全局页面柔和冷灰底色 |
| `--color-bg-card` | `#FFFFFF` | 纯白浮卡背景 |
| `--color-bg-subtle` | `#F1F3F8` | 输入框内底、次级胶囊底、进度条轨道 |
| `--color-text-primary` | `#1A1D26` | 主标题、核心正文、数字指标 |
| `--color-text-secondary` | `#525866` | 次级正文、卡片副文、分组标题 |
| `--color-text-muted` | `#8C93A3` | 辅助说明、时间戳、占位符、未选中图标 |
| `--color-border` | `rgba(26, 29, 38, 0.06)` | 卡片极细描边、内缩分割线 |
| `--color-success` / `-soft` | `#22A861` / `rgba(34, 168, 97, 0.12)` | 掌握、审核通过、正向反馈 |
| `--color-warning` / `-soft` | `#F59E0B` / `rgba(245, 158, 11, 0.12)` | 模糊、待复习、待审核 |
| `--color-danger` / `-soft` | `#EF4444` / `rgba(239, 68, 68, 0.12)` | 不熟、审核拒绝、注销/删除 |
| `--radius-sm` / `md` / `lg` / `xl` | `12rpx` / `20rpx` / `28rpx` / `36rpx` | 标签 / 输入框与按钮 / 常规卡片 / Hero 与翻转大卡 |
| `--shadow-card` | `0 8rpx 28rpx rgba(26, 29, 38, 0.05)` | 统一柔和浮卡阴影（无脏黑感） |
| `--shadow-float` | `0 16rpx 40rpx rgba(79, 99, 240, 0.16)` | 主按钮 / Hero 卡 / 悬浮组件投影 |

在 `app.wxss` 中同步提供以下高复用基础类（供全站 11 个页面直接复用）：
- `.ds-card`：纯白圆角卡片（`background: var(--color-bg-card); border-radius: var(--radius-lg); box-shadow: var(--shadow-card); border: 1rpx solid var(--color-border);`）
- `.ds-section-header` / `.ds-section-title`：精致分组标题（左侧 `32rpx` 粗体 `#1A1D26`，右侧可选副标题或计数胶囊，水平边距 `32rpx`，不再使用臃肿的 `padding: 32rpx` 嵌套）
- `.ds-btn-primary` / `.ds-btn-secondary` / `.ds-btn-ghost`：统一按钮体系（含 `:active` 按压缩放 `transform: scale(0.98)` 反馈）
- `.ds-pill` / `.ds-badge-success` / `.ds-badge-warning` / `.ds-badge-danger` / `.ds-badge-primary`：统一圆角胶囊标签
- `.ds-empty` / `.ds-loading`：统一优雅的空状态与加载态（柔和圆底线性图标 + 主副文案）
- `.ds-grouped-list` / `.ds-list-row` / `.ds-chevron`：iOS Inset Grouped 分组列表样式（单张大白卡内嵌多行 + 左侧对齐的 `1rpx` 内缩分割线 + 纯 CSS 旋转 45° 细箭头 `.ds-chevron`）
- `.safe-bottom`：`padding-bottom: calc(32rpx + env(safe-area-inset-bottom));`

### 2.3 升级自定义底部导航栏（`card-mini/custom-tab-bar/`）
- **视觉升级**：
  - 改为**底部毛玻璃悬浮感底栏**：`background: rgba(255, 255, 255, 0.92); backdrop-filter: blur(20px); -webkit-backdrop-filter: blur(20px); box-shadow: 0 -4rpx 24rpx rgba(26, 29, 38, 0.04); border-top: 1rpx solid rgba(26, 29, 38, 0.05);`
  - **严格适配安全区**：`padding-bottom: env(safe-area-inset-bottom);`（主体内容高度 `104rpx`，总高度自动随安全区撑开）。
  - **移除 `🏠` / `👤` Emoji**：使用精致的内联 SVG Data URI 线性图标（首页：简约书屋/卡片网格图标；我的：简约用户轮廓图标），未选中 `#8C93A3`，选中 `#4F63F0` 并叠加柔和药丸浅底（`#EEF1FF`）与微缩放过渡 `transition: all 0.2s ease`。
  - 同步确保首页和个人中心底部预留 `padding-bottom: calc(140rpx + env(safe-area-inset-bottom))`，内容绝不被 TabBar 遮挡。

### 2.4 升级 `components/markdown-render/` 排版质感
- 正文字号调整为 `30rpx`，行高 `1.75`，字色 `#252936`（比纯黑更护眼，长时间刷题不累眼）。
- 优化 `markdown-render.js` 中生成的富文本内联样式：
  - 标题（h1~h3）：深墨蓝 `#1A1D26`，加粗并留出清晰段前距。
  - 行内代码：柔和靛蓝浅底 `#EEF1FF` + 深靛蓝字 `#3B4CD9` + `6rpx` 圆角 + `4rpx 10rpx` 内边距。
  - 代码块：深色编辑器风格或柔和浅灰 `#F6F8FC` + 细边框 + 左侧 `6rpx` `#4F63F0` 竖条 + 等宽字体 + 横向可滚动。
  - 引用块：浅底 `#F7F8FC` + 左侧 `6rpx solid #4F63F0` + 柔和内边距。
  - 列表项与重点加粗：加粗文字使用 `#1A1D26`，公式/高亮词使用 `#4F63F0`。

---

## 三、Phase 1：四大核心高频页面全面重塑

### 3.1 首页（`pages/index/index`）—— 精致考研仪表盘

**旧版痛点**：通栏紫块笨重；section 间距过大（96rpx）；专业选择器占据整行显得呆板；科目列表是纯蓝圆点首字母；推荐卡片视觉平淡。

**新版布局结构（从上到下，紧凑且有呼吸感，左右统一 `32rpx` 边距）**：
1. **顶部悬浮 Hero 冲刺倒计时卡（圆角 `32rpx` 独立悬浮卡片，不再通栏死板贴边）**：
   - 背景：`linear-gradient(135deg, #4F63F0 0%, #6E56E8 100%)`，右上角叠加低透明度纯 CSS 装饰光晕（`radial-gradient`）。
   - 左侧：顶部半透明小徽章（如“考研冲刺” / `countdownText`）+ 考试名称副标题。
   - 右侧：毛玻璃数字胶囊（`background: rgba(255,255,255,0.16); border: 1rpx solid rgba(255,255,255,0.22); border-radius: 24rpx;`），超大等宽数字（`64rpx` Bold，`font-variant-numeric: tabular-nums`）+ `天`。
2. **专业选择条（紧凑胶囊卡片，合并进顶部节奏）**：
   - 改为单行高质感白卡（高度约 `96rpx`，圆角 `24rpx`）：左侧靛蓝浅底圆角小图标 + 标签“当前专业” + 选中专业名加粗，右侧精致 CSS 下拉箭头（展开时平滑旋转 180°）。
   - 下拉面板优化：带柔和阴影 `0 16rpx 48rpx rgba(26,29,38,0.12)`、圆角 `24rpx`，内置圆角胶囊搜索框（去掉 `🔍` Emoji，换 SVG 搜索图标），选中项使用 `#EEF1FF` 浅底 + `#4F63F0` 文字与精致对勾。
3. **科目网格（2 列精致卡片 Grid，替代单调纯蓝圆点）**：
   - 使用 `display: grid; grid-template-columns: repeat(2, 1fr); gap: 20rpx;`。
   - 每个科目卡为纯白圆角卡片（`padding: 28rpx 24rpx; border-radius: 24rpx;`），含：
     - 左上/左侧：柔和渐变圆角图标托盘（`76rpx × 76rpx`，`border-radius: 22rpx`），通过 `:nth-child(4n+1..4)` 分配 4 组高级低饱和学术配色（靛蓝 `#EEF1FF/#4F63F0`、翡翠 `#E9F8F0/#1E9B58`、琥珀 `#FFF6E5/#D97706`、紫罗兰 `#F3EEFF/#7C3AED`），内部放科目首字（Bold `34rpx`）。
     - 右侧：科目名称（`28rpx` Semibold，`#1A1D26`，最多 2 行省略）+ 副文案“进入刷卡 ›”（`22rpx` `#8C93A3`）。
     - 按压态（`:active`）：轻微缩放 `0.97` + 背景微变 `#FAFBFE`。
4. **今日推荐卡片列表**：
   - 分组标题旁增加右侧提示（如“每日精选”小胶囊）。
   - 每张推荐卡片采用**左色条 + 三段式排版**：
     - 顶部栏：左侧柔和靛蓝学科胶囊（`item.subjectName`），右侧语义化难度胶囊（1-2 级绿色“基础”、3 级琥珀“进阶”、4-5 级红色“高频难题”或“难度 X 级”）。
     - 中间题干：`30rpx` 中粗 `#1A1D26`，行高 `1.6`，限制最多显示 3 行（`-webkit-line-clamp: 3`），信息清晰不撑爆屏幕。
     - 底部栏：虚线/细分割线下方，左侧轻提示，右侧 `#4F63F0` “查看答案 ›” 胶囊文字。

---

### 3.2 科目学习页（`pages/study/study`）—— 高效刷题工作台

**旧版痛点**：头部 + 搜索 + 开始按钮 + Tab 栏占去大半屏幕，卡片列表被压得很低；Emoji 泛滥；列表卡片元素散乱。

**新版布局结构**：
1. **顶部紧凑学科仪表盘卡片（`margin: 20rpx 32rpx 0`）**：
   - 白底圆角大卡（或柔和浅靛蓝微渐变顶栏 + 白卡），上部显示**科目标题 + 掌握进度百分比 + 一条精致的线性进度条**（已掌握/总卡片，直观可视化学习进展！）。
   - 下部 4 列紧凑数据条（已学习 / 已掌握 / 待复习 / 总卡片），数字用 `tabular-nums` 加粗、分别配主色/翡翠绿/琥珀橙/深灰，竖向用极细 `1rpx` 分割线隔开，整体高度压缩 30%，精致度提升一倍。
2. **主操作区（紧凑两行变高效组合）**：
   - **开始刷卡主按钮**：全宽圆角渐变按钮（`height: 92rpx; border-radius: 24rpx; background: linear-gradient(135deg, #4F63F0, #7456E8); box-shadow: var(--shadow-float);`），左侧白色线性卡片图标 + “开始沉浸刷卡”，右侧半透明小标签“左右滑动切卡 ›”。
   - **胶囊搜索栏**：圆角 `999rpx` 柔和白卡输入框 + 左侧 SVG 搜索图标 + 右侧“搜索”主色文字按钮（替代突兀的蓝方块按钮）。
3. **现代分段控制器（Segmented Control）筛选栏**：
   - 浅灰圆角轨道（`background: #E9ECF3; border-radius: 20rpx; padding: 6rpx;`），内部 3 个等宽选项（全部 / 已学 / 未学），选中项为**纯白浮起滑块（`background: #FFFFFF; box-shadow: 0 4rpx 12rpx rgba(26,29,38,0.08); color: #4F63F0; font-weight: 600;`）**，质感瞬间对齐 iOS 原生。
4. **知识点列表卡片**：
   - 纯白圆角卡片（`border-radius: 24rpx; padding: 28rpx; margin-bottom: 20rpx;`），按学习状态在卡片左侧加一条 `6rpx` 精致圆角状态指示色条（掌握绿 / 模糊黄 / 未学浅灰）。
   - 顶部：左侧难度小胶囊 + 标签（最多展示前 3 个精简标签），右侧语义状态胶囊（去 `✓/~ /✗` 粗暴符号，用柔和色点 + 汉字“已掌握 / 待巩固 / 未学习”）。
   - 中间：`markdown-render` 展示题干（限制最大预览高度防单卡过长），底部精简展示 `#ID` 与“去背诵 ›”。

---

### 3.3 刷卡学习核心页（`pages/card/card`）—— 沉浸式纸质翻转体验（最关键页面！）

**旧版痛点**：整屏刺眼紫蓝渐变背景导致严重视觉疲劳；双层头部（系统导航 + 页面内 `.nav-bar` + 点状进度）占用过多空间；下方元素堆叠杂乱；三态按钮样式陈旧。

**新版布局结构（全屏 Flex 垂直布局，100vh 精准分配，零视觉噪音）**：
1. **背景底色彻底革新**：
   - 改为**护眼冷雾灰 `#F4F6FA`**（顶部可叠加极淡的 `rgba(79, 99, 240, 0.06)` 顶部柔光渐变，绝不刺眼！），让纯白翻转卡片成为绝对视觉焦点。
2. **极简顶部进度控制条（单行搞定导航 + 进度，省出 120rpx 给卡片阅读！）**：
   - 左侧：圆角白底上一张按钮（`64rpx × 64rpx` 轻阴影 + 细左箭头）。
   - 中间：科目标题（`28rpx` Semibold `#1A1D26`）+ 下方紧凑数字进度 `3 / 24`（`22rpx` `#8C93A3`）。
   - 右侧：圆角白底下一张按钮（`64rpx × 64rpx` 轻阴影 + 细右箭头）。
   - 紧贴下方一条 **全宽 6rpx 极细渐变进度条**（`#E6E9F2` 轨道 + `#4F63F0 → #7456E8` 填充，平滑 `transition: width 0.3s ease`），彻底取代杂乱的 `.progress-dots` 和重复的底部进度条！
3. **核心 3D 翻转卡片（纸质叠层高级质感）**：
   - 占据页面主体弹性空间（`flex: 1; min-height: 620rpx;`），左右留白 `32rpx`。
   - **叠层卡堆视觉**：卡片下方用伪元素或柔和双层阴影模拟下方叠放的 1~2 张实体记忆卡片，强化“翻卡片”的物理愉悦感！
   - **卡片正面（问题面）**：
     - 纯白 `#FFFFFF`，圆角 `36rpx`，顶部一条 `8rpx` 靛蓝渐变装饰顶带。
     - 头部：左侧“问题”柔和靛蓝胶囊，右侧精致星级难度（金色 `#F5B400` 实心星 + 浅灰空星）。
     - 中间：`scroll-view` 舒适留白（`padding: 36rpx 40rpx`），`markdown-render` 清晰排版。
     - 底部：柔和居中的翻转提示条（轻呼吸动画的旋转图标 + “轻触卡片翻转查看答案”），去掉 `👆` Emoji。
   - **卡片反面（答案面）**：
     - 纯白 `#FFFFFF`，圆角 `36rpx`，顶部一条 `8rpx` 翡翠绿 `#22A861 → #14B8A6` 装饰顶带（一眼区分正反面！）。
     - 头部：左侧“答案解析”柔和翡翠绿胶囊，右侧星级难度。
     - 底部：左侧“轻触返回问题”，右侧精致线性纠错按钮（去掉 `📝` Emoji）。
4. **精简信息互动条（卡片下方单行轻呈现）**：
   - 标签采用横向可滚动细胶囊行（`scroll-view scroll-x`），不换行霸占高度。
   - 评论入口整合为一行极简白底圆角条（`border-radius: 20rpx; padding: 18rpx 24rpx;`）：左侧线性评论图标 + `X 条评论` + 优质/踩数小徽章，右侧“写评价”靛蓝浅底小按钮（去掉 `💬👍👎✏️` Emoji）。
5. **底部评估 Dock（翻转后平滑滑入，适配 `env(safe-area-inset-bottom)`）**：
   - 翻转后展示 3 枚高质感水平均分操作卡（`gap: 20rpx`）：
     - **不熟（0）**：柔红浅底 `#FEF2F2` + 边框 `rgba(239,68,68,0.2)` + 红色圆标与文字 `#EF4444` + 小副标“稍后重学”。
     - **模糊（1）**：柔琥珀浅底 `#FFFBEB` + 边框 `rgba(245,158,11,0.25)` + 琥珀圆标与文字 `#D97706` + 小副标“近期巩固”。
     - **掌握（2）**：柔翡翠浅底 `#ECFDF5` + 边框 `rgba(34,168,97,0.25)` + 翡翠圆标与文字 `#16A34A` + 小副标“拉长间隔”。
   - 按压时有干脆的 `scale(0.96)` 缩放反馈；未翻转时底部保持简洁提示或留白，绝不跳动闪烁。
6. **评论弹窗升级为底部抽屉（Bottom Sheet）**：
   - 改为从底部弹出的大圆角白底抽屉（`border-radius: 36rpx 36rpx 0 0` + 顶部居中灰色拖拽小横条 + 底部安全区适配），内容质量 3 选项去掉 Emoji 改为简洁语义卡片，星级评分、文本域、保存笔记勾选框（`color="#4F63F0"`）排版疏密得当。

---

### 3.4 个人中心（`pages/profile/profile`）—— iOS Inset Grouped 精致排版

**旧版痛点**：10+ 个菜单/设置项全是零散独立 `.card`，视觉极度碎片化；倒计时卡和首页风格重复；满屏 Emoji；登录弹窗有廉价装饰圆圈。

**新版布局结构**：
1. **顶部一体化个人资料 Hero 卡片（白卡 + 柔和顶部装饰光感）**：
   - 左侧：`112rpx × 112rpx` 精致圆角/圆形头像（已登录用靛蓝渐变白字 + 微妙外光环；游客用柔和灰蓝底）。
   - 中间：用户名（`36rpx` Bold `#1A1D26`）+ 状态小胶囊（已登录显示翡翠绿“学习中”徽章，未登录显示靛蓝“点击登录同步进度 ›”）。
   - 右侧（已登录）：精简的“退出”浅灰小胶囊与“注销”淡红文字按钮，克制不抢镜。
2. **紧凑冲刺倒计时横幅（若开启）**：
   - 改为单行精致靛蓝渐变圆角横幅（高度约 `108rpx`），左显示考试名与日期，右显示醒目 `XX 天`，不占满半屏。
3. **学习统计三栏一体化仪表卡**：
   - 将原本 3 张碎卡片整合为 **1 张完整大白卡**，内部 3 等分（已学习 / 已掌握 / 待复习），中间用 `1rpx` 竖向分割线隔开；超大 `44rpx` 等宽数字 + 对应语义色 + 下方柔和标签与细微右箭头，点击区域清晰大块。
4. **最近学习（若有记录）**：
   - 合入单张分组白卡，每条记录展示科目名、时间与精致圆角靛蓝渐变进度条。
5. **所有功能入口重构为 3 组 Inset Grouped 分组白卡（彻底告别零散小卡！）**：
   - **学习与创作组**（已登录展示）：我的笔记、添加学习卡片、我的添加记录（合在一张 `.ds-grouped-list` 白卡内，每行左侧配 `64rpx` 柔和色底圆角 SVG 图标托盘，右侧细箭头 `.ds-chevron`）。
   - **偏好设置组**：学习提醒（`switch color="#4F63F0"`）、音效（`switch color="#4F63F0"`）、清除缓存（右侧浅灰胶囊显示大小），合在一张白卡内。
   - **帮助与反馈组**：提交反馈、我的反馈记录，合在一张白卡内。
6. **登录弹窗 & 注销确认弹窗全面美化**：
   - 移除廉价的 `.decoration-circle` 和 `🔐👤🔑🔢🔄🙈👁️` Emoji！
   - 改为纯净高级白卡居中弹窗（`border-radius: 36rpx`，遮罩 `rgba(15, 23, 42, 0.45)` + `backdrop-filter: blur(6px)`）：
     - 顶部简洁品牌徽标 + “欢迎回来” + 副标题。
     - 3 个柔和浅灰圆角输入框（`background: #F4F6FA; border-radius: 20rpx; height: 92rpx;`，聚焦态显示 `2rpx solid #4F63F0` + 浅蓝外光晕），内嵌干净的线性 SVG 图标；密码显示切换改用清晰“显示/隐藏”文字或线性眼睛图标。
     - 验证码图片框圆角 `20rpx` 带细边框，点击图片即可刷新，下方轻提示。
     - 主按钮全宽靛蓝渐变圆角按钮（`height: 92rpx; border-radius: 24rpx;`）。

---

## 四、Phase 2：7 个二级页面全量视觉统一

确保整个小程序没有任何“旧风格孤岛”，全部接入 `app.wxss` 的 Design Tokens 与通用类：

| 页面 | 改造重点 |
| :--- | :--- |
| **`pages/progress-cards/progress-cards`** | 头部统计与筛选栏对齐 `study` 页的分段控制器风格；卡片项采用左侧状态色条 + 纯白浮卡 + 统一难度/状态胶囊；移除所有 `#409EFF` 与 Emoji |
| **`pages/my-cards/my-cards`** | 顶部审核状态筛选改为现代分段控制器（全部/待审/已通过/已拒绝）；卡片项清晰展示审核状态语义胶囊（琥珀/翡翠/红色）、驳回原因柔红提示条、编辑/删除轻按钮；统一空状态 |
| **`pages/add-card/add-card`** | 表单区块按 Inset Grouped 卡片分区（基本信息卡：科目/难度星级选择、标签胶囊多选；内容编辑卡：正面问题与背面答案优雅圆角 `textarea` 带字数统计）；底部悬浮全宽主按钮 + 安全区适配 |
| **`pages/comment-list/comment-list`** | 顶部评论统计概览白卡（总评、好评/差评占比可视化条）；评论项采用清爽头像首字圆标 + 昵称时间 + 评分星级 + 内容 + 底部轻盈点赞/回复操作栏；回复列表采用柔和浅灰圆角嵌套块 |
| **`pages/note-list/note-list`** | 笔记卡片采用“顶部关联知识点浅蓝引用头 + 中间精致笔记正文 + 底部时间与编辑/删除操作”；支持顶部搜索或筛选保持胶囊风格；统一空状态 |
| **`pages/feedback/feedback`** | 反馈类型改为 2 列或圆角胶囊网格单选（选中态 `#EEF1FF` + `#4F63F0` 描边）；内容输入框与联系方式统一浅灰圆角内底；底部悬浮提交主按钮 + 安全区适配 |
| **`pages/feedback-list/feedback-list`** | 每条反馈采用清爽白卡 + 类型小胶囊 + 处理状态语义徽章（待处理/处理中/已回复）；若有管理员回复，下方以柔和靛蓝浅底引用框突出展示 |

---

## 五、分阶段执行顺序与验收标准

### 推荐执行节奏
- **Step 1（Design System + TabBar + Markdown）**：更新 `app.json`、`app.wxss`、`custom-tab-bar/*`、`components/markdown-render/*`。
- **Step 2（核心 4 页）**：依次重构 `pages/index/*`、`pages/study/*`、`pages/card/*`、`pages/profile/*`。
- **Step 3（二级 7 页）**：依次重构 `progress-cards`、`my-cards`、`add-card`、`comment-list`、`note-list`、`feedback`、`feedback-list`。
- **Step 4（全量静态自检）**：运行下方验收脚本确认 0 遗留旧色值、0 遗留 UI Emoji、0 缺失安全区、0 WXML/JS 绑定断链。

### 自动化静态验收脚本（DeepSeek Harness 每步必跑）

```powershell
$root = 'card-mini'

Write-Host '=== 1. 检查是否残留旧主色/旧紫蓝渐变 (#409EFF / #667eea / #764ba2) ==='
Select-String -Path (Get-ChildItem $root -Recurse -Include '*.wxss','*.wxml','*.json').FullName -Pattern '#409EFF|#667eea|#764ba2|#43e97b' -CaseSensitive:$false

Write-Host '=== 2. 检查底部安全区适配覆盖情况 ==='
Select-String -Path (Get-ChildItem $root -Recurse -Filter '*.wxss').FullName -Pattern 'safe-area-inset-bottom'

Write-Host '=== 3. 检查 WXML 中是否仍残留常见 UI Emoji ==='
Select-String -Path (Get-ChildItem $root -Recurse -Filter '*.wxml').FullName -Pattern '🏠|👤|🔍|📖|⚠️|📚|👆|📝|💬|👍|👎|✏️|📋|📒|🔐|🔑|🔢|🔄|🙈|👁️'

Write-Host '=== 4. 校验所有 WXML bindtap/catchtap 事件是否在对应 JS 中存在 ==='
Get-ChildItem "$root\pages","$root\custom-tab-bar" -Recurse -Filter '*.wxml' | ForEach-Object {
    $wxml = $_.FullName
    $js = $wxml -replace '\.wxml$', '.js'
    if (Test-Path $js) {
        $jsText = Get-Content $js -Raw
        $matches = [regex]::Matches((Get-Content $wxml -Raw), '(?:bind|catch)(?:tap|input|change|confirm|focus|blur|touchstart|touchmove|touchend)="([a-zA-Z0-9_]+)"')
        foreach ($m in $matches) {
            $fn = $m.Groups[1].Value
            if ($jsText -notmatch "\b$fn\s*(?:\(|:)") {
                Write-Host "MISSING HANDLER: $fn in $($_.Name)"
            }
        }
    }
}

Write-Host '=== 5. 校验所有 JSON 文件语法合法 ==='
Get-ChildItem $root -Recurse -Filter '*.json' | ForEach-Object {
    try { Get-Content $_.FullName -Raw | ConvertFrom-Json | Out-Null }
    catch { Write-Host "INVALID JSON: $($_.FullName) -> $_" }
}
```
