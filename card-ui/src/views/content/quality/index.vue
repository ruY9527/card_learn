<template>
  <div class="quality-page">
    <el-card>
      <template #header>
        <div class="header-row">
          <span>存量题库健康度巡检</span>
          <div class="header-actions">
            <el-select v-model="subjectId" clearable placeholder="全部科目" style="width: 180px" @change="reloadAll">
              <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
            </el-select>
            <el-button type="primary" @click="reloadAll">重新扫描</el-button>
          </div>
        </div>
      </template>

      <el-row :gutter="16" v-if="report" style="margin-bottom: 16px">
        <el-col :span="6">
          <el-statistic title="健康度综合评分" :value="report.healthScore" suffix="/ 100" />
        </el-col>
        <el-col :span="6">
          <el-statistic title="扫描卡片总数" :value="report.totalCards" />
        </el-col>
        <el-col :span="6">
          <el-statistic title="健康卡片数" :value="report.healthyCards" />
        </el-col>
        <el-col :span="6">
          <el-statistic title="重复正面告警" :value="report.issueCounts?.DUPLICATE_FRONT || 0" />
        </el-col>
      </el-row>

      <el-tabs v-model="activeIssueType" @tab-change="loadIssues">
        <el-tab-pane label="全部问题" name="" />
        <el-tab-pane :label="`乱码 (${countOf('GARBLED_TEXT')})`" name="GARBLED_TEXT" />
        <el-tab-pane :label="`LaTeX异常 (${countOf('BROKEN_LATEX')})`" name="BROKEN_LATEX" />
        <el-tab-pane :label="`挖空无效 (${countOf('INVALID_CLOZE')})`" name="INVALID_CLOZE" />
        <el-tab-pane :label="`重复卡 (${countOf('DUPLICATE_FRONT')})`" name="DUPLICATE_FRONT" />
        <el-tab-pane :label="`内容过短 (${countOf('CONTENT_TOO_SHORT')})`" name="CONTENT_TOO_SHORT" />
        <el-tab-pane :label="`未归章节 (${countOf('MISSING_CHAPTER')})`" name="MISSING_CHAPTER" />
      </el-tabs>

      <el-table :data="issues" v-loading="loading" border>
        <el-table-column prop="cardId" label="卡片ID" width="90" />
        <el-table-column prop="subjectName" label="科目" width="120" />
        <el-table-column prop="cardType" label="题型" width="80" />
        <el-table-column prop="frontContent" label="正面内容" min-width="240" show-overflow-tooltip />
        <el-table-column prop="issueType" label="问题类型" width="160" />
        <el-table-column prop="issueDetail" label="诊断说明" min-width="200" show-overflow-tooltip />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.issueType === 'DUPLICATE_FRONT' && row.duplicateCardIds && row.duplicateCardIds.length > 1"
              link
              type="warning"
              @click="handleMerge(row)"
            >
              保留此卡并合并
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          :total="total"
          layout="total, prev, pager, next"
          @current-change="loadIssues"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getSubjectList } from '@/api/content'
import { getQualityIssues, getQualityReport, mergeDuplicateCards } from '@/api/contentPipeline'
import type { CardQualityIssueVO, CardQualityReportVO } from '@/api/contentPipeline'

const subjects = ref<any[]>([])
const subjectId = ref<number | undefined>(undefined)
const report = ref<CardQualityReportVO | null>(null)
const activeIssueType = ref('')
const issues = ref<CardQualityIssueVO[]>([])
const loading = ref(false)
const pageNum = ref(1)
const pageSize = ref(20)
const total = ref(0)

const countOf = (type: string) => report.value?.issueCounts?.[type] || 0

const loadReport = async () => {
  const res = await getQualityReport(subjectId.value)
  report.value = res.data
}

const loadIssues = async () => {
  loading.value = true
  try {
    const res = await getQualityIssues({
      subjectId: subjectId.value,
      issueType: activeIssueType.value || undefined,
      pageNum: pageNum.value,
      pageSize: pageSize.value
    })
    issues.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

const reloadAll = async () => {
  pageNum.value = 1
  await Promise.all([loadReport(), loadIssues()])
}

const handleMerge = async (row: CardQualityIssueVO) => {
  const removeIds = (row.duplicateCardIds || []).filter((id) => id !== row.cardId)
  if (removeIds.length === 0) return
  await ElMessageBox.confirm(
    `将保留卡片 #${row.cardId}，并把冗余卡片 [${removeIds.join(', ')}] 的标签合并后逻辑删除，确定继续？`,
    '合并重复卡片',
    { type: 'warning' }
  )
  const res = await mergeDuplicateCards({ keepCardId: row.cardId, removeCardIds: removeIds })
  ElMessage.success(`已合并删除 ${res.data} 张重复卡片`)
  reloadAll()
}

onMounted(async () => {
  const res = await getSubjectList()
  subjects.value = res.data || []
  reloadAll()
})
</script>

<style scoped>
.header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.header-actions {
  display: flex;
  gap: 8px;
}
.pager {
  margin-top: 14px;
  display: flex;
  justify-content: flex-end;
}
</style>
