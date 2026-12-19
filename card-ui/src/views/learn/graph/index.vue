<template>
  <div class="graph-page">
    <div class="subpage-header">
      <el-button link @click="$router.push('/learn/home')">返回学习中心</el-button>
      <h2>知识关联图谱</h2>
      <div class="header-ops">
        <el-input-number v-model="subjectId" :min="1" size="small" style="width: 120px; margin-right: 8px" />
        <el-select v-model="edgeType" clearable placeholder="关系类型" size="small" style="width: 130px; margin-right: 8px">
          <el-option label="前置依赖" value="PREREQUISITE" />
          <el-option label="易混对比" value="CONFUSABLE" />
          <el-option label="相关考点" value="RELATED" />
        </el-select>
        <el-button type="primary" size="small" @click="loadGraph">加载图谱</el-button>
      </div>
    </div>

    <el-row :gutter="16">
      <el-col :span="14">
        <el-card v-loading="loading">
          <template #header>
            <span>知识点节点（{{ graph.nodes.length }} 个节点 / {{ graph.edges.length }} 条关系）</span>
          </template>
          <el-empty v-if="graph.nodes.length === 0" description="暂无知识图谱节点，请切换科目ID重试" />
          <div v-else class="node-grid">
            <div
              v-for="node in graph.nodes"
              :key="node.cardId"
              class="graph-node"
              :class="nodeStatusClass(node.masteryStatus)"
              @click="selectNode(node.cardId)"
            >
              <div class="node-title">{{ node.title }}</div>
              <div class="node-meta">
                <span>#{{ node.cardId }}</span>
                <span>{{ statusLabel(node.masteryStatus) }}</span>
              </div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="10">
        <el-card style="margin-bottom: 16px">
          <template #header><span>关联关系边</span></template>
          <el-table :data="graph.edges" size="small" border max-height="260">
            <el-table-column prop="sourceCardId" label="起点" width="80" />
            <el-table-column prop="targetCardId" label="终点" width="80" />
            <el-table-column prop="edgeType" label="类型" width="120" />
            <el-table-column prop="reason" label="说明" show-overflow-tooltip />
          </el-table>
        </el-card>
        <el-card>
          <template #header>
            <span>语义相似卡片 {{ selectedCardId ? `(#${selectedCardId})` : '' }}</span>
          </template>
          <el-empty v-if="!selectedCardId" description="点击左侧节点查看语义相似推荐" :image-size="60" />
          <el-table v-else :data="similars" size="small" border>
            <el-table-column prop="frontContent" label="题目" min-width="180" show-overflow-tooltip />
            <el-table-column prop="similarity" label="相似度" width="80" />
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { findSimilarCards, getSubjectKnowledgeGraph, type KnowledgeGraphVO, type SimilarCardVO } from '@/api/examGraph'

const loading = ref(false)
const subjectId = ref<number>(1)
const edgeType = ref<string>('')
const selectedCardId = ref<number | null>(null)
const graph = ref<KnowledgeGraphVO>({ nodes: [], edges: [] })
const similars = ref<SimilarCardVO[]>([])

const loadGraph = async () => {
  loading.value = true
  try {
    const res = await getSubjectKnowledgeGraph(subjectId.value, {
      edgeType: edgeType.value || undefined,
      maxNodes: 50
    })
    graph.value = res.data || { nodes: [], edges: [] }
  } finally {
    loading.value = false
  }
}

const selectNode = async (cardId: number) => {
  selectedCardId.value = cardId
  const res = await findSimilarCards(cardId, 5)
  similars.value = res.data || []
}

const statusLabel = (s: number) => {
  if (s === 2) return '掌握'
  if (s === 1) return '模糊'
  if (s === 0) return '不熟'
  return '未学'
}

const nodeStatusClass = (s: number) => {
  if (s === 2) return 'status-mastered'
  if (s === 1) return 'status-fuzzy'
  if (s === 0) return 'status-weak'
  return 'status-new'
}

onMounted(loadGraph)
</script>

<style scoped>
.graph-page { padding: 4px 0; }
.subpage-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; }
.node-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(180px, 1fr)); gap: 10px; }
.graph-node { border: 1px solid var(--el-border-color); border-radius: 8px; padding: 10px; cursor: pointer; transition: transform .15s; }
.graph-node:hover { transform: translateY(-2px); border-color: var(--el-color-primary); }
.node-title { font-size: 13px; font-weight: 500; margin-bottom: 6px; }
.node-meta { display: flex; justify-content: space-between; font-size: 12px; color: var(--el-text-color-secondary); }
.status-mastered { border-left: 4px solid #16a34a; }
.status-fuzzy { border-left: 4px solid #d97706; }
.status-weak { border-left: 4px solid #dc2626; }
.status-new { border-left: 4px solid #6366f1; }
</style>
