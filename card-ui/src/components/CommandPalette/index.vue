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
            placeholder="搜索并直达学习端页面…（Ctrl/Cmd + K 唤起，Esc 关闭）"
            @input="activeIndex = 0"
            @keydown="onInputKeydown"
          />
          <kbd class="cp-kbd">ESC</kbd>
        </div>
        <div class="cp-list">
          <div v-if="filtered.length === 0" class="cp-empty">没有匹配的学习端页面</div>
          <button
            v-for="(item, index) in filtered"
            :key="item.path || item.title"
            type="button"
            class="cp-item"
            :class="{ 'cp-item-active': index === activeIndex }"
            @mouseenter="activeIndex = index"
            @click="execute(item)"
          >
            <span class="cp-item-title">{{ item.title }}</span>
            <span class="cp-item-desc">{{ item.desc }}</span>
            <span class="cp-item-path">{{ item.path || '快捷动作' }}</span>
          </button>
        </div>
        <div class="cp-footer">
          <span>↑↓ 选择</span>
          <span>↵ 直达</span>
          <span>共 {{ filtered.length }} 项</span>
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

type CommandAction = 'toggle-theme' | 'export-ics' | 'go-weekly-digest'

interface CommandItem {
  path?: string
  title: string
  desc: string
  keywords: string
  action?: CommandAction
}

const router = useRouter()
const visible = ref(false)
const query = ref('')
const activeIndex = ref(0)
const inputRef = ref<HTMLInputElement | null>(null)

const commands: CommandItem[] = [
  { path: '/learn/home', title: '学习中心', desc: '今日概览与快捷入口', keywords: 'home index 首页 概览' },
  { path: '/learn/study', title: '刷知识卡片', desc: 'FSRS 间隔重复与 AI 伴学', keywords: 'study card 刷卡 卡片 记忆' },
  { path: '/learn/heatmap', title: '学习天数', desc: '连续打卡热力图', keywords: 'heatmap 打卡 日历 热力图' },
  { path: '/learn/chapters', title: '按章节学习', desc: '教材章节树与掌握度', keywords: 'chapter 章节 目录 教材' },
  { path: '/learn/wrong-book', title: '错题本与卡组', desc: '错题归集与自定义卡组', keywords: 'wrong book 错题 卡组' },
  { path: '/learn/quiz', title: '考前冲刺快测', desc: '高强度限时快测', keywords: 'quiz 快测 冲刺 测验' },
  { path: '/learn/review', title: '智能复习计划', desc: '到期卡片与复习队列', keywords: 'review 复习 到期 计划' },
  { path: '/learn/history', title: '学习历史与笔记', desc: '历史记录与随记', keywords: 'history 历史 笔记 记录' },
  { path: '/learn/stats', title: '学习报告与激励', desc: '就绪度、战报与经验等级', keywords: 'stats report 统计 报告 战报 激励' },
  { path: '/learn/roadmap', title: '自适应备考路线图', desc: '薄弱维度与阶段目标', keywords: 'roadmap 路线图 备考 规划' },
  { path: '/learn/exam', title: '真题模考中心', desc: '历年真题与模拟考试', keywords: 'exam 真题 模考 试卷' },
  { path: '/learn/graph', title: '知识关联图谱', desc: '知识点前置与关联网络', keywords: 'graph 图谱 知识网络 关联' },
  { path: '/learn/plaza', title: '卡组广场与自习室', desc: '研友小组与实时伴学', keywords: 'plaza community 广场 自习室 研友 小组' },
  { path: '/learn/audio', title: '通勤语音听背', desc: '卡片语音朗读与听背', keywords: 'audio 听背 语音 音频' },
  { path: '/learn/sprint', title: '考前高危预测与速查讲义', desc: '考点预测与速查', keywords: 'sprint 冲刺 预测 讲义 高危' },
  { path: '/learn/focus', title: '专注番茄钟', desc: '沉浸计时与阶段战报', keywords: 'focus pomodoro 番茄钟 专注 计时' },
  { title: '切换亮 / 暗色模式', desc: '桌面端主题切换并持久化', keywords: 'theme dark light 暗色 深色 亮色 主题 夜间', action: 'toggle-theme' },
  { title: '导出备考日历 (.ics)', desc: '下载周里程碑与考试日日程', keywords: 'ics calendar 日历 导出 备考 日程', action: 'export-ics' },
  { title: '本周错题复盘周报', desc: '直达错题本查看近 7 天复盘摘要', keywords: 'digest weekly 错题 周报 复盘 摘要', action: 'go-weekly-digest' }
]

const filtered = computed(() => {
  const q = query.value.trim().toLowerCase()
  if (!q) return commands
  return commands.filter((item) =>
    (item.title + ' ' + item.desc + ' ' + (item.path || '') + ' ' + item.keywords).toLowerCase().includes(q)
  )
})

const close = () => {
  visible.value = false
  query.value = ''
  activeIndex.value = 0
}

const open = async () => {
  visible.value = true
  query.value = ''
  activeIndex.value = 0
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
    if (filtered.value.length > 0) activeIndex.value = (activeIndex.value + 1) % filtered.value.length
  } else if (e.key === 'ArrowUp') {
    e.preventDefault()
    if (filtered.value.length > 0) {
      activeIndex.value = (activeIndex.value - 1 + filtered.value.length) % filtered.value.length
    }
  } else if (e.key === 'Enter') {
    e.preventDefault()
    const target = filtered.value[activeIndex.value]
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
onUnmounted(() => window.removeEventListener('keydown', onGlobalKeydown))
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
