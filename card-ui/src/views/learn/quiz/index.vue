<template>
  <div class="quiz-page">
    <header class="quiz-nav">
      <div class="nav-inner">
        <div class="nav-left">
          <el-button text :icon="ArrowLeft" class="back-btn" @click="$router.push('/learn')">
            返回
          </el-button>
          <h1>考前冲刺快测</h1>
          <span class="phase-pill">
            {{ phase === 'setup' ? '组卷配置' : phase === 'exam' ? '答题进行中' : '诊断报告' }}
          </span>
        </div>
        <div class="nav-right">
          <div v-if="phase === 'exam' && remaining > 0" class="timer-chip" :class="{ urgent: remaining <= 60 }">
            <el-icon><Timer /></el-icon>
            <span>剩余 {{ remainingText }}</span>
          </div>
          <el-button v-if="phase === 'exam'" type="primary" round :loading="finishing" @click="handleFinish">
            交卷并生成报告
          </el-button>
        </div>
      </div>
    </header>

    <div class="page-body">
      <!-- 1. 组卷阶段 -->
      <section v-if="phase === 'setup'" class="panel-card setup-card">
        <div class="section-header">
          <div>
            <h2>选择组卷策略</h2>
            <p class="section-sub">支持薄弱优先、按章节、按卡组或随机抽题，快速定位知识盲区</p>
          </div>
        </div>

        <el-form :model="startForm" label-position="top" class="start-form">
          <el-form-item label="组卷模式">
            <div class="mode-grid">
              <button
                v-for="m in modeOptions"
                :key="m.value"
                type="button"
                class="mode-tile"
                :class="{ active: startForm.mode === m.value }"
                @click="startForm.mode = m.value"
              >
                <span class="mode-title">{{ m.label }}</span>
                <span class="mode-desc">{{ m.desc }}</span>
              </button>
            </div>
          </el-form-item>

          <div class="form-row-grid">
            <el-form-item label="科目">
              <el-select v-model="startForm.subjectId" placeholder="全部科目" clearable style="width: 100%" @change="loadChapters">
                <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
              </el-select>
            </el-form-item>
            <el-form-item v-if="startForm.mode === 'CHAPTER'" label="章节">
              <el-select v-model="startForm.chapterId" placeholder="请选择章节" clearable style="width: 100%">
                <el-option v-for="c in flatChapters" :key="c.chapterId" :label="c.chapterName" :value="c.chapterId" />
              </el-select>
            </el-form-item>
            <el-form-item v-if="startForm.mode === 'DECK'" label="卡组">
              <el-select v-model="startForm.deckId" placeholder="请选择卡组" style="width: 100%">
                <el-option label="我的收藏夹" :value="-1" />
                <el-option v-for="d in decks" :key="d.deckId" :label="d.deckName" :value="d.deckId" />
              </el-select>
            </el-form-item>
            <el-form-item label="题目数量">
              <el-select v-model="startForm.count" style="width: 100%">
                <el-option :value="10" label="10 题（快速检测）" />
                <el-option :value="20" label="20 题（标准练习）" />
                <el-option :value="30" label="30 题（深度冲刺）" />
              </el-select>
            </el-form-item>
            <el-form-item label="限时设置">
              <el-select v-model="startForm.timeLimitSec" style="width: 100%" clearable placeholder="不限时">
                <el-option :value="300" label="5 分钟" />
                <el-option :value="600" label="10 分钟" />
                <el-option :value="900" label="15 分钟" />
              </el-select>
            </el-form-item>
          </div>

          <div class="setup-cta-row">
            <el-button type="primary" size="large" round class="start-btn" :loading="starting" @click="handleStart">
              开始冲刺快测
            </el-button>
          </div>
        </el-form>
      </section>

      <!-- 2. 答题阶段：双栏宽敞工作台（主答题卡 + 右侧答题卡导航） -->
      <div v-else-if="phase === 'exam' && session" class="exam-workbench">
        <div class="exam-main">
          <!-- 进度条卡片 -->
          <div class="progress-card">
            <span class="progress-label">第 <strong>{{ current.seqNo }}</strong> / {{ session.totalCount }} 题</span>
            <el-progress
              :percentage="progressPercent"
              :stroke-width="9"
              :show-text="false"
              color="#4f6ef7"
              class="progress-bar"
            />
            <span class="progress-pct">{{ progressPercent }}%</span>
            <span class="progress-done">已答 {{ answeredCount }}</span>
          </div>

          <!-- 大尺寸题目卡片 -->
          <section class="question-card">
            <div class="question-top">
              <div class="question-meta">
                <span class="seq-badge">第 {{ current.seqNo }} 题</span>
                <span class="id-chip">题目 #{{ current.cardId }}</span>
                <el-tag v-if="current.cardType === 'CLOZE'" size="small" type="warning" effect="light" round>
                  挖空卡
                </el-tag>
                <el-tag v-else size="small" type="info" effect="plain" round>
                  问答卡
                </el-tag>
              </div>
              <el-tag
                v-if="answers[current.seqNo] != null"
                size="small"
                :type="getAnswerTagType(answers[current.seqNo])"
                effect="light"
                round
              >
                已评：{{ getAnswerLabel(answers[current.seqNo]) }}
              </el-tag>
            </div>

            <div class="question-content" v-html="renderClozeMarkdown(current.frontContent, revealed, revealedAll)" />

            <div class="reveal-row">
              <button type="button" class="reveal-btn" @click="revealedAll = !revealedAll">
                {{ revealedAll ? '隐藏参考答案 (Space)' : '显示全部挖空 / 查看答案 (Space)' }}
              </button>
            </div>

            <transition name="fade">
              <div v-if="revealedAll" class="answer-box">
                <div class="answer-label">参考答案</div>
                <div class="answer-content" v-html="renderSafeMarkdown(current.backContent)" />
              </div>
            </transition>

            <div class="self-assess">
              <button
                type="button"
                class="assess-btn again"
                :class="{ selected: answers[current.seqNo] === 0 }"
                @click="submitAnswer(0)"
              >
                <el-icon class="assess-icon"><CloseBold /></el-icon>
                <span class="assess-label">不会</span>
                <kbd>1</kbd>
              </button>
              <button
                type="button"
                class="assess-btn fuzzy"
                :class="{ selected: answers[current.seqNo] === 1 }"
                @click="submitAnswer(1)"
              >
                <el-icon class="assess-icon"><QuestionFilled /></el-icon>
                <span class="assess-label">模糊</span>
                <kbd>2</kbd>
              </button>
              <button
                type="button"
                class="assess-btn mastered"
                :class="{ selected: answers[current.seqNo] === 2 }"
                @click="submitAnswer(2)"
              >
                <el-icon class="assess-icon"><Select /></el-icon>
                <span class="assess-label">掌握</span>
                <kbd>3</kbd>
              </button>
            </div>
          </section>

          <!-- 底部切题操作条 -->
          <div class="exam-actions">
            <el-button size="large" round :disabled="current.seqNo <= 1" :icon="ArrowLeft" @click="goPrev">
              上一题
            </el-button>
            <div class="actions-right">
              <el-button size="large" round :disabled="current.seqNo >= session.totalCount" @click="goNext">
                下一题 <el-icon class="el-icon--right"><ArrowRight /></el-icon>
              </el-button>
              <el-button type="primary" size="large" round :loading="finishing" @click="handleFinish">
                交卷并生成报告
              </el-button>
            </div>
          </div>
        </div>

        <!-- 右侧答题卡 -->
        <aside class="answer-sheet">
          <div class="sheet-header">
            <span class="sheet-title">答题卡</span>
            <span class="sheet-count">{{ answeredCount }} / {{ session.totalCount }}</span>
          </div>

          <div class="sheet-grid">
            <button
              v-for="(item, idx) in session.items"
              :key="item.seqNo"
              type="button"
              class="sheet-num"
              :class="[
                getAnswerClass(answers[item.seqNo]),
                { current: idx === currentIndex }
              ]"
              @click="jumpToQuestion(idx)"
            >
              {{ item.seqNo }}
            </button>
          </div>

          <div class="sheet-legend">
            <div class="legend-item"><span class="dot mastered" /> 掌握 {{ statusCounts.mastered }}</div>
            <div class="legend-item"><span class="dot fuzzy" /> 模糊 {{ statusCounts.fuzzy }}</div>
            <div class="legend-item"><span class="dot again" /> 不会 {{ statusCounts.again }}</div>
            <div class="legend-item"><span class="dot empty" /> 未答 {{ session.totalCount - answeredCount }}</div>
          </div>

          <div class="sheet-shortcuts">
            <div class="shortcut-row"><kbd>Space</kbd><span>显示 / 隐藏答案</span></div>
            <div class="shortcut-row"><kbd>1 2 3</kbd><span>不会 / 模糊 / 掌握</span></div>
            <div class="shortcut-row"><kbd>← →</kbd><span>切换上下题</span></div>
          </div>
        </aside>
      </div>

      <!-- 3. 诊断报告阶段 -->
      <section v-else-if="phase === 'report' && report" class="panel-card report-area">
        <div class="section-header">
          <h2>快测诊断报告</h2>
          <div class="report-actions-top">
            <el-button type="warning" round plain @click="handleSync">错题同步至复习计划</el-button>
            <el-button type="primary" round @click="backToSetup">再测一次</el-button>
          </div>
        </div>
        <div class="score-banner">
          <div class="score-value">{{ report.score }}<small> 分</small></div>
          <div class="score-summary">
            <span class="sum-chip mastered">答对 {{ report.correctCount }}</span>
            <span class="sum-chip fuzzy">模糊 {{ report.fuzzyCount }}</span>
            <span class="sum-chip again">不会 {{ report.wrongCount }}</span>
          </div>
        </div>
        <div class="report-grid">
          <div class="report-col">
            <h3>科目正确率</h3>
            <div v-for="item in report.subjectAccuracy" :key="item.subjectId" class="accuracy-row">
              <span class="accuracy-name">{{ item.subjectName }}</span>
              <el-progress :percentage="Math.round(item.accuracy)" style="flex: 1" />
            </div>
          </div>
          <div class="report-col">
            <h3>章节正确率</h3>
            <div v-for="item in report.chapterAccuracy" :key="item.chapterId" class="accuracy-row">
              <span class="accuracy-name">{{ item.chapterName }}</span>
              <el-progress :percentage="Math.round(item.accuracy)" style="flex: 1" />
            </div>
          </div>
        </div>
        <div v-if="report.slowestCards && report.slowestCards.length > 0" class="slow-row">
          <h3>耗时最长 Top 3</h3>
          <el-tag v-for="item in report.slowestCards" :key="item.cardId" class="slow-tag" type="info" round>
            题目 #{{ item.cardId }} · {{ item.timeSpentSec }}s
          </el-tag>
        </div>
      </section>

      <!-- 4. 历史成绩趋势 -->
      <section class="panel-card history-card">
        <div class="history-header">
          <h3>历史成绩趋势</h3>
          <el-tag size="small" type="info" effect="plain" round>共 {{ history.length }} 条</el-tag>
        </div>

        <div v-if="history.length > 0" class="trend">
          <div v-for="item in history" :key="item.sessionId" class="trend-item" :title="item.startTime">
            <div class="trend-bar" :style="{ height: `${Math.max(10, item.score)}px` }" />
            <span class="trend-score">{{ item.score }}</span>
          </div>
        </div>
        <div v-else class="history-empty">
          <el-empty description="暂无快测记录，完成一次冲刺快测后将在这里展示得分趋势" :image-size="72" />
        </div>

        <el-table v-if="history.length > 0" :data="history.slice(0, 10)" border stripe class="history-table">
          <el-table-column prop="sessionId" label="会话" width="90" align="center" />
          <el-table-column prop="mode" label="模式" width="140" align="center" />
          <el-table-column prop="score" label="得分" width="100" align="center">
            <template #default="{ row }">
              <strong class="score-cell">{{ row.score }}</strong>
            </template>
          </el-table-column>
          <el-table-column prop="correctCount" label="掌握题数" width="110" align="center" />
          <el-table-column prop="startTime" label="开始时间" min-width="180" align="center" />
        </el-table>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft, ArrowRight, Timer, CloseBold, QuestionFilled, Select } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getSubjectList } from '@/api/content'
import {
  startQuiz, answerQuiz, finishQuiz, getQuizHistory, getDeckList, getChapterTree
} from '@/api/deepStudy'
import type { QuizStartVO, QuizReportVO, QuizHistoryVO } from '@/api/deepStudy'
import { renderClozeMarkdown, renderSafeMarkdown } from '@/utils/safeMarkdown'
import { flattenTree } from '@/utils/commonHelpers'
import { useLearnPlatformConfig } from '@/composables/useLearnPlatformConfig'

const { loadPlatformConfig } = useLearnPlatformConfig()

type Phase = 'setup' | 'exam' | 'report'

const modeOptions: Array<{ value: 'WEAK_FIRST' | 'CHAPTER' | 'DECK' | 'RANDOM'; label: string; desc: string }> = [
  { value: 'WEAK_FIRST', label: '薄弱优先', desc: '优先抽取易忘与低掌握卡片' },
  { value: 'CHAPTER', label: '按章节', desc: '针对指定章节进行专项突破' },
  { value: 'DECK', label: '按卡组', desc: '从收藏夹或自定义卡组抽题' },
  { value: 'RANDOM', label: '随机抽题', desc: '模拟真实考场随机覆盖检测' }
]

const route = useRoute()
const phase = ref<Phase>('setup')
const subjects = ref<any[]>([])
const decks = ref<any[]>([])
const chapters = ref<any[]>([])
const session = ref<QuizStartVO | null>(null)
const report = ref<QuizReportVO | null>(null)
const history = ref<QuizHistoryVO[]>([])
const currentIndex = ref(0)
const answers = reactive<Record<number, number>>({})
const revealed = ref<Set<number>>(new Set<number>())
const revealedAll = ref(false)
const starting = ref(false)
const finishing = ref(false)
const remaining = ref(0)
let timer: number | undefined

const startForm = reactive({
  mode: 'WEAK_FIRST' as 'WEAK_FIRST' | 'CHAPTER' | 'DECK' | 'RANDOM',
  subjectId: undefined as number | undefined,
  chapterId: undefined as number | undefined,
  deckId: undefined as number | undefined,
  count: 10,
  timeLimitSec: undefined as number | undefined
})

const flatChapters = computed(() => flattenTree(chapters.value))

const current = computed(() => session.value?.items[currentIndex.value] || {
  seqNo: 1,
  cardId: 0,
  cardType: undefined as string | undefined,
  frontContent: '',
  backContent: ''
})

const answeredCount = computed(() => Object.keys(answers).length)
const progressPercent = computed(() => {
  if (!session.value?.totalCount) return 0
  return Math.round((answeredCount.value / session.value.totalCount) * 100)
})

const statusCounts = computed(() => {
  let mastered = 0
  let fuzzy = 0
  let again = 0
  Object.values(answers).forEach((v) => {
    if (v === 2) mastered++
    else if (v === 1) fuzzy++
    else if (v === 0) again++
  })
  return { mastered, fuzzy, again }
})

const getAnswerClass = (val?: number) => {
  if (val === 2) return 'mastered'
  if (val === 1) return 'fuzzy'
  if (val === 0) return 'again'
  return 'unanswered'
}

const getAnswerLabel = (val?: number) => {
  if (val === 2) return '掌握'
  if (val === 1) return '模糊'
  return '不会'
}

const getAnswerTagType = (val?: number): 'success' | 'warning' | 'danger' => {
  if (val === 2) return 'success'
  if (val === 1) return 'warning'
  return 'danger'
}

const remainingText = computed(() => {
  const s = remaining.value
  return `${String(Math.floor(s / 60)).padStart(2, '0')}:${String(s % 60).padStart(2, '0')}`
})

const loadHistory = async () => {
  try {
    const res = await getQuizHistory(1, 20)
    history.value = res.data?.records || []
  } catch {
    history.value = []
  }
}

const loadChapters = async () => {
  if (!startForm.subjectId) {
    chapters.value = []
    return
  }
  try {
    const res = await getChapterTree(startForm.subjectId)
    chapters.value = res.data || []
  } catch {
    chapters.value = []
  }
}

const handleStart = async () => {
  starting.value = true
  try {
    const res = await startQuiz({ ...startForm })
    session.value = res.data
    phase.value = 'exam'
    currentIndex.value = 0
    revealed.value = new Set<number>()
    revealedAll.value = false
    Object.keys(answers).forEach((key) => delete answers[Number(key)])
    remaining.value = res.data.timeLimitSec || 0
    if (timer) window.clearInterval(timer)
    if (remaining.value > 0) {
      timer = window.setInterval(() => {
        remaining.value = Math.max(0, remaining.value - 1)
        if (remaining.value === 0 && timer) {
          window.clearInterval(timer)
          handleFinish()
        }
      }, 1000)
    }
  } finally {
    starting.value = false
  }
}

const jumpToQuestion = (idx: number) => {
  if (!session.value || idx < 0 || idx >= session.value.items.length) return
  currentIndex.value = idx
  revealed.value = new Set<number>()
  revealedAll.value = false
}

const goPrev = () => {
  if (currentIndex.value > 0) jumpToQuestion(currentIndex.value - 1)
}

const goNext = () => {
  if (session.value && currentIndex.value < session.value.items.length - 1) {
    jumpToQuestion(currentIndex.value + 1)
  }
}

const submitAnswer = async (status: number) => {
  if (!session.value) return
  const item = current.value
  const startAt = Date.now()
  answers[item.seqNo] = status
  try {
    await answerQuiz(session.value.sessionId, {
      seqNo: item.seqNo,
      resultStatus: status,
      timeSpentSec: Math.max(1, Math.round((Date.now() - startAt) / 1000) + item.seqNo)
    })
    if (currentIndex.value < session.value.items.length - 1) goNext()
    else ElMessage.success('已记录最后一题，可点击交卷生成报告')
  } catch {
    delete answers[item.seqNo]
  }
}

const handleFinish = async () => {
  if (!session.value) return
  finishing.value = true
  try {
    const res = await finishQuiz(session.value.sessionId, false)
    report.value = res.data
    phase.value = 'report'
    if (timer) window.clearInterval(timer)
    loadHistory()
  } finally {
    finishing.value = false
  }
}

const handleSync = async () => {
  if (!session.value) return
  const res = await finishQuiz(session.value.sessionId, true)
  report.value = res.data
  ElMessage.success('错题与模糊卡片已同步至复习计划')
}

const backToSetup = () => {
  phase.value = 'setup'
  session.value = null
  report.value = null
}

const isTypingTarget = (target: EventTarget | null): boolean => {
  const el = target as HTMLElement | null
  if (!el || !el.tagName) return false
  const tag = el.tagName.toUpperCase()
  return tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT' || el.isContentEditable
}

const handleKeydown = (e: KeyboardEvent) => {
  if (phase.value !== 'exam' || e.ctrlKey || e.metaKey || e.altKey || isTypingTarget(e.target)) return
  if (e.code === 'Space') { e.preventDefault(); revealedAll.value = !revealedAll.value }
  else if (e.key === '1') submitAnswer(0)
  else if (e.key === '2') submitAnswer(1)
  else if (e.key === '3') submitAnswer(2)
  else if (e.key === 'ArrowLeft') goPrev()
  else if (e.key === 'ArrowRight') goNext()
}

onMounted(async () => {
  window.addEventListener('keydown', handleKeydown)
  loadHistory()
  try {
    const [subjectRes, deckRes, cfg] = await Promise.all([
      getSubjectList(),
      getDeckList(),
      loadPlatformConfig()
    ])
    if (cfg.quiz) {
      startForm.count = cfg.quiz.defaultCount || 10
      if (cfg.quiz.defaultTimeLimitMinutes > 0) {
        startForm.timeLimitSec = cfg.quiz.defaultTimeLimitMinutes * 60
      }
    }
    subjects.value = subjectRes.data || []
    decks.value = deckRes.data || []
    const qMode = typeof route.query.mode === 'string' ? route.query.mode.toUpperCase() : ''
    if (qMode === 'DECK' || qMode === 'CHAPTER' || qMode === 'WEAK_FIRST' || qMode === 'RANDOM') {
      startForm.mode = qMode
    }
    const qDeckId = Number(route.query.deckId)
    if (Number.isFinite(qDeckId) && qDeckId !== 0) startForm.deckId = qDeckId
    const qSubjectId = Number(route.query.subjectId)
    if (Number.isFinite(qSubjectId) && qSubjectId > 0) startForm.subjectId = qSubjectId
    const qChapterId = Number(route.query.chapterId)
    if (Number.isFinite(qChapterId) && qChapterId > 0) startForm.chapterId = qChapterId
    const qCount = Number(route.query.count)
    if (Number.isFinite(qCount) && qCount >= 5 && qCount <= 50) startForm.count = qCount
    if (!startForm.subjectId && subjects.value.length > 0) {
      startForm.subjectId = subjects.value[0].subjectId
      loadChapters()
    }
  } catch {
    subjects.value = []
  }
})

onUnmounted(() => {
  window.removeEventListener('keydown', handleKeydown)
  if (timer) window.clearInterval(timer)
})
</script>

<style scoped lang="scss">
.quiz-page {
  min-height: 100vh;
  background: var(--el-bg-color-page, #f5f7fb);
}

.quiz-nav {
  position: sticky;
  top: 0;
  z-index: 40;
  background: var(--el-bg-color, #fff);
  border-bottom: 1px solid var(--el-border-color-lighter, #e8ebf5);
}

.nav-inner {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 0 28px;
  height: 64px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.nav-left,
.nav-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.nav-left h1 {
  margin: 0;
  font-size: 19px;
  font-weight: 700;
  color: var(--el-text-color-primary, #1a1a2e);
}

.phase-pill {
  font-size: 11.5px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 999px;
  background: var(--el-color-primary-light-9, #eef1ff);
  color: var(--el-color-primary, #4f63f0);
}

.timer-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 14px;
  border-radius: 999px;
  background: rgba(239, 68, 68, 0.1);
  color: #dc2626;
  font-size: 13px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;

  &.urgent {
    background: #ef4444;
    color: #fff;
  }
}

.page-body {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 24px 28px 56px;
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.panel-card,
.question-card,
.answer-sheet,
.progress-card {
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
  border-radius: 18px;
  box-shadow: 0 6px 24px rgba(15, 23, 42, 0.04);
}

.panel-card {
  padding: 26px 30px;
}

.section-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  margin-bottom: 20px;

  h2 {
    margin: 0 0 4px;
    font-size: 19px;
    font-weight: 700;
    color: var(--el-text-color-primary, #1a1a2e);
  }

  .section-sub {
    margin: 0;
    font-size: 13px;
    color: var(--el-text-color-secondary, #6b7280);
  }
}

.mode-grid {
  width: 100%;
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.mode-tile {
  padding: 14px 16px;
  border-radius: 12px;
  border: 1.5px solid var(--el-border-color-lighter, #e5e7eb);
  background: var(--el-fill-color-lighter, #f7f8fc);
  text-align: left;
  cursor: pointer;
  display: flex;
  flex-direction: column;
  gap: 4px;
  transition: all 0.18s ease;

  .mode-title {
    font-size: 14px;
    font-weight: 700;
    color: var(--el-text-color-primary, #1f2937);
  }

  .mode-desc {
    font-size: 12px;
    color: var(--el-text-color-secondary, #6b7280);
  }

  &:hover {
    border-color: #667eea;
  }

  &.active {
    border-color: #4f6ef7;
    background: var(--el-color-primary-light-9, #eef1ff);

    .mode-title { color: #4f63f0; }
  }
}

.form-row-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.setup-cta-row {
  display: flex;
  justify-content: flex-end;
  margin-top: 8px;

  .start-btn {
    min-width: 180px;
    height: 44px;
    font-weight: 600;
    background: linear-gradient(135deg, #4f6ef7 0%, #764ba2 100%);
    border: none;
  }
}

.exam-workbench {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 290px;
  gap: 20px;
  align-items: start;
}

.exam-main {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.progress-card {
  padding: 14px 20px;
  display: flex;
  align-items: center;
  gap: 16px;
  font-size: 13.5px;
  color: var(--el-text-color-secondary, #6b7280);

  strong { color: var(--el-text-color-primary, #1a1a2e); }
  .progress-bar { flex: 1; }
  .progress-pct {
    font-weight: 700;
    color: #4f6ef7;
    font-variant-numeric: tabular-nums;
  }
  .progress-done {
    font-variant-numeric: tabular-nums;
  }
}

.question-card {
  min-height: 430px;
  padding: 30px 36px;
  display: flex;
  flex-direction: column;
}

.question-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 24px;
}

.question-meta {
  display: flex;
  align-items: center;
  gap: 8px;
}

.seq-badge {
  font-size: 12px;
  font-weight: 700;
  padding: 3px 10px;
  border-radius: 999px;
  background: linear-gradient(135deg, #4f6ef7 0%, #764ba2 100%);
  color: #fff;
}

.id-chip {
  font-size: 12px;
  color: var(--el-text-color-secondary, #6b7280);
  background: var(--el-fill-color-lighter, #f3f4f6);
  padding: 2px 9px;
  border-radius: 999px;
}

.question-content {
  font-size: 22px;
  font-weight: 600;
  line-height: 1.75;
  color: var(--el-text-color-primary, #1a1a2e);
  margin-bottom: 24px;
  word-break: break-word;
}

.reveal-row {
  margin-bottom: 16px;
}

.reveal-btn {
  padding: 9px 20px;
  border-radius: 999px;
  border: 1px solid var(--el-color-primary-light-5, #a5b4fc);
  background: var(--el-color-primary-light-9, #eef1ff);
  color: var(--el-color-primary, #4f63f0);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.18s ease;

  &:hover {
    background: var(--el-color-primary, #4f63f0);
    color: #fff;
  }
}

.answer-box {
  margin-top: 4px;
  padding: 18px 20px;
  border-radius: 12px;
  background: var(--el-fill-color-lighter, #f7f8fc);
  border-left: 4px solid #10b981;

  .answer-label {
    font-size: 12px;
    font-weight: 700;
    color: #059669;
    margin-bottom: 8px;
  }

  .answer-content {
    font-size: 15px;
    line-height: 1.8;
    color: var(--el-text-color-primary, #1f2937);
  }
}

.self-assess {
  margin-top: auto;
  padding-top: 28px;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.assess-btn {
  position: relative;
  padding: 16px 12px;
  border-radius: 14px;
  border: 1.5px solid var(--el-border-color-lighter, #e5e7eb);
  background: var(--el-bg-color, #fff);
  cursor: pointer;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  transition: all 0.18s ease;

  .assess-icon { font-size: 22px; }
  .assess-label { font-size: 14px; font-weight: 700; color: var(--el-text-color-primary, #1f2937); }
  kbd {
    position: absolute;
    top: 8px;
    right: 10px;
    font-size: 10px;
    font-weight: 700;
    color: var(--el-text-color-secondary, #9ca3af);
    background: var(--el-fill-color-lighter, #f3f4f6);
    border-radius: 5px;
    padding: 1px 6px;
  }

  &:hover { transform: translateY(-2px); box-shadow: 0 8px 20px rgba(15, 23, 42, 0.08); }

  &.again {
    .assess-icon { color: #ef4444; }
    &:hover, &.selected { border-color: #ef4444; background: rgba(239, 68, 68, 0.08); }
  }

  &.fuzzy {
    .assess-icon { color: #f59e0b; }
    &:hover, &.selected { border-color: #f59e0b; background: rgba(245, 158, 11, 0.09); }
  }

  &.mastered {
    .assess-icon { color: #10b981; }
    &:hover, &.selected { border-color: #10b981; background: rgba(16, 185, 129, 0.09); }
  }
}

.exam-actions {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;

  .actions-right {
    display: flex;
    gap: 10px;
  }
}

.answer-sheet {
  padding: 18px;
  position: sticky;
  top: 82px;
}

.sheet-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14px;

  .sheet-title {
    font-size: 14.5px;
    font-weight: 700;
    color: var(--el-text-color-primary, #1a1a2e);
  }

  .sheet-count {
    font-size: 12.5px;
    font-weight: 600;
    color: #4f63f0;
    font-variant-numeric: tabular-nums;
  }
}

.sheet-grid {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 8px;
}

.sheet-num {
  height: 38px;
  border-radius: 10px;
  border: 1.5px solid var(--el-border-color-lighter, #e5e7eb);
  background: var(--el-fill-color-lighter, #f7f8fc);
  color: var(--el-text-color-regular, #4b5563);
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  transition: all 0.15s ease;

  &:hover { border-color: #667eea; }
  &.mastered { background: rgba(16, 185, 129, 0.14); border-color: #10b981; color: #059669; }
  &.fuzzy { background: rgba(245, 158, 11, 0.14); border-color: #f59e0b; color: #d97706; }
  &.again { background: rgba(239, 68, 68, 0.14); border-color: #ef4444; color: #dc2626; }
  &.current { box-shadow: 0 0 0 2px #4f6ef7; border-color: #4f6ef7; }
}

.sheet-legend {
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--el-border-color-extra-light, #edf0f7);
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary, #6b7280);
}

.legend-item {
  display: flex;
  align-items: center;
  gap: 6px;

  .dot {
    width: 8px;
    height: 8px;
    border-radius: 50%;

    &.mastered { background: #10b981; }
    &.fuzzy { background: #f59e0b; }
    &.again { background: #ef4444; }
    &.empty { background: #cbd5e1; }
  }
}

.sheet-shortcuts {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid var(--el-border-color-extra-light, #edf0f7);
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.shortcut-row {
  display: flex;
  justify-content: space-between;
  font-size: 11.5px;
  color: var(--el-text-color-secondary, #6b7280);

  kbd {
    font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
    font-size: 10.5px;
    font-weight: 600;
    color: var(--el-text-color-primary, #1f2937);
    background: var(--el-fill-color-lighter, #f3f4f6);
    border: 1px solid var(--el-border-color, #d1d5db);
    border-radius: 4px;
    padding: 0 5px;
  }
}

.score-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 16px;
  padding: 20px 24px;
  border-radius: 14px;
  background: linear-gradient(135deg, rgba(79, 110, 247, 0.08) 0%, rgba(118, 75, 162, 0.06) 100%);
  margin-bottom: 22px;
}

.score-value {
  font-size: 52px;
  font-weight: 800;
  color: #4f63f0;
  line-height: 1;

  small { font-size: 16px; font-weight: 600; }
}

.score-summary {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.sum-chip {
  padding: 6px 14px;
  border-radius: 999px;
  font-size: 13px;
  font-weight: 600;

  &.mastered { background: rgba(16, 185, 129, 0.14); color: #059669; }
  &.fuzzy { background: rgba(245, 158, 11, 0.14); color: #d97706; }
  &.again { background: rgba(239, 68, 68, 0.14); color: #dc2626; }
}

.report-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 24px;

  h3 {
    margin: 0 0 12px;
    font-size: 15px;
    font-weight: 700;
  }
}

.accuracy-row {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 10px;
}

.accuracy-name {
  width: 120px;
  font-size: 13px;
  color: var(--el-text-color-regular, #606266);
}

.slow-row {
  margin-top: 20px;
  h3 { margin: 0 0 10px; font-size: 15px; }
}

.slow-tag { margin-right: 8px; }

.history-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;

  h3 {
    margin: 0;
    font-size: 16px;
    font-weight: 700;
    color: var(--el-text-color-primary, #1a1a2e);
  }
}

.history-empty {
  padding: 16px 0;
}

.trend {
  display: flex;
  align-items: flex-end;
  gap: 12px;
  height: 130px;
  padding: 12px 10px 4px;
  margin-bottom: 16px;
  border-radius: 12px;
  background: var(--el-fill-color-lighter, #f7f8fc);
  overflow-x: auto;
}

.trend-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
}

.trend-bar {
  width: 24px;
  background: linear-gradient(180deg, #4f6ef7, #8b5cf6);
  border-radius: 6px 6px 0 0;
}

.trend-score {
  font-size: 11px;
  font-weight: 600;
  color: var(--el-text-color-secondary, #6b7280);
}

.score-cell {
  color: #4f63f0;
  font-variant-numeric: tabular-nums;
}

.fade-enter-active, .fade-leave-active { transition: opacity 0.2s ease; }
.fade-enter-from, .fade-leave-to { opacity: 0; }

@media (max-width: 960px) {
  .exam-workbench { grid-template-columns: 1fr; }
  .answer-sheet { position: static; }
  .mode-grid { grid-template-columns: repeat(2, 1fr); }
  .form-row-grid { grid-template-columns: 1fr; }
  .report-grid { grid-template-columns: 1fr; }
}

@media (max-width: 640px) {
  .nav-inner, .page-body { padding-left: 14px; padding-right: 14px; }
  .question-card { padding: 20px; min-height: 360px; }
  .question-content { font-size: 18px; }
}
</style>
