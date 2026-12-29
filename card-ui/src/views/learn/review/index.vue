<template>
  <div class="learn-subpage">
    <div class="subpage-header">
      <el-button link @click="$router.push('/learn/home')">返回学习中心</el-button>
      <h2>智能复习计划</h2>
      <div class="header-ops">
        <el-button @click="profileVisible = true">复习与提醒设置</el-button>
        <el-button type="primary" @click="loadQueue">刷新队列</el-button>
      </div>
    </div>

    <el-alert
      v-if="queue.overloadCount > 0"
      type="warning"
      :closable="false"
      style="margin-bottom: 14px"
      :title="`当前共有 ${queue.totalDueCount} 张到期卡，超出每日上限(${queue.dailyCap}张) ${queue.overloadCount} 张`"
    >
      <template #default>
        <div class="overload-bar">
          <span>建议保留今日高危卡片，将低风险超载卡片均匀分散到未来几天，减轻背诵焦虑。</span>
          <el-select v-model="spreadDays" size="small" style="width: 110px">
            <el-option label="分散 3 天" :value="3" />
            <el-option label="分散 5 天" :value="5" />
            <el-option label="分散 7 天" :value="7" />
          </el-select>
          <el-button size="small" type="warning" :loading="rebalancing" @click="handleRebalance">一键顺延分散</el-button>
        </div>
      </template>
    </el-alert>

    <el-row :gutter="14" style="margin-bottom: 14px">
      <el-col :span="8"><el-card><el-statistic title="总到期卡片" :value="queue.totalDueCount" /></el-card></el-col>
      <el-col :span="8"><el-card><el-statistic title="今日推荐队列" :value="queue.recommendedCards.length" /></el-card></el-col>
      <el-col :span="8"><el-card><el-statistic title="每日复习上限" :value="queue.dailyCap" /></el-card></el-col>
    </el-row>

    <FsrsSettingsCard
      v-model:target-algorithm="targetAlgorithm"
      v-model:simulate-retention="simulateRetention"
      :fsrs-settings="fsrsSettings"
      :forecast="forecast"
      :calibrate-result="calibrateResult"
      :algo-loading="algoLoading"
      :calibrating="calibrating"
      @apply-algorithm="applyAlgorithm"
      @apply-retention="applyRetention"
      @load-forecast="loadForecast"
      @calibrate="handleCalibrate"
    />

    <el-card>
      <template #header>
        <div class="card-head">
          <span>今日高优复习队列（按遗忘风险综合排序）</span>
          <el-radio-group v-model="riskFilter" size="small">
            <el-radio-button label="">全部</el-radio-button>
            <el-radio-button label="HIGH">高危</el-radio-button>
            <el-radio-button label="MEDIUM">中危</el-radio-button>
            <el-radio-button label="LOW">常规</el-radio-button>
          </el-radio-group>
        </div>
      </template>

      <el-table :data="filteredCards" v-loading="loading" border>
        <el-table-column prop="cardId" label="ID" width="80" />
        <el-table-column prop="subjectName" label="科目" width="130" />
        <el-table-column prop="frontContent" label="知识点问题" min-width="260" show-overflow-tooltip />
        <el-table-column label="风险等级" width="110">
          <template #default="{ row }">
            <el-tag :type="riskType(row.riskLevel)" size="small">{{ row.riskLevel || 'LOW' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="priorityScore" label="优先级分" width="100" />
        <el-table-column label="操作" width="120">
          <template #default="{ row }">
            <el-button link type="primary" @click="goStudy(row)">立即复习</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <ReviewProfileDialog v-model:visible="profileVisible" :profile="profile" @save="saveProfile" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '@/api/request'
import {
  getFsrsSettings, updateFsrsSettings, migrateToFsrs, getFsrsForecast, calibrateFsrs
} from '@/api/fsrsRoadmap'
import type { FsrsSettingsVO, FsrsForecastVO, FsrsCalibrateResultVO } from '@/api/fsrsRoadmap'
import FsrsSettingsCard from './components/FsrsSettingsCard.vue'
import ReviewProfileDialog from './components/ReviewProfileDialog.vue'
import type { ReviewProfileForm } from './components/ReviewProfileDialog.vue'

const router = useRouter()
const loading = ref(false)
const rebalancing = ref(false)
const spreadDays = ref(5)
const riskFilter = ref('')
const profileVisible = ref(false)

const queue = reactive({ totalDueCount: 0, dailyCap: 30, overloadCount: 0, recommendedCards: [] as any[] })
const profile = reactive<ReviewProfileForm>({
  dailyReviewCap: 30, reminderEnabled: 1, reminderHour: 20, emailReminderEnabled: 0, pushReminderEnabled: 1
})

const fsrsSettings = ref<FsrsSettingsVO | null>(null)
const targetAlgorithm = ref<'SM2' | 'FSRS'>('SM2')
const simulateRetention = ref(0.9)
const forecast = ref<FsrsForecastVO | null>(null)
const calibrateResult = ref<FsrsCalibrateResultVO | null>(null)
const algoLoading = ref(false)
const calibrating = ref(false)

const loadFsrsSettings = async () => {
  try {
    const res = await getFsrsSettings()
    fsrsSettings.value = res.data
    if (res.data) {
      targetAlgorithm.value = res.data.schedulerAlgorithm === 'FSRS' ? 'FSRS' : 'SM2'
      if (res.data.desiredRetention) simulateRetention.value = res.data.desiredRetention
    }
  } catch { fsrsSettings.value = null }
}

const loadForecast = async () => {
  try { forecast.value = (await getFsrsForecast({ days: 14, simulateRetention: simulateRetention.value })).data }
  catch { forecast.value = null }
}

const applyAlgorithm = async () => {
  if (algoLoading.value) return
  algoLoading.value = true
  try {
    if (targetAlgorithm.value === 'FSRS') {
      const res = await migrateToFsrs(simulateRetention.value)
      ElMessage.success(`已迁移 ${res.data?.migratedCount ?? 0} 条进度并启用 FSRS-4.5`)
    } else {
      await updateFsrsSettings({ schedulerAlgorithm: 'SM2' })
      ElMessage.success('已切换回经典 SM-2 算法')
    }
    await Promise.all([loadFsrsSettings(), loadForecast()])
  } finally { algoLoading.value = false }
}

const applyRetention = async () => {
  if (algoLoading.value) return
  algoLoading.value = true
  try {
    await updateFsrsSettings({ desiredRetention: simulateRetention.value })
    ElMessage.success(`目标保留率已设为 ${Math.round(simulateRetention.value * 100)}%`)
    await Promise.all([loadFsrsSettings(), loadForecast()])
  } finally { algoLoading.value = false }
}

const handleCalibrate = async () => {
  if (calibrating.value) return
  calibrating.value = true
  try {
    const res = await calibrateFsrs()
    calibrateResult.value = res.data
    ElMessage.success(res.data?.message || '个性化校准完成')
    await loadForecast()
  } finally { calibrating.value = false }
}

const filteredCards = computed(() =>
  !riskFilter.value ? queue.recommendedCards : queue.recommendedCards.filter((c) => c.riskLevel === riskFilter.value)
)
const riskType = (level: string) => (level === 'HIGH' ? 'danger' : level === 'MEDIUM' ? 'warning' : 'success')

const loadQueue = async () => {
  loading.value = true
  try {
    const data = ((await request.get('/learning/smart-review/queue')) as any).data || {}
    queue.totalDueCount = data.totalDueCount || 0
    queue.dailyCap = data.dailyCap || 30
    queue.overloadCount = data.overloadCount || 0
    queue.recommendedCards = data.recommendedCards || []
  } finally { loading.value = false }
}
const loadProfile = async () => {
  const res: any = await request.get('/learning/smart-review/profile')
  if (res.data) Object.assign(profile, res.data)
}
const handleRebalance = async () => {
  rebalancing.value = true
  try {
    await request.post('/learning/smart-review/rebalance', { spreadDays: spreadDays.value })
    ElMessage.success(`已将超载卡片均匀分散到未来 ${spreadDays.value} 天`)
    loadQueue()
  } finally { rebalancing.value = false }
}
const saveProfile = async () => {
  await request.put('/learning/smart-review/profile', { ...profile })
  ElMessage.success('复习偏好已保存')
  profileVisible.value = false
  loadQueue()
}
const goStudy = (row: any) => router.push(row.subjectId ? `/learn/study/${row.subjectId}` : '/learn/study')

onMounted(() => { loadQueue(); loadProfile(); loadFsrsSettings(); loadForecast() })
</script>

<style scoped>
.learn-subpage { max-width: min(1680px, 94vw); margin: 0 auto; padding: 20px; }
.subpage-header { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px; margin-bottom: 16px; }
.header-ops { display: flex; gap: 8px; flex-wrap: wrap; }
.overload-bar { display: flex; align-items: center; gap: 10px; margin-top: 6px; flex-wrap: wrap; }
.card-head { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px; }
@media (max-width: 768px) {
  .learn-subpage { padding: 12px; }
}
</style>
