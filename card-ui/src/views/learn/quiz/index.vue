<template>
  <div class="quiz-page">
    <header class="page-nav">
      <el-button text @click="$router.push('/learn')">
        <el-icon><ArrowLeft /></el-icon>返回
      </el-button>
      <h1>考前冲刺快测</h1>
      <el-tag v-if="phase === 'exam'" type="danger">剩余 {{ remainingText }}</el-tag>
    </header>

    <div class="page-body">
      <!-- 组卷 -->
      <el-card v-if="phase === 'setup'" class="setup-card">
        <template #header>选择组卷策略</template>
        <el-form :model="startForm" label-width="100px" class="start-form">
          <el-form-item label="组卷模式">
            <el-radio-group v-model="startForm.mode">
              <el-radio-button value="WEAK_FIRST">薄弱优先</el-radio-button>
              <el-radio-button value="CHAPTER">按章节</el-radio-button>
              <el-radio-button value="DECK">按卡组</el-radio-button>
              <el-radio-button value="RANDOM">随机</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="科目">
            <el-select v-model="startForm.subjectId" placeholder="全部科目" clearable style="width: 220px">
              <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
            </el-select>
          </el-form-item>
          <el-form-item v-if="startForm.mode === 'CHAPTER'" label="章节">
            <el-select v-model="startForm.chapterId" placeholder="请选择章节" clearable style="width: 220px">
              <el-option v-for="c in flatChapters" :key="c.chapterId" :label="c.chapterName" :value="c.chapterId" />
            </el-select>
          </el-form-item>
          <el-form-item v-if="startForm.mode === 'DECK'" label="卡组">
            <el-select v-model="startForm.deckId" placeholder="请选择卡组（收藏夹为 -1）" style="width: 260px">
              <el-option label="我的收藏夹" :value="-1" />
              <el-option v-for="d in decks" :key="d.deckId" :label="d.deckName" :value="d.deckId" />
            </el-select>
          </el-form-item>
          <el-form-item label="题数">
            <el-select v-model="startForm.count" style="width: 120px">
              <el-option :value="10" label="10 题" />
              <el-option :value="20" label="20 题" />
              <el-option :value="30" label="30 题" />
            </el-select>
          </el-form-item>
          <el-form-item label="限时">
            <el-select v-model="startForm.timeLimitSec" style="width: 150px" clearable placeholder="不限时">
              <el-option :value="300" label="5 分钟" />
              <el-option :value="600" label="10 分钟" />
              <el-option :value="900" label="15 分钟" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="starting" @click="handleStart">开始快测</el-button>
          </el-form-item>
        </el-form>
      </el-card>

      <!-- 答题 -->
      <div v-else-if="phase === 'exam' && session" class="exam-area">
        <div class="exam-header">
          <span>第 {{ current.seqNo }} / {{ session.totalCount }} 题</span>
          <el-progress
            :percentage="Math.round((answeredCount / session.totalCount) * 100)"
            :stroke-width="8"
            style="flex: 1; margin: 0 20px"
          />
          <span>已答 {{ answeredCount }}</span>
        </div>
        <el-card class="question-card">
          <div class="question-subject">
            题目 #{{ current.cardId }}
            <el-tag v-if="current.cardType === 'CLOZE'" size="small" type="warning">挖空卡</el-tag>
          </div>
          <div class="question-content" v-html="renderClozeMarkdown(current.frontContent, revealed, revealedAll)" />
          <el-button link type="primary" @click="revealedAll = true">显示全部挖空 / 查看答案</el-button>
          <div v-if="revealedAll" class="answer-content" v-html="renderSafeMarkdown(current.backContent)" />
          <div class="self-assess">
            <el-button :type="answers[current.seqNo] === 0 ? 'danger' : ''" @click="submitAnswer(0)">1 · 不会</el-button>
            <el-button :type="answers[current.seqNo] === 1 ? 'warning' : ''" @click="submitAnswer(1)">2 · 模糊</el-button>
            <el-button :type="answers[current.seqNo] === 2 ? 'success' : ''" @click="submitAnswer(2)">3 · 掌握</el-button>
          </div>
        </el-card>
        <div class="exam-actions">
          <el-button :disabled="current.seqNo <= 1" @click="goPrev">上一题</el-button>
          <el-button :disabled="current.seqNo >= session.totalCount" @click="goNext">下一题</el-button>
          <el-button type="primary" :loading="finishing" @click="handleFinish">交卷并生成报告</el-button>
        </div>
      </div>

      <!-- 报告 -->
      <div v-else-if="phase === 'report' && report" class="report-area">
        <el-card>
          <template #header>诊断报告</template>
          <div class="score-row">
            <div class="score-value">{{ report.score }}</div>
            <div class="score-label">综合得分 · 答对 {{ report.correctCount }} / 模糊 {{ report.fuzzyCount }} / 不会 {{ report.wrongCount }}</div>
          </div>
          <el-row :gutter="20">
            <el-col :span="12">
              <h3>科目正确率</h3>
              <div v-for="item in report.subjectAccuracy" :key="item.subjectId" class="accuracy-row">
                <span class="accuracy-name">{{ item.subjectName }}</span>
                <el-progress :percentage="Math.round(item.accuracy)" style="flex: 1" />
              </div>
            </el-col>
            <el-col :span="12">
              <h3>章节正确率</h3>
              <div v-for="item in report.chapterAccuracy" :key="item.chapterId" class="accuracy-row">
                <span class="accuracy-name">{{ item.chapterName }}</span>
                <el-progress :percentage="Math.round(item.accuracy)" style="flex: 1" />
              </div>
            </el-col>
          </el-row>
          <div class="slow-row">
            <h3>耗时最长 Top 3</h3>
            <el-tag v-for="item in report.slowestCards" :key="item.cardId" class="slow-tag" type="info">
              #{{ item.cardId }} · {{ item.timeSpentSec }}s
            </el-tag>
          </div>
          <div class="report-actions">
            <el-button type="warning" @click="handleSync">错题同步至复习计划</el-button>
            <el-button @click="backToSetup">再测一次</el-button>
          </div>
        </el-card>
      </div>

      <!-- 历史 -->
      <el-card class="history-card">
        <template #header>历史成绩趋势</template>
        <div class="trend">
          <div v-for="item in history" :key="item.sessionId" class="trend-item" :title="item.startTime">
            <div class="trend-bar" :style="{ height: `${Math.max(6, item.score / 2)}px` }" />
            <span class="trend-score">{{ item.score }}</span>
          </div>
          <el-empty v-if="history.length === 0" description="暂无快测记录" :image-size="60" />
        </div>
        <el-table :data="history.slice(0, 10)" border size="small" class="history-table">
          <el-table-column prop="sessionId" label="会话" width="90" />
          <el-table-column prop="mode" label="模式" width="120" />
          <el-table-column prop="score" label="得分" width="80" />
          <el-table-column prop="correctCount" label="掌握" width="80" />
          <el-table-column prop="startTime" label="开始时间" />
        </el-table>
      </el-card>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getSubjectList } from '@/api/content'
import {
  startQuiz, answerQuiz, finishQuiz, getQuizHistory, getDeckList, getChapterTree
} from '@/api/deepStudy'
import type { QuizStartVO, QuizReportVO, QuizHistoryVO } from '@/api/deepStudy'
import { renderClozeMarkdown, renderSafeMarkdown } from '@/utils/safeMarkdown'
import { flattenTree } from '@/utils/commonHelpers'

type Phase = 'setup' | 'exam' | 'report'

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

const goPrev = () => {
  if (currentIndex.value > 0) {
    currentIndex.value--
    revealed.value = new Set<number>()
    revealedAll.value = false
  }
}

const goNext = () => {
  if (session.value && currentIndex.value < session.value.items.length - 1) {
    currentIndex.value++
    revealed.value = new Set<number>()
    revealedAll.value = false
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
    else ElMessage.success('已记录最后一题，可交卷')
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
    const [subjectRes, deckRes] = await Promise.all([getSubjectList(), getDeckList()])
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
.quiz-page { min-height: 100vh; background: var(--el-bg-color-page, #f5f7fb); }
.page-nav {
  max-width: 1000px; margin: 0 auto; padding: 20px 24px;
  display: flex; align-items: center; gap: 18px;
  h1 { flex: 1; margin: 0; font-size: 20px; color: var(--el-text-color-primary, #1a1a2e); }
}
.page-body { max-width: 1000px; margin: 0 auto; padding: 0 24px 48px; }
.start-form { max-width: 520px; }
.exam-header { display: flex; align-items: center; margin-bottom: 16px; font-size: 14px; color: var(--el-text-color-regular, #606266); flex-wrap: wrap; gap: 8px; }
.question-card { min-height: 360px; }
.question-subject { font-size: 12px; color: var(--el-text-color-secondary, #909399); margin-bottom: 18px; display: flex; gap: 8px; align-items: center; }
.question-content { font-size: 18px; line-height: 1.8; color: var(--el-text-color-primary, #1a1a2e); margin-bottom: 16px; }
.answer-content { margin-top: 18px; padding: 16px; background: var(--el-fill-color-light, #f7f8fc); border-radius: 10px; font-size: 14px; color: var(--el-text-color-primary); }
.self-assess { display: flex; gap: 12px; margin-top: 26px; justify-content: center; flex-wrap: wrap; }
.exam-actions { display: flex; gap: 12px; justify-content: flex-end; margin-top: 16px; flex-wrap: wrap; }
.score-row { display: flex; align-items: center; gap: 20px; margin-bottom: 24px; flex-wrap: wrap; }
.score-value { font-size: 56px; font-weight: 700; color: var(--el-color-primary, #4f63f0); }
.score-label { color: var(--el-text-color-regular, #606266); }
.accuracy-row { display: flex; align-items: center; gap: 12px; margin-bottom: 10px; }
.accuracy-name { width: 120px; font-size: 13px; color: var(--el-text-color-regular, #606266); }
.slow-row { margin-top: 24px; }
.slow-tag { margin-right: 8px; }
.report-actions { margin-top: 28px; display: flex; gap: 12px; flex-wrap: wrap; }
.history-card { margin-top: 20px; }
.trend { display: flex; align-items: flex-end; gap: 10px; height: 90px; margin-bottom: 16px; overflow-x: auto; }
.trend-item { display: flex; flex-direction: column; align-items: center; gap: 4px; }
.trend-bar { width: 18px; background: linear-gradient(180deg, #4f63f0, #8c9bff); border-radius: 4px 4px 0 0; }
.trend-score { font-size: 10px; color: var(--el-text-color-secondary, #909399); }
@media (max-width: 768px) {
  .page-nav, .page-body { padding-left: 12px; padding-right: 12px; }
  .score-value { font-size: 40px; }
}
</style>
