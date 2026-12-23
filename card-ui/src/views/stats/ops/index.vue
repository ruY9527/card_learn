<template>
  <div class="ops-overview">
    <div class="ops-header">
      <div>
        <h2>v3.0 运营可观测总览</h2>
        <p class="ops-sub">活跃、算法采纳、AI 运行健康与审核积压一屏掌握</p>
      </div>
      <div class="ops-header-right">
        <span class="ops-generated" v-if="overview">更新于 {{ overview.generatedAt }}</span>
        <el-button type="primary" size="small" :loading="loading" @click="loadOverview">刷新</el-button>
      </div>
    </div>

    <el-alert v-if="errorMessage" type="error" :closable="false" :title="errorMessage" style="margin-bottom: 14px" />

    <el-row :gutter="16" v-if="overview">
      <el-col :span="6">
        <el-card shadow="hover">
          <div class="ops-metric"><span class="ops-metric-label">今日活跃 DAU</span><span class="ops-metric-value">{{ overview.active.dau }}</span></div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover">
          <div class="ops-metric"><span class="ops-metric-label">今日刷卡数</span><span class="ops-metric-value">{{ overview.active.todaySwipeCount }}</span></div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover">
          <div class="ops-metric"><span class="ops-metric-label">今日番茄钟</span><span class="ops-metric-value">{{ overview.active.todayFocusCount }}</span></div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover">
          <div class="ops-metric"><span class="ops-metric-label">近 7 天 AI 调用</span><span class="ops-metric-value">{{ overview.ai.last7DaysCalls }}</span></div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" v-if="overview" style="margin-top: 16px">
      <el-col :span="8">
        <el-card shadow="hover">
          <template #header><span>SM-2 vs FSRS 采纳占比</span></template>
          <div ref="algoChartRef" class="ops-chart"></div>
          <div class="ops-footnote">
            已个性化校准用户 {{ overview.algorithm.calibratedUsers }} 人
          </div>
        </el-card>
      </el-col>
      <el-col :span="16">
        <el-card shadow="hover">
          <template #header><span>近 7 天 AI 调用与失败/降级</span></template>
          <div ref="aiChartRef" class="ops-chart"></div>
          <div class="ops-footnote">
            累计 Token {{ overview.ai.last7DaysTokens }} · 失败/降级 {{ overview.ai.last7DaysFailedOrDegraded }} 次（{{ overview.ai.failureDegradeRatePercent }}%）
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="hover" v-if="overview" style="margin-top: 16px">
      <template #header><span>社区待办积压（合计 {{ overview.backlog.totalPending }} 项）</span></template>
      <el-row :gutter="16">
        <el-col :span="8">
          <div class="ops-backlog">
            <span>待审卡片草稿</span>
            <strong>{{ overview.backlog.pendingCardDrafts }}</strong>
            <el-button link type="primary" @click="$router.push('/admin/pipeline')">去审核</el-button>
          </div>
        </el-col>
        <el-col :span="8">
          <div class="ops-backlog">
            <span>待审图谱边</span>
            <strong>{{ overview.backlog.pendingGraphEdges }}</strong>
            <el-button link type="primary" @click="$router.push('/admin/contribution')">去审核</el-button>
          </div>
        </el-col>
        <el-col :span="8">
          <div class="ops-backlog">
            <span>待处理反馈</span>
            <strong>{{ overview.backlog.pendingFeedback }}</strong>
            <el-button link type="primary" @click="$router.push('/admin/contribution')">去处理</el-button>
          </div>
        </el-col>
      </el-row>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, onUnmounted, ref } from 'vue'
import * as echarts from 'echarts'
import { ElMessage } from 'element-plus'
import { getOpsOverview, type OpsOverviewVO } from '@/api/ops'

const loading = ref(false)
const errorMessage = ref('')
const overview = ref<OpsOverviewVO | null>(null)
const algoChartRef = ref<HTMLElement | null>(null)
const aiChartRef = ref<HTMLElement | null>(null)
let algoChart: echarts.ECharts | null = null
let aiChart: echarts.ECharts | null = null

const renderCharts = async () => {
  if (!overview.value) return
  await nextTick()
  if (algoChartRef.value) {
    algoChart = echarts.init(algoChartRef.value)
    algoChart.setOption({
      tooltip: { trigger: 'item' },
      legend: { bottom: 0 },
      series: [{
        type: 'pie',
        radius: ['42%', '68%'],
        data: [
          { name: 'SM-2', value: overview.value.algorithm.sm2Users },
          { name: 'FSRS-4.5', value: overview.value.algorithm.fsrsUsers }
        ]
      }]
    })
  }
  if (aiChartRef.value) {
    aiChart = echarts.init(aiChartRef.value)
    const daily = overview.value.ai.dailyUsage
    aiChart.setOption({
      tooltip: { trigger: 'axis' },
      legend: { data: ['调用次数', '失败/降级'], bottom: 0 },
      xAxis: { type: 'category', data: daily.map((d) => d.date) },
      yAxis: { type: 'value' },
      series: [
        { name: '调用次数', type: 'bar', data: daily.map((d) => d.callCount) },
        { name: '失败/降级', type: 'line', data: daily.map((d) => d.failedCount), smooth: true }
      ]
    })
  }
}

const handleResize = () => {
  algoChart?.resize()
  aiChart?.resize()
}

const loadOverview = async () => {
  loading.value = true
  errorMessage.value = ''
  try {
    overview.value = (await getOpsOverview()).data
    algoChart?.dispose()
    aiChart?.dispose()
    algoChart = null
    aiChart = null
    await renderCharts()
  } catch {
    errorMessage.value = '运营总览加载失败，请确认管理员权限后重试'
    ElMessage.error(errorMessage.value)
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  loadOverview()
  window.addEventListener('resize', handleResize)
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  algoChart?.dispose()
  aiChart?.dispose()
})
</script>

<style scoped>
.ops-overview { padding: 4px 0; }
.ops-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
.ops-header h2 { margin: 0; font-size: 20px; }
.ops-sub { margin: 4px 0 0; font-size: 13px; color: #909399; }
.ops-header-right { display: flex; align-items: center; gap: 12px; }
.ops-generated { font-size: 12px; color: #909399; }
.ops-metric { display: flex; flex-direction: column; gap: 6px; }
.ops-metric-label { font-size: 13px; color: #909399; }
.ops-metric-value { font-size: 28px; font-weight: 700; color: #303133; }
.ops-chart { height: 260px; }
.ops-footnote { font-size: 12px; color: #909399; margin-top: 8px; }
.ops-backlog { display: flex; align-items: center; gap: 10px; font-size: 14px; color: #606266; }
.ops-backlog strong { font-size: 20px; color: #303133; }
</style>
