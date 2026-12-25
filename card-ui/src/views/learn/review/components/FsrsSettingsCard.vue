<template>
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
          <el-radio-group
            :model-value="targetAlgorithm"
            size="default"
            @update:model-value="emit('update:targetAlgorithm', $event as 'SM2' | 'FSRS')"
            @change="emit('apply-algorithm')"
          >
            <el-radio-button label="SM2">经典 SM-2</el-radio-button>
            <el-radio-button label="FSRS">FSRS-4.5</el-radio-button>
          </el-radio-group>
          <div class="algo-meta" v-if="fsrsSettings">
            <div>已跟踪进度：<strong>{{ fsrsSettings.totalProgressCount }}</strong> 条</div>
            <div>已迁移至 FSRS：<strong>{{ fsrsSettings.migratedCardCount }}</strong> 条</div>
            <div>当前目标保留率：<strong>{{ Math.round((fsrsSettings.desiredRetention || 0.9) * 100) }}%</strong></div>
          </div>
          <div class="algo-actions">
            <el-button type="primary" size="small" :loading="algoLoading" @click="emit('apply-algorithm')">
              {{ targetAlgorithm === 'FSRS' ? '迁移并启用 FSRS' : '切换回 SM-2' }}
            </el-button>
            <el-button size="small" :loading="calibrating" @click="emit('calibrate')">个性化校准</el-button>
          </div>
          <el-alert
            v-if="calibrateResult"
            :type="calibrateResult.calibrated ? 'success' : 'info'"
            :closable="false"
            :title="calibrateResult.message"
            style="margin-top: 10px"
          >
            <template #default>
              <div class="calibrate-detail">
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
                :model-value="simulateRetention"
                :min="0.8"
                :max="0.95"
                :step="0.01"
                style="width: 220px"
                @update:model-value="emit('update:simulateRetention', $event as number)"
                @change="emit('load-forecast')"
              />
              <strong class="retention-value">{{ Math.round(simulateRetention * 100) }}%</strong>
              <el-button size="small" plain :loading="algoLoading" @click="emit('apply-retention')">应用为目标值</el-button>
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
                <div class="forecast-bar" :style="{ height: `${barHeight(item.estimatedDueCount)}%` }"></div>
              </div>
              <span class="forecast-date">{{ item.date.slice(5) }}</span>
            </div>
          </div>
          <el-empty v-else description="暂无负荷预测数据" :image-size="60" />
        </div>
      </el-col>
    </el-row>
  </el-card>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { FsrsSettingsVO, FsrsForecastVO, FsrsCalibrateResultVO } from '@/api/fsrsRoadmap'

const props = defineProps<{
  fsrsSettings: FsrsSettingsVO | null
  targetAlgorithm: 'SM2' | 'FSRS'
  simulateRetention: number
  forecast: FsrsForecastVO | null
  calibrateResult: FsrsCalibrateResultVO | null
  algoLoading: boolean
  calibrating: boolean
}>()

const emit = defineEmits<{
  (e: 'update:targetAlgorithm', value: 'SM2' | 'FSRS'): void
  (e: 'update:simulateRetention', value: number): void
  (e: 'apply-algorithm'): void
  (e: 'apply-retention'): void
  (e: 'load-forecast'): void
  (e: 'calibrate'): void
}>()

const maxDailyDue = computed(() => {
  const items = props.forecast?.dailyItems || []
  return items.reduce((max, item) => Math.max(max, item.estimatedDueCount || 0), 0)
})

const barHeight = (count: number) => {
  if (maxDailyDue.value <= 0 || !count) return 0
  return Math.max(4, Math.round((count / maxDailyDue.value) * 100))
}
</script>

<style scoped>
.card-head { display: flex; justify-content: space-between; align-items: center; }
.panel-title { font-size: 14px; font-weight: 600; color: #303133; margin-bottom: 12px; }
.algo-panel { padding: 4px 0; }
.algo-meta { margin-top: 14px; font-size: 13px; line-height: 1.9; color: #606266; }
.algo-actions { display: flex; gap: 8px; margin-top: 14px; flex-wrap: wrap; }
.calibrate-detail { font-size: 12px; color: #606266; margin-top: 4px; }
.forecast-head { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 10px; }
.retention-control { display: flex; align-items: center; gap: 10px; }
.retention-value { color: #4f63f0; min-width: 38px; }
.forecast-summary { font-size: 12px; color: #606266; margin-bottom: 12px; }
.forecast-chart { display: flex; align-items: flex-end; gap: 8px; height: 150px; padding: 8px 4px 0; border-bottom: 1px solid #ebeef5; }
.forecast-col { flex: 1; min-width: 0; display: flex; flex-direction: column; align-items: center; justify-content: flex-end; height: 100%; gap: 4px; }
.forecast-num { font-size: 11px; color: #606266; line-height: 1; }
.forecast-track { width: 100%; max-width: 28px; height: 100px; display: flex; align-items: flex-end; background: #f3f5fa; border-radius: 6px 6px 0 0; overflow: hidden; }
.forecast-bar { width: 100%; background: linear-gradient(180deg, #4f63f0, #7456e8); border-radius: 6px 6px 0 0; transition: height 0.3s ease; }
.forecast-date { font-size: 10px; color: #909399; white-space: nowrap; }
</style>
