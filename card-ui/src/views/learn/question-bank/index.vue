<template>
  <div class="qb-page">
    <!-- 紧凑顶栏 -->
    <header class="qb-nav">
      <div class="nav-inner">
        <div class="nav-left">
          <el-button text @click="router.push('/learn/home')">
            <el-icon><ArrowLeft /></el-icon><span>返回</span>
          </el-button>
          <h1>题库与真题专练</h1>
          <el-tag type="danger" effect="light" round size="small" class="hide-sm">
            题源溯源 · 双向关联知识卡
          </el-tag>
        </div>
        <div class="nav-stats">
          <el-popover placement="bottom" :width="260" trigger="hover">
            <template #reference>
              <el-button size="small" plain round class="shortcut-btn">⌨️ 快捷键</el-button>
            </template>
            <div class="shortcut-list">
              <div><strong>A-D / 1-4</strong>：快速选择选项</div>
              <div><strong>右键选项</strong>：排除 / 恢复干扰项</div>
              <div><strong>Enter</strong>：提交当前作答</div>
              <div><strong>← / →</strong>：上一题 / 下一题</div>
              <div><strong>S</strong>：收藏 / 取消收藏本题</div>
              <div><strong>K</strong>：展开 / 收起全部关联卡背面</div>
              <div><strong>F</strong>：收起 / 显示左侧题目目录</div>
            </div>
          </el-popover>
          <div class="mini-kpi">
            <span class="k-val">{{ stats.totalQuestions }}</span>
            <span class="k-lbl">总题库</span>
          </div>
          <div class="mini-kpi hot">
            <span class="k-val">{{ stats.realExamQuestions }}</span>
            <span class="k-lbl">真题</span>
          </div>
          <div class="mini-kpi ok">
            <span class="k-val">{{ stats.userAttemptedCount }}</span>
            <span class="k-lbl">已刷</span>
          </div>
          <div class="mini-kpi err">
            <span class="k-val">{{ stats.userWrongCount }}</span>
            <span class="k-lbl">错题</span>
          </div>
        </div>
      </div>
    </header>

    <div class="qb-container">
      <!-- 主筛选一行 + 折叠高级筛选 -->
      <QuestionFilterBar
        :query="query"
        :subjects="subjects"
        :sources="sources"
        :mistake-stats="mistakeStats"
        :launching-drill="launchingDrill"
        :sidebar-collapsed="sidebarCollapsed"
        @update-query="patchQuery"
        @subject-change="handleSubjectChange"
        @user-filter-change="handleUserFilterChange"
        @search="handleSearch"
        @reset="resetFilters"
        @clear-card-filter="clearCardFilter"
        @toggle-mistake-reason="toggleMistakeReasonFilter"
        @clear-mistake-reason="clearMistakeReasonFilter"
        @start-drill="startTimedDrill"
        @toggle-sidebar="sidebarCollapsed = !sidebarCollapsed"
      />

      <!-- 专项限时测验模式 -->
      <TimedDrillOverlay
        v-if="timedDrillActive"
        :questions="timedDrillQuestions"
        @exit="timedDrillActive = false"
        @finished="handleTimedDrillFinished"
        @jump-card="jumpToCard"
      />

      <!-- 主内容区：可折叠吸顶左侧目录 + 沉浸刷题主舞台 -->
      <div v-else class="qb-workspace" :class="{ 'sidebar-hidden': sidebarCollapsed }">
        <QuestionSidebar
          v-if="!sidebarCollapsed"
          :questions="questions"
          :active-question-id="activeQuestion?.questionId ?? null"
          :loading="loading"
          :total="total"
          :page-num="query.pageNum || 1"
          :page-size="query.pageSize || 12"
          @select="selectQuestion"
          @page-change="handlePageChange"
          @collapse="sidebarCollapsed = true"
        />

        <QuestionStageCard
          v-model:current-answer="currentAnswer"
          v-model:personal-note-draft="personalNoteDraft"
          v-model:auto-demote-on-wrong="autoDemoteOnWrong"
          :question="activeQuestion"
          :active-index="activeIndex"
          :total-in-page="questions.length"
          :sidebar-collapsed="sidebarCollapsed"
          :submitting="submitting"
          :attempt-result="attemptResult"
          :subjective-revealed="subjectiveRevealed"
          :selected-mistake-tag="selectedMistakeTag"
          :saving-note="savingNote"
          :linked-cards="linkedCards"
          :expanded-card-ids="expandedCardIds"
          :related-questions="relatedQuestions"
          :demoting-fake-cards="demotingFakeCards"
          :ai-generating-card="aiGeneratingCard"
          @option-click="handleOptionClick"
          @submit="handleSubmitAttempt"
          @toggle-subjective="subjectiveRevealed = !subjectiveRevealed"
          @toggle-favorite="toggleFavoriteQuestion"
          @switch-offset="switchByOffset"
          @save-mistake-tag="saveMistakeTag"
          @save-note="savePersonalNote"
          @demote-fake-cards="demoteFakeMasteryCards"
          @ai-extract-card="handleAiExtractCard"
          @ask-ai="handleAskAiAboutQuestion"
          @toggle-card-preview="toggleCardPreview"
          @jump-card="jumpToCard"
          @select-related="selectQuestion"
        />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getSubjectList } from '@/api/learn'
import QuestionFilterBar from './components/QuestionFilterBar.vue'
import QuestionSidebar from './components/QuestionSidebar.vue'
import QuestionStageCard from './components/QuestionStageCard.vue'
import TimedDrillOverlay from './components/TimedDrillOverlay.vue'
import {
  demoteCardForReview,
  drillLearnerQuestions,
  generateLearnerCardFromQuestion,
  getLearnerMistakeStats,
  getLearnerQuestionStats,
  getQuestionLinkedCards,
  getRelatedQuestions,
  listLearnerSources,
  submitQuestionAttempt,
  updateQuestionUserStat
} from '@/api/questionBank'
import type {
  QuestionAttemptResultVO,
  QuestionBankStatsVO,
  QuestionCardLinkVO,
  QuestionMistakeStatsVO,
  QuestionQueryParams,
  QuestionSourceVO,
  QuestionVO
} from '@/api/questionBank'

const route = useRoute()
const router = useRouter()

const subjects = ref<Array<{ subjectId: number; subjectName: string }>>([])
const sources = ref<QuestionSourceVO[]>([])
const loading = ref(false)
const questions = ref<QuestionVO[]>([])
const total = ref(0)
const sidebarCollapsed = ref(false)

const stats = reactive<QuestionBankStatsVO>({
  totalQuestions: 0,
  totalSources: 0,
  linkedQuestions: 0,
  unlinkedQuestions: 0,
  pendingRelCount: 0,
  realExamQuestions: 0,
  userAttemptedCount: 0,
  userWrongCount: 0,
  userFavoritedCount: 0
})

const query = reactive<QuestionQueryParams>({
  subjectId: undefined,
  sourceType: undefined,
  sourceId: undefined,
  questionType: undefined,
  cardId: undefined,
  keyword: '',
  userFilter: 'ALL',
  pageNum: 1,
  pageSize: 15
})

const activeQuestion = ref<QuestionVO | null>(null)
const currentAnswer = ref('')
const submitting = ref(false)
const attemptResult = ref<QuestionAttemptResultVO | null>(null)
const subjectiveRevealed = ref(false)
const selectedMistakeTag = ref('')
const personalNoteDraft = ref('')
const savingNote = ref(false)
const expandedCardIds = reactive<Record<number, boolean>>({})
const mistakeStats = ref<QuestionMistakeStatsVO | null>(null)
const relatedQuestions = ref<QuestionVO[]>([])
const timedDrillActive = ref(false)
const timedDrillQuestions = ref<QuestionVO[]>([])
const launchingDrill = ref(false)
const demotingFakeCards = ref(false)
const aiGeneratingCard = ref(false)
const autoDemoteOnWrong = ref(true)
let questionEnteredAt = Date.now()

const activeIndex = computed(() => {
  if (!activeQuestion.value) return -1
  return questions.value.findIndex((q) => q.questionId === activeQuestion.value?.questionId)
})

const linkedCards = computed<QuestionCardLinkVO[]>(() => {
  if (attemptResult.value?.linkedCards && attemptResult.value.linkedCards.length > 0) {
    return attemptResult.value.linkedCards
  }
  return activeQuestion.value?.cardLinks || []
})

const isObjective = (type: string) => ['SINGLE', 'MULTIPLE', 'JUDGE', 'FILL_BLANK'].includes(type)

const patchQuery = (patch: Partial<QuestionQueryParams>) => {
  Object.assign(query, patch)
}

const fetchStats = async () => {
  try {
    const [statsRes, mistakeRes] = await Promise.all([
      getLearnerQuestionStats(),
      getLearnerMistakeStats().catch(() => ({ data: null }))
    ])
    if (statsRes.data) Object.assign(stats, statsRes.data)
    mistakeStats.value = mistakeRes.data || null
  } catch {
    // 顶部统计为非关键增强信息，降级保持默认 0
  }
}

const loadRelatedQuestions = async (questionId: number) => {
  try {
    const res = await getRelatedQuestions(questionId, 4)
    relatedQuestions.value = res.data || []
  } catch {
    relatedQuestions.value = []
  }
}

const fetchSubjects = async () => {
  try {
    const res = await getSubjectList()
    subjects.value = (res.data || []) as Array<{ subjectId: number; subjectName: string }>
  } catch {
    subjects.value = []
  }
}

const fetchSources = async () => {
  try {
    const res = await listLearnerSources({
      subjectId: query.subjectId || undefined,
      sourceType: query.sourceType || undefined
    })
    sources.value = res.data || []
  } catch {
    sources.value = []
  }
}

const selectQuestion = (item: QuestionVO) => {
  activeQuestion.value = item
  currentAnswer.value = ''
  attemptResult.value = null
  subjectiveRevealed.value = false
  selectedMistakeTag.value = item.userStat?.lastMistakeReason || ''
  personalNoteDraft.value = item.userStat?.personalNote || ''
  questionEnteredAt = Date.now()
  Object.keys(expandedCardIds).forEach((k) => delete expandedCardIds[Number(k)])
  loadRelatedQuestions(item.questionId)
}

const fetchQuestions = async () => {
  loading.value = true
  try {
    const res = await drillLearnerQuestions(query)
    questions.value = res.data?.records || []
    total.value = res.data?.total || 0
    if (questions.value.length > 0) {
      const keep = activeQuestion.value && questions.value.find((q) => q.questionId === activeQuestion.value?.questionId)
      selectQuestion(keep || questions.value[0])
    } else {
      activeQuestion.value = null
    }
  } finally {
    loading.value = false
  }
}

const handlePageChange = (page: number) => {
  query.pageNum = page
  fetchQuestions()
}

const handleSearch = () => {
  query.pageNum = 1
  fetchQuestions()
}

const handleSubjectChange = (subjectId: number | undefined) => {
  query.subjectId = subjectId || undefined
  query.sourceId = undefined
  fetchSources()
  handleSearch()
}

const handleUserFilterChange = (filter: string) => {
  query.userFilter = filter as QuestionQueryParams['userFilter']
  if (query.userFilter !== 'WRONG') {
    query.mistakeReason = undefined
  }
  handleSearch()
}

const toggleMistakeReasonFilter = (reasonKey: string) => {
  if (query.mistakeReason === reasonKey) {
    query.mistakeReason = undefined
  } else {
    query.userFilter = 'WRONG'
    query.mistakeReason = reasonKey
  }
  handleSearch()
}

const clearMistakeReasonFilter = () => {
  query.mistakeReason = undefined
  handleSearch()
}

const clearCardFilter = () => {
  query.cardId = undefined
  router.replace({ query: {} })
  handleSearch()
}

const resetFilters = () => {
  query.subjectId = undefined
  query.sourceType = undefined
  query.sourceId = undefined
  query.questionType = undefined
  query.cardId = undefined
  query.keyword = ''
  query.userFilter = 'ALL'
  query.mistakeReason = undefined
  query.pageNum = 1
  router.replace({ query: {} })
  fetchSources()
  fetchQuestions()
}

const startTimedDrill = async (count: number) => {
  launchingDrill.value = true
  try {
    const res = await drillLearnerQuestions({
      ...query,
      pageNum: 1,
      pageSize: count
    })
    const picked = res.data?.records || []
    if (picked.length === 0) {
      ElMessage.warning('当前筛选条件下暂无可抽取的题目')
      return
    }
    timedDrillQuestions.value = picked
    timedDrillActive.value = true
  } finally {
    launchingDrill.value = false
  }
}

const handleTimedDrillFinished = () => {
  fetchStats()
  fetchQuestions()
}

const handleOptionClick = (key: string) => {
  if (!activeQuestion.value) return
  if (activeQuestion.value.questionType === 'MULTIPLE') {
    const arr = currentAnswer.value.split(',').map((s) => s.trim()).filter(Boolean)
    const idx = arr.indexOf(key)
    if (idx >= 0) arr.splice(idx, 1)
    else arr.push(key)
    arr.sort()
    currentAnswer.value = arr.join(',')
  } else {
    currentAnswer.value = key
  }
}

const handleSubmitAttempt = async (selfEval?: number) => {
  if (!activeQuestion.value) return
  if (isObjective(activeQuestion.value.questionType) && !currentAnswer.value.trim()) {
    ElMessage.warning('请先选择或填写你的答案')
    return
  }
  const spent = Math.max(1, Math.round((Date.now() - questionEnteredAt) / 1000))
  submitting.value = true
  try {
    const res = await submitQuestionAttempt(activeQuestion.value.questionId, {
      sourceCardId: query.cardId || null,
      practiceScene: query.userFilter === 'WRONG' ? 'WRONG_RETRY' : 'BANK_DRILL',
      userAnswer: currentAnswer.value.trim() || (selfEval === 1 ? '已掌握' : '未掌握'),
      selfEvalCorrect: selfEval,
      spentSeconds: spent,
      mistakeReasonTag: selectedMistakeTag.value || undefined,
      autoDemoteOnWrong: autoDemoteOnWrong.value
    })
    if (res.data) {
      attemptResult.value = res.data
      activeQuestion.value.userStat = res.data.userStat || activeQuestion.value.userStat
      activeQuestion.value.cardLinks = res.data.linkedCards || activeQuestion.value.cardLinks
      fetchStats()
    }
  } finally {
    submitting.value = false
  }
}

const toggleFavoriteQuestion = async () => {
  if (!activeQuestion.value) return
  const nextVal = activeQuestion.value.userStat?.favorited === 1 ? 0 : 1
  const res = await updateQuestionUserStat(activeQuestion.value.questionId, { favorited: nextVal })
  if (res.data) {
    activeQuestion.value.userStat = res.data
    ElMessage.success(nextVal === 1 ? '已加入题目收藏' : '已取消收藏')
    fetchStats()
  }
}

const saveMistakeTag = async (tag: string) => {
  if (!activeQuestion.value) return
  selectedMistakeTag.value = tag
  const res = await updateQuestionUserStat(activeQuestion.value.questionId, { lastMistakeReason: tag })
  if (res.data) {
    activeQuestion.value.userStat = res.data
    ElMessage.success('已记录错因归类')
  }
}

const savePersonalNote = async () => {
  if (!activeQuestion.value) return
  savingNote.value = true
  try {
    const res = await updateQuestionUserStat(activeQuestion.value.questionId, { personalNote: personalNoteDraft.value })
    if (res.data) {
      activeQuestion.value.userStat = res.data
      ElMessage.success('解题心得已保存')
    }
  } finally {
    savingNote.value = false
  }
}

const demoteFakeMasteryCards = async (cardIds: number[]) => {
  if (!cardIds || cardIds.length === 0) return
  demotingFakeCards.value = true
  try {
    await Promise.all(cardIds.map((cid) => demoteCardForReview(cid)))
    ElMessage.success(`已将 ${cardIds.length} 张假会知识卡降级为「待巩固」并排入今日复习`)
  } finally {
    demotingFakeCards.value = false
  }
}

const handleAiExtractCard = async () => {
  if (!activeQuestion.value) return
  aiGeneratingCard.value = true
  try {
    const res = await generateLearnerCardFromQuestion({
      questionId: activeQuestion.value.questionId,
      cardType: 'QA',
      persist: true
    })
    ElMessage.success(`AI 已由本题提炼知识卡 #${res.data?.cardId || ''} 并自动关联`)
    const linkRes = await getQuestionLinkedCards(activeQuestion.value.questionId)
    if (linkRes.data) {
      activeQuestion.value.cardLinks = linkRes.data
      if (attemptResult.value) {
        attemptResult.value.linkedCards = linkRes.data
      }
    }
  } finally {
    aiGeneratingCard.value = false
  }
}

const handleAskAiAboutQuestion = () => {
  if (!activeQuestion.value) return
  const q = activeQuestion.value
  const prompt = [
    `请帮我深度解析这道题：`,
    q.stem,
    currentAnswer.value ? `我的作答：${currentAnswer.value}` : '',
    attemptResult.value?.correctAnswer ? `标准答案：${attemptResult.value.correctAnswer}` : '',
    '请重点讲清核心考点、易混干扰项辨析以及考场快速解题技巧。'
  ]
    .filter(Boolean)
    .join('\n')
  router.push({
    path: '/learn/ai-hub',
    query: {
      topic: prompt.slice(0, 600),
      ...(q.subjectId ? { subjectId: String(q.subjectId) } : {})
    }
  })
}

const toggleCardPreview = (cardId: number) => {
  expandedCardIds[cardId] = !expandedCardIds[cardId]
}

const jumpToCard = (cardId?: number, subjectId?: number) => {
  if (!cardId) return
  router.push({
    path: '/learn/study',
    query: {
      cardId: String(cardId),
      ...(subjectId ? { subjectId: String(subjectId) } : {})
    }
  })
}

const switchByOffset = (delta: number) => {
  const nextIdx = activeIndex.value + delta
  if (nextIdx >= 0 && nextIdx < questions.value.length) {
    selectQuestion(questions.value[nextIdx])
  }
}

const handleKeydown = (e: KeyboardEvent) => {
  if (timedDrillActive.value || !activeQuestion.value) return
  const target = e.target as HTMLElement | null
  if (target && (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA' || target.tagName === 'SELECT')) return
  if (e.ctrlKey || e.metaKey || e.altKey) return

  const key = e.key
  if (key === 'f' || key === 'F') {
    e.preventDefault()
    sidebarCollapsed.value = !sidebarCollapsed.value
    return
  }
  if (key === 'ArrowLeft') {
    e.preventDefault()
    switchByOffset(-1)
    return
  }
  if (key === 'ArrowRight') {
    e.preventDefault()
    switchByOffset(1)
    return
  }
  if (key === 's' || key === 'S') {
    e.preventDefault()
    toggleFavoriteQuestion()
    return
  }
  if (key === 'k' || key === 'K') {
    e.preventDefault()
    const anyCollapsed = linkedCards.value.some((lk) => !expandedCardIds[lk.cardId])
    linkedCards.value.forEach((lk) => {
      expandedCardIds[lk.cardId] = anyCollapsed
    })
    return
  }
  if (key === 'Enter' && isObjective(activeQuestion.value.questionType) && currentAnswer.value.trim()) {
    e.preventDefault()
    handleSubmitAttempt()
    return
  }
  const opts = activeQuestion.value.options || []
  if (opts.length > 0) {
    const upper = key.toUpperCase()
    const numMap: Record<string, string> = { '1': 'A', '2': 'B', '3': 'C', '4': 'D', '5': 'E' }
    const mapped = numMap[key] || upper
    if (opts.some((o) => o.key.toUpperCase() === mapped)) {
      e.preventDefault()
      handleOptionClick(mapped)
    }
  }
}

onMounted(async () => {
  window.addEventListener('keydown', handleKeydown)
  const cardIdParam = Number(route.query.cardId)
  if (cardIdParam > 0) query.cardId = cardIdParam
  const subjectIdParam = Number(route.query.subjectId)
  if (subjectIdParam > 0) query.subjectId = subjectIdParam
  const chapterIdParam = Number(route.query.chapterId)
  if (chapterIdParam > 0) query.chapterId = chapterIdParam
  const userFilterParam = typeof route.query.userFilter === 'string' ? route.query.userFilter.toUpperCase() : ''
  if (['ALL', 'UNATTEMPTED', 'WRONG', 'FAVORITED'].includes(userFilterParam)) {
    query.userFilter = userFilterParam as QuestionQueryParams['userFilter']
  }
  await Promise.all([fetchStats(), fetchSubjects(), fetchSources()])
  await fetchQuestions()
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleKeydown)
})
</script>

<style scoped lang="scss">
.qb-page {
  min-height: 100vh;
  background: var(--el-bg-color-page);
  padding-bottom: 32px;
}

.qb-nav {
  background: var(--el-bg-color);
  border-bottom: 1px solid var(--el-border-color-lighter);
  position: sticky;
  top: 0;
  z-index: 20;

  .nav-inner {
    max-width: 1440px;
    margin: 0 auto;
    padding: 8px 20px;
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
  }

  .nav-left {
    display: flex;
    align-items: center;
    gap: 10px;

    h1 {
      margin: 0;
      font-size: 17px;
      color: var(--el-text-color-primary);
    }
  }

  .nav-stats {
    display: flex;
    align-items: center;
    gap: 14px;
  }

  .shortcut-btn {
    align-self: center;
  }

  .mini-kpi {
    display: flex;
    align-items: baseline;
    gap: 4px;

    .k-val {
      font-size: 15px;
      font-weight: 700;
      color: var(--el-text-color-primary);
    }

    .k-lbl {
      font-size: 11.5px;
      color: var(--el-text-color-secondary);
    }

    &.hot .k-val { color: var(--el-color-danger); }
    &.ok .k-val { color: var(--el-color-success); }
    &.err .k-val { color: var(--el-color-warning); }
  }
}

.shortcut-list {
  font-size: 12.5px;
  line-height: 1.9;
  color: var(--el-text-color-regular);
}

.qb-container {
  max-width: 1440px;
  margin: 14px auto 0;
  padding: 0 20px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.qb-workspace {
  display: grid;
  grid-template-columns: 300px minmax(0, 1fr);
  gap: 16px;
  align-items: start;

  &.sidebar-hidden {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 1024px) {
  .qb-workspace {
    grid-template-columns: 1fr;
  }
  .hide-sm {
    display: none;
  }
}
</style>
