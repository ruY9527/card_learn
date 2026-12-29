<template>
  <div class="exam-page">
    <!-- 顶部粘性导航 -->
    <header class="exam-nav">
      <div class="nav-inner">
        <div class="nav-left">
          <el-button text :icon="ArrowLeft" @click="$router.push('/learn/home')">
            返回学习中心
          </el-button>
          <h1>真题模考中心</h1>
          <span class="phase-pill">
            {{ mode === 'list' ? '试卷大厅' : mode === 'taking' ? '限时作答中' : '诊断报告' }}
          </span>
        </div>
        <div class="nav-right">
          <el-button v-if="mode !== 'list'" plain round @click="mode = 'list'">
            返回试卷列表
          </el-button>
          <template v-if="mode === 'taking' && session">
            <span class="countdown-chip" :class="{ urgent: remainingSeconds <= 60 }">
              剩余 {{ formatCountdown(remainingSeconds) }}
            </span>
            <el-button type="danger" plain round @click="handleDiscard(session.attemptId, true)">
              放弃本次
            </el-button>
            <el-button type="primary" round @click="handleSubmit">
              交卷判分
            </el-button>
          </template>
        </div>
      </div>
    </header>

    <div class="page-body">
      <!-- 1. 试卷大厅 -->
      <template v-if="mode === 'list'">
        <!-- 概览横幅 -->
        <section class="exam-hero">
          <div class="hero-copy">
            <h2>全真限时模拟考试</h2>
            <p>支持断线自动暂存与恢复、交卷即时判分、错题一键打包专项卡组或回流复习队列</p>
          </div>
          <div class="hero-stats">
            <div class="hero-stat-pill">
              <span class="num">{{ papers.length }}</span>
              <span class="lbl">已发布试卷</span>
            </div>
            <div class="hero-stat-pill">
              <span class="num">{{ inProgressAttempts.length }}</span>
              <span class="lbl">进行中</span>
            </div>
            <div class="hero-stat-pill">
              <span class="num">{{ history.length }}</span>
              <span class="lbl">模考次数</span>
            </div>
          </div>
        </section>

        <!-- 未完成模考恢复条 -->
        <section v-if="inProgressAttempts.length > 0" class="resume-banner">
          <div class="resume-banner-head">
            <span class="resume-banner-title">继续未完成模考</span>
            <span class="resume-banner-sub">检测到 {{ inProgressAttempts.length }} 场进行中的限时作答，点击可恢复已暂存答案与倒计时</span>
          </div>
          <div class="resume-banner-list">
            <div v-for="a in inProgressAttempts" :key="a.attemptId" class="resume-banner-item">
              <span class="resume-paper-title">{{ a.paperTitle || '试卷 #' + a.paperId }}</span>
              <span class="resume-started">开考 {{ a.startedAt }}</span>
              <el-button type="primary" size="small" round @click="handleResume(a.attemptId)">继续作答</el-button>
              <el-button type="danger" plain size="small" round @click="handleDiscard(a.attemptId)">放弃</el-button>
            </div>
          </div>
        </section>

        <!-- 已发布试卷 -->
        <section v-loading="loading" class="panel-card">
          <div class="card-head">
            <h3>已发布真题试卷</h3>
            <el-tag size="small" type="info" effect="plain" round>共 {{ papers.length }} 套</el-tag>
          </div>
          <div v-if="papers.length === 0" class="empty-wrap">
            <el-empty description="暂无已发布真题试卷，可在管理端导入并发布" :image-size="90">
              <template #extra>
                <div class="empty-actions">
                  <el-button type="primary" round @click="$router.push('/learn/quiz')">
                    先去冲刺快测
                  </el-button>
                  <el-button plain round @click="$router.push('/learn/study')">
                    去刷知识卡片
                  </el-button>
                </div>
              </template>
            </el-empty>
          </div>
          <el-table v-else :data="papers" border stripe class="exam-table">
            <el-table-column prop="title" label="试卷名称" min-width="240" />
            <el-table-column prop="examYear" label="年份" width="90" align="center" />
            <el-table-column prop="durationMinutes" label="时长（分钟）" width="120" align="center" />
            <el-table-column prop="questionCount" label="题数" width="90" align="center" />
            <el-table-column prop="totalScore" label="满分" width="90" align="center" />
            <el-table-column prop="bestScore" label="最高分" width="100" align="center">
              <template #default="{ row }">
                <strong v-if="row.bestScore != null" class="score-accent">{{ row.bestScore }}</strong>
                <span v-else class="text-muted">—</span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="140" align="center" fixed="right">
              <template #default="{ row }">
                <el-button type="primary" size="small" round @click="handleStart(row.paperId)">
                  开始模考
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </section>

        <!-- 模考历史 -->
        <section class="panel-card">
          <div class="card-head">
            <h3>模考历史记录</h3>
            <el-tag size="small" type="info" effect="plain" round>共 {{ history.length }} 次</el-tag>
          </div>
          <template v-if="history.length > 0">
            <ExamScoreTrendChart :history="history" />
            <el-table :data="history" size="small" border stripe class="exam-table">
              <el-table-column prop="paperTitle" label="试卷" min-width="220" />
              <el-table-column prop="status" label="状态" width="110" align="center" />
              <el-table-column label="得分" width="120" align="center">
                <template #default="{ row }">
                  <strong class="score-accent">{{ row.obtainedScore ?? '—' }}</strong> / {{ row.totalScore }}
                </template>
              </el-table-column>
              <el-table-column label="对 / 错" width="110" align="center">
                <template #default="{ row }">{{ row.correctCount }} / {{ row.wrongCount }}</template>
              </el-table-column>
              <el-table-column prop="startedAt" label="开考时间" width="180" align="center" />
            </el-table>
          </template>
          <div v-else class="empty-wrap">
            <el-empty description="暂无模考历史，完成首次模考后将自动生成分数趋势" :image-size="76" />
          </div>
        </section>
      </template>

      <!-- 2. 答题中 -->
      <section v-else-if="mode === 'taking' && session" class="panel-card">
        <div class="card-head taking-head">
          <div>
            <h3>{{ session.title }}</h3>
            <span class="taking-sub">限时 {{ session.durationMinutes }} 分钟 · 按 J / K 快速上下跳题，作答自动保存</span>
          </div>
        </div>
        <div
          v-for="(q, idx) in session.questions"
          :key="q.questionId"
          class="question-item"
          :class="{ 'question-active': activeQuestionIndex === idx }"
        >
          <div class="q-title">
            <el-tag size="small" effect="light" round>{{ q.questionType }}</el-tag>
            <span class="q-stem">第 {{ q.questionNo }} 题（{{ q.score }} 分）：{{ q.stem }}</span>
          </div>
          <div class="q-input">
            <el-radio-group
              v-if="q.questionType === 'SINGLE'"
              v-model="answers[q.questionId]"
              class="radio-col"
              @change="persistAnswer(q.questionId)"
            >
              <el-radio v-for="opt in parseOptions(q.optionsJson)" :key="opt.key" :value="opt.key">
                {{ opt.key }}. {{ opt.text }}
              </el-radio>
            </el-radio-group>
            <el-input
              v-else
              v-model="answers[q.questionId]"
              :type="q.questionType === 'ESSAY' ? 'textarea' : 'text'"
              :rows="3"
              :placeholder="q.questionType === 'MULTIPLE' ? '输入多选字母，如 AC' : '输入作答内容'"
              @blur="persistAnswer(q.questionId)"
            />
          </div>
        </div>
      </section>

      <!-- 3. 诊断报告 -->
      <section v-else-if="mode === 'report' && report" class="panel-card">
        <div class="card-head">
          <h3>{{ report.title }} · 诊断报告</h3>
          <div class="report-ops">
            <el-button
              type="primary"
              size="small"
              plain
              round
              :disabled="!report.wrongCount"
              @click="handlePackExamDeck"
            >
              错题打包为专项卡组
            </el-button>
            <el-button
              type="warning"
              size="small"
              round
              :disabled="!report.wrongCount"
              @click="handleConvertWrong"
            >
              错题一键转闪卡回流
            </el-button>
          </div>
        </div>

        <div class="kpi-grid">
          <div class="kpi-tile primary">
            <span class="kpi-lbl">综合得分</span>
            <span class="kpi-val">{{ Number(report.obtainedScore || 0) }}<small> / {{ report.totalScore }}</small></span>
          </div>
          <div class="kpi-tile success">
            <span class="kpi-lbl">答对</span>
            <span class="kpi-val">{{ report.correctCount }}<small> 题</small></span>
          </div>
          <div class="kpi-tile danger">
            <span class="kpi-lbl">答错</span>
            <span class="kpi-val">{{ report.wrongCount }}<small> 题</small></span>
          </div>
          <div class="kpi-tile warning">
            <span class="kpi-lbl">待自评简答</span>
            <span class="kpi-val">{{ report.pendingEssayCount }}<small> 题</small></span>
          </div>
        </div>

        <el-table :data="report.questions" border stripe class="exam-table">
          <el-table-column prop="questionNo" label="题号" width="76" align="center" />
          <el-table-column prop="stem" label="题干" min-width="240" show-overflow-tooltip />
          <el-table-column prop="userAnswer" label="你的答案" width="110" align="center" />
          <el-table-column prop="answer" label="标准答案" width="110" align="center" />
          <el-table-column label="结果" width="96" align="center">
            <template #default="{ row }">
              <el-tag :type="row.isCorrect === 1 ? 'success' : row.isCorrect === 0 ? 'danger' : 'info'" size="small" round>
                {{ row.isCorrect === 1 ? '正确' : row.isCorrect === 0 ? '错误' : '待评' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="analysis" label="解析" min-width="220" show-overflow-tooltip />
        </el-table>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, onUnmounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft } from '@element-plus/icons-vue'
import ExamScoreTrendChart from './components/ExamScoreTrendChart.vue'
import {
  convertExamWrongToCards,
  createDeckFromExamAttempt,
  discardExamAttempt,
  listExamHistory,
  listInProgressAttempts,
  listExamPapers,
  resumeExamAttempt,
  saveExamAnswer,
  startExamAttempt,
  submitExamAttempt,
  type ExamAttemptSummaryVO,
  type ExamPaperVO,
  type ExamReportVO,
  type ExamStartVO
} from '@/api/examGraph'

const ACTIVE_ATTEMPT_KEY = 'exam_active_attempt_id'

const loading = ref(false)
const mode = ref<'list' | 'taking' | 'report'>('list')
const papers = ref<ExamPaperVO[]>([])
const history = ref<ExamAttemptSummaryVO[]>([])
const inProgressAttempts = ref<ExamAttemptSummaryVO[]>([])
const session = ref<ExamStartVO | null>(null)
const report = ref<ExamReportVO | null>(null)
const answers = reactive<Record<number, string>>({})
const activeQuestionIndex = ref(0)
const remainingSeconds = ref(0)
let countdownTimer: ReturnType<typeof setInterval> | null = null

const isTypingTarget = (target: EventTarget | null): boolean => {
  const el = target as HTMLElement | null
  if (!el || !el.tagName) return false
  const tag = el.tagName.toUpperCase()
  return tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT' || el.isContentEditable
}

const handleKeydown = (e: KeyboardEvent) => {
  if (e.ctrlKey || e.metaKey || e.altKey || isTypingTarget(e.target)) return
  const key = e.key.toLowerCase()
  if (key === 'escape') {
    if (mode.value === 'taking') {
      stopCountdown()
      mode.value = 'list'
      loadAll()
    }
    return
  }
  if (mode.value !== 'taking' || !session.value || session.value.questions.length === 0) return
  if (key === 'j') {
    activeQuestionIndex.value = Math.min(session.value.questions.length - 1, activeQuestionIndex.value + 1)
  } else if (key === 'k') {
    activeQuestionIndex.value = Math.max(0, activeQuestionIndex.value - 1)
  } else {
    return
  }
  e.preventDefault()
  const items = document.querySelectorAll('.question-item')
  const el = items[activeQuestionIndex.value] as HTMLElement | undefined
  if (el && typeof el.scrollIntoView === 'function') {
    el.scrollIntoView({ behavior: 'smooth', block: 'center' })
  }
}

const stopCountdown = () => {
  if (countdownTimer) {
    clearInterval(countdownTimer)
    countdownTimer = null
  }
}

const formatCountdown = (seconds: number): string => {
  const safe = Math.max(0, seconds)
  const h = Math.floor(safe / 3600)
  const m = Math.floor((safe % 3600) / 60)
  const s = safe % 60
  const pad = (n: number) => String(n).padStart(2, '0')
  return h > 0 ? `${pad(h)}:${pad(m)}:${pad(s)}` : `${pad(m)}:${pad(s)}`
}

const startCountdown = (seconds: number) => {
  stopCountdown()
  remainingSeconds.value = Math.max(0, seconds)
  countdownTimer = setInterval(() => {
    if (remainingSeconds.value <= 1) {
      remainingSeconds.value = 0
      stopCountdown()
      ElMessage.warning('模考时间已到，正在自动交卷')
      handleSubmit()
      return
    }
    remainingSeconds.value -= 1
  }, 1000)
}

const applySession = (vo: ExamStartVO, seconds: number) => {
  session.value = vo
  Object.keys(answers).forEach((k) => delete answers[Number(k)])
  for (const q of vo.questions || []) {
    if (q.userAnswer) answers[q.questionId] = q.userAnswer
  }
  activeQuestionIndex.value = 0
  mode.value = 'taking'
  try { localStorage.setItem(ACTIVE_ATTEMPT_KEY, String(vo.attemptId)) } catch { /* ignore */ }
  startCountdown(seconds)
}

const loadAll = async () => {
  loading.value = true
  try {
    const [pRes, hRes, ipRes] = await Promise.all([
      listExamPapers(),
      listExamHistory(),
      listInProgressAttempts()
    ])
    papers.value = pRes.data || []
    history.value = hRes.data || []
    inProgressAttempts.value = ipRes.data || []
  } finally {
    loading.value = false
  }
}

const handleResume = async (attemptId: number) => {
  const res = await resumeExamAttempt(attemptId)
  const vo = res.data
  applySession(vo, vo.remainingSeconds ?? 0)
}

const clearActiveAttemptIfMatch = (attemptId: number) => {
  try {
    if (localStorage.getItem(ACTIVE_ATTEMPT_KEY) === String(attemptId)) {
      localStorage.removeItem(ACTIVE_ATTEMPT_KEY)
    }
  } catch { /* ignore */ }
}

const handleDiscard = async (attemptId: number, fromTaking = false) => {
  try {
    await ElMessageBox.confirm(
      '放弃后将永久删除本次未交卷模考及已暂存答案，且无法恢复，确定继续？',
      '放弃本次模考',
      { type: 'warning', confirmButtonText: '确定放弃', cancelButtonText: '再想想' }
    )
  } catch {
    return
  }
  await discardExamAttempt(attemptId)
  if (fromTaking) {
    stopCountdown()
    session.value = null
    mode.value = 'list'
  }
  clearActiveAttemptIfMatch(attemptId)
  ElMessage.success('已放弃本次模考')
  loadAll()
}

const autoResumeActiveAttempt = async () => {
  let saved: string | null = null
  try { saved = localStorage.getItem(ACTIVE_ATTEMPT_KEY) } catch { return }
  if (!saved || !/^\d+$/.test(saved)) return
  try {
    await handleResume(Number(saved))
  } catch {
    try { localStorage.removeItem(ACTIVE_ATTEMPT_KEY) } catch { /* ignore */ }
  }
}

onMounted(() => {
  window.addEventListener('keydown', handleKeydown)
  loadAll()
  autoResumeActiveAttempt()
})
onUnmounted(() => {
  window.removeEventListener('keydown', handleKeydown)
  stopCountdown()
})

const parseOptions = (raw?: string): { key: string; text: string }[] => {
  if (!raw) return []
  try {
    const arr = JSON.parse(raw)
    return Array.isArray(arr) ? arr : []
  } catch {
    return []
  }
}

const handleStart = async (paperId: number) => {
  const res = await startExamAttempt(paperId)
  const vo = res.data
  applySession(vo, Math.max(0, (vo.durationMinutes || 0) * 60))
}

const persistAnswer = async (questionId: number) => {
  if (!session.value) return
  await saveExamAnswer(session.value.attemptId, {
    questionId,
    userAnswer: answers[questionId] || ''
  })
}

const handleSubmit = async () => {
  if (!session.value) return
  stopCountdown()
  const attemptId = session.value.attemptId
  const res = await submitExamAttempt(attemptId)
  report.value = res.data
  session.value = null
  mode.value = 'report'
  try { localStorage.removeItem(ACTIVE_ATTEMPT_KEY) } catch { /* ignore */ }
  ElMessage.success('交卷成功，已生成诊断报告')
  loadAll()
}

const handleConvertWrong = async () => {
  if (!report.value || !report.value.wrongCount) {
    ElMessage.warning('本次模考暂无错题可回流')
    return
  }
  const res = await convertExamWrongToCards(report.value.attemptId, { syncToScheduler: true })
  const d = res.data
  ElMessage.success(`已生成 ${d.draftsCreated} 张闪卡草稿，回流 ${d.syncedToScheduler} 张卡片至复习队列`)
}

const handlePackExamDeck = async () => {
  if (!report.value || !report.value.wrongCount) {
    ElMessage.warning('本次模考暂无错题可打包')
    return
  }
  const res = await createDeckFromExamAttempt(report.value.attemptId)
  const d = res.data
  ElMessage.success(`已创建卡组「${d.deckName}」，共 ${d.cardCount} 张关联错题卡片`)
}
</script>

<style scoped lang="scss">
.exam-page {
  min-height: 100vh;
  background: var(--el-bg-color-page, #f5f7fb);
}

.exam-nav {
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

.countdown-chip {
  padding: 5px 14px;
  border-radius: 999px;
  background: rgba(79, 110, 247, 0.12);
  color: #4f63f0;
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
  padding: 22px 28px 56px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.exam-hero {
  border-radius: 18px;
  padding: 24px 28px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 16px;
  background: linear-gradient(135deg, #4f6ef7 0%, #764ba2 100%);
  color: #fff;
  box-shadow: 0 10px 26px rgba(79, 110, 247, 0.22);

  h2 { margin: 0 0 6px; font-size: 20px; font-weight: 700; }
  p { margin: 0; font-size: 13.5px; opacity: 0.88; }
}

.hero-stats {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.hero-stat-pill {
  min-width: 92px;
  padding: 10px 14px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.16);
  backdrop-filter: blur(8px);
  border: 1px solid rgba(255, 255, 255, 0.22);
  display: flex;
  flex-direction: column;
  align-items: center;

  .num { font-size: 20px; font-weight: 800; line-height: 1.1; font-variant-numeric: tabular-nums; }
  .lbl { font-size: 11px; opacity: 0.85; margin-top: 2px; }
}

.panel-card {
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
  border-radius: 18px;
  padding: 20px 24px;
  box-shadow: 0 6px 24px rgba(15, 23, 42, 0.04);
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 16px;

  h3 {
    margin: 0;
    font-size: 15.5px;
    font-weight: 700;
    color: var(--el-text-color-primary, #1f2937);
  }
}

.taking-sub {
  font-size: 12.5px;
  color: var(--el-text-color-secondary, #6b7280);
}

.report-ops,
.empty-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  justify-content: center;
}

.empty-wrap {
  padding: 28px 0;
}

.exam-table {
  width: 100%;
  border-radius: 8px;
  overflow: hidden;
}

.score-accent {
  color: #4f63f0;
  font-variant-numeric: tabular-nums;
}

.text-muted {
  color: var(--el-text-color-placeholder, #9ca3af);
}

.resume-banner {
  background: var(--el-color-primary-light-9, #eef1ff);
  border: 1px solid var(--el-color-primary-light-7, #d7dffb);
  border-radius: 14px;
  padding: 16px 20px;
}

.resume-banner-head { display: flex; align-items: baseline; gap: 10px; flex-wrap: wrap; }
.resume-banner-title { font-size: 15px; font-weight: 700; color: #3d4b8c; }
.resume-banner-sub { font-size: 12px; color: var(--el-text-color-secondary, #6b7280); }
.resume-banner-list { margin-top: 10px; display: flex; flex-direction: column; gap: 8px; }
.resume-banner-item { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
.resume-paper-title { font-size: 14px; font-weight: 600; color: var(--el-text-color-primary, #1f2937); }
.resume-started { font-size: 12px; color: var(--el-text-color-secondary, #6b7280); margin-right: auto; }

.question-item {
  padding: 16px 14px;
  border-bottom: 1px solid var(--el-border-color-lighter, #edf0f7);
  border-radius: 10px;
  transition: background 0.2s;
}

.question-active {
  background: var(--el-fill-color-lighter, #f7f8fc);
}

.q-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 600;
  margin-bottom: 12px;
  color: var(--el-text-color-primary, #1f2937);
}

.radio-col {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 8px;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 18px;
}

.kpi-tile {
  padding: 14px 18px;
  border-radius: 12px;
  background: var(--el-fill-color-lighter, #f7f8fc);
  border: 1px solid var(--el-border-color-extra-light, #edf0f7);
  display: flex;
  flex-direction: column;
  gap: 4px;

  .kpi-lbl { font-size: 12px; color: var(--el-text-color-secondary, #6b7280); }
  .kpi-val {
    font-size: 26px;
    font-weight: 800;
    line-height: 1.1;
    font-variant-numeric: tabular-nums;
    small { font-size: 12px; font-weight: 500; color: var(--el-text-color-secondary, #8c93a3); }
  }

  &.primary .kpi-val { color: #4f6ef7; }
  &.success .kpi-val { color: #10b981; }
  &.danger .kpi-val { color: #ef4444; }
  &.warning .kpi-val { color: #f59e0b; }
}

@media (max-width: 768px) {
  .nav-inner, .page-body { padding-left: 12px; padding-right: 12px; }
  .kpi-grid { grid-template-columns: repeat(2, 1fr); }
}
</style>
