<template>
  <section class="goal-section">
    <el-card shadow="never" class="goal-card">
      <div class="goal-head">
        <span class="goal-title">今日备考目标进度</span>
        <div class="goal-links">
          <el-button link type="primary" size="small" @click="$router.push('/learn/review')">继续复习</el-button>
          <el-button link type="primary" size="small" @click="$router.push('/learn/question-bank')">去刷题库</el-button>
          <el-button
            v-if="wrongQuestionCount > 0"
            link
            type="danger"
            size="small"
            @click="$router.push({ path: '/learn/question-bank', query: { userFilter: 'WRONG' } })"
          >
            攻克错题 ({{ wrongQuestionCount }})
          </el-button>
          <el-button link type="primary" size="small" @click="$router.push('/learn/focus')">开始专注</el-button>
        </div>
      </div>
      <div class="goal-grid">
        <div class="goal-item">
          <div class="goal-label-row">
            <span>到期复习压力</span>
            <strong>{{ dueReviewCount }} 张待清</strong>
          </div>
          <el-progress :percentage="reviewPercent" :stroke-width="8" :color="reviewPercent >= 80 ? '#67c23a' : '#4f63f0'" />
        </div>
        <div class="goal-item">
          <div class="goal-label-row">
            <span>路线图今日新卡</span>
            <strong>{{ newCardCount }} 张待学</strong>
          </div>
          <el-progress :percentage="newCardPercent" :stroke-width="8" color="#e6a23c" />
        </div>
        <div class="goal-item">
          <div class="goal-label-row">
            <span>今日专注时长（目标 {{ focusGoalMin }} 分钟）</span>
            <strong>{{ todayFocusMin }} / {{ focusGoalMin }} min</strong>
          </div>
          <el-progress :percentage="focusPercent" :stroke-width="8" color="#67c23a" />
        </div>
        <div class="goal-item clickable" @click="$router.push('/learn/question-bank')">
          <div class="goal-label-row">
            <span>今日刷题（目标 {{ questionGoal }} 题）</span>
            <strong>{{ todayQuestionCount }} / {{ questionGoal }} 题 · 正确率 {{ todayQuestionAccuracy }}%</strong>
          </div>
          <el-progress :percentage="questionPercent" :stroke-width="8" color="#8b5cf6" />
        </div>
      </div>
    </el-card>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted } from 'vue'
import type { DailyBriefingVO } from '@/api/briefing'
import type { QuestionTodaySummaryVO } from '@/api/questionBank'
import { useLearnPlatformConfig } from '@/composables/useLearnPlatformConfig'

const props = defineProps<{
  briefing: DailyBriefingVO | null
  todayFocusMinutes: number
  questionSummary?: QuestionTodaySummaryVO | null
}>()

const { platformConfig, loadPlatformConfig } = useLearnPlatformConfig()

const focusGoalMin = computed(() => Math.max(10, platformConfig.value.focus?.dailyGoalMinutes || 60))
const questionGoal = 10
const dueReviewCount = computed(() => props.briefing?.todayDueReviewCount ?? 0)
const newCardCount = computed(() => props.briefing?.todayNewCardCount ?? 0)
const todayFocusMin = computed(() => props.todayFocusMinutes || 0)
const todayQuestionCount = computed(() => props.questionSummary?.todayAttemptCount ?? 0)
const todayQuestionAccuracy = computed(() => props.questionSummary?.todayAccuracyRate ?? 0)
const wrongQuestionCount = computed(() => props.questionSummary?.totalWrongCount ?? 0)

const reviewPercent = computed(() => Math.max(0, Math.min(100, Math.round((1 - Math.min(dueReviewCount.value, 50) / 50) * 100))))
const newCardPercent = computed(() => Math.max(0, Math.min(100, Math.round((1 - Math.min(newCardCount.value, 20) / 20) * 100))))
const focusPercent = computed(() => Math.max(0, Math.min(100, Math.round((todayFocusMin.value / focusGoalMin.value) * 100))))
const questionPercent = computed(() => Math.max(0, Math.min(100, Math.round((todayQuestionCount.value / questionGoal) * 100))))

onMounted(() => {
  void loadPlatformConfig()
})
</script>

<style scoped lang="scss">
.goal-section { max-width: min(1680px, 94vw); margin: 0 auto; padding: 16px 32px 0; }
.goal-card { border-radius: 16px; border: 1px solid #f0f0f0; }
.goal-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 14px; }
.goal-title { font-size: 15px; font-weight: 600; color: #1a1a2e; }
.goal-links { display: flex; gap: 12px; }
.goal-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 18px; }
.goal-item.clickable { cursor: pointer; }
.goal-label-row { display: flex; justify-content: space-between; font-size: 12px; color: #606266; margin-bottom: 8px; strong { color: #1a1a2e; } }
@media (max-width: 1100px) { .goal-grid { grid-template-columns: repeat(2, 1fr); } }
@media (max-width: 768px) { .goal-grid { grid-template-columns: 1fr; } }
</style>
