<template>
  <div class="contribution-page">
    <el-card>
      <template #header>
        <div class="header-row">
          <span>共创审核与激励发放</span>
          <el-button type="primary" plain @click="reloadAll">刷新数据</el-button>
        </div>
      </template>

      <el-tabs v-model="activeTab">
        <!-- 待审知识图谱关联边 -->
        <el-tab-pane :label="`待审图谱边 (${pendingEdges.length})`" name="edges">
          <el-alert
            type="info"
            :closable="false"
            show-icon
            title="审核通过后将自动向贡献者发放共创经验奖励（幂等，重复审核不会重复发奖）"
            style="margin-bottom: 14px"
          />
          <el-table :data="pendingEdges" v-loading="edgesLoading" border stripe>
            <el-table-column prop="edgeId" label="边ID" width="90" />
            <el-table-column label="科目" width="120">
              <template #default="{ row }">{{ subjectNameOf(row.subjectId) }}</template>
            </el-table-column>
            <el-table-column prop="sourceCardId" label="源卡ID" width="100" />
            <el-table-column prop="targetCardId" label="目标卡ID" width="100" />
            <el-table-column label="关联类型" width="120">
              <template #default="{ row }">
                <el-tag size="small" :type="edgeTypeTag(row.edgeType)">{{ edgeTypeLabel(row.edgeType) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="weight" label="权重" width="90" />
            <el-table-column prop="reason" label="投稿理由" min-width="200" show-overflow-tooltip />
            <el-table-column prop="sourceType" label="来源" width="110" />
            <el-table-column prop="createBy" label="投稿人ID" width="100" />
            <el-table-column prop="createTime" label="投稿时间" width="160" />
            <el-table-column label="操作" width="180" fixed="right">
              <template #default="{ row }">
                <el-button type="success" size="small" :loading="auditingId === row.edgeId" @click="auditEdge(row, true)">
                  通过并奖励
                </el-button>
                <el-button type="danger" size="small" plain :loading="auditingId === row.edgeId" @click="auditEdge(row, false)">
                  拒绝
                </el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-empty v-if="!edgesLoading && pendingEdges.length === 0" description="暂无待审核的图谱关联边" />
        </el-tab-pane>

        <!-- 卡片纠错反馈采纳发奖 -->
        <el-tab-pane :label="`纠错反馈发奖 (${feedbackTotal})`" name="feedback">
          <el-alert
            type="info"
            :closable="false"
            show-icon
            title="采纳卡片纠错反馈后将把反馈标记为已处理，并向提交者发放经验奖励（幂等）"
            style="margin-bottom: 14px"
          />
          <el-form :inline="true" class="filter-form">
            <el-form-item label="处理状态">
              <el-select v-model="feedbackStatus" style="width: 140px" @change="reloadFeedback">
                <el-option label="待处理" value="0" />
                <el-option label="已处理" value="1" />
                <el-option label="全部" value="" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-button @click="reloadFeedback">查询</el-button>
            </el-form-item>
          </el-form>
          <el-table :data="feedbacks" v-loading="feedbackLoading" border stripe>
            <el-table-column prop="id" label="反馈ID" width="90" />
            <el-table-column prop="userId" label="用户ID" width="90" />
            <el-table-column prop="userNickname" label="用户" width="120" />
            <el-table-column prop="cardId" label="卡片ID" width="90" />
            <el-table-column prop="cardFrontContent" label="关联卡片" min-width="180" show-overflow-tooltip />
            <el-table-column prop="type" label="反馈类型" width="110" />
            <el-table-column prop="content" label="反馈内容" min-width="220" show-overflow-tooltip />
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag size="small" :type="row.status === '0' ? 'warning' : 'success'">
                  {{ row.status === '0' ? '待处理' : '已处理' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="createTime" label="提交时间" width="160" />
            <el-table-column label="操作" width="160" fixed="right">
              <template #default="{ row }">
                <el-button
                  type="primary"
                  size="small"
                  :loading="rewardingId === row.id"
                  @click="rewardFeedback(row)"
                >采纳并发奖</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="pager">
            <el-pagination
              v-model:current-page="feedbackPageNum"
              :page-size="feedbackPageSize"
              :total="feedbackTotal"
              layout="total, prev, pager, next"
              @current-change="loadFeedback"
            />
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/api/request'
import { getSubjectList } from '@/api/content'

interface PendingEdge {
  edgeId: number
  subjectId?: number
  sourceCardId: number
  targetCardId: number
  edgeType: string
  weight?: number
  reason?: string
  sourceType?: string
  auditStatus: string
  createBy?: number
  createTime?: string
}

interface FeedbackRow {
  id: number
  userId?: number
  userNickname?: string
  cardId?: number
  cardFrontContent?: string
  type?: string
  content?: string
  status: string
  createTime?: string
}

const activeTab = ref('edges')
const subjects = ref<any[]>([])
const pendingEdges = ref<PendingEdge[]>([])
const edgesLoading = ref(false)
const auditingId = ref<number | null>(null)

const feedbacks = ref<FeedbackRow[]>([])
const feedbackLoading = ref(false)
const feedbackStatus = ref('0')
const feedbackPageNum = ref(1)
const feedbackPageSize = ref(20)
const feedbackTotal = ref(0)
const rewardingId = ref<number | null>(null)

const subjectNameOf = (subjectId?: number) =>
  subjects.value.find((s) => s.subjectId === subjectId)?.subjectName || '通用'

const edgeTypeLabel = (type?: string) => {
  if (type === 'PREREQUISITE') return '前置依赖'
  if (type === 'CONFUSABLE') return '易混淆'
  return '相关'
}

const edgeTypeTag = (type?: string): 'success' | 'warning' | 'info' => {
  if (type === 'PREREQUISITE') return 'success'
  if (type === 'CONFUSABLE') return 'warning'
  return 'info'
}

const loadSubjects = async () => {
  try {
    const res = await getSubjectList()
    subjects.value = res.data || []
  } catch {
    subjects.value = []
  }
}

const loadPendingEdges = async () => {
  edgesLoading.value = true
  try {
    const res = await request.get<any, { data: PendingEdge[] }>('/community/contributions/edges/pending')
    pendingEdges.value = res.data || []
  } finally {
    edgesLoading.value = false
  }
}

const auditEdge = async (row: PendingEdge, approved: boolean) => {
  if (!approved) {
    await ElMessageBox.confirm(`确定拒绝图谱关联边 #${row.edgeId}？`, '拒绝审核', { type: 'warning' })
  }
  auditingId.value = row.edgeId
  try {
    const res = await request.post<any, { data: { edgeId: number; auditStatus: string; expAwarded: number } }>(
      `/community/contributions/edges/${row.edgeId}/audit`,
      { approved }
    )
    ElMessage.success(approved ? `审核通过，已发放 ${res.data?.expAwarded ?? 0} 经验` : '已拒绝该图谱边')
    await loadPendingEdges()
  } finally {
    auditingId.value = null
  }
}

const loadFeedback = async () => {
  feedbackLoading.value = true
  try {
    const res = await request.get<any, { data: { records: FeedbackRow[]; total: number } }>('/feedback/page', {
      params: {
        pageNum: feedbackPageNum.value,
        pageSize: feedbackPageSize.value,
        status: feedbackStatus.value || undefined
      }
    })
    feedbacks.value = res.data?.records || []
    feedbackTotal.value = res.data?.total || 0
  } finally {
    feedbackLoading.value = false
  }
}

const reloadFeedback = () => {
  feedbackPageNum.value = 1
  loadFeedback()
}

const rewardFeedback = async (row: FeedbackRow) => {
  await ElMessageBox.confirm(`确定采纳反馈 #${row.id} 并向提交者发放经验奖励？`, '采纳并发奖')
  rewardingId.value = row.id
  try {
    const res = await request.post<any, { data: { feedbackId: number; expAwarded: number } }>(
      `/community/contributions/feedback/${row.id}/reward`
    )
    ElMessage.success(`已采纳，发放 ${res.data?.expAwarded ?? 0} 经验`)
    await loadFeedback()
  } finally {
    rewardingId.value = null
  }
}

const reloadAll = async () => {
  await Promise.all([loadPendingEdges(), loadFeedback()])
}

onMounted(async () => {
  await loadSubjects()
  await reloadAll()
})
</script>

<style scoped>
.contribution-page {
  padding: 4px;
}
.header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.filter-form {
  margin-bottom: 4px;
}
.pager {
  margin-top: 14px;
  display: flex;
  justify-content: flex-end;
}
</style>
