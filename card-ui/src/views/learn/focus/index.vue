<template>
  <div class="focus-page">
    <header class="focus-header">
      <div class="header-left">
        <el-button text :icon="ArrowLeft" class="back-btn" @click="$router.push('/learn/home')">
          返回学习中心
        </el-button>
      </div>
      <div class="header-center">
        <h2>沉浸式专注番茄钟</h2>
        <span class="status-pill" :class="{ active: running }">
          {{ running ? '专注进行中' : '准备就绪' }}
        </span>
      </div>
      <div class="header-right">
        <el-button plain round :icon="Refresh" @click="loadSummary">刷新统计</el-button>
      </div>
    </header>

    <div class="focus-grid">
      <!-- 左侧：番茄钟主卡片 -->
      <section class="timer-card">
        <!-- SVG 环形倒计时表盘 -->
        <div class="ring-wrap">
          <svg class="ring-svg" viewBox="0 0 220 220">
            <defs>
              <linearGradient id="focusRingGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                <stop offset="0%" stop-color="#4f6ef7" />
                <stop offset="100%" stop-color="#8b5cf6" />
              </linearGradient>
            </defs>
            <circle class="ring-track" cx="110" cy="110" r="96" />
            <circle
              class="ring-progress"
              :class="{ running }"
              cx="110"
              cy="110"
              r="96"
              :stroke-dasharray="ringCircumference"
              :stroke-dashoffset="ringDashOffset"
            />
          </svg>
          <div class="ring-inner">
            <div class="timer-display">{{ formattedTime }}</div>
            <div class="timer-sub">{{ running ? '专注中，保持心流节奏' : '准备开始一段沉浸自习' }}</div>
            <div v-if="running" class="timer-progress-chip">已完成 {{ progressPercent }}%</div>
          </div>
        </div>

        <!-- 时长预设胶囊 -->
        <div class="preset-row">
          <button
            v-for="preset in durationPresets"
            :key="preset.minutes"
            type="button"
            class="preset-pill"
            :class="{ active: plannedMinutes === preset.minutes }"
            :disabled="running"
            @click="plannedMinutes = preset.minutes"
          >
            {{ preset.label }}
          </button>
        </div>

        <!-- 配置项 2x2 栅格 -->
        <div class="config-grid">
          <div class="config-item">
            <label class="config-label">绑定科目</label>
            <el-select v-model="subjectId" placeholder="全部科目" clearable :disabled="running" style="width: 100%">
              <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
            </el-select>
          </div>
          <div class="config-item">
            <label class="config-label">研友自习室</label>
            <el-select v-model="groupId" placeholder="不绑定自习室" clearable :disabled="running" style="width: 100%">
              <el-option v-for="g in groups" :key="g.groupId" :label="g.groupName" :value="g.groupId" />
            </el-select>
          </div>
          <div class="config-item">
            <label class="config-label">本轮完成卡数</label>
            <el-input-number v-model="completedCards" :min="0" :max="500" :disabled="!running" style="width: 100%" />
          </div>
          <div class="config-item sound-item">
            <label class="config-label">完成提示音</label>
            <div class="sound-switch-row">
              <span class="sound-hint">{{ soundEnabled ? '开启双音提示' : '已静音' }}</span>
              <el-switch v-model="soundEnabled" />
            </div>
          </div>
        </div>

        <!-- 主操作按钮 -->
        <div class="timer-actions">
          <el-button
            v-if="!running"
            type="primary"
            size="large"
            round
            class="start-btn"
            :loading="submitting"
            @click="handleStart"
          >
            开始专注
          </el-button>
          <template v-else>
            <el-button
              type="success"
              size="large"
              round
              class="finish-btn"
              :loading="submitting"
              @click="handleFinish(false)"
            >
              完成并结算
            </el-button>
            <el-button
              size="large"
              round
              plain
              :loading="submitting"
              @click="handleFinish(true)"
            >
              放弃本轮
            </el-button>
          </template>
        </div>

        <el-alert
          v-if="notice"
          :title="notice"
          type="info"
          show-icon
          :closable="false"
          class="focus-notice"
        />
      </section>

      <!-- 右侧：统计与激励卡片 -->
      <aside class="stats-card">
        <div class="stats-header">
          <span class="stats-title">我的专注统计</span>
          <el-tag size="small" type="primary" effect="light" round>今日数据</el-tag>
        </div>

        <div class="stats-grid">
          <div class="stat-tile">
            <span class="stat-label">累计会话</span>
            <span class="stat-value">{{ summary.totalSessions }}<small> 次</small></span>
          </div>
          <div class="stat-tile accent">
            <span class="stat-label">累计分钟</span>
            <span class="stat-value">{{ summary.totalMinutes }}<small> min</small></span>
          </div>
          <div class="stat-tile success">
            <span class="stat-label">今日分钟</span>
            <span class="stat-value">{{ summary.todayMinutes }}<small> min</small></span>
          </div>
          <div class="stat-tile warning">
            <span class="stat-label">平均分钟</span>
            <span class="stat-value">{{ summary.avgMinutes }}<small> min</small></span>
          </div>
        </div>

        <!-- 每日奖励进度 -->
        <div class="reward-box">
          <div class="reward-top">
            <span class="reward-title">每日经验奖励进度</span>
            <span class="reward-count">
              <strong>{{ summary.todayAwardedCount }}</strong> / {{ summary.dailyAwardLimit }} 次
            </span>
          </div>
          <el-progress
            :percentage="rewardPercent"
            :show-text="false"
            :stroke-width="8"
            color="#4f6ef7"
          />
          <p class="award-note">
            实际专注 <strong>≥ 10 分钟</strong> 可获 <strong>+20 EXP</strong>，每日最多奖励
            <strong>{{ summary.dailyAwardLimit }}</strong> 次有效番茄钟。
          </p>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, onUnmounted, ref, computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowLeft, Refresh } from '@element-plus/icons-vue'
import { getSubjectList } from '@/api/content'
import { listStudyGroups } from '@/api/communityPlaza'
import { startFocusSession, finishFocusSession, getFocusSummary } from '@/api/focus'
import type { FocusSummaryVO } from '@/api/focus'
import {
  FOCUS_DURATION_PRESETS,
  formatCountdownSeconds,
  formatFocusDocumentTitle,
  playFocusDoneChime
} from '@/utils/focusTimer'

const durationPresets = FOCUS_DURATION_PRESETS
const soundEnabled = ref(true)
const originalTitle = typeof document !== 'undefined' ? document.title : 'Card Learn — 全学段智能闪卡学习平台'

const route = useRoute()
const subjects = ref<any[]>([])
const groups = ref<any[]>([])
const summary = ref<FocusSummaryVO>({
  totalSessions: 0, completedSessions: 0, totalMinutes: 0, todayMinutes: 0,
  todayAwardedCount: 0, awardedExpToday: 0, dailyAwardLimit: 4, avgMinutes: 0
})
const plannedMinutes = ref(25)
const subjectId = ref<number | undefined>(undefined)
const groupId = ref<number | undefined>(undefined)
const completedCards = ref(0)
const sessionId = ref<number | null>(null)
const startedAt = ref<number>(0)
const elapsedSeconds = ref(0)
const running = ref(false)
const submitting = ref(false)
const notice = ref('')
let timer: ReturnType<typeof setInterval> | null = null

const ringRadius = 96
const ringCircumference = 2 * Math.PI * ringRadius

const remainingSeconds = computed(() =>
  running.value ? Math.max(0, plannedMinutes.value * 60 - elapsedSeconds.value) : plannedMinutes.value * 60
)

const progressPercent = computed(() => {
  const totalSec = Math.max(1, plannedMinutes.value * 60)
  if (!running.value) return 0
  return Math.min(100, Math.round((elapsedSeconds.value / totalSec) * 100))
})

const ringDashOffset = computed(() => {
  const ratio = running.value ? Math.min(1, elapsedSeconds.value / Math.max(1, plannedMinutes.value * 60)) : 0
  return ringCircumference * (1 - ratio)
})

const rewardPercent = computed(() => {
  const limit = summary.value.dailyAwardLimit || 4
  return Math.min(100, Math.round(((summary.value.todayAwardedCount || 0) / limit) * 100))
})

const formattedTime = computed(() => formatCountdownSeconds(remainingSeconds.value))

watch([remainingSeconds, running], ([rem, isRun]) => {
  if (typeof document !== 'undefined') {
    document.title = formatFocusDocumentTitle(rem, isRun, originalTitle)
  }
})

const stopTick = () => {
  if (timer) { clearInterval(timer); timer = null }
}

const loadSummary = async () => {
  try { summary.value = (await getFocusSummary()).data || summary.value } catch { /* 静默 */ }
}

const handleStart = async () => {
  submitting.value = true
  notice.value = ''
  try {
    const res = await startFocusSession({
      subjectId: subjectId.value,
      groupId: groupId.value,
      mode: 'POMODORO',
      plannedMinutes: plannedMinutes.value
    })
    sessionId.value = res.data.sessionId
    startedAt.value = Date.now()
    elapsedSeconds.value = 0
    running.value = true
    stopTick()
    timer = setInterval(() => {
      elapsedSeconds.value = Math.floor((Date.now() - startedAt.value) / 1000)
    }, 1000)
    ElMessage.success('专注已开始，加油！')
  } finally {
    submitting.value = false
  }
}

const handleFinish = async (aborted: boolean) => {
  if (!sessionId.value) return
  stopTick()
  submitting.value = true
  try {
    const actualMinutes = Math.max(1, Math.round((Date.now() - startedAt.value) / 60000))
    const res = await finishFocusSession(sessionId.value, {
      actualMinutes,
      completedCards: completedCards.value,
      aborted
    })
    running.value = false
    sessionId.value = null
    notice.value = res.data.expAwarded > 0
      ? `本次专注 ${actualMinutes} 分钟，获得 +${res.data.expAwarded} EXP（今日已奖 ${res.data.todayAwardedCount}/4 次）`
      : `本次专注 ${actualMinutes} 分钟已记录（需 ≥10 分钟且每日 ≤4 次方可获经验）`
    if (!aborted && soundEnabled.value) {
      playFocusDoneChime()
    }
    ElMessage.success(aborted ? '已放弃本轮专注' : '专注完成并已结算')
    await loadSummary()
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  const qMin = Number(route.query.minutes)
  if (!Number.isNaN(qMin) && qMin >= 1 && qMin <= 180) {
    plannedMinutes.value = Math.round(qMin)
  }
  if (route.query.mode === 'sprint') {
    notice.value = `已进入「考前 ${plannedMinutes.value} 分钟高危突击」模式，点击开始专注即可计时。`
  }
  await Promise.all([
    getSubjectList().then((res) => { subjects.value = res.data || [] }).catch(() => {}),
    listStudyGroups().then((res) => { groups.value = res.data || [] }).catch(() => {}),
    loadSummary()
  ])
})

onUnmounted(() => {
  stopTick()
  if (typeof document !== 'undefined') {
    document.title = originalTitle
  }
})
</script>

<style scoped lang="scss">
.focus-page {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 24px 24px 48px;
}

.focus-header {
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  align-items: center;
  gap: 12px;
  margin-bottom: 20px;

  .header-left { justify-self: start; }
  .header-right { justify-self: end; }
  .header-center {
    display: flex;
    align-items: center;
    gap: 10px;

    h2 {
      margin: 0;
      font-size: 20px;
      font-weight: 700;
      color: var(--el-text-color-primary, #1a1a2e);
    }
  }
}

.status-pill {
  font-size: 11.5px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 999px;
  background: var(--el-fill-color-lighter, #eef2f6);
  color: var(--el-text-color-secondary, #64748b);

  &.active {
    background: rgba(16, 185, 129, 0.14);
    color: #059669;
  }
}

.focus-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(0, 0.9fr);
  gap: 20px;
  align-items: start;
}

.timer-card,
.stats-card {
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
  border-radius: 20px;
  padding: 28px;
  box-shadow: 0 8px 28px rgba(15, 23, 42, 0.05);
}

.ring-wrap {
  position: relative;
  width: 240px;
  height: 240px;
  margin: 0 auto 20px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.ring-svg {
  width: 100%;
  height: 100%;
  transform: rotate(-90deg);
}

.ring-track {
  fill: none;
  stroke: var(--el-fill-color, #eef1f7);
  stroke-width: 12;
}

.ring-progress {
  fill: none;
  stroke: url(#focusRingGrad);
  stroke-width: 12;
  stroke-linecap: round;
  transition: stroke-dashoffset 0.6s ease;
}

.ring-inner {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
}

.timer-display {
  font-size: 52px;
  font-weight: 800;
  line-height: 1;
  letter-spacing: 1px;
  font-variant-numeric: tabular-nums;
  background: linear-gradient(135deg, #4f6ef7 0%, #764ba2 100%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.timer-sub {
  font-size: 12.5px;
  color: var(--el-text-color-secondary, #6b7280);
  margin-top: 8px;
}

.timer-progress-chip {
  margin-top: 8px;
  font-size: 11px;
  font-weight: 700;
  color: #4f63f0;
  background: #eef1ff;
  padding: 2px 10px;
  border-radius: 999px;
}

.preset-row {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 8px;
  margin-bottom: 22px;
}

.preset-pill {
  padding: 7px 14px;
  border-radius: 999px;
  border: 1px solid var(--el-border-color, #e5e7eb);
  background: var(--el-fill-color-blank, #fff);
  color: var(--el-text-color-regular, #4b5563);
  font-size: 12.5px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.18s ease;

  &:hover:not(:disabled) {
    border-color: #667eea;
    color: #4f63f0;
  }

  &.active {
    background: linear-gradient(135deg, #4f6ef7 0%, #764ba2 100%);
    border-color: transparent;
    color: #fff;
    box-shadow: 0 4px 12px rgba(79, 110, 247, 0.25);
  }

  &:disabled {
    opacity: 0.6;
    cursor: not-allowed;
  }
}

.config-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 22px;
}

.config-item {
  padding: 12px 14px;
  border-radius: 12px;
  background: var(--el-fill-color-lighter, #f7f8fc);
  border: 1px solid var(--el-border-color-extra-light, #edf0f7);
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.config-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--el-text-color-secondary, #6b7280);
}

.sound-switch-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 32px;

  .sound-hint {
    font-size: 13px;
    color: var(--el-text-color-primary, #1f2937);
  }
}

.timer-actions {
  display: flex;
  justify-content: center;
  gap: 12px;
  flex-wrap: wrap;
}

.start-btn {
  min-width: 180px;
  height: 44px;
  font-size: 15px;
  font-weight: 600;
  background: linear-gradient(135deg, #4f6ef7 0%, #764ba2 100%);
  border: none;
  box-shadow: 0 6px 18px rgba(79, 110, 247, 0.3);

  &:hover {
    opacity: 0.92;
  }
}

.finish-btn {
  min-width: 160px;
  height: 44px;
  font-weight: 600;
}

.focus-notice {
  margin-top: 16px;
  border-radius: 10px;
}

.stats-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;

  .stats-title {
    font-size: 16px;
    font-weight: 700;
    color: var(--el-text-color-primary, #1a1a2e);
  }
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12px;
}

.stat-tile {
  padding: 16px;
  border-radius: 14px;
  background: var(--el-fill-color-lighter, #f7f8fc);
  border: 1px solid var(--el-border-color-extra-light, #edf0f7);
  display: flex;
  flex-direction: column;
  gap: 6px;

  .stat-label {
    font-size: 12px;
    color: var(--el-text-color-secondary, #6b7280);
  }

  .stat-value {
    font-size: 28px;
    font-weight: 800;
    color: var(--el-text-color-primary, #1a1a2e);
    font-variant-numeric: tabular-nums;
    line-height: 1.1;

    small {
      font-size: 12px;
      font-weight: 500;
      color: var(--el-text-color-secondary, #8c93a3);
    }
  }

  &.accent .stat-value { color: #4f6ef7; }
  &.success .stat-value { color: #10b981; }
  &.warning .stat-value { color: #f59e0b; }
}

.reward-box {
  margin-top: 18px;
  padding: 16px;
  border-radius: 14px;
  background: linear-gradient(135deg, rgba(79, 110, 247, 0.08) 0%, rgba(139, 92, 246, 0.06) 100%);
  border: 1px solid rgba(79, 110, 247, 0.18);
}

.reward-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 10px;
  font-size: 13px;

  .reward-title {
    font-weight: 600;
    color: var(--el-text-color-primary, #1f2937);
  }

  .reward-count {
    color: var(--el-text-color-secondary, #6b7280);
    font-variant-numeric: tabular-nums;

    strong { color: #4f6ef7; }
  }
}

.award-note {
  margin: 12px 0 0;
  font-size: 12.5px;
  color: var(--el-text-color-secondary, #64748b);
  line-height: 1.7;

  strong {
    color: var(--el-text-color-primary, #1f2937);
  }
}

@media (max-width: 860px) {
  .focus-header {
    grid-template-columns: 1fr;
    justify-items: center;

    .header-left, .header-right { justify-self: center; }
  }

  .focus-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 540px) {
  .focus-page { padding: 14px; }
  .timer-card, .stats-card { padding: 20px; }
  .config-grid { grid-template-columns: 1fr; }
  .timer-display { font-size: 44px; }
}
</style>
