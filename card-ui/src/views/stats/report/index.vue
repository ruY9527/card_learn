<template>
  <div class="report-dashboard">
    <!-- 顶部标题与管理筛选栏 -->
    <header class="report-toolbar">
      <div class="toolbar-left">
        <div class="title-row">
          <h2>学习报告中心</h2>
          <el-tag :type="selectedUserId ? 'primary' : 'success'" effect="light" round size="small">
            {{ scopeLabel }}
          </el-tag>
          <span v-if="report" class="period-chip">
            {{ report.periodStart }} ~ {{ report.periodEnd }}
          </span>
        </div>
        <p class="toolbar-sub">
          支持全站聚合与指定学员下钻分析，清晰区分「已学掌握率」与「题库覆盖率」口径
        </p>
      </div>

      <div class="toolbar-controls">
        <el-select
          v-model="selectedUserId"
          filterable
          clearable
          placeholder="全站汇总（可筛选学员）"
          style="width: 210px"
          @change="handleScopeOrTypeChange"
        >
          <el-option
            v-for="u in users"
            :key="u.userId"
            :label="`${u.nickname || u.username} (UID ${u.userId})`"
            :value="u.userId"
          />
        </el-select>

        <el-radio-group v-model="reportType" @change="handleScopeOrTypeChange">
          <el-radio-button value="weekly">周报</el-radio-button>
          <el-radio-button value="monthly">月报</el-radio-button>
        </el-radio-group>

        <el-select
          v-model="selectedHistoryId"
          placeholder="当前实时周期"
          style="width: 195px"
          @change="handleHistoryChange"
        >
          <el-option label="当前实时周期" :value="0" />
          <el-option
            v-for="h in historyReports"
            :key="h.reportId"
            :label="`${h.periodStart} ~ ${h.periodEnd}`"
            :value="h.reportId"
          />
        </el-select>

        <el-button plain :icon="Refresh" :loading="loading" @click="loadCurrent">刷新</el-button>
        <el-button plain :icon="Download" :disabled="!report" @click="exportMarkdown">导出 MD</el-button>
        <el-button plain :icon="Printer" :disabled="!report" @click="handlePrint">打印</el-button>
      </div>
    </header>

    <div v-if="loading && !report" class="loading-box">
      <el-icon class="is-loading" :size="30"><Loading /></el-icon>
      <span>正在聚合学习报告数据...</span>
    </div>

    <template v-else-if="report">
      <!-- 顶部 5 列 KPI 概览卡片 -->
      <section v-loading="loading" class="kpi-grid">
        <div class="kpi-card primary">
          <div class="kpi-top">
            <span class="kpi-lbl">本期学习卡片</span>
            <span v-if="report.overview.comparison?.totalCardsChange" class="delta-pill">
              环比 {{ report.overview.comparison.totalCardsChange }}
            </span>
          </div>
          <div class="kpi-val">{{ report.overview.totalCards }}<small> 张</small></div>
          <div class="kpi-sub">本周期内产生学习/复习记录的卡片数</div>
        </div>

        <div class="kpi-card success">
          <div class="kpi-top">
            <span class="kpi-lbl">本期新掌握</span>
            <span v-if="report.overview.comparison?.newMasteredChange" class="delta-pill">
              环比 {{ report.overview.comparison.newMasteredChange }}
            </span>
          </div>
          <div class="kpi-val">{{ report.overview.newMastered }}<small> 张</small></div>
          <div class="kpi-sub">达到已掌握状态的卡片增量</div>
        </div>

        <div class="kpi-card danger">
          <div class="kpi-top">
            <span class="kpi-lbl">本期遗忘</span>
            <span v-if="report.overview.comparison?.forgottenChange" class="delta-pill">
              环比 {{ report.overview.comparison.forgottenChange }}
            </span>
          </div>
          <div class="kpi-val">{{ report.overview.forgotten }}<small> 张</small></div>
          <div class="kpi-sub">回落到待重新巩固状态的卡片</div>
        </div>

        <div class="kpi-card warning">
          <div class="kpi-top">
            <span class="kpi-lbl">连续学习天数</span>
            <span class="delta-pill">周频次 {{ report.learningHabits?.studyFrequency ?? 0 }} 天/周</span>
          </div>
          <div class="kpi-val">{{ report.overview.streakDays }}<small> 天</small></div>
          <div class="kpi-sub">持续打卡稳定性指标</div>
        </div>

        <div class="kpi-card accent">
          <div class="kpi-top">
            <span class="kpi-lbl">预估学习时长</span>
            <span class="delta-pill">日均 {{ report.learningHabits?.avgDailyDuration ?? 0 }} min</span>
          </div>
          <div class="kpi-val">{{ report.overview.studyDuration ?? 0 }}<small> min</small></div>
          <div class="kpi-sub">高峰时段：{{ report.learningHabits?.peakHour || '无数据' }}</div>
        </div>

        <div class="kpi-card primary">
          <div class="kpi-top">
            <span class="kpi-lbl">本期题库刷题</span>
            <span class="delta-pill">正确率 {{ report.overview.questionAccuracy ?? 0 }}%</span>
          </div>
          <div class="kpi-val">{{ report.overview.questionAttempts ?? 0 }}<small> 题</small></div>
          <div class="kpi-sub">已纳入预估学习时长统计</div>
        </div>
      </section>

      <!-- 中段双栏：掌握率每日趋势 ECharts + 学习习惯时段分布 -->
      <section class="mid-grid">
        <el-card shadow="never" class="panel-card">
          <template #header>
            <div class="panel-head">
              <div>
                <span class="panel-title">已学卡片掌握率趋势</span>
                <span class="panel-note">口径：已掌握数 ÷ 已学卡片总数</span>
              </div>
              <div v-if="report.masteryTrend" class="trend-badges">
                <span class="t-badge">期初 <strong>{{ report.masteryTrend.startRate }}%</strong></span>
                <span class="t-arrow">→</span>
                <span class="t-badge end">期末 <strong>{{ report.masteryTrend.endRate }}%</strong></span>
                <el-tag
                  size="small"
                  round
                  :type="report.masteryTrend.changeRate >= 0 ? 'success' : 'danger'"
                >
                  {{ report.masteryTrend.changeRate >= 0 ? '+' : '' }}{{ report.masteryTrend.changeRate }}%
                </el-tag>
              </div>
            </div>
          </template>
          <div ref="trendChartRef" class="trend-chart" />
        </el-card>

        <el-card shadow="never" class="panel-card">
          <template #header>
            <div class="panel-head">
              <span class="panel-title">学习习惯与时段分布</span>
              <span class="panel-note">最活跃日：{{ report.learningHabits?.mostActiveDay || '无数据' }}</span>
            </div>
          </template>

          <div v-if="report.learningHabits" class="habits-body">
            <div class="habit-slots">
              <div class="habit-slot">
                <div class="slot-head">
                  <span>上午 (06:00 - 12:00)</span>
                  <strong>{{ report.learningHabits.morning }}%</strong>
                </div>
                <el-progress :percentage="report.learningHabits.morning" :show-text="false" :stroke-width="10" color="#f59e0b" />
              </div>
              <div class="habit-slot">
                <div class="slot-head">
                  <span>下午 (12:00 - 18:00)</span>
                  <strong>{{ report.learningHabits.afternoon }}%</strong>
                </div>
                <el-progress :percentage="report.learningHabits.afternoon" :show-text="false" :stroke-width="10" color="#4f6ef7" />
              </div>
              <div class="habit-slot">
                <div class="slot-head">
                  <span>晚上 (18:00 - 06:00)</span>
                  <strong>{{ report.learningHabits.evening }}%</strong>
                </div>
                <el-progress :percentage="report.learningHabits.evening" :show-text="false" :stroke-width="10" color="#8b5cf6" />
              </div>
            </div>

            <div class="habit-meta-grid">
              <div class="meta-tile">
                <span>高峰时段</span>
                <strong>{{ report.learningHabits.peakHour || '无数据' }}</strong>
              </div>
              <div class="meta-tile">
                <span>最活跃日</span>
                <strong>{{ report.learningHabits.mostActiveDay || '无数据' }}</strong>
              </div>
              <div class="meta-tile">
                <span>日均学习</span>
                <strong>{{ report.learningHabits.avgDailyDuration }} 分钟</strong>
              </div>
            </div>
          </div>
          <el-empty v-else description="暂无时段数据" :image-size="64" />
        </el-card>
      </section>

      <!-- 下段双栏：科目学习进度 + 改进建议与薄弱点预警 -->
      <section class="bottom-grid">
        <el-card shadow="never" class="panel-card">
          <template #header>
            <div class="panel-head">
              <div>
                <span class="panel-title">科目进度明细</span>
                <span class="panel-note">已学科目 {{ startedSubjectCount }} / 全部 {{ allSubjects.length }}</span>
              </div>
              <el-radio-group v-model="subjectScope" size="small">
                <el-radio-button value="started">已学科目 ({{ startedSubjectCount }})</el-radio-button>
                <el-radio-button value="all">全部科目 ({{ allSubjects.length }})</el-radio-button>
              </el-radio-group>
            </div>
          </template>

          <el-table v-if="displayedSubjects.length > 0" :data="displayedSubjects" stripe size="small">
            <el-table-column label="科目 / 方向" min-width="170">
              <template #default="{ row }">
                <div class="subject-cell">
                  <span class="subj-name">{{ row.subjectName }}</span>
                  <span v-if="row.majorName" class="subj-major">{{ row.majorName }}</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="已学 / 总卡" width="105" align="center">
              <template #default="{ row }">
                <strong>{{ row.studied ?? row.mastered }}</strong> / {{ row.totalCards }}
              </template>
            </el-table-column>
            <el-table-column prop="mastered" label="已掌握" width="76" align="center" />
            <el-table-column label="已学掌握率" min-width="150">
              <template #default="{ row }">
                <el-progress
                  v-if="(row.studied ?? row.mastered) > 0"
                  :percentage="row.learnedMasteryRate ?? row.masteryRate"
                  :color="(row.learnedMasteryRate ?? row.masteryRate) < 40 ? '#ef4444' : '#10b981'"
                  :stroke-width="8"
                />
                <span v-else class="muted-text">未开始</span>
              </template>
            </el-table-column>
            <el-table-column label="题库覆盖率" width="110" align="center">
              <template #default="{ row }">
                <span class="coverage-val">{{ row.masteryRate }}%</span>
              </template>
            </el-table-column>
          </el-table>
          <el-empty v-else description="当前筛选条件下暂无科目记录，可切换「全部科目」查看" :image-size="68" />
        </el-card>

        <div class="right-stack">
          <!-- 改进建议（已去噪，仅针对已学科目与真实薄弱点） -->
          <el-card shadow="never" class="panel-card">
            <template #header>
              <div class="panel-head">
                <span class="panel-title">智能改进建议</span>
                <el-tag size="small" type="info" effect="plain" round>已过滤未学跨专业科目</el-tag>
              </div>
            </template>

            <el-timeline v-if="report.suggestions?.length" class="suggestion-timeline">
              <el-timeline-item
                v-for="(s, idx) in report.suggestions"
                :key="idx"
                :type="s.priority === 'high' ? 'danger' : s.priority === 'medium' ? 'warning' : 'success'"
                :hollow="s.priority !== 'high'"
              >
                <div class="suggestion-row">
                  <span>{{ s.content }}</span>
                  <el-tag
                    v-if="s.priority === 'high'"
                    type="danger"
                    size="small"
                    effect="light"
                    round
                  >重点关注</el-tag>
                  <el-tag
                    v-else-if="s.priority === 'medium'"
                    type="warning"
                    size="small"
                    effect="light"
                    round
                  >建议提升</el-tag>
                </div>
              </el-timeline-item>
            </el-timeline>
            <el-empty v-else description="当前学习状态良好，暂无风险建议" :image-size="60" />
          </el-card>

          <!-- 薄弱点预警 -->
          <el-card shadow="never" class="panel-card">
            <template #header>
              <div class="panel-head">
                <span class="panel-title">高频薄弱点预警</span>
                <el-tag size="small" :type="report.weakPoints?.length ? 'danger' : 'success'" effect="light" round>
                  {{ report.weakPoints?.length || 0 }} 张
                </el-tag>
              </div>
            </template>

            <el-table v-if="report.weakPoints?.length" :data="report.weakPoints" stripe size="small" max-height="260">
              <el-table-column prop="subjectName" label="科目" width="110" show-overflow-tooltip />
              <el-table-column prop="frontContent" label="卡片内容" min-width="160" show-overflow-tooltip />
              <el-table-column label="错次" width="76" align="center">
                <template #default="{ row }">
                  <el-tag :type="row.errorCount >= 3 ? 'danger' : 'warning'" size="small" round>
                    {{ row.errorCount }}次
                  </el-tag>
                </template>
              </el-table-column>
            </el-table>
            <el-empty v-else description="本周期暂无高频错题薄弱点" :image-size="60" />
          </el-card>
        </div>
      </section>
    </template>

    <el-empty v-else description="暂无报告数据" />
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue'
import * as echarts from 'echarts'
import { ElMessage } from 'element-plus'
import { Loading, Refresh, Download, Printer } from '@element-plus/icons-vue'
import {
  getCurrentReport,
  getHistoryReports,
  getReportById,
  type ReportDetail,
  type ReportListItem
} from '@/api/report'
import { getUserList } from '@/api/content'
import type { SysUser } from '@/api/types'
import { downloadTextFile } from '@/utils/commonHelpers'

const users = ref<SysUser[]>([])
const selectedUserId = ref<number | undefined>(undefined)
const reportType = ref<'weekly' | 'monthly'>('weekly')
const selectedHistoryId = ref<number>(0)
const historyReports = ref<ReportListItem[]>([])
const subjectScope = ref<'started' | 'all'>('started')

const loading = ref(false)
const report = ref<ReportDetail | null>(null)
const trendChartRef = ref<HTMLElement | null>(null)
let trendChart: echarts.ECharts | null = null

const scopeLabel = computed(() => {
  if (!selectedUserId.value) return '全站汇总视图'
  const hit = users.value.find((u) => u.userId === selectedUserId.value)
  return hit ? `学员：${hit.nickname || hit.username} (UID ${hit.userId})` : `学员 UID ${selectedUserId.value}`
})

const allSubjects = computed(() => report.value?.subjectAnalysis || [])
const startedSubjectCount = computed(() =>
  allSubjects.value.filter((s) => (s.studied ?? s.mastered ?? 0) > 0).length
)
const displayedSubjects = computed(() => {
  if (subjectScope.value === 'all') return allSubjects.value
  return allSubjects.value.filter((s) => (s.studied ?? s.mastered ?? 0) > 0)
})

const renderTrendChart = async () => {
  await nextTick()
  if (!trendChartRef.value || !report.value?.masteryTrend) return
  if (!trendChart) {
    trendChart = echarts.init(trendChartRef.value)
  }
  const points = report.value.masteryTrend.trendData || []
  const dates = points.map((p) => (p.date && p.date.length >= 10 ? p.date.slice(5) : p.date))
  const rates = points.map((p) => p.rate ?? 0)

  trendChart.setOption({
    tooltip: {
      trigger: 'axis',
      formatter: (params: any) => {
        const p = Array.isArray(params) ? params[0] : params
        return p ? `${p.axisValue}<br/>已学掌握率：<strong>${p.value}%</strong>` : ''
      }
    },
    grid: { left: 42, right: 20, top: 20, bottom: 28 },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: dates,
      axisLine: { lineStyle: { color: '#dcdfe6' } },
      axisLabel: { color: '#64748b', fontSize: 12 }
    },
    yAxis: {
      type: 'value',
      min: 0,
      max: 100,
      axisLabel: { color: '#64748b', formatter: '{value}%' },
      splitLine: { lineStyle: { type: 'dashed', color: '#ebeef5' } }
    },
    series: [
      {
        name: '已学掌握率',
        type: 'line',
        smooth: true,
        symbol: 'circle',
        symbolSize: 7,
        data: rates,
        lineStyle: { width: 3, color: '#4f6ef7' },
        itemStyle: { color: '#4f6ef7' },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(79, 110, 247, 0.28)' },
            { offset: 1, color: 'rgba(79, 110, 247, 0.02)' }
          ])
        }
      }
    ]
  })
}

const loadHistoryList = async () => {
  try {
    const res = await getHistoryReports(reportType.value, 1, 12, selectedUserId.value)
    historyReports.value = res.data?.records || []
  } catch {
    historyReports.value = []
  }
}

const loadCurrent = async () => {
  loading.value = true
  try {
    let res
    if (selectedHistoryId.value && selectedHistoryId.value > 0) {
      res = await getReportById(selectedHistoryId.value, selectedUserId.value)
    } else {
      res = await getCurrentReport(reportType.value, selectedUserId.value)
    }
    report.value = res.data || null
    if (startedSubjectCount.value === 0) {
      subjectScope.value = 'all'
    } else {
      subjectScope.value = 'started'
    }
    await renderTrendChart()
  } catch {
    ElMessage.error('加载学习报告失败')
  } finally {
    loading.value = false
  }
}

const handleScopeOrTypeChange = async () => {
  selectedHistoryId.value = 0
  await Promise.all([loadHistoryList(), loadCurrent()])
}

const handleHistoryChange = () => {
  void loadCurrent()
}

const exportMarkdown = () => {
  if (!report.value) return
  const r = report.value
  const lines: string[] = [
    `# ${r.reportType === 'weekly' ? '学习周报' : '学习月报'}（${scopeLabel.value}）`,
    '',
    `- 统计周期：${r.periodStart} ~ ${r.periodEnd}`,
    `- 本期学习卡片：${r.overview.totalCards} 张`,
    `- 本期新掌握：${r.overview.newMastered} 张`,
    `- 本期遗忘：${r.overview.forgotten} 张`,
    `- 连续学习天数：${r.overview.streakDays} 天`,
    `- 预估学习时长：${r.overview.studyDuration ?? 0} 分钟`,
    `- 本期题库刷题：${r.overview.questionAttempts ?? 0} 题（正确率 ${r.overview.questionAccuracy ?? 0}%）`,
    ''
  ]
  if (r.masteryTrend) {
    lines.push(`## 已学卡片掌握率趋势`)
    lines.push(`- 期初：${r.masteryTrend.startRate}% → 期末：${r.masteryTrend.endRate}%（变化 ${r.masteryTrend.changeRate >= 0 ? '+' : ''}${r.masteryTrend.changeRate}%）`, '')
  }
  if (allSubjects.value.length > 0) {
    lines.push(`## 科目进度明细`)
    lines.push('| 科目 | 方向 | 已学/总卡 | 已掌握 | 已学掌握率 | 题库覆盖率 |')
    lines.push('| :--- | :--- | :---: | :---: | :---: | :---: |')
    for (const s of allSubjects.value) {
      const studied = s.studied ?? s.mastered
      const learnedRate = studied > 0 ? `${s.learnedMasteryRate ?? s.masteryRate}%` : '未开始'
      lines.push(`| ${s.subjectName} | ${s.majorName || '-'} | ${studied}/${s.totalCards} | ${s.mastered} | ${learnedRate} | ${s.masteryRate}% |`)
    }
    lines.push('')
  }
  if (r.suggestions?.length) {
    lines.push(`## 智能改进建议`)
    r.suggestions.forEach((s) => lines.push(`- [${s.priority}] ${s.content}`))
  }
  downloadTextFile(
    lines.join('\n'),
    `learning-report-${r.reportType}-${r.periodStart}.md`,
    'text/markdown;charset=utf-8'
  )
  ElMessage.success('已导出 Markdown 学习报告')
}

const handlePrint = () => {
  window.print()
}

const handleResize = () => {
  trendChart?.resize()
}

onMounted(async () => {
  window.addEventListener('resize', handleResize)
  try {
    users.value = (await getUserList()) || []
  } catch {
    users.value = []
  }
  await Promise.all([loadHistoryList(), loadCurrent()])
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  trendChart?.dispose()
})
</script>

<style scoped lang="scss">
.report-dashboard {
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding: 4px 0 24px;
}

.report-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  flex-wrap: wrap;
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #ebeef5);
  border-radius: 14px;
  padding: 18px 22px;
}

.title-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;

  h2 {
    margin: 0;
    font-size: 20px;
    font-weight: 700;
    color: var(--el-text-color-primary, #1f2937);
  }
}

.period-chip {
  font-size: 12.5px;
  color: var(--el-text-color-secondary, #64748b);
  background: var(--el-fill-color-lighter, #f1f5f9);
  padding: 3px 10px;
  border-radius: 999px;
}

.toolbar-sub {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--el-text-color-secondary, #909399);
}

.toolbar-controls {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.loading-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  padding: 80px 0;
  color: var(--el-text-color-secondary, #909399);
}

/* 顶部 5 列 KPI */
.kpi-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 14px;
}

.kpi-card {
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #ebeef5);
  border-radius: 14px;
  padding: 16px 18px;
  display: flex;
  flex-direction: column;
  gap: 6px;

  .kpi-top {
    display: flex;
    justify-content: space-between;
    align-items: center;
    gap: 6px;
  }

  .kpi-lbl {
    font-size: 12.5px;
    font-weight: 600;
    color: var(--el-text-color-secondary, #64748b);
  }

  .delta-pill {
    font-size: 11px;
    padding: 2px 7px;
    border-radius: 999px;
    background: var(--el-fill-color-lighter, #f1f5f9);
    color: var(--el-text-color-secondary, #64748b);
    white-space: nowrap;
  }

  .kpi-val {
    font-size: 28px;
    font-weight: 800;
    line-height: 1.15;
    font-variant-numeric: tabular-nums;
    color: var(--el-text-color-primary, #1f2937);

    small {
      font-size: 12px;
      font-weight: 500;
      color: var(--el-text-color-secondary, #94a3b8);
    }
  }

  .kpi-sub {
    font-size: 11.5px;
    color: var(--el-text-color-secondary, #94a3b8);
  }

  &.primary .kpi-val { color: #4f6ef7; }
  &.success .kpi-val { color: #10b981; }
  &.danger .kpi-val { color: #ef4444; }
  &.warning .kpi-val { color: #f59e0b; }
  &.accent .kpi-val { color: #8b5cf6; }
}

/* 中段与下段双栏 */
.mid-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.45fr) minmax(0, 1fr);
  gap: 18px;
}

.bottom-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(0, 1fr);
  gap: 18px;
  align-items: start;
}

.right-stack {
  display: flex;
  flex-direction: column;
  gap: 18px;
  min-width: 0;
}

.panel-card {
  border-radius: 14px;
}

.panel-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.panel-title {
  font-size: 15px;
  font-weight: 700;
  color: var(--el-text-color-primary, #1f2937);
}

.panel-note {
  margin-left: 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary, #94a3b8);
}

.trend-badges {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;

  .t-badge {
    color: var(--el-text-color-secondary, #64748b);

    strong {
      color: var(--el-text-color-primary, #1f2937);
    }

    &.end strong {
      color: #4f6ef7;
    }
  }

  .t-arrow {
    color: #94a3b8;
  }
}

.trend-chart {
  height: 250px;
  width: 100%;
}

.habits-body {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.habit-slots {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.habit-slot {
  .slot-head {
    display: flex;
    justify-content: space-between;
    font-size: 13px;
    margin-bottom: 6px;
    color: var(--el-text-color-regular, #475569);

    strong {
      color: var(--el-text-color-primary, #1f2937);
    }
  }
}

.habit-meta-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--el-border-color-lighter, #ebeef5);
}

.meta-tile {
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--el-fill-color-lighter, #f8fafc);
  display: flex;
  flex-direction: column;
  gap: 4px;

  span {
    font-size: 11.5px;
    color: var(--el-text-color-secondary, #94a3b8);
  }

  strong {
    font-size: 14px;
    color: var(--el-text-color-primary, #1f2937);
  }
}

.subject-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;

  .subj-name {
    font-weight: 600;
    color: var(--el-text-color-primary, #1f2937);
  }

  .subj-major {
    font-size: 11.5px;
    color: var(--el-text-color-secondary, #94a3b8);
  }
}

.muted-text {
  font-size: 12px;
  color: var(--el-text-color-placeholder, #94a3b8);
}

.coverage-val {
  font-weight: 600;
  color: var(--el-text-color-regular, #475569);
  font-variant-numeric: tabular-nums;
}

.suggestion-timeline {
  padding-left: 4px;
}

.suggestion-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
  font-size: 13.5px;
  line-height: 1.5;
}

@media (max-width: 1200px) {
  .kpi-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .mid-grid,
  .bottom-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 720px) {
  .kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media print {
  .toolbar-controls {
    display: none;
  }
}
</style>
