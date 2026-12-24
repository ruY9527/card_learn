<template>
  <div class="exam-page">
    <div class="subpage-header">
      <el-button link @click="$router.push('/learn/home')">返回学习中心</el-button>
      <h2>真题模考中心</h2>
      <div class="header-ops">
        <el-button v-if="mode !== 'list'" @click="mode = 'list'">返回试卷列表</el-button>
      </div>
    </div>

    <!-- 试卷大厅 -->
    <template v-if="mode === 'list'">
      <el-card style="margin-bottom: 16px" v-loading="loading">
        <template #header><span>已发布试卷</span></template>
        <el-empty v-if="papers.length === 0" description="暂无已发布真题试卷，可在管理端导入发布" />
        <el-table v-else :data="papers" border>
          <el-table-column prop="title" label="试卷名称" min-width="220" />
          <el-table-column prop="examYear" label="年份" width="80" />
          <el-table-column prop="durationMinutes" label="时长(分钟)" width="110" />
          <el-table-column prop="questionCount" label="题数" width="80" />
          <el-table-column prop="totalScore" label="满分" width="80" />
          <el-table-column prop="bestScore" label="最高分" width="90">
            <template #default="{ row }">{{ row.bestScore != null ? row.bestScore : '-' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="120">
            <template #default="{ row }">
              <el-button type="primary" size="small" @click="handleStart(row.paperId)">开始模考</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-card>

      <el-card>
        <template #header><span>模考历史</span></template>
        <el-table :data="history" size="small" border>
          <el-table-column prop="paperTitle" label="试卷" min-width="200" />
          <el-table-column prop="status" label="状态" width="110" />
          <el-table-column label="得分" width="110">
            <template #default="{ row }">{{ row.obtainedScore ?? '-' }} / {{ row.totalScore }}</template>
          </el-table-column>
          <el-table-column label="对 / 错" width="100">
            <template #default="{ row }">{{ row.correctCount }} / {{ row.wrongCount }}</template>
          </el-table-column>
          <el-table-column prop="startedAt" label="开考时间" width="180" />
        </el-table>
      </el-card>
    </template>

    <!-- 答题中 -->
    <template v-else-if="mode === 'taking' && session">
      <el-card>
        <template #header>
          <div class="card-head">
            <span>{{ session.title }}（限时 {{ session.durationMinutes }} 分钟）</span>
            <el-button type="primary" @click="handleSubmit">交卷判分</el-button>
          </div>
        </template>
        <div
          v-for="(q, idx) in session.questions"
          :key="q.questionId"
          class="question-item"
          :class="{ 'question-active': activeQuestionIndex === idx }"
        >
          <div class="q-title">
            <el-tag size="small" style="margin-right: 8px">{{ q.questionType }}</el-tag>
            <span>第 {{ q.questionNo }} 题（{{ q.score }} 分）：{{ q.stem }}</span>
          </div>
          <div class="q-input">
            <el-radio-group
              v-if="q.questionType === 'SINGLE'"
              v-model="answers[q.questionId]"
              @change="persistAnswer(q.questionId)"
            >
              <el-radio v-for="opt in parseOptions(q.optionsJson)" :key="opt.key" :label="opt.key">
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
      </el-card>
    </template>

    <!-- 诊断报告 -->
    <template v-else-if="mode === 'report' && report">
      <el-card style="margin-bottom: 16px">
        <template #header>
          <div class="card-head">
            <span>{{ report.title }} - 诊断报告</span>
            <el-button type="warning" size="small" @click="handleConvertWrong">错题一键转闪卡回流</el-button>
          </div>
        </template>
        <el-row :gutter="16" style="margin-bottom: 14px">
          <el-col :span="6"><el-statistic title="得分" :value="Number(report.obtainedScore || 0)" :suffix="`/ ${report.totalScore}`" /></el-col>
          <el-col :span="6"><el-statistic title="答对" :value="report.correctCount" suffix="题" /></el-col>
          <el-col :span="6"><el-statistic title="答错" :value="report.wrongCount" suffix="题" /></el-col>
          <el-col :span="6"><el-statistic title="待自评简答" :value="report.pendingEssayCount" suffix="题" /></el-col>
        </el-row>
        <el-table :data="report.questions" border size="small">
          <el-table-column prop="questionNo" label="题号" width="70" />
          <el-table-column prop="stem" label="题干" min-width="220" show-overflow-tooltip />
          <el-table-column prop="userAnswer" label="你的答案" width="100" />
          <el-table-column prop="answer" label="标准答案" width="100" />
          <el-table-column label="结果" width="90">
            <template #default="{ row }">
              <el-tag :type="row.isCorrect === 1 ? 'success' : row.isCorrect === 0 ? 'danger' : 'info'" size="small">
                {{ row.isCorrect === 1 ? '正确' : row.isCorrect === 0 ? '错误' : '待评' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="analysis" label="解析" min-width="220" show-overflow-tooltip />
        </el-table>
      </el-card>
    </template>
  </div>
</template>

<script setup lang="ts">
import { onMounted, onUnmounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  convertExamWrongToCards,
  listExamHistory,
  listExamPapers,
  saveExamAnswer,
  startExamAttempt,
  submitExamAttempt,
  type ExamAttemptSummaryVO,
  type ExamPaperVO,
  type ExamReportVO,
  type ExamStartVO
} from '@/api/examGraph'

const loading = ref(false)
const mode = ref<'list' | 'taking' | 'report'>('list')
const papers = ref<ExamPaperVO[]>([])
const history = ref<ExamAttemptSummaryVO[]>([])
const session = ref<ExamStartVO | null>(null)
const report = ref<ExamReportVO | null>(null)
const answers = reactive<Record<number, string>>({})
const activeQuestionIndex = ref(0)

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
    if (mode.value === 'taking') mode.value = 'list'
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

onMounted(() => window.addEventListener('keydown', handleKeydown))
onUnmounted(() => window.removeEventListener('keydown', handleKeydown))

const loadAll = async () => {
  loading.value = true
  try {
    const [pRes, hRes] = await Promise.all([listExamPapers(), listExamHistory()])
    papers.value = pRes.data || []
    history.value = hRes.data || []
  } finally {
    loading.value = false
  }
}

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
  session.value = res.data
  Object.keys(answers).forEach((k) => delete answers[Number(k)])
  activeQuestionIndex.value = 0
  mode.value = 'taking'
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
  const res = await submitExamAttempt(session.value.attemptId)
  report.value = res.data
  mode.value = 'report'
  ElMessage.success('交卷成功，已生成诊断报告')
  loadAll()
}

const handleConvertWrong = async () => {
  if (!report.value) return
  const res = await convertExamWrongToCards(report.value.attemptId, { syncToScheduler: true })
  const d = res.data
  ElMessage.success(`已生成 ${d.draftsCreated} 张闪卡草稿，回流 ${d.syncedToScheduler} 张卡片至复习队列`)
}

onMounted(loadAll)
</script>

<style scoped>
.exam-page { padding: 4px 0; }
.subpage-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; }
.card-head { display: flex; align-items: center; justify-content: space-between; }
.question-item { padding: 12px 0; border-bottom: 1px solid var(--el-border-color-lighter); transition: background .2s; }
.question-active { background: var(--el-fill-color-light); border-radius: 6px; }
.q-title { font-weight: 500; margin-bottom: 10px; }
.q-input { padding-left: 4px; }
</style>
