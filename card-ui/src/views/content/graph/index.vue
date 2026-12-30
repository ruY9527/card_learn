<template>
  <div class="graph-admin-page">
    <div class="page-head">
      <div>
        <h2>知识图谱与语义关联管理</h2>
        <p class="page-sub">维护卡片之间的前置依赖、易混对比与相似关联边，支持语义自动推荐审核与全库向量索引重建</p>
      </div>
      <div class="head-actions">
        <el-button type="primary" :disabled="!subjectId" @click="openAddEdge">新增关联边</el-button>
        <el-button type="warning" plain :loading="rebuilding" @click="handleRebuild(subjectId)">
          重建当前科目向量索引
        </el-button>
        <el-button plain :loading="rebuilding" @click="handleRebuild(undefined)">重建全库索引</el-button>
      </div>
    </div>

    <el-card shadow="never" style="margin-bottom: 16px">
      <el-form inline>
        <el-form-item label="选择科目">
          <el-select v-model="subjectId" placeholder="请选择科目" style="width: 220px" @change="loadGraphAndSuggestions">
            <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
          </el-select>
        </el-form-item>
        <el-form-item label="边类型">
          <el-select v-model="edgeTypeFilter" clearable placeholder="全部类型" style="width: 150px" @change="loadGraph">
            <el-option label="前置依赖 (PREREQUISITE)" value="PREREQUISITE" />
            <el-option label="易混对比 (CONFUSABLE)" value="CONFUSABLE" />
            <el-option label="关联扩展 (RELATED)" value="RELATED" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" plain :loading="loading" @click="loadGraphAndSuggestions">查询图谱</el-button>
        </el-form-item>
      </el-form>

      <el-row :gutter="16" class="kpi-row">
        <el-col :span="6">
          <div class="kpi-tile"><span>图谱节点数</span><strong>{{ graph.nodes.length }}</strong></div>
        </el-col>
        <el-col :span="6">
          <div class="kpi-tile"><span>现有关联边</span><strong>{{ graph.edges.length }}</strong></div>
        </el-col>
        <el-col :span="6">
          <div class="kpi-tile"><span>前置依赖 / 易混对比</span><strong>{{ prerequisiteCount }} / {{ confusableCount }}</strong></div>
        </el-col>
        <el-col :span="6">
          <div class="kpi-tile"><span>待审核语义推荐</span><strong>{{ suggestions.length }}</strong></div>
        </el-col>
      </el-row>
    </el-card>

    <el-card shadow="never">
      <el-tabs v-model="activeTab">
        <el-tab-pane :label="`现有关联边 (${graph.edges.length})`" name="edges">
          <el-table :data="graph.edges" v-loading="loading" border stripe size="small">
            <el-table-column prop="edgeId" label="边ID" width="80" />
            <el-table-column label="源卡片" min-width="200" show-overflow-tooltip>
              <template #default="{ row }">#{{ row.sourceCardId }} · {{ nodeTitleOf(row.sourceCardId) }}</template>
            </el-table-column>
            <el-table-column label="关系类型" width="130" align="center">
              <template #default="{ row }">
                <el-tag :type="edgeTagType(row.edgeType)" size="small">{{ edgeTypeLabel(row.edgeType) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="目标卡片" min-width="200" show-overflow-tooltip>
              <template #default="{ row }">#{{ row.targetCardId }} · {{ nodeTitleOf(row.targetCardId) }}</template>
            </el-table-column>
            <el-table-column prop="weight" label="权重" width="80" align="center" />
            <el-table-column prop="reason" label="关联说明" min-width="180" show-overflow-tooltip />
            <el-table-column label="操作" width="90" align="center" fixed="right">
              <template #default="{ row }">
                <el-button link type="danger" @click="handleDeleteEdge(row.edgeId)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane :label="`语义推荐潜在关联边 (${suggestions.length})`" name="suggest">
          <el-table :data="suggestions" v-loading="suggestLoading" border stripe size="small">
            <el-table-column label="源卡片" min-width="200" show-overflow-tooltip>
              <template #default="{ row }">#{{ row.sourceCardId }} · {{ row.sourceTitle || nodeTitleOf(row.sourceCardId) }}</template>
            </el-table-column>
            <el-table-column label="目标卡片" min-width="200" show-overflow-tooltip>
              <template #default="{ row }">#{{ row.targetCardId }} · {{ row.targetTitle || nodeTitleOf(row.targetCardId) }}</template>
            </el-table-column>
            <el-table-column label="相似度" width="100" align="center">
              <template #default="{ row }">{{ Math.round((row.similarity || 0) * 100) }}%</template>
            </el-table-column>
            <el-table-column label="一键采纳" width="240" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="adoptSuggestion(row, 'PREREQUISITE')">采纳为前置</el-button>
                <el-button link type="warning" @click="adoptSuggestion(row, 'CONFUSABLE')">采纳为易混</el-button>
                <el-button link type="success" @click="adoptSuggestion(row, 'RELATED')">采纳为关联</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- 新增关联边弹窗 -->
    <el-dialog v-model="addDialogVisible" title="新增知识关联边" width="540px">
      <el-form :model="edgeForm" label-width="96px">
        <el-form-item label="源卡片 ID" required>
          <el-select v-model="edgeForm.sourceCardId" filterable placeholder="选择或输入源卡片" style="width: 100%">
            <el-option v-for="c in subjectCards" :key="c.cardId" :label="`#${c.cardId} ${c.frontContent}`" :value="c.cardId" />
          </el-select>
        </el-form-item>
        <el-form-item label="目标卡片 ID" required>
          <el-select v-model="edgeForm.targetCardId" filterable placeholder="选择或输入目标卡片" style="width: 100%">
            <el-option v-for="c in subjectCards" :key="c.cardId" :label="`#${c.cardId} ${c.frontContent}`" :value="c.cardId" />
          </el-select>
        </el-form-item>
        <el-form-item label="关系类型" required>
          <el-select v-model="edgeForm.edgeType" style="width: 100%">
            <el-option label="前置依赖 (PREREQUISITE)" value="PREREQUISITE" />
            <el-option label="易混对比 (CONFUSABLE)" value="CONFUSABLE" />
            <el-option label="关联扩展 (RELATED)" value="RELATED" />
          </el-select>
        </el-form-item>
        <el-form-item label="关联权重">
          <el-slider v-model="edgeForm.weight" :min="0.1" :max="1" :step="0.05" show-input />
        </el-form-item>
        <el-form-item label="关联原因">
          <el-input v-model="edgeForm.reason" placeholder="例如：理解进程调度前需先掌握进程状态转换" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingEdge" @click="submitEdge">保存关联边</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getSubjectList, getCardPage } from '@/api/content'
import { getSubjectKnowledgeGraph, type KnowledgeGraphVO } from '@/api/examGraph'
import {
  adminAddKnowledgeEdge,
  adminDeleteKnowledgeEdge,
  adminSuggestKnowledgeEdges,
  adminRebuildGraphEmbeddings,
  type CardPairSuggestionVO
} from '@/api/adminGovernance'

const subjects = ref<any[]>([])
const subjectId = ref<number | undefined>(undefined)
const edgeTypeFilter = ref<string | undefined>(undefined)
const activeTab = ref('edges')
const loading = ref(false)
const suggestLoading = ref(false)
const rebuilding = ref(false)

const graph = ref<KnowledgeGraphVO>({ nodes: [], edges: [] })
const suggestions = ref<CardPairSuggestionVO[]>([])
const subjectCards = ref<any[]>([])

const addDialogVisible = ref(false)
const savingEdge = ref(false)
const edgeForm = reactive({
  sourceCardId: undefined as number | undefined,
  targetCardId: undefined as number | undefined,
  edgeType: 'PREREQUISITE',
  weight: 0.8,
  reason: ''
})

const prerequisiteCount = computed(() => graph.value.edges.filter((e) => e.edgeType === 'PREREQUISITE').length)
const confusableCount = computed(() => graph.value.edges.filter((e) => e.edgeType === 'CONFUSABLE').length)

const nodeTitleOf = (cardId: number) => {
  const n = graph.value.nodes.find((item) => item.cardId === cardId)
  if (n?.title) return n.title
  const c = subjectCards.value.find((item) => item.cardId === cardId)
  return c?.frontContent || `卡片#${cardId}`
}

const edgeTypeLabel = (t?: string) => {
  if (t === 'PREREQUISITE') return '前置依赖'
  if (t === 'CONFUSABLE') return '易混对比'
  return '关联扩展'
}

const edgeTagType = (t?: string) => {
  if (t === 'PREREQUISITE') return 'primary'
  if (t === 'CONFUSABLE') return 'warning'
  return 'success'
}

const loadGraph = async () => {
  if (!subjectId.value) return
  loading.value = true
  try {
    const res = await getSubjectKnowledgeGraph(subjectId.value, {
      edgeType: edgeTypeFilter.value,
      maxNodes: 100
    })
    graph.value = res.data || { nodes: [], edges: [] }
  } finally {
    loading.value = false
  }
}

const loadSuggestions = async () => {
  if (!subjectId.value) return
  suggestLoading.value = true
  try {
    const res = await adminSuggestKnowledgeEdges(subjectId.value, 0.35, 30)
    suggestions.value = res.data || []
  } catch {
    suggestions.value = []
  } finally {
    suggestLoading.value = false
  }
}

const loadSubjectCards = async () => {
  if (!subjectId.value) return
  try {
    const res = await getCardPage({ subjectId: subjectId.value, pageNum: 1, pageSize: 200 })
    subjectCards.value = res.data?.records || []
  } catch {
    subjectCards.value = []
  }
}

const loadGraphAndSuggestions = async () => {
  await Promise.all([loadGraph(), loadSuggestions(), loadSubjectCards()])
}

const openAddEdge = () => {
  edgeForm.sourceCardId = undefined
  edgeForm.targetCardId = undefined
  edgeForm.edgeType = 'PREREQUISITE'
  edgeForm.weight = 0.8
  edgeForm.reason = ''
  addDialogVisible.value = true
}

const submitEdge = async () => {
  if (!edgeForm.sourceCardId || !edgeForm.targetCardId) {
    ElMessage.warning('请选择源卡片与目标卡片')
    return
  }
  if (edgeForm.sourceCardId === edgeForm.targetCardId) {
    ElMessage.warning('源卡片与目标卡片不能相同')
    return
  }
  savingEdge.value = true
  try {
    await adminAddKnowledgeEdge({
      sourceCardId: edgeForm.sourceCardId,
      targetCardId: edgeForm.targetCardId,
      edgeType: edgeForm.edgeType,
      weight: edgeForm.weight,
      reason: edgeForm.reason || undefined
    })
    ElMessage.success('关联边已添加')
    addDialogVisible.value = false
    await loadGraph()
  } finally {
    savingEdge.value = false
  }
}

const handleDeleteEdge = async (edgeId: number) => {
  await ElMessageBox.confirm('确认删除该条知识关联边？', '删除确认', { type: 'warning' })
  await adminDeleteKnowledgeEdge(edgeId)
  ElMessage.success('已删除关联边')
  await loadGraph()
}

const adoptSuggestion = async (row: CardPairSuggestionVO, edgeType: string) => {
  await adminAddKnowledgeEdge({
    sourceCardId: row.sourceCardId,
    targetCardId: row.targetCardId,
    edgeType,
    weight: Number((row.similarity || 0.7).toFixed(2)),
    reason: `语义相似度 ${Math.round((row.similarity || 0) * 100)}%（后台一键采纳）`
  })
  ElMessage.success('已采纳为知识图谱关联边')
  suggestions.value = suggestions.value.filter(
    (s) => !(s.sourceCardId === row.sourceCardId && s.targetCardId === row.targetCardId)
  )
  await loadGraph()
}

const handleRebuild = async (targetSubjectId?: number) => {
  rebuilding.value = true
  try {
    const res = await adminRebuildGraphEmbeddings(targetSubjectId)
    const count = res.data?.processedCount ?? res.data?.rebuiltCount ?? ''
    ElMessage.success(`语义向量索引重建完成${count !== '' ? `（处理 ${count} 张卡片）` : ''}`)
    if (subjectId.value) {
      await loadSuggestions()
    }
  } finally {
    rebuilding.value = false
  }
}

onMounted(async () => {
  const res = await getSubjectList()
  subjects.value = res.data || []
  if (subjects.value.length > 0) {
    subjectId.value = subjects.value[0].subjectId
    await loadGraphAndSuggestions()
  }
})
</script>

<style scoped lang="scss">
.graph-admin-page {
  padding: 4px 0;
}

.page-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 16px;

  h2 {
    margin: 0;
    font-size: 20px;
  }

  .page-sub {
    margin: 4px 0 0;
    font-size: 13px;
    color: var(--el-text-color-secondary, #909399);
  }
}

.head-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.kpi-row {
  margin-top: 8px;
}

.kpi-tile {
  padding: 12px 16px;
  border-radius: 10px;
  background: var(--el-fill-color-lighter, #f5f7fb);
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 13px;
  color: var(--el-text-color-secondary, #606266);

  strong {
    font-size: 20px;
    color: var(--el-text-color-primary, #303133);
  }
}
</style>
