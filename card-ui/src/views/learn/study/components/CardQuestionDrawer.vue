<template>
  <el-drawer
    :model-value="modelValue"
    title="本卡关联真题与练题"
    size="560px"
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div class="cq-drawer">
      <!-- 顶部卡片标题与真题考频摘要 -->
      <div class="cq-header-card">
        <div class="cq-card-title">
          <el-tag v-if="subjectName" size="small" effect="plain" round>{{ subjectName }}</el-tag>
          <span>{{ stripText(cardFront, 68) || `卡片 #${cardId}` }}</span>
        </div>
        <div class="cq-metrics">
          <div class="metric-pill">
            <span class="m-num">{{ summary?.totalCount ?? 0 }}</span>
            <span class="m-lbl">关联题</span>
          </div>
          <div class="metric-pill hot">
            <span class="m-num">{{ summary?.realExamCount ?? 0 }}</span>
            <span class="m-lbl">真题</span>
          </div>
          <div class="metric-pill ok">
            <span class="m-num">{{ summary?.attemptedCount ?? 0 }}</span>
            <span class="m-lbl">已做</span>
          </div>
          <div class="metric-pill err">
            <span class="m-num">{{ summary?.wrongCount ?? 0 }}</span>
            <span class="m-lbl">错题</span>
          </div>
        </div>
        <div v-if="summary?.examYears && summary.examYears.length > 0" class="exam-years-row">
          <span class="years-label">真题考过年份：</span>
          <el-tag v-for="yr in summary.examYears" :key="yr" size="small" type="danger" effect="light" round>
            {{ yr }} 年
          </el-tag>
          <div style="flex: 1" />
          <el-checkbox v-model="autoDemoteOnWrong" size="small">错题自动降级本卡</el-checkbox>
        </div>
        <div v-else class="exam-years-row">
          <el-checkbox v-model="autoDemoteOnWrong" size="small">做错关联题时自动将本卡降级为待巩固</el-checkbox>
        </div>
      </div>

      <!-- 题号切换条与视图模式（>1 题时显示） -->
      <div v-if="questions.length > 1" class="cq-switcher-bar">
        <div class="cq-pills">
          <button
            v-for="(q, idx) in questions"
            :key="q.questionId"
            type="button"
            class="cq-pill"
            :class="[
              q.userStat?.lastIsCorrect === 1 ? 'ok' : q.userStat?.lastIsCorrect === 0 ? 'err' : 'idle',
              { active: viewMode === 'focus' && activeIdx === idx }
            ]"
            @click="selectFocusIndex(idx)"
          >
            Q{{ idx + 1 }}
          </button>
        </div>
        <el-radio-group v-model="viewMode" size="small">
          <el-radio-button value="focus">单题</el-radio-button>
          <el-radio-button value="all">全部</el-radio-button>
        </el-radio-group>
      </div>

      <!-- 题目列表与内联作答 -->
      <div v-loading="loading" class="cq-body">
        <el-empty v-if="!loading && questions.length === 0" description="当前卡片暂未关联练习题">
          <el-button type="primary" plain @click="goQuestionBank">前往统一题库逛逛</el-button>
        </el-empty>

        <div v-for="entry in visibleQuestionEntries" :key="entry.q.questionId" class="cq-item">
          <div class="cq-item-head">
            <span class="q-idx">Q{{ entry.idx + 1 }}</span>
            <el-tag size="small" :type="getSourceTypeMeta(entry.q.sourceType).tagType" effect="light">
              {{ formatSourceBadge(entry.q) }}
            </el-tag>
            <el-tag size="small" type="info" effect="plain">{{ getQuestionTypeLabel(entry.q.questionType) }}</el-tag>
            <el-tag
              v-if="currentCardLinkRole(entry.q)"
              size="small"
              :type="getRelationRoleMeta(currentCardLinkRole(entry.q)).tagType"
              effect="plain"
            >
              {{ getRelationRoleMeta(currentCardLinkRole(entry.q)).label }}
            </el-tag>
            <div class="head-spacer" />
            <span v-if="entry.q.userStat?.lastIsCorrect === 1" class="status-dot ok">上次做对</span>
            <span v-else-if="entry.q.userStat?.lastIsCorrect === 0" class="status-dot err">上次做错</span>
          </div>

          <!-- 共享病例/材料 -->
          <div v-if="entry.q.materialContent" class="cq-material">
            <div class="mat-title">📋 {{ entry.q.materialTitle || '共享题干材料' }}</div>
            <div class="mat-body markdown-body" v-html="renderSafeMarkdown(entry.q.materialContent)" />
          </div>

          <!-- 题干 -->
          <div class="cq-stem markdown-body" v-html="renderSafeMarkdown(entry.q.stem)" />

          <!-- 单选/多选选项 -->
          <div v-if="entry.q.options && entry.q.options.length > 0" class="cq-options">
            <div
              v-for="opt in entry.q.options"
              :key="opt.key"
              class="cq-option"
              :class="optionClass(entry.q, opt.key)"
              @click="selectOption(entry.q, opt.key)"
            >
              <span class="opt-key">{{ opt.key }}</span>
              <span class="opt-text" v-html="renderSafeMarkdown(opt.text)" />
            </div>
          </div>

          <!-- 判断题 -->
          <div v-else-if="entry.q.questionType === 'JUDGE'" class="cq-judge">
            <el-button
              v-for="val in ['正确', '错误']"
              :key="val"
              :type="draftAnswers[entry.q.questionId] === val ? 'primary' : 'default'"
              plain
              @click="draftAnswers[entry.q.questionId] = val"
            >
              {{ val }}
            </el-button>
          </div>

          <!-- 填空/简答 -->
          <div v-else class="cq-text-input">
            <el-input
              v-model="draftAnswers[entry.q.questionId]"
              :type="entry.q.questionType === 'FILL_BLANK' ? 'text' : 'textarea'"
              :rows="3"
              :placeholder="entry.q.questionType === 'FILL_BLANK' ? '请输入填空答案' : '先自己构思要点，再对照参考答案自评'"
            />
          </div>

          <!-- 操作按钮 -->
          <div class="cq-actions">
            <template v-if="isObjective(entry.q.questionType)">
              <el-button
                type="primary"
                size="small"
                :loading="submittingId === entry.q.questionId"
                @click="handleSubmit(entry.q)"
              >
                {{ attemptResults[entry.q.questionId] ? '重新提交' : '提交判分' }}
              </el-button>
            </template>
            <template v-else>
              <el-button size="small" plain @click="revealedSubjective[entry.q.questionId] = !revealedSubjective[entry.q.questionId]">
                {{ revealedSubjective[entry.q.questionId] ? '收起参考答案' : '查看参考答案' }}
              </el-button>
              <el-button
                v-if="revealedSubjective[entry.q.questionId]"
                size="small"
                type="success"
                plain
                :loading="submittingId === entry.q.questionId"
                @click="handleSubmit(entry.q, 1)"
              >
                自评：已掌握
              </el-button>
              <el-button
                v-if="revealedSubjective[entry.q.questionId]"
                size="small"
                type="danger"
                plain
                :loading="submittingId === entry.q.questionId"
                @click="handleSubmit(entry.q, 0)"
              >
                自评：未掌握
              </el-button>
            </template>
            <div v-if="viewMode === 'focus' && questions.length > 1" class="focus-nav">
              <el-button size="small" text :disabled="activeIdx <= 0" @click="activeIdx--">← 上一题</el-button>
              <el-button size="small" text :disabled="activeIdx >= questions.length - 1" @click="activeIdx++">
                下一题 →
              </el-button>
            </div>
          </div>

          <!-- 判分结果与假会预警 -->
          <div v-if="attemptResults[entry.q.questionId] || revealedSubjective[entry.q.questionId]" class="cq-result-box">
            <template v-if="attemptResults[entry.q.questionId]">
              <div class="result-banner" :class="attemptResults[entry.q.questionId].isCorrect === 1 ? 'ok' : 'err'">
                <strong>{{ attemptResults[entry.q.questionId].isCorrect === 1 ? '回答正确！' : '回答有误' }}</strong>
                <span>标准答案：{{ attemptResults[entry.q.questionId].correctAnswer }}</span>
              </div>
              <el-alert
                v-if="attemptResults[entry.q.questionId].fakeMasteryWarning"
                type="warning"
                show-icon
                :closable="false"
                style="margin-top: 8px"
              >
                <template #title>
                  <span>假会预警：你曾将本卡标记为「已掌握」，但刚做错了关联题，建议重新巩固！</span>
                </template>
                <div style="margin-top: 6px; display: flex; gap: 8px; align-items: center">
                  <el-button
                    v-if="!demotedDone[entry.q.questionId]"
                    size="small"
                    type="warning"
                    :loading="demotingId === entry.q.questionId"
                    @click="handleDemoteCard(entry.q.questionId)"
                  >
                    一键降级本卡为「待巩固」
                  </el-button>
                  <el-tag v-else size="small" type="success">已降级并重新加入复习队列</el-tag>
                </div>
              </el-alert>
            </template>
            <div v-else class="result-banner neutral">
              <strong>参考答案：</strong>
              <span>{{ entry.q.answer }}</span>
            </div>

            <div v-if="entry.q.analysis" class="cq-analysis">
              <div class="analysis-title">考点解析</div>
              <div class="markdown-body" v-html="renderSafeMarkdown(entry.q.analysis)" />
            </div>

            <!-- 本题关联的其他知识卡 -->
            <div v-if="otherLinkedCards(entry.q).length > 0" class="other-cards-box">
              <div class="other-title">本题还涉及其他知识卡（点击可跳转）：</div>
              <div class="other-chips">
                <el-tag
                  v-for="lk in otherLinkedCards(entry.q)"
                  :key="`${lk.cardId}-${lk.optionKey || ''}`"
                  size="small"
                  :type="getRelationRoleMeta(lk.relationRole).tagType"
                  effect="plain"
                  class="other-chip"
                  @click="emit('jump-card', lk.cardId)"
                >
                  {{ getRelationRoleMeta(lk.relationRole).label }} · {{ stripText(lk.cardFront || `#${lk.cardId}`, 22) }}
                </el-tag>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 底部跳转统一题库 & AI 依卡出题 -->
      <div class="cq-footer">
        <el-button
          type="warning"
          plain
          :loading="aiGenerating"
          :disabled="!cardId"
          @click="handleAiGenPractice"
        >
          ✨ AI 依本卡出 2 道巩固题
        </el-button>
        <el-button type="primary" plain @click="goQuestionBank">
          进入统一题库专练 →
        </el-button>
      </div>
    </div>
  </el-drawer>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'
import {
  demoteCardForReview,
  formatSourceBadge,
  generateLearnerQuestionsFromCard,
  getQuestionTypeLabel,
  getQuestionsByCard,
  getRelationRoleMeta,
  getSourceTypeMeta,
  submitQuestionAttempt
} from '@/api/questionBank'
import type {
  CardQuestionSummaryVO,
  QuestionAttemptResultVO,
  QuestionVO
} from '@/api/questionBank'

const props = defineProps<{
  modelValue: boolean
  cardId: number | null
  cardFront?: string
  subjectName?: string
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'count-change', count: number): void
  (e: 'jump-card', cardId: number): void
  (e: 'demoted', cardId: number): void
}>()

const router = useRouter()
const loading = ref(false)
const summary = ref<CardQuestionSummaryVO | null>(null)
const questions = computed(() => summary.value?.questions || [])
const viewMode = ref<'focus' | 'all'>('focus')
const activeIdx = ref(0)

const visibleQuestionEntries = computed(() => {
  const list = questions.value.map((q, idx) => ({ q, idx }))
  if (viewMode.value === 'all' || list.length <= 1) return list
  const clamped = Math.min(Math.max(0, activeIdx.value), list.length - 1)
  return [list[clamped]]
})

const selectFocusIndex = (idx: number) => {
  viewMode.value = 'focus'
  activeIdx.value = idx
}
const draftAnswers = reactive<Record<number, string>>({})
const attemptResults = reactive<Record<number, QuestionAttemptResultVO>>({})
const revealedSubjective = reactive<Record<number, boolean>>({})
const submittingId = ref<number | null>(null)
const autoDemoteOnWrong = ref(false)
const demotingId = ref<number | null>(null)
const demotedDone = reactive<Record<number, boolean>>({})
const aiGenerating = ref(false)

const handleDemoteCard = async (questionId: number) => {
  if (!props.cardId) return
  demotingId.value = questionId
  try {
    await demoteCardForReview(props.cardId)
    demotedDone[questionId] = true
    emit('demoted', props.cardId)
    ElMessage.success('已将本卡降级为「待巩固」并排入今日优先复习')
  } finally {
    demotingId.value = null
  }
}

const handleAiGenPractice = async () => {
  if (!props.cardId) return
  aiGenerating.value = true
  try {
    const res = await generateLearnerQuestionsFromCard({
      cardId: props.cardId,
      questionType: 'SINGLE',
      count: 2,
      persist: true
    })
    ElMessage.success(`AI 已基于本卡新生成 ${(res.data || []).length} 道巩固题`)
    await loadCardQuestions(props.cardId)
  } finally {
    aiGenerating.value = false
  }
}

const isObjective = (type: string) => ['SINGLE', 'MULTIPLE', 'JUDGE', 'FILL_BLANK'].includes(type)

const stripText = (text?: string, maxLen = 60) => {
  if (!text) return ''
  const clean = text.replace(/[#*`>$\n\r]/g, ' ').replace(/\s+/g, ' ').trim()
  return clean.length > maxLen ? `${clean.slice(0, maxLen)}…` : clean
}

const currentCardLinkRole = (q: QuestionVO) => {
  const found = (q.cardLinks || []).find((lk) => lk.cardId === props.cardId)
  return found?.relationRole
}

const otherLinkedCards = (q: QuestionVO) => {
  return (q.cardLinks || []).filter((lk) => lk.cardId !== props.cardId)
}

const selectOption = (q: QuestionVO, key: string) => {
  if (q.questionType === 'MULTIPLE') {
    const current = (draftAnswers[q.questionId] || '')
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean)
    const idx = current.indexOf(key)
    if (idx >= 0) current.splice(idx, 1)
    else current.push(key)
    current.sort()
    draftAnswers[q.questionId] = current.join(',')
  } else {
    draftAnswers[q.questionId] = key
  }
}

const optionClass = (q: QuestionVO, key: string) => {
  const selectedList = (draftAnswers[q.questionId] || '')
    .split(',')
    .map((s) => s.trim().toUpperCase())
    .filter(Boolean)
  const isSelected = selectedList.includes(key.toUpperCase())
  const res = attemptResults[q.questionId]
  if (!res) {
    return { selected: isSelected }
  }
  const stdList = (res.correctAnswer || '')
    .split(/[,\s]+/)
    .map((s) => s.trim().toUpperCase())
    .filter(Boolean)
  const isCorrectKey = stdList.includes(key.toUpperCase())
  return {
    selected: isSelected,
    correct: isCorrectKey,
    wrong: isSelected && !isCorrectKey
  }
}

const handleSubmit = async (q: QuestionVO, selfEval?: number) => {
  const answer = (draftAnswers[q.questionId] || '').trim()
  if (isObjective(q.questionType) && !answer) {
    ElMessage.warning('请先选择或输入答案')
    return
  }
  submittingId.value = q.questionId
  try {
    const res = await submitQuestionAttempt(q.questionId, {
      sourceCardId: props.cardId,
      practiceScene: 'CARD_PRACTICE',
      userAnswer: answer || (selfEval === 1 ? '已掌握' : '未掌握'),
      selfEvalCorrect: selfEval
    })
    if (res.data) {
      attemptResults[q.questionId] = res.data
      if (q.userStat) {
        q.userStat.lastIsCorrect = res.data.isCorrect
      } else {
        q.userStat = res.data.userStat || {
          attemptCount: 1,
          correctCount: res.data.isCorrect,
          wrongCount: res.data.isCorrect === 1 ? 0 : 1,
          lastIsCorrect: res.data.isCorrect,
          favorited: 0
        }
      }
      if (res.data.fakeMasteryWarning) {
        if (autoDemoteOnWrong.value && props.cardId) {
          await handleDemoteCard(q.questionId)
        } else {
          ElMessage.warning('触发假会预警：可一键降级本卡重新巩固')
        }
      }
    }
  } finally {
    submittingId.value = null
  }
}

const loadCardQuestions = async (cardId: number | null) => {
  if (!cardId) {
    summary.value = null
    emit('count-change', 0)
    return
  }
  loading.value = true
  try {
    const res = await getQuestionsByCard(cardId)
    summary.value = res.data || null
    emit('count-change', res.data?.totalCount || 0)
  } catch {
    summary.value = null
    emit('count-change', 0)
  } finally {
    loading.value = false
  }
}

const goQuestionBank = () => {
  emit('update:modelValue', false)
  router.push({
    path: '/learn/question-bank',
    query: props.cardId ? { cardId: String(props.cardId) } : undefined
  })
}

watch(
  () => props.cardId,
  (newId) => {
    Object.keys(draftAnswers).forEach((k) => delete draftAnswers[Number(k)])
    Object.keys(attemptResults).forEach((k) => delete attemptResults[Number(k)])
    Object.keys(revealedSubjective).forEach((k) => delete revealedSubjective[Number(k)])
    activeIdx.value = 0
    loadCardQuestions(newId)
  },
  { immediate: true }
)
</script>

<style scoped lang="scss">
.cq-drawer {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap: 14px;
}

.cq-header-card {
  background: var(--el-fill-color-lighter);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 12px;
  padding: 12px 14px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.cq-switcher-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 6px 8px;
  background: var(--el-fill-color-lighter);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 10px;

  .cq-pills {
    display: flex;
    flex-wrap: wrap;
    gap: 5px;
    flex: 1;
  }

  .cq-pill {
    border: 1px solid var(--el-border-color);
    background: var(--el-bg-color);
    color: var(--el-text-color-regular);
    border-radius: 7px;
    padding: 3px 9px;
    font-size: 12px;
    font-weight: 600;
    cursor: pointer;
    transition: all 0.15s;

    &.ok {
      border-color: var(--el-color-success-light-5);
      background: var(--el-color-success-light-9);
      color: var(--el-color-success-dark-2);
    }

    &.err {
      border-color: var(--el-color-danger-light-5);
      background: var(--el-color-danger-light-9);
      color: var(--el-color-danger-dark-2);
    }

    &.active {
      border-color: var(--el-color-primary);
      background: var(--el-color-primary);
      color: #fff;
    }
  }
}

.cq-card-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.cq-metrics {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
}

.metric-pill {
  background: var(--el-bg-color);
  border-radius: 8px;
  padding: 7px 6px;
  text-align: center;
  border: 1px solid var(--el-border-color-lighter);
  .m-num {
    display: block;
    font-size: 17px;
    font-weight: 700;
    color: var(--el-text-color-primary);
  }
  .m-lbl {
    font-size: 11px;
    color: var(--el-text-color-secondary);
  }
  &.hot .m-num { color: var(--el-color-danger); }
  &.ok .m-num { color: var(--el-color-success); }
  &.err .m-num { color: var(--el-color-warning); }
}

.exam-years-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  .years-label {
    font-size: 12px;
    color: #64748b;
  }
}

.cq-body {
  flex: 1;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding-right: 4px;
}

.cq-item {
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 12px;
  padding: 14px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.cq-item-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  .q-idx {
    font-weight: 700;
    font-size: 13px;
    color: #4f46e5;
  }
  .head-spacer { flex: 1; }
  .status-dot {
    font-size: 11.5px;
    padding: 2px 8px;
    border-radius: 999px;
    &.ok { background: #ecfdf5; color: #059669; }
    &.err { background: #fef2f2; color: #dc2626; }
  }
}

.cq-material {
  background: #fffbeb;
  border: 1px solid #fde68a;
  border-radius: 8px;
  padding: 10px 12px;
  font-size: 13px;
  .mat-title {
    font-weight: 600;
    color: #92400e;
    margin-bottom: 4px;
  }
  .mat-body {
    color: #78350f;
    line-height: 1.6;
  }
}

.cq-stem {
  font-size: 14px;
  line-height: 1.65;
  color: #1f2937;
}

.cq-options {
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.cq-option {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 9px 12px;
  border-radius: 9px;
  border: 1px solid #e5e7eb;
  background: #f9fafb;
  cursor: pointer;
  transition: all 0.15s;
  font-size: 13.5px;
  &:hover { border-color: #818cf8; background: #eef2ff; }
  &.selected { border-color: #4f46e5; background: #eef2ff; }
  &.correct { border-color: #10b981; background: #ecfdf5; }
  &.wrong { border-color: #ef4444; background: #fef2f2; }
  .opt-key {
    width: 22px;
    height: 22px;
    border-radius: 50%;
    background: #fff;
    border: 1px solid #cbd5e1;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    font-size: 12px;
    font-weight: 700;
    flex-shrink: 0;
  }
  &.selected .opt-key { background: #4f46e5; border-color: #4f46e5; color: #fff; }
  &.correct .opt-key { background: #10b981; border-color: #10b981; color: #fff; }
  &.wrong .opt-key { background: #ef4444; border-color: #ef4444; color: #fff; }
  .opt-text { line-height: 1.5; }
}

.cq-judge {
  display: flex;
  gap: 10px;
}

.cq-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  .focus-nav {
    margin-left: auto;
    display: flex;
    align-items: center;
    gap: 2px;
  }
}

.cq-result-box {
  background: var(--el-fill-color-lighter);
  border-radius: 10px;
  padding: 12px;
  border: 1px solid var(--el-border-color-lighter);
}

.result-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6px 10px;
  border-radius: 7px;
  font-size: 13px;
  &.ok { background: #ecfdf5; color: #047857; }
  &.err { background: #fef2f2; color: #b91c1c; }
  &.neutral { background: #eef2ff; color: #3730a3; }
}

.cq-analysis {
  margin-top: 10px;
  font-size: 13px;
  line-height: 1.65;
  color: #334155;
  .analysis-title {
    font-weight: 700;
    color: #1e293b;
    margin-bottom: 4px;
  }
}

.other-cards-box {
  margin-top: 10px;
  padding-top: 8px;
  border-top: 1px dashed #cbd5e1;
  .other-title {
    font-size: 12px;
    color: #64748b;
    margin-bottom: 6px;
  }
  .other-chips {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }
  .other-chip {
    cursor: pointer;
  }
}

.cq-footer {
  padding-top: 8px;
  border-top: 1px solid #ebeef5;
  display: flex;
  gap: 8px;
  > button {
    flex: 1;
  }
}
</style>
