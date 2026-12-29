const STAGE_DATA = {
  MIDDLE: {
    badge: '初中学习 · 数理化',
    chapter: '初中数学',
    diff: '难度 Lv.2',
    question: '一元二次方程 ax² + bx + c = 0 什么时候没有实数根？',
    answer: '判别式 Δ = b² − 4ac < 0 时无实数根。记住口诀：“Δ 大于零两异根，等于零两等根，小于零无实根”。',
    title: '初中学习（中考备考）',
    desc: '语言通俗生动、多用生活类比，把核心定理拆解为轻松可消化的基础步骤。',
    bullets: [
      '已内置初中数理化精要示范卡包（15 张）',
      '欧姆定律、浮力、凸透镜成像口诀化记忆',
      'AI 私教采用鼓励式引导，先打牢基础概念'
    ],
    userMsg: '我总是记混凸透镜成像规律怎么办？',
    aiMsg: '我们可以想象自己在用放大镜看书：字离镜子很近时是不是正立放大的？那你猜把物体挪到 2 倍焦距以外，它更像照相机还是投影仪？'
  },
  HIGH: {
    badge: '高中学习 · 理化',
    chapter: '高中物理',
    diff: '难度 Lv.3',
    question: '带电粒子垂直进入匀强磁场做圆周运动，周期 T 与速率 v 有关吗？',
    answer: '无关！由洛伦兹力提供向心力 qvB = mv²/r 可得半径 r = mv/(qB)，周期 T = 2πm/(qB)，与 v 和 r 均无关。',
    title: '高中学习（高考备考）',
    desc: '聚焦核心考点、公式适用条件与典型解题套路，主动提示高频易错陷阱。',
    bullets: [
      '已内置高中物理化学核心示范卡包（15 张）',
      '力学、电磁感应、平衡移动与原电池/电解池全覆盖',
      '配合 LaTeX 公式渲染与限时模考强化得分能力'
    ],
    userMsg: '用动能定理解题时总漏力做功怎么办？',
    aiMsg: '好习惯是“先画受力图，再写 W合 = ΔEk”。先检查哪些力对研究对象做了功：重力、弹力、摩擦力各自在位移方向有没有分量？'
  },
  COLLEGE: {
    badge: '大学学习 · 高数 / 四六级',
    chapter: '高等数学',
    diff: '难度 Lv.3',
    question: '一元函数中“连续、可导、可微”三者之间的逻辑关系是什么？',
    answer: '可导 ⇔ 可微 ⇒ 连续 ⇒ 极限存在。注意反向不成立：例如 y = |x| 在 x = 0 处连续，但不可导。',
    title: '大学学习（期末 / 四六级 / 高数）',
    desc: '注重概念严谨性、逻辑推导、典型例题与跨学科知识迁移。',
    bullets: [
      '已内置四六级高频词汇辨析（15 张）与高数微积分核心（15 张）',
      '重要极限、等价无穷小、分部积分与级数敛散性公式完整支持',
      '适配期末突击模式与考前 30 分钟高危抢救'
    ],
    userMsg: '为什么等价无穷小不能随便用在加减法里？',
    aiMsg: '试着计算 x → 0 时 (sin x − x) / x³：如果直接把 sin x 换成 x，分子就会变成 0，丢失了主部 x³/6。你能想到用哪种工具保留更高阶信息吗？'
  },
  POSTGRAD: {
    badge: '考研备考 · 408 / 308',
    chapter: '计算机网络',
    diff: '难度 Lv.3',
    question: 'TCP 三次握手中，为什么需要第三次确认（ACK），而不能只用两次？',
    answer: '防止已失效的历史连接请求报文突然到达服务器导致错误建立连接并浪费资源。第三次 ACK 让服务端确认双方初始序列号同步完成。',
    title: '考研备考（408 / 308）',
    desc: '深入底层原理、易混概念对比与真题命题视角，帮助建立完整高分知识体系。',
    bullets: [
      '408 全 26 章 ≥ 15 张达标（共 401 张）',
      '308 护理综合六科权威版（220 张，零错配）',
      '高危遗忘预测 + A4 双栏打印自测讲义'
    ],
    userMsg: '帮我检验一下对 TCP 三次握手的理解。',
    aiMsg: '假设客户端第一次发出的 SYN 在网络里滞留很久，直到连接释放后才到达服务端。如果只有两次握手，服务端会怎么处理？会带来什么后果？'
  },
  CERT: {
    badge: '职业考证 · 考纲突击',
    chapter: '通用考证',
    diff: '难度 Lv.3',
    question: '如何在大量法规条文与标准规范中快速抓住考证得分点？',
    answer: '优先聚焦“数值阈值、时间节点、主体责任、例外情形与禁止条款”，用挖空卡（Cloze）逐空主动回忆，结合错题本高频复盘。',
    title: '职业考证（考纲 / 实务）',
    desc: '紧扣考纲标准、法规条文与实务判断要点，帮助快速抓住得分关键词。',
    bullets: [
      '5 阶段教材流水线自动从 PDF / MD 抽卡',
      '挖空卡（Cloze）专攻数字、阈值与条款关键词',
      '离线增量同步，通勤碎片时间随时刷题'
    ],
    userMsg: '条文太多背不住怎么办？',
    aiMsg: '我们把一条长规定拆成 3 个问题：谁来做？什么时候做？违规后果是什么？你能试着把最近错的那条按这个结构复述一遍吗？'
  },
  GENERAL: {
    badge: '通用学习 · 长期记忆',
    chapter: '学习方法',
    diff: '难度 Lv.2',
    question: '为什么“主动回忆 + 间隔重复”比反复通读笔记有效得多？',
    answer: '主动回忆会在提取记忆时强化神经连接；间隔重复则在即将遗忘的临界点复习，用最少时间获得最高长期记忆保留率。',
    title: '通用技能 & 长期记忆',
    desc: '结构清晰、循序渐进，结合实用场景举例，打造你的个人第二大脑。',
    bullets: [
      '支持 Obsidian YAML Frontmatter 双向增量同步',
      '支持 JSON / Markdown / Anki TSV 一键导入导出',
      'FSRS-4.5 动态预测每日最佳复习量'
    ],
    userMsg: '怎么把我的 Markdown 笔记变成可复习闪卡？',
    aiMsg: '直接把笔记粘贴到卡组「文本导入预演」或拖入教材流水线，系统会自动切块生成问答与挖空卡，去重后即可一键开刷。'
  }
}

const CODE_SNIPPETS = {
  docker: `git clone https://github.com/ruY9527/card_learn.git
cd card_learn
cp .env.example .env
docker compose up -d`,
  local: `# 1. 初始化数据库
mysql -uroot -p card_learn < sql/card_learn_latest.sql

# 2. 启动后端 (8080) & Web 端 (3000)
mvn -f card-learn-boot/pom.xml spring-boot:run
npm --prefix card-ui run dev`,
  gate: `# 运行统一质量门禁（9/9 全绿）
python scripts/quality_gate.py --min-per-chapter 15 --strict-content

# 运行 Web 前端单元测试（16/16 passed）
npm --prefix card-ui run test:run`
}

const RATE_MESSAGES = {
  again: '已安排 10 分钟后重学 — 记忆稳定度重新校准',
  hard: '已安排 1 天后复习 — 略微缩短间隔巩固难点',
  good: '已安排 4 天后复习 — 命中最佳遗忘临界点',
  easy: '已安排 11 天后复习 — 记忆牢固，释放今日负荷'
}

// Flashcard Flip
const scene = document.getElementById('flashcard-scene')
const card = document.getElementById('flashcard')
const toast = document.getElementById('demo-toast')
const toggleFlip = () => card.classList.toggle('is-flipped')
scene.addEventListener('click', toggleFlip)
scene.addEventListener('keydown', (e) => {
  if (e.key === 'Enter' || e.key === ' ') {
    e.preventDefault()
    toggleFlip()
  }
})

document.querySelectorAll('.rate-btn').forEach((btn) => {
  btn.addEventListener('click', () => {
    toast.textContent = RATE_MESSAGES[btn.dataset.rate] || ''
    card.classList.remove('is-flipped')
  })
})

// Stage Switcher
const stageTabs = document.querySelectorAll('.stage-tab')
function applyStage(code) {
  const data = STAGE_DATA[code] || STAGE_DATA.POSTGRAD
  stageTabs.forEach((t) => t.classList.toggle('active', t.dataset.stage === code))
  document.getElementById('demo-stage-badge').textContent = data.badge
  document.getElementById('card-chapter').textContent = data.chapter
  document.getElementById('card-diff').textContent = data.diff
  document.getElementById('card-question').textContent = data.question
  document.getElementById('card-answer').textContent = data.answer
  document.getElementById('stage-title').textContent = data.title
  document.getElementById('stage-desc').textContent = data.desc
  document.getElementById('tutor-user').textContent = data.userMsg
  document.getElementById('tutor-ai').textContent = data.aiMsg
  const list = document.getElementById('stage-bullets')
  list.innerHTML = data.bullets.map((b) => `<li>${b}</li>`).join('')
  card.classList.remove('is-flipped')
}
stageTabs.forEach((tab) => {
  tab.addEventListener('click', () => applyStage(tab.dataset.stage))
})

// Quick Start Tabs & Copy
let currentCmd = 'docker'
const codeContent = document.getElementById('code-content')
const copyBtn = document.getElementById('copy-btn')
document.querySelectorAll('.code-tab').forEach((tab) => {
  tab.addEventListener('click', () => {
    currentCmd = tab.dataset.cmd
    document.querySelectorAll('.code-tab').forEach((t) => t.classList.toggle('active', t === tab))
    codeContent.textContent = CODE_SNIPPETS[currentCmd]
  })
})
copyBtn.addEventListener('click', async () => {
  try {
    await navigator.clipboard.writeText(CODE_SNIPPETS[currentCmd])
    copyBtn.textContent = '已复制 ✓'
    setTimeout(() => { copyBtn.textContent = '复制命令' }, 1500)
  } catch {
    copyBtn.textContent = '请手动复制'
  }
})
