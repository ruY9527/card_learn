<template>
  <div class="timed-drill-wrap">
    <!-- 顶部计时器与答题卡进度 -->
    <div class="td-header">
      <div class="td-title">
        <el-tag type="danger" effect="dark" round>专项限时测验</el-tag>
        <span>共 {{ questions.length }} 题 · 已作答 {{ answeredCount }} 题</span>
      </div>
      <div class="td-right">
        <span class="td-timer">⏱ {{ formattedTime }}</span>
        <el-button v-if="!submitted" type="primary" :loading="submittingAll" @click="handleFinishExam">
          交卷出分
        </el-button>
        <el-button plain @click="emit('exit')">退出测验</el-button>
      </div>
    </div>

    <!-- 交卷成绩与薄弱知识卡诊断报告 -->
    <div v-if="submitted" class="td-report">
      <div class="report-kpis">
        <div class="rk-box main">
          <div class="rk-val">{{ accuracyPercent }}%</div>
          <div class="rk-lbl">本次正确率</div>
        </div>
        <div class="rk-box ok">
          <div class="rk-val">{{ correctCount }} / {{ questions.length }}</div>
          <div class="rk-lbl">答对题数</div>
        </div>
        <div class="rk-box">
          <div class="rk-val">{{ formattedTime }}</div>
          <div class="rk-lbl">总用时</div>
        </div>
        <div class="rk-box warn">
          <div class="rk-val">{{ weakCards.length }}</div>
          <div class="rk-lbl">暴露薄弱知识卡</div>
        </div>
      </div>

      <!-- 薄弱知识卡诊断清单 -->
      <div v-if="weakCards.length > 0" class="weak-cards-card">
        <div class="wc-head">
          <span>🎯 本次测验暴露的薄弱知识卡（按错题命中频次排序）</span>
          <el-button size="small" type="warning" :loading="demotingAll" @click="demoteAllWeakCards">
            一键全部降级并加入今日复习
          </el-button>
        </div>
        <div class="wc-list">
          <div v-for="wc in weakCards" :key="wc.cardId" class="wc-item">
            <el-tag size="small" type="danger" effect="light">错 {{ wc.missCount }} 题</el-tag>
            <span class="wc-front">#{{ wc.cardId }} {{ wc.cardFront }}</span>
            <el-button link type="primary" size="small" @click="emit('jump-card', wc.cardId, wc.subjectId)">
              立即回刷此卡 →
            </el-button>
          </div>
        </div>
      </div>

      <!-- 逐题回顾 -->
      <div class="review-list">
        <div v-for="(q, idx) in questions" :key="q.questionId" class="rev-item" :class="results[q.questionId]?.isCorrect === 1 ? 'ok' : 'err'">
          <div class="rev-head">
            <span class="rev-no">第 {{ idx + 1 }} 题</span>
            <el-tag size="small" :type="results[q.questionId]?.isCorrect === 1 ? 'success' : 'danger'">
              {{ results[q.questionId]?.isCorrect === 1 ? '正确' : '错误' }}
            </el-tag>
            <el-tag size="small" effect="plain">{{ formatSourceBadge(q) }}</el-tag>
            <span class="rev-ans">
              你的答案：<strong>{{ answers[q.questionId] || '未作答' }}</strong> ｜ 标准答案：<strong>{{ q.answer }}</strong>
            </span>
          </div>
          <div class="rev-stem markdown-body" v-html="renderSafeMarkdown(q.stem)" />
          <div v-if="q.analysis" class="rev-analysis markdown-body" v-html="renderSafeMarkdown(q.analysis)" />
        </div>
      </div>
    </div>

    <!-- 答题进行中 -->
    <div v-else class="td-active">
      <div class="td-dots">
        <button
          v-for="(q, idx) in questions"
          :key="q.questionId"
          type="button"
          class="td-dot"
          :class="{
            active: idx === currentIdx,
            answered: Boolean(answers[q.questionId]),
            flagged: Boolean(flagged[q.questionId])
          }"
          @click="currentIdx = idx"
        >
          {{ idx + 1 }}
        </button>
      </div>

      <div v-if="currentQ" class="td-question-card">
        <div class="td-q-meta">
          <span class="q-badge">第 {{ currentIdx + 1 }} / {{ questions.length }} 题</span>
          <el-tag size="small" :type="getSourceTypeMeta(currentQ.sourceType).tagType" effect="light">
            {{ formatSourceBadge(currentQ) }}
          </el-tag>
          <el-tag size="small" type="info">{{ getQuestionTypeLabel(currentQ.questionType) }}</el-tag>
          <div style="flex: 1" />
          <el-button
            size="small"
            :type="flagged[currentQ.questionId] ? 'warning' : 'default'"
            plain
            @click="flagged[currentQ.questionId] = !flagged[currentQ.questionId]"
          >
            {{ flagged[currentQ.questionId] ? '🚩 已标记存疑' : '标为存疑' }}
          </el-button>
        </div>

        <div v-if="currentQ.materialContent" class="td-material markdown-body" v-html="renderSafeMarkdown(currentQ.materialContent)" />
        <div class="td-stem markdown-body" v-html="renderSafeMarkdown(currentQ.stem)" />

        <div v-if="currentQ.options && currentQ.options.length > 0" class="td-options">
          <div
            v-for="opt in currentQ.options"
            :key="opt.key"
            class="td-opt"
            :class="{ selected: isOptionSelected(currentQ, opt.key) }"
            @click="toggleOpt(currentQ, opt.key)"
          >
            <span class="opt-k">{{ opt.key }}</span>
            <span class="opt-t" v-html="renderSafeMarkdown(opt.text)" />
          </div>
        </div>
        <div v-else-if="currentQ.questionType === 'JUDGE'" class="td-judge">
          <el-button
            v-for="v in ['正确', '错误']"
            :key="v"
            :type="answers[currentQ.questionId] === v ? 'primary' : 'default'"
            plain
            @click="answers[currentQ.questionId] = v"
          >
            {{ v }}
          </el-button>
        </div>
        <div v-else>
          <el-input
            v-model="answers[currentQ.questionId]"
            :type="currentQ.questionType === 'FILL_BLANK' ? 'text' : 'textarea'"
            :rows="3"
            placeholder="输入你的作答..."
          />
        </div>

        <div class="td-nav">
          <el-button :disabled="currentIdx <= 0" @click="currentIdx--">上一题</el-button>
          <el-button v-if="currentIdx < questions.length - 1" type="primary" @click="currentIdx++">下一题</el-button>
          <el-button v-else type="success" :loading="submittingAll" @click="handleFinishExam">完成并交卷</el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'
import {
  demoteCardForReview,
  formatSourceBadge,
  getQuestionTypeLabel,
  getSourceTypeMeta,
  submitQuestionAttempt
} from '@/api/questionBank'
import type { QuestionAttemptResultVO, QuestionVO } from '@/api/questionBank'

const props = defineProps<{
  questions: QuestionVO[]
}>()

const emit = defineEmits<{
  (e: 'exit'): void
  (e: 'finished'): void
  (e: 'jump-card', cardId: number, subjectId?: number): void
}>()

const currentIdx = ref(0)
const answers = reactive<Record<number, string>>({})
const flagged = reactive<Record<number, boolean>>({})
const results = reactive<Record<number, QuestionAttemptResultVO>>({})
const submitted = ref(false)
const submittingAll = ref(false)
const demotingAll = ref(false)
const elapsedSec = ref(0)
let timer: ReturnType<typeof setInterval> | null = null

const currentQ = computed(() => props.questions[currentIdx.value] || null)
const answeredCount = computed(() => props.questions.filter((q) => Boolean((answers[q.questionId] || '').trim())).length)
const correctCount = computed(() => props.questions.filter((q) => results[q.questionId]?.isCorrect === 1).length)
const accuracyPercent = computed(() =>
  props.questions.length === 0 ? 0 : Math.round((correctCount.value / props.questions.length) * 100)
)
const formattedTime = computed(() => {
  const m = String(Math.floor(elapsedSec.value / 60)).padStart(2, '0')
  const s = String(elapsedSec.value % 60).padStart(2, '0')
  return `${m}:${s}`
})

const weakCards = computed(() => {
  const map = new Map<number, { cardId: number; cardFront: string; subjectId?: number; missCount: number }>()
  for (const q of props.questions) {
    const r = results[q.questionId]
    if (!r || r.isCorrect === 1) continue
    for (const lk of r.linkedCards || q.cardLinks || []) {
      const existing = map.get(lk.cardId)
      if (existing) {
        existing.missCount++
      } else {
        map.set(lk.cardId, {
          cardId: lk.cardId,
          cardFront: lk.cardFront || `卡片 #${lk.cardId}`,
          subjectId: lk.subjectId || q.subjectId,
          missCount: 1
        })
      }
    }
  }
  return Array.from(map.values()).sort((a, b) => b.missCount - a.missCount)
})

const isOptionSelected = (q: QuestionVO, key: string) => {
  return (answers[q.questionId] || '').split(',').map((s) => s.trim()).includes(key)
}

const toggleOpt = (q: QuestionVO, key: string) => {
  if (q.questionType === 'MULTIPLE') {
    const arr = (answers[q.questionId] || '').split(',').map((s) => s.trim()).filter(Boolean)
    const idx = arr.indexOf(key)
    if (idx >= 0) arr.splice(idx, 1)
    else arr.push(key)
    arr.sort()
    answers[q.questionId] = arr.join(',')
  } else {
    answers[q.questionId] = key
  }
}

const handleFinishExam = async () => {
  submittingAll.value = true
  if (timer) {
    clearInterval(timer)
    timer = null
  }
  const avgSec = Math.max(1, Math.round(elapsedSec.value / Math.max(1, props.questions.length)))
  try {
    for (const q of props.questions) {
      const userAns = (answers[q.questionId] || '').trim() || '（未作答）'
      try {
        const res = await submitQuestionAttempt(q.questionId, {
          practiceScene: 'BANK_DRILL',
          userAnswer: userAns,
          selfEvalCorrect: userAns === '（未作答）' ? 0 : 1,
          spentSeconds: avgSec
        })
        if (res.data) {
          results[q.questionId] = res.data
        }
      } catch {
        // continue grading remaining questions
      }
    }
    submitted.value = true
    emit('finished')
  } finally {
    submittingAll.value = false
  }
}

const demoteAllWeakCards = async () => {
  if (weakCards.value.length === 0) return
  demotingAll.value = true
  try {
    await Promise.all(weakCards.value.map((wc) => demoteCardForReview(wc.cardId)))
    ElMessage.success(`已将 ${weakCards.value.length} 张薄弱知识卡全部加入今日优先复习`)
  } finally {
    demotingAll.value = false
  }
}

onMounted(() => {
  timer = setInterval(() => {
    elapsedSec.value++
  }, 1000)
})

onBeforeUnmount(() => {
  if (timer) clearInterval(timer)
})
</script>

<style scoped lang="scss">
.timed-drill-wrap {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.td-header {
  background: #fff;
  border-radius: 14px;
  border: 1px solid #ebeef5;
  padding: 14px 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  .td-title, .td-right { display: flex; align-items: center; gap: 10px; }
  .td-timer { font-weight: 700; color: #ef4444; background: #fef2f2; padding: 4px 12px; border-radius: 999px; font-size: 14px; }
}
.td-dots {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  background: #fff;
  padding: 12px 16px;
  border-radius: 12px;
  border: 1px solid #ebeef5;
  margin-bottom: 14px;
}
.td-dot {
  width: 34px;
  height: 34px;
  border-radius: 8px;
  border: 1px solid #cbd5e1;
  background: #f8fafc;
  font-weight: 600;
  cursor: pointer;
  &.answered { background: #eef2ff; border-color: #6366f1; color: #4338ca; }
  &.flagged { border-color: #f59e0b; background: #fffbeb; color: #b45309; }
  &.active { background: #4f46e5; border-color: #4f46e5; color: #fff; }
}
.td-question-card {
  background: #fff;
  border-radius: 16px;
  border: 1px solid #ebeef5;
  padding: 22px 24px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.td-q-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  .q-badge { font-weight: 700; color: #4f46e5; }
}
.td-material {
  background: #fffbeb;
  border: 1px solid #fde68a;
  padding: 12px 14px;
  border-radius: 10px;
  font-size: 13.5px;
}
.td-stem { font-size: 16px; line-height: 1.75; color: #0f172a; }
.td-options { display: flex; flex-direction: column; gap: 10px; }
.td-opt {
  display: flex;
  gap: 12px;
  padding: 12px 16px;
  border-radius: 10px;
  border: 1.5px solid #e2e8f0;
  background: #f8fafc;
  cursor: pointer;
  &.selected { border-color: #4f46e5; background: #eef2ff; }
  .opt-k {
    width: 26px; height: 26px; border-radius: 50%; background: #fff; border: 1px solid #cbd5e1;
    display: inline-flex; align-items: center; justify-content: center; font-weight: 700; flex-shrink: 0;
  }
  &.selected .opt-k { background: #4f46e5; border-color: #4f46e5; color: #fff; }
}
.td-judge { display: flex; gap: 10px; }
.td-nav { display: flex; justify-content: space-between; padding-top: 8px; }
.td-report { display: flex; flex-direction: column; gap: 16px; }
.report-kpis { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; }
.rk-box {
  background: #fff; border-radius: 12px; border: 1px solid #ebeef5; padding: 16px; text-align: center;
  .rk-val { font-size: 26px; font-weight: 800; color: #1e293b; }
  .rk-lbl { font-size: 12px; color: #64748b; margin-top: 4px; }
  &.main .rk-val { color: #4f46e5; }
  &.ok .rk-val { color: #10b981; }
  &.warn .rk-val { color: #f59e0b; }
}
.weak-cards-card {
  background: #fffbeb; border: 1px solid #fde68a; border-radius: 14px; padding: 16px 18px;
  .wc-head { display: flex; justify-content: space-between; align-items: center; font-weight: 700; color: #92400e; margin-bottom: 10px; flex-wrap: wrap; gap: 8px; }
  .wc-list { display: flex; flex-direction: column; gap: 8px; }
  .wc-item { display: flex; align-items: center; gap: 8px; background: #fff; padding: 8px 12px; border-radius: 8px; border: 1px solid #fef3c7; }
  .wc-front { flex: 1; font-size: 13.5px; color: #1e293b; }
}
.review-list { display: flex; flex-direction: column; gap: 12px; }
.rev-item {
  background: #fff; border-radius: 12px; border: 1px solid #e2e8f0; padding: 14px 16px;
  &.ok { border-left: 4px solid #10b981; }
  &.err { border-left: 4px solid #ef4444; }
  .rev-head { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-bottom: 8px; font-size: 13px; }
  .rev-no { font-weight: 700; color: #334155; }
  .rev-ans { margin-left: auto; color: #475569; }
  .rev-stem { font-size: 14.5px; margin-bottom: 8px; }
  .rev-analysis { background: #f8fafc; padding: 10px 12px; border-radius: 8px; font-size: 13px; color: #334155; }
}
</style>
