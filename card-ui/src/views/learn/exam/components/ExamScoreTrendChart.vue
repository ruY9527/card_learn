<template>
  <div v-if="points.length >= 2" class="score-trend-card">
    <div class="trend-head">
      <span>模考成绩趋势</span>
      <span class="trend-sub">共 {{ points.length }} 次已交卷记录 · 按时间正序</span>
    </div>
    <div ref="chartRef" class="trend-chart"></div>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import * as echarts from 'echarts'
import type { ExamAttemptSummaryVO } from '@/api/examGraph'

const props = defineProps<{ history: ExamAttemptSummaryVO[] }>()

interface TrendPoint {
  attemptId: number
  label: string
  title: string
  scoreRate: number
  obtainedScore: number
  totalScore: number
  submittedAt: string
}

const chartRef = ref<HTMLElement | null>(null)
let chart: echarts.ECharts | null = null

const points = computed<TrendPoint[]>(() => {
  const submitted = (props.history || []).filter(
    (a) =>
      a.status === 'SUBMITTED' &&
      a.obtainedScore != null &&
      a.totalScore != null &&
      Number(a.totalScore) > 0 &&
      Number.isFinite(Number(a.obtainedScore))
  )
  submitted.sort((a, b) => {
    const ta = a.submittedAt || a.startedAt || ''
    const tb = b.submittedAt || b.startedAt || ''
    if (ta !== tb) return ta < tb ? -1 : 1
    return a.attemptId - b.attemptId
  })
  return submitted.map((a) => {
    const total = Number(a.totalScore)
    const obtained = Number(a.obtainedScore)
    const time = a.submittedAt || a.startedAt || ''
    return {
      attemptId: a.attemptId,
      label: time.length >= 16 ? time.slice(5, 16) : time || '#' + a.attemptId,
      title: a.paperTitle || '试卷 #' + a.paperId,
      scoreRate: Math.round((obtained / total) * 1000) / 10,
      obtainedScore: obtained,
      totalScore: total,
      submittedAt: time
    }
  })
})

const renderChart = async () => {
  await nextTick()
  if (points.value.length < 2 || !chartRef.value) {
    disposeChart()
    return
  }
  if (!chart) {
    chart = echarts.init(chartRef.value)
  }
  const option: echarts.EChartsOption = {
    tooltip: {
      trigger: 'axis',
      formatter: (params: any) => {
        const list = Array.isArray(params) ? params : [params]
        const idx = list[0] && list[0].dataIndex != null ? Number(list[0].dataIndex) : 0
        const p = points.value[idx]
        if (!p) return ''
        return [
          `${p.title}`,
          `交卷时间：${p.submittedAt || '-'}`,
          `得分：${p.obtainedScore} / ${p.totalScore}`,
          `得分率：${p.scoreRate}%`
        ].join('<br/>')
      }
    },
    legend: { data: ['得分率(%)', '总分'], top: 0 },
    grid: { left: 48, right: 48, top: 36, bottom: 28 },
    xAxis: {
      type: 'category',
      data: points.value.map((p) => p.label),
      axisLabel: { fontSize: 11 }
    },
    yAxis: [
      { type: 'value', name: '得分率 %', min: 0, max: 100 },
      { type: 'value', name: '总分', min: 0 }
    ],
    series: [
      {
        name: '得分率(%)',
        type: 'line',
        smooth: true,
        symbolSize: 7,
        data: points.value.map((p) => p.scoreRate),
        itemStyle: { color: '#4F63F0' },
        lineStyle: { width: 2 }
      },
      {
        name: '总分',
        type: 'line',
        yAxisIndex: 1,
        smooth: true,
        symbolSize: 5,
        lineStyle: { type: 'dashed' },
        data: points.value.map((p) => p.totalScore),
        itemStyle: { color: '#7C8BA1' }
      }
    ]
  }
  chart.setOption(option, true)
  chart.resize()
}

const handleResize = () => {
  if (chart) chart.resize()
}

const disposeChart = () => {
  if (chart) {
    chart.dispose()
    chart = null
  }
}

onMounted(() => {
  window.addEventListener('resize', handleResize)
  renderChart()
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  disposeChart()
})

watch(() => props.history, renderChart, { deep: true })
</script>

<style scoped>
.score-trend-card {
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 10px;
  padding: 12px 14px 6px;
  margin-bottom: 14px;
}
.trend-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  font-size: 14px;
  font-weight: 600;
}
.trend-sub {
  font-size: 12px;
  font-weight: 400;
  color: var(--el-text-color-secondary);
}
.trend-chart {
  width: 100%;
  height: 230px;
}
</style>
