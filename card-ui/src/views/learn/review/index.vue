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

    <!-- 记忆算法设置与负荷模拟面板 -->
    <el-card style="margin-bottom: 14px">
      <template #header>
        <div class="card-head">
          <span>记忆算法设置与负荷模拟</span>
          <el-tag :type="fsrsSettings?.schedulerAlgorithm === 'FSRS' ? 'success' : 'info'" size="small">
            当前算法：{{ fsrsSettings?.schedulerAlgorithm === 'FSRS' ? 'FSRS-4.5' : 'SM-2' }}
          </el-tag>
        </div>
      </template>

      <el-row :gutter="20">
        <el-col :span="7">
          <div class="algo-panel">
            <div class="panel-title">调度算法切换</div>
            <el-radio-group v-model="targetAlgorithm" size="default" @change="applyAlgorithm">
              <el-radio-button label="SM2">经典 SM-2</el-radio-button>
              <el-radio-button label="FSRS">FSRS-4.5</el-radio-button>
            </el-radio-group>
            <div class="algo-meta" v-if="fsrsSettings">
              <div>已跟踪进度：<strong>{{ fsrsSettings.totalProgressCount }}</strong> 条</div>
              <div>已迁移至 FSRS：<strong>{{ fsrsSettings.migratedCardCount }}</strong> 条</div>
              <div>当前目标保留率：<strong>{{ Math.round((fsrsSettings.desiredRetention || 0.9) * 100) }}%</strong></div>
            </div>
            <div class="algo-actions">
              <el-button type="primary" size="small" :loading="algoLoading" @click="applyAlgorithm">
                {{ targetAlgorithm === 'FSRS' ? '迁移并启用 FSRS' : '切换回 SM-2' }}
              </el-button>
              <el-button size="small" :loading="calibrating" @click="handleCalibrate">个性化校准</el-button>
            </div>
            <el-alert
              v-if="calibrateResult"
              :type="calibrateResult.calibrated ? 'success' : 'info'"
              :closable="false"
              :title="calibrateResult.message"
              style="margin-top: 10px"
            >
              <template #default>
                <div class="calibrate-detail" v-if="calibrateResult">
                  样本 {{ calibrateResult.sampleCount }}/{{ calibrateResult.minRequiredSamples }} ·
                  实测保留率 {{ calibrateResult.observedRetentionPercent }}% ·
                  稳定性系数 {{ calibrateResult.stabilityScaleFactor }}
                </div>
              </template>
            </el-alert>
          </div>
        </el-col>

        <el-col :span="17">
          <div class="forecast-panel">
            <div class="panel-title forecast-head">
              <span>目标保留率模拟（80% - 95%）</span>
              <div class="retention-control">
                <el-slider
                  v-model="simulateRetention"
                  :min="0.8"
                  :max="0.95"
                  :step="0.01"
                  style="width: 220px"
                  @change="loadForecast"
                />
                <strong class="retention-value">{{ Math.round(simulateRetention * 100) }}%</strong>
                <el-button size="small" plain :loading="algoLoading" @click="applyRetention">应用为目标值</el-button>
              </div>
            </div>
            <div class="forecast-summary" v-if="forecast">
              未来 {{ forecast.forecastDays }} 天 · 跟踪卡片 {{ forecast.totalTrackedCards }} 张 ·
              日均预计复习 <strong>{{ forecast.avgDailyDue }}</strong> 张 · 模拟保留率 {{ Math.round(forecast.simulatedRetention * 100) }}%
            </div>
            <div class="forecast-chart" v-if="forecast && forecast.dailyItems.length > 0">
              <div
                v-for="item in forecast.dailyItems"
                :key="item.date"
                class="forecast-col"
                :title="`${item.date}：预计 ${item.estimatedDueCount} 张，平均保留率 ${item.expectedAvgRetentionPercent}%`"
              >
                <span class="forecast-num">{{ item.estimatedDueCount }}</span>
                <div class="forecast-track">
                  <div
                    class="forecast-bar"
                    :style="{ height: `${barHeight(item.estimatedDueCount)}%` }"
                  ></div>
                </div>
                <span class="forecast-date">{{ item.date.slice(5) }}</span>
              </div>
            </div>
            <el-empty v-else description="暂无负荷预测数据" :image-size="60" />
          </div>
        </el-col>
      </el-row>
    </el-card>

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

    <el-dialog v-model="profileVisible" title="复习上限与提醒偏好" width="460px">
      <el-form :model="profile" label-width="110px">
        <el-form-item label="每日复习上限">
          <el-input-number v-model="profile.dailyReviewCap" :min="10" :max="200" :step="5" />
        </el-form-item>
        <el-form-item label="开启复习提醒">
          <el-switch v-model="profile.reminderEnabled" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="偏好提醒时段">
          <el-input-number v-model="profile.reminderHour" :min="0" :max="23" /> <span style="margin-left: 6px">点</span>
        </el-form-item>
        <el-form-item label="邮件复习摘要">
          <el-switch v-model="profile.emailReminderEnabled" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="profileVisible = false">取消</el-button>
        <el-button type="primary" @click="saveProfile">保存设置</el-button>
      </template>
    </el-dialog>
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

const router = useRouter()
const loading = ref(false)
const rebalancing = ref(false)
const spreadDays = ref(5)
const riskFilter = ref('')
const profileVisible = ref(false)

const queue = reactive({
  totalDueCount: 0,
  dailyCap: 30,
  overloadCount: 0,
  recommendedCards: [] as any[]
})

const profile = reactive({
  dailyReviewCap: 30,
  reminderEnabled: 1,
  reminderHour: 20,
  emailReminderEnabled: 0,
  pushReminderEnabled: 1
})

// FSRS 记忆算法设置与负荷模拟
const fsrsSettings = ref<FsrsSettingsVO | null>(null)
const targetAlgorithm = ref<'SM2' | 'FSRS'>('SM2')
const simulateRetention = ref(0.9)
const forecast = ref<FsrsForecastVO | null>(null)
const calibrateResult = ref<FsrsCalibrateResultVO | null>(null)
const algoLoading = ref(false)
const calibrating = ref(false)

const maxDailyDue = computed(() => {
  const items = forecast.value?.dailyItems || []
  return items.reduce((max, item) => Math.max(max, item.estimatedDueCount || 0), 0)
})

const barHeight = (count: number) => {
  if (maxDailyDue.value <= 0 || !count) return 0
  return Math.max(4, Math.round((count / maxDailyDue.value) * 100))
}

const loadFsrsSettings = async () => {
  try {
    const res = await getFsrsSettings()
    fsrsSettings.value = res.data
    if (res.data) {
      targetAlgorithm.value = res.data.schedulerAlgorithm === 'FSRS' ? 'FSRS' : 'SM2'
      if (res.data.desiredRetention) simulateRetention.value = res.data.desiredRetention
    }
  } catch {
    fsrsSettings.value = null
  }
}

const loadForecast = async () => {
  try {
    const res = await getFsrsForecast({ days: 14, simulateRetention: simulateRetention.value })
    forecast.value = res.data
  } catch {
    forecast.value = null
  }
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
  } finally {
    algoLoading.value = false
  }
}

const applyRetention = async () => {
  if (algoLoading.value) return
  algoLoading.value = true
  try {
    await updateFsrsSettings({ desiredRetention: simulateRetention.value })
    ElMessage.success(`目标保留率已设为 ${Math.round(simulateRetention.value * 100)}%`)
    await Promise.all([loadFsrsSettings(), loadForecast()])
  } finally {
    algoLoading.value = false
  }
}

const handleCalibrate = async () => {
  if (calibrating.value) return
  calibrating.value = true
  try {
    const res = await calibrateFsrs()
    calibrateResult.value = res.data
    ElMessage.success(res.data?.message || '个性化校准完成')
    await loadForecast()
  } finally {
    calibrating.value = false
  }
}

const filteredCards = computed(() => {
  if (!riskFilter.value) return queue.recommendedCards
  return queue.recommendedCards.filter((c) => c.riskLevel === riskFilter.value)
})

const riskType = (level: string) => {
  if (level === 'HIGH') return 'danger'
  if (level === 'MEDIUM') return 'warning'
  return 'success'
}

const loadQueue = async () => {
  loading.value = true
  try {
    const res: any = await request.get('/learning/smart-review/queue')
    const data = res.data || {}
    queue.totalDueCount = data.totalDueCount || 0
    queue.dailyCap = data.dailyCap || 30
    queue.overloadCount = data.overloadCount || 0
    queue.recommendedCards = data.recommendedCards || []
  } finally {
    loading.value = false
  }
}

const loadProfile = async () => {
  const res: any = await request.get('/learning/smart-review/profile')
  if (res.data) {
    Object.assign(profile, res.data)
  }
}

const handleRebalance = async () => {
  rebalancing.value = true
  try {
    await request.post('/learning/smart-review/rebalance', { spreadDays: spreadDays.value })
    ElMessage.success(`已将超载卡片均匀分散到未来 ${spreadDays.value} 天`)
    loadQueue()
  } finally {
    rebalancing.value = false
  }
}

const saveProfile = async () => {
  await request.put('/learning/smart-review/profile', { ...profile })
  ElMessage.success('复习偏好已保存')
  profileVisible.value = false
  loadQueue()
}

const goStudy = (row: any) => {
  if (row.subjectId) {
    router.push(`/learn/study/${row.subjectId}`)
  } else {
    router.push('/learn/study')
  }
}

onMounted(() => {
  loadQueue()
  loadProfile()
  loadFsrsSettings()
  loadForecast()
})
</script>

<style scoped>
.learn-subpage {
  max-width: 1120px;
  margin: 0 auto;
  padding: 20px;
}
.subpage-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
}
.header-ops {
  display: flex;
  gap: 8px;
}
.overload-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 6px;
  flex-wrap: wrap;
}
.card-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.panel-title {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 12px;
}
.algo-panel {
  padding: 4px 0;
}
.algo-meta {
  margin-top: 14px;
  font-size: 13px;
  line-height: 1.9;
  color: #606266;
}
.algo-actions {
  display: flex;
  gap: 8px;
  margin-top: 14px;
  flex-wrap: wrap;
}
.calibrate-detail {
  font-size: 12px;
  color: #606266;
  margin-top: 4px;
}
.forecast-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}
.retention-control {
  display: flex;
  align-items: center;
  gap: 10px;
}
.retention-value {
  color: #4f63f0;
  min-width: 38px;
}
.forecast-summary {
  font-size: 12px;
  color: #606266;
  margin-bottom: 12px;
}
.forecast-chart {
  display: flex;
  align-items: flex-end;
  gap: 8px;
  height: 150px;
  padding: 8px 4px 0;
  border-bottom: 1px solid #ebeef5;
}
.forecast-col {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: flex-end;
  height: 100%;
  gap: 4px;
}
.forecast-num {
  font-size: 11px;
  color: #606266;
  line-height: 1;
}
.forecast-track {
  width: 100%;
  max-width: 28px;
  height: 100px;
  display: flex;
  align-items: flex-end;
  background: #f3f5fa;
  border-radius: 6px 6px 0 0;
  overflow: hidden;
}
.forecast-bar {
  width: 100%;
  background: linear-gradient(180deg, #4f63f0, #7456e8);
  border-radius: 6px 6px 0 0;
  transition: height 0.3s ease;
}
.forecast-date {
  font-size: 10px;
  color: #909399;
  white-space: nowrap;
}
</style>
