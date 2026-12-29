<template>
  <div class="heatmap-page">
    <header class="heatmap-nav">
      <div class="nav-inner">
        <div class="nav-left">
          <el-button text class="back-btn" @click="$router.push('/learn')">
            <el-icon><ArrowLeft /></el-icon>
            <span>返回</span>
          </el-button>
          <h1 class="page-title">学习天数</h1>
        </div>
      </div>
    </header>

    <section class="summary-section">
      <div class="summary-grid">
        <div class="summary-card">
          <div class="summary-value">{{ yearDays }}</div>
          <div class="summary-label">学习天数</div>
        </div>
        <div class="summary-card">
          <div class="summary-value">{{ totalCount }}</div>
          <div class="summary-label">总学习次数</div>
        </div>
        <div class="summary-card">
          <div class="summary-value">{{ maxDaily }}</div>
          <div class="summary-label">单日最高</div>
        </div>
        <div class="summary-card">
          <div class="summary-value">{{ streakDays }}</div>
          <div class="summary-label">连续天数</div>
        </div>
      </div>
    </section>

    <section class="chart-section">
      <div class="chart-container" ref="chartRef"></div>
    </section>

    <HeatmapDayDrawer
      v-model:visible="drawerVisible"
      :title="drawerTitle"
      :loading="dayLoading"
      :day-detail="dayDetail"
    />
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted, nextTick } from 'vue'
import { ArrowLeft } from '@element-plus/icons-vue'
import * as echarts from 'echarts'
import { getLearnTrend } from '@/api/content'
import { getDayLearnDetail, getUserStreak } from '@/api/learn'
import { useUserStore } from '@/store/user'
import HeatmapDayDrawer from './components/HeatmapDayDrawer.vue'

const userStore = useUserStore()
const chartRef = ref<HTMLElement | null>(null)
let chart: echarts.ECharts | null = null

const trendData = ref<{ date: string; count: number }[]>([])
const drawerVisible = ref(false)
const drawerTitle = ref('')
const dayDetail = ref<any>(null)
const dayLoading = ref(false)
const streakCount = ref(0)

const yearDays = computed(() => trendData.value.filter(d => d.count > 0).length)
const totalCount = computed(() => trendData.value.reduce((sum, d) => sum + d.count, 0))
const maxDaily = computed(() => (trendData.value.length === 0 ? 0 : Math.max(...trendData.value.map(d => d.count))))
const streakDays = computed(() => streakCount.value)

const handleResize = () => { chart?.resize() }

const getLocalDateStr = (d: Date) => {
  const year = d.getFullYear()
  const month = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

const initChart = () => {
  if (!chartRef.value) return
  chart = echarts.init(chartRef.value)

  const endDate = new Date()
  const startDate = new Date()
  startDate.setFullYear(startDate.getFullYear() - 1)
  startDate.setDate(startDate.getDate() + 1)

  const dataMap = new Map<string, number>()
  trendData.value.forEach(d => dataMap.set(d.date, d.count))

  const heatData: [string, number][] = []
  const current = new Date(startDate)
  while (current <= endDate) {
    const dateStr = getLocalDateStr(current)
    heatData.push([dateStr, dataMap.get(dateStr) || 0])
    current.setDate(current.getDate() + 1)
  }

  const maxVal = Math.max(...heatData.map(d => d[1]), 1)
  chart.setOption({
    tooltip: {
      formatter: (params: any) => {
        const [date, count] = params.data
        return `<div style="font-weight:600">${date}</div><div>${count} 次学习</div>`
      }
    },
    visualMap: {
      min: 0, max: maxVal, type: 'piecewise', orient: 'horizontal', left: 'center', bottom: 10,
      itemGap: 10, itemWidth: 14, itemHeight: 14, padding: [8, 16],
      pieces: [
        { min: 0, max: 0, label: '0', color: '#ebedf0' },
        { min: 1, max: 3, label: '1-3', color: '#9be9a8' },
        { min: 4, max: 9, label: '4-9', color: '#40c463' },
        { min: 10, max: 19, label: '10-19', color: '#30a14e' },
        { min: 20, label: '20+', color: '#216e39' }
      ],
      textStyle: { color: '#666', fontSize: 12 }
    },
    calendar: {
      range: [getLocalDateStr(startDate), getLocalDateStr(endDate)],
      cellSize: ['auto', 14], orient: 'horizontal', left: 40, right: 20, top: 35, bottom: 65,
      yearLabel: { show: false },
      monthLabel: { nameMap: 'ZH', color: '#666', fontSize: 12, margin: 8 },
      dayLabel: { nameMap: 'ZH', color: '#999', fontSize: 11, show: true, position: 'start' },
      itemStyle: { borderWidth: 3, borderColor: '#fff' },
      splitLine: { show: false }
    },
    series: [{
      type: 'heatmap', coordinateSystem: 'calendar', data: heatData,
      emphasis: { itemStyle: { borderColor: '#667eea', borderWidth: 1 } }
    }]
  })

  chart.on('click', (params: any) => {
    if (params.data && params.data[1] > 0) openDayDetail(params.data[0])
  })
}

const openDayDetail = async (date: string) => {
  drawerTitle.value = `${date} 学习详情`
  drawerVisible.value = true
  dayDetail.value = null
  dayLoading.value = true
  try {
    const res = await getDayLearnDetail(date, userStore.userInfo?.userId)
    dayDetail.value = res.data
  } catch {
    dayDetail.value = { date, totalCount: 0, masteredCount: 0, fuzzyCount: 0, againCount: 0, cards: [] }
  } finally {
    dayLoading.value = false
  }
}

onMounted(async () => {
  const userId = userStore.userInfo?.userId
  try { trendData.value = (await getLearnTrend(365, userId)).data || [] } catch { trendData.value = [] }
  try {
    if (userId) streakCount.value = (await getUserStreak(userId)).data?.currentStreak || 0
  } catch { streakCount.value = 0 }
  await nextTick()
  initChart()
  window.addEventListener('resize', handleResize)
})

onUnmounted(() => {
  chart?.dispose()
  window.removeEventListener('resize', handleResize)
})
</script>

<style scoped lang="scss">
.heatmap-page { min-height: 100vh; background: #f5f7fb; }
.heatmap-nav { background: #fff; border-bottom: 1px solid #f0f0f0; position: sticky; top: 0; z-index: 50; }
.nav-inner { max-width: min(1680px, 94vw); margin: 0 auto; padding: 0 32px; height: 64px; display: flex; align-items: center; justify-content: space-between; }
.nav-left { display: flex; align-items: center; gap: 16px; }
.back-btn { color: #666; font-size: 14px; display: flex; align-items: center; gap: 4px; &:hover { color: #667eea; } }
.page-title { font-size: 18px; font-weight: 600; color: #1a1a2e; margin: 0; }
.summary-section { max-width: 800px; margin: 0 auto; padding: 24px 32px 0; }
.summary-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; }
.summary-card {
  background: #fff; border-radius: 16px; padding: 20px; text-align: center; border: 1px solid #f0f0f0;
  .summary-value { font-size: 32px; font-weight: 800; color: #1a1a2e; line-height: 1; }
  .summary-label { font-size: 13px; color: #999; margin-top: 8px; }
}
.chart-section { max-width: 800px; margin: 0 auto; padding: 24px 32px; }
.chart-container { background: #fff; border-radius: 20px; border: 1px solid #f0f0f0; width: 100%; height: 300px; }
@media (max-width: 640px) {
  .summary-grid { grid-template-columns: repeat(2, 1fr); }
  .chart-container { height: 270px; }
}
</style>
