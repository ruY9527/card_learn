<template>
  <div class="sprint-page">
    <div class="subpage-header">
      <el-button link @click="$router.push('/learn/home')">返回学习中心</el-button>
      <h2>考前高危考点预测与速查讲义</h2>
      <div class="header-ops">
        <el-button type="warning" plain @click="$router.push({ path: '/learn/focus', query: { minutes: 30, mode: 'sprint' } })">
          一键 30 分钟高危突击
        </el-button>
        <el-button :disabled="items.length === 0" @click="$router.push('/learn/sprint/print')">A4 打印排版</el-button>
        <el-button type="primary" :disabled="items.length === 0" @click="downloadCheatSheet">导出 Markdown 速查表</el-button>
      </div>
    </div>

    <el-row :gutter="16" style="margin-bottom: 16px">
      <el-col :span="8"><el-statistic title="高危抢救考点" :value="summary.highRiskCount" suffix="张" /></el-col>
      <el-col :span="8"><el-statistic title="中危需巩固" :value="summary.mediumRiskCount" suffix="张" /></el-col>
      <el-col :span="8"><el-statistic title="本次分析总量" :value="summary.totalReturned" suffix="张" /></el-col>
    </el-row>

    <el-card v-loading="loading">
      <el-empty v-if="items.length === 0" description="当前暂无高危遗忘考点，继续保持复习节奏！" />
      <el-table v-else :data="items" border>
        <el-table-column label="等级" width="90">
          <template #default="{ row }">
            <el-tag :type="row.riskLevel === 'HIGH' ? 'danger' : row.riskLevel === 'MEDIUM' ? 'warning' : 'success'" size="small">
              {{ row.riskLevel }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="riskScore" label="风险分" width="80" />
        <el-table-column prop="retrievabilityPercent" label="保留率(%)" width="100" />
        <el-table-column prop="failStreak" label="连续不熟" width="90" />
        <el-table-column prop="frontContent" label="考点题目" min-width="240" show-overflow-tooltip />
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-button link type="primary" @click="$router.push(`/learn/study/${row.subjectId}`)">去抢救</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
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

<style scoped>
.sprint-page { padding: 4px 0; }
.subpage-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; }
</style>
