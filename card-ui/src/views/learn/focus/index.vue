<template>
  <div class="focus-page">
    <div class="subpage-header">
      <el-button link @click="$router.push('/learn/home')">返回学习中心</el-button>
      <h2>沉浸式专注番茄钟</h2>
      <el-button @click="loadSummary">刷新统计</el-button>
    </div>

    <el-row :gutter="16">
      <el-col :span="14">
        <el-card class="timer-card">
          <div class="timer-ring">
            <div class="timer-display">{{ formattedTime }}</div>
            <div class="timer-sub">{{ running ? '专注中，保持节奏' : '准备开始一段沉浸自习' }}</div>
          </div>
          <el-form label-width="96px" class="focus-form">
            <el-form-item label="计划时长">
              <el-radio-group v-model="plannedMinutes" :disabled="running" size="small">
                <el-radio-button v-for="preset in durationPresets" :key="preset.minutes" :value="preset.minutes">
                  {{ preset.label }}
                </el-radio-button>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="完成提示音">
              <el-switch v-model="soundEnabled" active-text="开启双音提示" inactive-text="静音" />
            </el-form-item>
            <el-form-item label="绑定科目">
              <el-select v-model="subjectId" placeholder="全部科目" clearable :disabled="running" style="width: 220px">
                <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
              </el-select>
            </el-form-item>
            <el-form-item label="研友自习室">
              <el-select v-model="groupId" placeholder="不绑定自习室" clearable :disabled="running" style="width: 220px">
                <el-option v-for="g in groups" :key="g.groupId" :label="g.groupName" :value="g.groupId" />
              </el-select>
            </el-form-item>
            <el-form-item label="本轮完成卡数">
              <el-input-number v-model="completedCards" :min="0" :max="500" :disabled="!running" />
            </el-form-item>
          </el-form>
          <div class="timer-actions">
            <el-button v-if="!running" type="primary" size="large" :loading="submitting" @click="handleStart">
              开始专注
            </el-button>
            <template v-else>
              <el-button type="success" size="large" :loading="submitting" @click="handleFinish(false)">
                完成并结算
              </el-button>
              <el-button size="large" :loading="submitting" @click="handleFinish(true)">放弃本轮</el-button>
            </template>
          </div>
          <el-alert
            v-if="notice"
            :title="notice"
            type="info"
            :closable="false"
            style="margin-top: 14px"
          />
        </el-card>
      </el-col>
      <el-col :span="10">
        <el-card>
          <template #header><span>我的专注统计</span></template>
          <el-row :gutter="10">
            <el-col :span="12"><el-statistic title="累计会话" :value="summary.totalSessions" /></el-col>
            <el-col :span="12"><el-statistic title="累计分钟" :value="summary.totalMinutes" /></el-col>
            <el-col :span="12"><el-statistic title="今日分钟" :value="summary.todayMinutes" /></el-col>
            <el-col :span="12"><el-statistic title="平均分钟" :value="summary.avgMinutes" /></el-col>
          </el-row>
          <el-divider />
          <div class="award-note">
            规则：实际专注 ≥ 10 分钟且每日最多 4 次有效番茄钟可获经验奖励（每次 +20 EXP）；
            今日已获奖 <b>{{ summary.todayAwardedCount }} / {{ summary.dailyAwardLimit }}</b> 次。
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { onMounted, onUnmounted, ref, computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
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

const remainingSeconds = computed(() =>
  running.value ? Math.max(0, plannedMinutes.value * 60 - elapsedSeconds.value) : plannedMinutes.value * 60
)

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

<style scoped>
.focus-page { max-width: 1120px; margin: 0 auto; padding: 20px; }
.subpage-header { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 10px; margin-bottom: 16px; }
.timer-card { text-align: center; }
.timer-ring { padding: 24px 0 12px; }
.timer-display { font-size: 64px; font-weight: 700; color: var(--el-color-primary, #4f63f0); letter-spacing: 2px; font-variant-numeric: tabular-nums; }
.timer-sub { font-size: 13px; color: var(--el-text-color-secondary, #909399); margin-top: 6px; }
.focus-form { text-align: left; max-width: 520px; margin: 12px auto 0; }
.timer-actions { display: flex; justify-content: center; gap: 12px; margin-top: 16px; flex-wrap: wrap; }
.award-note { font-size: 13px; color: var(--el-text-color-regular, #606266); line-height: 1.8; }
@media (max-width: 768px) {
  .focus-page { padding: 12px; }
  .timer-display { font-size: 46px; }
}
</style>
