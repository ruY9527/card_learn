<template>
  <div class="sprint-page">
    <header class="sprint-nav">
      <div class="nav-inner">
        <div class="nav-left">
          <el-button text :icon="ArrowLeft" @click="$router.push('/learn/home')">
            返回学习中心
          </el-button>
          <h1>考前高危考点预测与速查讲义</h1>
        </div>
        <div class="nav-right">
          <el-button type="warning" plain round @click="$router.push({ path: '/learn/focus', query: { minutes: 30, mode: 'sprint' } })">
            一键 30 分钟高危突击
          </el-button>
          <el-button round :disabled="items.length === 0" @click="$router.push('/learn/sprint/print')">
            A4 打印排版
          </el-button>
          <el-button type="primary" round :disabled="items.length === 0" @click="downloadCheatSheet">
            导出 Markdown 速查表
          </el-button>
        </div>
      </div>
    </header>

    <div class="page-body">
      <div class="kpi-grid">
        <div class="kpi-tile danger">
          <span class="kpi-lbl">高危抢救考点</span>
          <span class="kpi-val">{{ summary.highRiskCount }}<small> 张</small></span>
        </div>
        <div class="kpi-tile warning">
          <span class="kpi-lbl">中危需巩固</span>
          <span class="kpi-val">{{ summary.mediumRiskCount }}<small> 张</small></span>
        </div>
        <div class="kpi-tile primary">
          <span class="kpi-lbl">本次分析总量</span>
          <span class="kpi-val">{{ summary.totalReturned }}<small> 张</small></span>
        </div>
      </div>

      <section v-loading="loading" class="panel-card">
        <div class="card-head">
          <h3>高危遗忘考点清单</h3>
          <el-tag size="small" type="info" effect="plain" round>Top 30</el-tag>
        </div>

        <div v-if="items.length === 0" class="empty-wrap">
          <el-empty description="当前暂无高危遗忘考点，继续保持当前复习节奏！" :image-size="90">
            <template #extra>
              <el-button type="primary" round @click="$router.push('/learn/study')">
                继续刷知识卡片
              </el-button>
            </template>
          </el-empty>
        </div>
        <el-table v-else :data="items" border stripe class="sprint-table">
          <el-table-column label="等级" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="row.riskLevel === 'HIGH' ? 'danger' : row.riskLevel === 'MEDIUM' ? 'warning' : 'success'" size="small" round>
                {{ row.riskLevel === 'HIGH' ? '高危' : row.riskLevel === 'MEDIUM' ? '中危' : '常规' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="riskScore" label="风险分" width="90" align="center" />
          <el-table-column prop="retrievabilityPercent" label="保留率" width="110" align="center">
            <template #default="{ row }">{{ row.retrievabilityPercent }}%</template>
          </el-table-column>
          <el-table-column prop="failStreak" label="连续不熟" width="100" align="center">
            <template #default="{ row }">{{ row.failStreak }} 次</template>
          </el-table-column>
          <el-table-column prop="frontContent" label="考点题目" min-width="260" show-overflow-tooltip />
          <el-table-column label="操作" width="110" align="center" fixed="right">
            <template #default="{ row }">
              <el-button type="primary" size="small" plain round @click="$router.push(`/learn/study/${row.subjectId}`)">
                去抢救
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { ArrowLeft } from '@element-plus/icons-vue'
import { getSprintCheatSheet, getSprintRiskReport } from '@/api/deepStudy'
import { downloadTextFile } from '@/utils/commonHelpers'

interface RiskItem {
  cardId: number
  subjectId: number
  frontContent: string
  riskScore: number
  riskLevel: string
  retrievabilityPercent: number
  failStreak: number
}

const loading = ref(false)
const items = ref<RiskItem[]>([])
const summary = reactive({ highRiskCount: 0, mediumRiskCount: 0, totalReturned: 0 })

const loadReport = async () => {
  loading.value = true
  try {
    const res = await getSprintRiskReport({ topK: 30 })
    const d = res.data
    summary.highRiskCount = d?.highRiskCount || 0
    summary.mediumRiskCount = d?.mediumRiskCount || 0
    summary.totalReturned = d?.totalReturned || 0
    items.value = d?.items || []
  } finally {
    loading.value = false
  }
}

const downloadCheatSheet = async () => {
  if (items.value.length === 0) {
    ElMessage.warning('当前暂无可导出的高危考点')
    return
  }
  const res = await getSprintCheatSheet({ topK: 30 })
  const content = (res.data || '').trim()
  if (!content) {
    ElMessage.warning('当前暂无可导出的高危考点')
    return
  }
  downloadTextFile(content, 'sprint-cheat-sheet.md')
  ElMessage.success('已导出考前速查讲义 sprint-cheat-sheet.md')
}

onMounted(loadReport)
</script>

<style scoped lang="scss">
.sprint-page {
  min-height: 100vh;
  background: var(--el-bg-color-page, #f5f7fb);
}

.sprint-nav {
  position: sticky;
  top: 0;
  z-index: 40;
  background: var(--el-bg-color, #fff);
  border-bottom: 1px solid var(--el-border-color-lighter, #e8ebf5);
}

.nav-inner {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 0 28px;
  height: 64px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.nav-left,
.nav-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.nav-left h1 {
  margin: 0;
  font-size: 19px;
  font-weight: 700;
  color: var(--el-text-color-primary, #1a1a2e);
}

.page-body {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 22px 28px 56px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.kpi-tile {
  padding: 18px 22px;
  border-radius: 16px;
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
  box-shadow: 0 4px 16px rgba(15, 23, 42, 0.04);
  display: flex;
  flex-direction: column;
  gap: 6px;

  .kpi-lbl { font-size: 12.5px; color: var(--el-text-color-secondary, #6b7280); }
  .kpi-val {
    font-size: 30px;
    font-weight: 800;
    line-height: 1.1;
    font-variant-numeric: tabular-nums;
    small { font-size: 13px; font-weight: 500; color: var(--el-text-color-secondary, #8c93a3); }
  }

  &.danger .kpi-val { color: #ef4444; }
  &.warning .kpi-val { color: #f59e0b; }
  &.primary .kpi-val { color: #4f6ef7; }
}

.panel-card {
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
  border-radius: 18px;
  padding: 20px 24px;
  box-shadow: 0 6px 24px rgba(15, 23, 42, 0.04);
}

.card-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;

  h3 {
    margin: 0;
    font-size: 15.5px;
    font-weight: 700;
    color: var(--el-text-color-primary, #1f2937);
  }
}

.empty-wrap {
  padding: 28px 0;
}

.sprint-table {
  width: 100%;
  border-radius: 8px;
  overflow: hidden;
}

@media (max-width: 768px) {
  .nav-inner, .page-body { padding-left: 12px; padding-right: 12px; }
  .kpi-grid { grid-template-columns: 1fr; }
}
</style>
