<template>
  <teleport to="body">
    <div v-if="visible" class="cp-backdrop" @click.self="close">
      <div class="cp-panel" role="dialog" aria-modal="true" aria-label="全局命令面板">
        <div class="cp-input-row">
          <span class="cp-search-icon">⌕</span>
          <input
            ref="inputRef"
            v-model="query"
            class="cp-input"
            type="text"
            placeholder="搜索页面、知识点卡片、章节或真题…（Ctrl/Cmd + K 唤起，Esc 关闭）"
            @input="onQueryInput"
            @keydown="onInputKeydown"
          />
          <span v-if="searching" class="cp-loading">检索中…</span>
          <kbd class="cp-kbd">ESC</kbd>
        </div>
        <div class="cp-list">
          <div v-if="flatItems.length === 0" class="cp-empty">
            {{ searching ? '正在检索…' : '没有匹配的内容' }}
          </div>
          <template v-for="group in renderedGroups" :key="group.label">
            <div class="cp-group-title">{{ group.label }}</div>
            <button
              v-for="item in group.items"
              :key="item.key"
              type="button"
              class="cp-item"
              :class="{ 'cp-item-active': item.flatIndex === activeIndex }"
              @mouseenter="activeIndex = item.flatIndex ?? 0"
              @click="execute(item)"
            >
              <span class="cp-item-title">{{ item.title }}</span>
              <span class="cp-item-desc">{{ item.desc }}</span>
              <span class="cp-item-path">{{ item.badge || item.path || '快捷动作' }}</span>
            </button>
          </template>
        </div>
        <div class="cp-footer">
          <span>↑↓ 选择</span>
          <span>↵ 直达</span>
          <span>共 {{ flatItems.length }} 项</span>
        </div>
      </div>
    </div>
  </teleport>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { toggleThemeMode } from '@/composables/useThemeMode'
import { exportRoadmapIcs } from '@/api/fsrsRoadmap'
import { downloadTextFile } from '@/utils/commonHelpers'
import { saveStoredStageCode } from '@/utils/stageWorkspace'
import request from '@/api/request'

type CommandAction =
  | 'toggle-theme'
  | 'export-ics'
  | 'go-weekly-digest'
  | 'stage-middle'
  | 'stage-high'
  | 'stage-college'
  | 'stage-postgrad'
  | 'stage-cert'
  | 'stage-general'

interface CommandItem {
  key: string
  group: string
  title: string
  desc: string
  path?: string
  keywords?: string
  action?: CommandAction
  badge?: string
  flatIndex?: number
}

interface SearchResult {
  keyword: string
  cards: Array<{ cardId: number; subjectId?: number; chapterId?: number; cardType?: string; frontContent?: string }>
  chapters: Array<{ chapterId: number; subjectId?: number; chapterName?: string; description?: string }>
  questions: Array<{ questionId: number; paperId?: number; paperTitle?: string; subjectId?: number; questionType?: string; stem?: string }>
}

const GROUP_ORDER = ['页面跳转', '知识点卡片', '章节', '真题']

const router = useRouter()
const visible = ref(false)
const query = ref('')
const activeIndex = ref(0)
const searching = ref(false)
const searchResult = ref<SearchResult | null>(null)
const inputRef = ref<HTMLInputElement | null>(null)

let debounceTimer: ReturnType<typeof setTimeout> | null = null
let searchSeq = 0

const commands: CommandItem[] = [
  { key: 'cmd-home', group: '页面跳转', path: '/learn/home', title: '学习中心', desc: '今日概览与快捷入口', keywords: 'home index 首页 概览' },
  { key: 'cmd-study', group: '页面跳转', path: '/learn/study', title: '刷知识卡片', desc: 'FSRS 间隔重复与 AI 伴学', keywords: 'study card 刷卡 卡片 记忆' },
  { key: 'cmd-heatmap', group: '页面跳转', path: '/learn/heatmap', title: '学习天数', desc: '连续打卡热力图', keywords: 'heatmap 打卡 日历 热力图' },
  { key: 'cmd-chapters', group: '页面跳转', path: '/learn/chapters', title: '按章节学习', desc: '教材章节树与掌握度', keywords: 'chapter 章节 目录 教材' },
  { key: 'cmd-wrong-book', group: '页面跳转', path: '/learn/wrong-book', title: '错题本与卡组', desc: '错题归集与自定义卡组', keywords: 'wrong book 错题 卡组' },
  { key: 'cmd-quiz', group: '页面跳转', path: '/learn/quiz', title: '考前冲刺快测', desc: '高强度限时快测', keywords: 'quiz 快测 冲刺 测验' },
  { key: 'cmd-review', group: '页面跳转', path: '/learn/review', title: '智能复习计划', desc: '到期卡片与复习队列', keywords: 'review 复习 到期 计划' },
  { key: 'cmd-history', group: '页面跳转', path: '/learn/history', title: '学习历史与笔记', desc: '历史记录与随记', keywords: 'history 历史 笔记 记录' },
  { key: 'cmd-stats', group: '页面跳转', path: '/learn/stats', title: '学习报告与激励', desc: '就绪度、战报与经验等级', keywords: 'stats report 统计 报告 战报 激励' },
  { key: 'cmd-roadmap', group: '页面跳转', path: '/learn/roadmap', title: '自适应备考路线图', desc: '薄弱维度与阶段目标', keywords: 'roadmap 路线图 备考 规划' },
  { key: 'cmd-exam', group: '页面跳转', path: '/learn/exam', title: '真题模考中心', desc: '历年真题与模拟考试', keywords: 'exam 真题 模考 试卷' },
  { key: 'cmd-graph', group: '页面跳转', path: '/learn/graph', title: '知识关联图谱', desc: '知识点前置与关联网络', keywords: 'graph 图谱 知识网络 关联' },
  { key: 'cmd-plaza', group: '页面跳转', path: '/learn/plaza', title: '卡组广场与自习室', desc: '研友小组与实时伴学', keywords: 'plaza community 广场 自习室 研友 小组' },
  { key: 'cmd-audio', group: '页面跳转', path: '/learn/audio', title: '通勤语音听背', desc: '卡片语音朗读与听背', keywords: 'audio 听背 语音 音频' },
  { key: 'cmd-sprint', group: '页面跳转', path: '/learn/sprint', title: '考前高危预测与速查讲义', desc: '考点预测与速查', keywords: 'sprint 冲刺 预测 讲义 高危' },
  { key: 'cmd-sprint-print', group: '页面跳转', path: '/learn/sprint/print', title: 'A4 考前打印讲义', desc: '直出 A4 纸质急救册', keywords: 'print a4 打印 讲义 纸质 速查' },
  { key: 'cmd-wrong-print', group: '页面跳转', path: '/learn/wrong-book/print?mode=wrong', title: '打印错题讲义 (A4)', desc: '错题本 A4 自测打印排版', keywords: 'wrong print a4 错题 打印 讲义' },
  { key: 'cmd-fav-print', group: '页面跳转', path: '/learn/wrong-book/print?mode=favorite', title: '打印收藏讲义 (A4)', desc: '收藏夹 A4 自测打印排版', keywords: 'favorite print a4 收藏 打印 讲义' },
  { key: 'cmd-focus', group: '页面跳转', path: '/learn/focus', title: '专注番茄钟', desc: '沉浸计时与阶段战报', keywords: 'focus pomodoro 番茄钟 专注 计时' },
  { key: 'act-theme', group: '页面跳转', title: '切换亮 / 暗色模式', desc: '桌面端主题切换并持久化', keywords: 'theme dark light 暗色 深色 亮色 主题 夜间', action: 'toggle-theme' },
  { key: 'act-ics', group: '页面跳转', title: '导出备考日历 (.ics)', desc: '下载周里程碑与考试日日程', keywords: 'ics calendar 日历 导出 备考 日程', action: 'export-ics' },
  { key: 'act-digest', group: '页面跳转', title: '本周错题复盘周报', desc: '直达错题本查看近 7 天复盘摘要', keywords: 'digest weekly 错题 周报 复盘 摘要', action: 'go-weekly-digest' },
  { key: 'act-pomodoro-25', group: '页面跳转', path: '/learn/focus?minutes=25', title: '开启 25 分钟专注番茄钟', desc: '立即开始标准 25 分钟沉浸学习', keywords: 'pomodoro 25 focus 番茄钟 专注', badge: '快捷' },
  { key: 'act-stage-middle', group: '页面跳转', title: '切换学段：初中学习', desc: '切换工作台至初中中考模式', keywords: 'stage middle 初中 中考 学段', action: 'stage-middle', badge: '学段' },
  { key: 'act-stage-high', group: '页面跳转', title: '切换学段：高中学习', desc: '切换工作台至高中高考模式', keywords: 'stage high 高中 高考 学段', action: 'stage-high', badge: '学段' },
  { key: 'act-stage-college', group: '页面跳转', title: '切换学段：大学学习', desc: '切换工作台至大学期末/四六级/高数', keywords: 'stage college 大学 四六级 高数 学段', action: 'stage-college', badge: '学段' },
  { key: 'act-stage-postgrad', group: '页面跳转', title: '切换学段：考研备考', desc: '切换工作台至 408 / 308 考研模式', keywords: 'stage postgrad 考研 408 308 学段', action: 'stage-postgrad', badge: '学段' },
  { key: 'act-stage-cert', group: '页面跳转', title: '切换学段：职业考证', desc: '切换工作台至职业资格考证模式', keywords: 'stage cert 考证 职业资格 学段', action: 'stage-cert', badge: '学段' },
  { key: 'act-stage-general', group: '页面跳转', title: '切换学段：通用学习', desc: '切换工作台至通用技能与长期记忆', keywords: 'stage general 通用 技能 学段', action: 'stage-general', badge: '学段' }
]

const flatItems = computed<CommandItem[]>(() => {
  const q = query.value.trim().toLowerCase()
  const items: CommandItem[] = []
  const matchedCommands = commands.filter((item) =>
    !q || (item.title + ' ' + item.desc + ' ' + (item.path || '') + ' ' + (item.keywords || '')).toLowerCase().includes(q)
  )
  for (const item of matchedCommands) items.push(item)

  const res = q.length >= 2 ? searchResult.value : null
  if (res) {
    for (const card of res.cards || []) {
      const front = (card.frontContent || '').replace(/\s+/g, ' ').trim()
      items.push({
        key: `card-${card.cardId}`,
        group: '知识点卡片',
        title: front.length > 60 ? front.slice(0, 60) + '…' : front || `卡片 #${card.cardId}`,
        desc: `${card.cardType || 'QA'} · 卡片 #${card.cardId}`,
        path: card.subjectId ? `/learn/study/${card.subjectId}` : '/learn/study',
        badge: '卡片'
      })
    }
    for (const chapter of res.chapters || []) {
      items.push({
        key: `chapter-${chapter.chapterId}`,
        group: '章节',
        title: chapter.chapterName || `章节 #${chapter.chapterId}`,
        desc: (chapter.description || '按章节学习').replace(/\s+/g, ' ').trim(),
        path: '/learn/chapters',
        badge: '章节'
      })
    }
    for (const question of res.questions || []) {
      const stem = (question.stem || '').replace(/\s+/g, ' ').trim()
      items.push({
        key: `question-${question.questionId}`,
        group: '真题',
        title: stem.length > 60 ? stem.slice(0, 60) + '…' : stem || `真题 #${question.questionId}`,
        desc: [question.paperTitle, question.questionType].filter(Boolean).join(' · ') || '已发布真题',
        path: '/learn/exam',
        badge: '真题'
      })
    }
  }
  return items.map((item, index) => ({ ...item, flatIndex: index }))
})

const renderedGroups = computed(() => {
  const groups: Array<{ label: string; items: CommandItem[] }> = []
  for (const label of GROUP_ORDER) {
    const items = flatItems.value.filter((item) => item.group === label)
    if (items.length > 0) groups.push({ label, items })
  }
  return groups
})

const fetchSearch = async (q: string) => {
  const seq = ++searchSeq
  if (q.length < 2) {
    searching.value = false
    searchResult.value = null
    return
  }
  searching.value = true
  try {
    const res = await request.get<any, { data: SearchResult }>('/learning/search', { params: { q, limit: 10 } })
    if (seq === searchSeq) {
      searchResult.value = res.data || null
    }
  } catch {
    if (seq === searchSeq) {
      searchResult.value = null
    }
  } finally {
    if (seq === searchSeq) {
      searching.value = false
    }
  }
}

const onQueryInput = () => {
  activeIndex.value = 0
  if (debounceTimer) clearTimeout(debounceTimer)
  const q = query.value.trim()
  if (q.length < 2) {
    searchSeq++
    searching.value = false
    searchResult.value = null
    return
  }
  debounceTimer = setTimeout(() => fetchSearch(q), 220)
}

const close = () => {
  visible.value = false
  query.value = ''
  activeIndex.value = 0
  searchResult.value = null
  searching.value = false
  if (debounceTimer) {
    clearTimeout(debounceTimer)
    debounceTimer = null
  }
  searchSeq++
}

const open = async () => {
  visible.value = true
  query.value = ''
  activeIndex.value = 0
  searchResult.value = null
  searching.value = false
  await nextTick()
  inputRef.value?.focus()
}

const runAction = async (action: CommandAction) => {
  try {
    if (action === 'toggle-theme') {
      const dark = toggleThemeMode()
      ElMessage.success(dark ? '已切换至暗色模式' : '已切换至亮色模式')
    } else if (action === 'export-ics') {
      const res = await exportRoadmapIcs()
      downloadTextFile(res.data.content, res.data.fileName, res.data.mimeType || 'text/calendar;charset=utf-8')
      ElMessage.success(`已导出 ${res.data.eventCount} 个日程事件`)
    } else if (action === 'go-weekly-digest') {
      router.push('/learn/wrong-book')
    } else if (action.startsWith('stage-')) {
      const code = action.replace('stage-', '').toUpperCase()
      saveStoredStageCode(code)
      ElMessage.success(`已切换学段为 ${code}，返回学习首页生效`)
      router.push('/learn/home')
    }
  } catch {
    ElMessage.error('快捷动作执行失败，请稍后重试')
  }
}

const execute = (item: CommandItem) => {
  close()
  if (item.action) {
    runAction(item.action)
  } else if (item.path) {
    router.push(item.path)
  }
}

const onInputKeydown = (e: KeyboardEvent) => {
  if (e.key === 'ArrowDown') {
    e.preventDefault()
    if (flatItems.value.length > 0) activeIndex.value = (activeIndex.value + 1) % flatItems.value.length
  } else if (e.key === 'ArrowUp') {
    e.preventDefault()
    if (flatItems.value.length > 0) {
      activeIndex.value = (activeIndex.value - 1 + flatItems.value.length) % flatItems.value.length
    }
  } else if (e.key === 'Enter') {
    e.preventDefault()
    const target = flatItems.value[activeIndex.value]
    if (target) execute(target)
  }
}

const onGlobalKeydown = (e: KeyboardEvent) => {
  if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
    e.preventDefault()
    if (visible.value) close()
    else open()
  } else if (visible.value && e.key === 'Escape') {
    e.preventDefault()
    close()
  }
}

onMounted(() => window.addEventListener('keydown', onGlobalKeydown))
onUnmounted(() => {
  window.removeEventListener('keydown', onGlobalKeydown)
  if (debounceTimer) clearTimeout(debounceTimer)
})
</script>

<style scoped>
.cp-backdrop {
  position: fixed;
  inset: 0;
  z-index: 3000;
  background: rgba(15, 23, 42, 0.42);
  display: flex;
  align-items: flex-start;
  justify-content: center;
  padding-top: 12vh;
}
.cp-panel {
  width: min(620px, 92vw);
  background: #fff;
  border-radius: 14px;
  box-shadow: 0 20px 60px rgba(15, 23, 42, 0.24);
  overflow: hidden;
  border: 1px solid #e6eaf2;
}
.cp-input-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px 16px;
  border-bottom: 1px solid #eef0f6;
}
.cp-search-icon {
  font-size: 22px;
  color: #4F63F0;
  line-height: 1;
}
.cp-input {
  flex: 1;
  border: none;
  outline: none;
  font-size: 15px;
  color: #1f2937;
  background: transparent;
}
.cp-loading {
  font-size: 11px;
  color: #8C93A3;
  white-space: nowrap;
}
.cp-kbd {
  font-size: 11px;
  color: #8C93A3;
  border: 1px solid #dfe3ec;
  border-radius: 4px;
  padding: 2px 6px;
}
.cp-list {
  max-height: 54vh;
  overflow-y: auto;
  padding: 8px;
}
.cp-group-title {
  padding: 8px 12px 4px;
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.04em;
  color: #8C93A3;
}
.cp-empty {
  padding: 32px 0;
  text-align: center;
  color: #8C93A3;
  font-size: 13px;
}
.cp-item {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 12px;
  border: none;
  border-radius: 8px;
  background: transparent;
  cursor: pointer;
  text-align: left;
  color: #1f2937;
}
.cp-item-active,
.cp-item:hover {
  background: #eef1ff;
}
.cp-item-title {
  font-size: 14px;
  font-weight: 600;
  min-width: 128px;
  flex: 0 1 46%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.cp-item-desc {
  flex: 1;
  font-size: 12px;
  color: #6b7280;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.cp-item-path {
  font-size: 11px;
  color: #9CA3AF;
  font-family: monospace;
  white-space: nowrap;
}
.cp-footer {
  display: flex;
  gap: 16px;
  padding: 10px 16px;
  border-top: 1px solid #eef0f6;
  font-size: 11px;
  color: #8C93A3;
}
.cp-footer span:last-child {
  margin-left: auto;
}
</style>
