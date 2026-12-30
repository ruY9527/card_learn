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
            <el-button type="warning" plain :loading="checkingLinks" @click="handleCheckLinks">
              检测外链连通性
            </el-button>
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

      <el-tabs v-model="activeIssueType" @tab-change="handleTabChange">
        <el-tab-pane label="全部问题" name="" />
        <el-tab-pane :label="`乱码 (${countOf('GARBLED_TEXT')})`" name="GARBLED_TEXT" />
        <el-tab-pane :label="`LaTeX异常 (${countOf('BROKEN_LATEX')})`" name="BROKEN_LATEX" />
        <el-tab-pane :label="`挖空无效 (${countOf('INVALID_CLOZE')})`" name="INVALID_CLOZE" />
        <el-tab-pane :label="`重复卡 (${countOf('DUPLICATE_FRONT')})`" name="DUPLICATE_FRONT" />
        <el-tab-pane :label="`内容过短 (${countOf('CONTENT_TOO_SHORT')})`" name="CONTENT_TOO_SHORT" />
        <el-tab-pane :label="`未归章节 (${countOf('MISSING_CHAPTER')})`" name="MISSING_CHAPTER" />
        <el-tab-pane :label="`失效外链 (${countOf('BROKEN_RESOURCE_LINK')})`" name="BROKEN_RESOURCE_LINK" />
        <el-tab-pane label="语义重复预警" name="SEMANTIC_DUPLICATE" />
      </el-tabs>

      <!-- 语义重复预警（按科目扫描高相似度卡片对） -->
      <template v-if="activeIssueType === 'SEMANTIC_DUPLICATE'">
        <div class="semantic-toolbar">
          <span class="semantic-desc">按科目扫描语义高相似度疑似重复卡片对，辅助管理员合并冗余卡</span>
          <div class="semantic-controls">
            <span class="semantic-label">相似度阈值</span>
            <el-slider v-model="minSimilarity" :min="0.75" :max="0.99" :step="0.01" style="width: 160px" />
            <span class="semantic-value">{{ minSimilarity.toFixed(2) }}</span>
            <el-button type="primary" :loading="semanticLoading" @click="loadSemanticDuplicates">扫描语义重复</el-button>
          </div>
        </div>
        <el-table :data="semanticPairs" v-loading="semanticLoading" border>
          <el-table-column prop="sourceCardId" label="源卡ID" width="100" />
          <el-table-column prop="sourceTitle" label="源卡正面" min-width="200" show-overflow-tooltip />
          <el-table-column prop="targetCardId" label="疑似重复卡ID" width="120" />
          <el-table-column prop="targetTitle" label="重复卡正面" min-width="200" show-overflow-tooltip />
          <el-table-column label="相似度" width="100">
            <template #default="{ row }">
              <el-tag :type="row.similarity >= 0.9 ? 'danger' : 'warning'" size="small">
                {{ (row.similarity * 100).toFixed(1) }}%
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="suggestedRelation" label="建议关系" width="120" />
          <el-table-column label="操作" width="160" fixed="right">
            <template #default="{ row }">
              <el-button link type="warning" @click="handleMergePair(row)">保留源卡并合并</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-if="!semanticLoading && semanticPairs.length === 0" description="未发现超过阈值的语义重复卡片对" />
      </template>

      <!-- 健康度问题卡片列表 -->
      <template v-else>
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
      </template>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getSubjectList } from '@/api/content'
import {
  checkQualityResourceLinks,
  getQualityIssues, getQualityReport, getSemanticDuplicates, mergeDuplicateCards
} from '@/api/contentPipeline'
import type { CardPairSuggestion, CardQualityIssueVO, CardQualityReportVO } from '@/api/contentPipeline'

const subjects = ref<any[]>([])
const subjectId = ref<number | undefined>(undefined)
const report = ref<CardQualityReportVO | null>(null)
const activeIssueType = ref('')
const issues = ref<CardQualityIssueVO[]>([])
const loading = ref(false)
const pageNum = ref(1)
const pageSize = ref(20)
const total = ref(0)

// 语义重复预警
const minSimilarity = ref(0.85)
const semanticPairs = ref<CardPairSuggestion[]>([])
const semanticLoading = ref(false)
const checkingLinks = ref(false)

const handleCheckLinks = async () => {
  checkingLinks.value = true
  try {
    const res = await checkQualityResourceLinks({ subjectId: subjectId.value, maxCheck: 100 })
    const r = res.data
    ElMessage.success(
      `外链巡检完成：共检测 ${r.checkedCount} 条，正常 ${r.okCount} 条，失效 ${r.brokenCount} 条，受限 ${r.unknownCount} 条`
    )
    await reloadAll()
  } finally {
    checkingLinks.value = false
  }
}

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
  if (activeIssueType.value === 'SEMANTIC_DUPLICATE') {
    await loadSemanticDuplicates()
  }
}

const handleTabChange = () => {
  if (activeIssueType.value === 'SEMANTIC_DUPLICATE') {
    loadSemanticDuplicates()
  } else {
    loadIssues()
  }
}

const loadSemanticDuplicates = async () => {
  if (!subjectId.value) {
    ElMessage.warning('请先在右上角选择科目，再扫描语义重复卡片对')
    semanticPairs.value = []
    return
  }
  semanticLoading.value = true
  try {
    const res = await getSemanticDuplicates({
      subjectId: subjectId.value,
      minSimilarity: minSimilarity.value,
      limit: 30
    })
    semanticPairs.value = res.data || []
  } finally {
    semanticLoading.value = false
  }
}

const handleMergePair = async (row: CardPairSuggestion) => {
  await ElMessageBox.confirm(
    `将保留卡片 #${row.sourceCardId}，合并并逻辑删除疑似重复卡 #${row.targetCardId}（相似度 ${(row.similarity * 100).toFixed(1)}%），确定继续？`,
    '合并语义重复卡片',
    { type: 'warning' }
  )
  const res = await mergeDuplicateCards({ keepCardId: row.sourceCardId, removeCardIds: [row.targetCardId] })
  ElMessage.success(`已合并删除 ${res.data} 张重复卡片`)
  reloadAll()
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
.semantic-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 14px;
  padding: 12px 14px;
  background: var(--el-fill-color-lighter);
  border-radius: 8px;
}
.semantic-desc {
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
.semantic-controls {
  display: flex;
  align-items: center;
  gap: 10px;
}
.semantic-label {
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
.semantic-value {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-color-primary);
  min-width: 36px;
}
</style>
