<template>
  <div class="card-audit-page">
    <el-card shadow="never" class="audit-card">
      <template #header>
        <div class="card-header">
          <div class="header-title-group">
            <span class="header-title">用户录入卡片审批</span>
            <el-tag size="small" type="info" effect="plain" round>共 {{ total }} 条</el-tag>
          </div>
          <el-badge :value="pendingCount" :hidden="pendingCount === 0" class="pending-badge">
            <el-button type="warning" plain @click="filterPending">仅看待审批</el-button>
          </el-badge>
        </div>
      </template>

      <el-form :inline="true" class="search-form">
        <el-form-item label="审批状态">
          <el-select v-model="queryParams.auditStatus" placeholder="全部状态" clearable class="status-select">
            <el-option label="待审批" value="0" />
            <el-option label="已通过" value="1" />
            <el-option label="已拒绝" value="2" />
          </el-select>
        </el-form-item>
        <el-form-item class="search-actions">
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="tableData" border stripe v-loading="loading" class="audit-table">
        <el-table-column prop="cardId" label="ID" width="72" align="center" />
        <el-table-column prop="subjectName" label="所属科目" width="136" align="center" show-overflow-tooltip>
          <template #default="{ row }">
            <el-tag size="small" effect="light" round>{{ row.subjectName || '未分类' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="卡片内容预览（正面 / 反面）" min-width="380">
          <template #default="{ row }">
            <el-popover
              placement="top-start"
              :width="440"
              trigger="hover"
              :show-after="300"
              :hide-after="120"
              :disabled="!row.frontContent && !row.backContent"
            >
              <template #reference>
                <div class="qa-cell">
                  <div class="qa-row">
                    <span class="qa-badge q">问</span>
                    <div class="qa-text front">{{ stripPreviewText(row.frontContent, 90) || '—' }}</div>
                  </div>
                  <div class="qa-row">
                    <span class="qa-badge a">答</span>
                    <div class="qa-text back">{{ stripPreviewText(row.backContent, 110) || '—' }}</div>
                  </div>
                </div>
              </template>
              <div class="card-popover-body">
                <div class="popover-section">
                  <span class="qa-badge q">问</span>
                  <div class="popover-md" v-html="renderSafeMarkdown(row.frontContent)"></div>
                </div>
                <div v-if="row.backContent" class="popover-section answer">
                  <span class="qa-badge a">答</span>
                  <div class="popover-md" v-html="renderSafeMarkdown(row.backContent)"></div>
                </div>
              </div>
            </el-popover>
          </template>
        </el-table-column>
        <el-table-column prop="difficultyLevel" label="难度" width="88" align="center">
          <template #default="{ row }">
            <el-tag :type="getDifficultyType(row.difficultyLevel)" size="small" round>
              {{ getDifficultyLabel(row.difficultyLevel) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createUserNickname" label="提交用户" width="160" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="user-cell">
              <span class="user-avatar">{{ (row.createUserNickname || '未').slice(0, 1) }}</span>
              <span class="user-name">{{ row.createUserNickname || '未知用户' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="auditStatus" label="状态" width="104" align="center">
          <template #default="{ row }">
            <el-tag :type="getStatusTagType(row.auditStatus)" size="small" effect="light" round>
              {{ row.auditStatusText || getStatusLabel(row.auditStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="提交时间" width="168" align="center" />
        <el-table-column label="操作" width="224" fixed="right" align="center">
          <template #default="{ row }">
            <div class="action-btns">
              <template v-if="row.auditStatus === '0'">
                <el-button type="success" size="small" plain :icon="Check" @click="handleApprove(row)">通过</el-button>
                <el-button type="danger" size="small" plain :icon="Close" @click="handleReject(row)">拒绝</el-button>
              </template>
              <el-button type="primary" size="small" plain :icon="View" @click="handleView(row)">详情</el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="queryParams.pageNum"
        v-model:page-size="queryParams.pageSize"
        :total="total"
        :page-sizes="[10, 20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        @size-change="fetchData"
        @current-change="fetchData"
      />
    </el-card>

    <CardAuditDetailDialog
      v-model:visible="dialogVisible"
      :audit-loading="auditLoading"
      :current-card="currentCard"
      :audit-form="auditForm"
      :get-difficulty-type="getDifficultyType"
      :get-difficulty-label="getDifficultyLabel"
      :get-status-tag-type="getStatusTagType"
      :get-status-label="getStatusLabel"
      @audit="handleAudit"
    />
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Check, Close, View, Search, Refresh } from '@element-plus/icons-vue'
import { getCardAuditPage, auditCard, getPendingCardCount } from '@/api/content'
import type { CardAuditVO } from '@/api/types'
import { useUserStore } from '@/store/user'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'
import CardAuditDetailDialog from './components/CardAuditDetailDialog.vue'

const userStore = useUserStore()
const queryParams = reactive({ auditStatus: '', pageNum: 1, pageSize: 10 })
const tableData = ref<CardAuditVO[]>([])
const total = ref(0)
const loading = ref(false)
const pendingCount = ref(0)
const dialogVisible = ref(false)
const currentCard = ref<CardAuditVO | null>(null)
const auditLoading = ref(false)
const auditForm = reactive({ auditStatus: '1', auditRemark: '' })

const diffTypeMap: Record<number, string> = { 1: 'success', 2: 'info', 3: 'warning', 4: 'danger', 5: 'danger' }
const diffLabelMap: Record<number, string> = { 1: '简单', 2: '中等', 3: '较难', 4: '困难', 5: '极难' }
const statusTypeMap: Record<string, string> = { '0': 'warning', '1': 'success', '2': 'danger' }
const statusLabelMap: Record<string, string> = { '0': '待审批', '1': '已通过', '2': '已拒绝' }

const getDifficultyType = (level: number | undefined) => diffTypeMap[level || 2] || 'info'
const getDifficultyLabel = (level: number | undefined) => diffLabelMap[level || 2] || '中等'
const getStatusTagType = (status: string | undefined) => statusTypeMap[status || '0'] || 'info'
const getStatusLabel = (status: string | undefined) => statusLabelMap[status || '0'] || '未知'

const stripPreviewText = (raw?: string, maxLen = 100): string => {
  if (!raw) return ''
  const cleaned = raw
    .replace(/```[\s\S]*?```/g, ' [代码] ')
    .replace(/\$\$([\s\S]+?)\$\$/g, (_m, expr: string) => ` ${expr.replace(/\\[a-zA-Z]+/g, ' ').trim()} `)
    .replace(/\$([^$\n]+?)\$/g, (_m, expr: string) => expr.replace(/\\[a-zA-Z]+/g, ' ').trim())
    .replace(/[#>*_`~]+/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
  return cleaned.length > maxLen ? `${cleaned.slice(0, maxLen)}…` : cleaned
}

const fetchData = async () => {
  loading.value = true
  try {
    const res = await getCardAuditPage(queryParams)
    tableData.value = res.data.records
    total.value = res.data.total
  } catch (error) {
    console.error(error)
    ElMessage.error('获取数据失败')
  } finally { loading.value = false }
}

const fetchPendingCount = async () => {
  try { pendingCount.value = (await getPendingCardCount()).data } catch (error) { console.error(error) }
}

const handleSearch = () => {
  queryParams.pageNum = 1
  fetchData()
}

const handleReset = () => {
  queryParams.auditStatus = ''
  queryParams.pageNum = 1
  fetchData()
}

const filterPending = () => {
  queryParams.auditStatus = '0'
  queryParams.pageNum = 1
  fetchData()
}

const handleView = (row: CardAuditVO) => {
  currentCard.value = { ...row }
  auditForm.auditStatus = '1'
  auditForm.auditRemark = ''
  dialogVisible.value = true
}

const handleApprove = async (row: CardAuditVO) => {
  if (!(await ElMessageBox.confirm('确定通过该卡片？通过后将添加到知识库中', '审批确认', {
    type: 'success', confirmButtonText: '通过', cancelButtonText: '取消'
  }).catch(() => false))) return
  try {
    await auditCard({ cardId: row.cardId!, auditStatus: '1', auditUserId: userStore.userInfo?.userId || 1 })
    ElMessage.success('审批通过，卡片已添加到知识库')
    fetchData(); fetchPendingCount()
  } catch (error) { console.error(error); ElMessage.error('审批失败') }
}

const handleReject = async (row: CardAuditVO) => {
  const result = await ElMessageBox.prompt('请输入拒绝原因', '审批拒绝', {
    confirmButtonText: '拒绝', cancelButtonText: '取消', inputPattern: /.+/, inputErrorMessage: '请输入拒绝原因'
  }).catch(() => null)
  if (!result) return
  try {
    await auditCard({ cardId: row.cardId!, auditStatus: '2', auditUserId: userStore.userInfo?.userId || 1, auditRemark: result.value })
    ElMessage.warning('已拒绝该卡片')
    fetchData(); fetchPendingCount()
  } catch (error) { console.error(error); ElMessage.error('审批失败') }
}

const handleAudit = async () => {
  if (!currentCard.value?.cardId) return
  auditLoading.value = true
  try {
    await auditCard({
      cardId: currentCard.value.cardId, auditStatus: auditForm.auditStatus,
      auditUserId: userStore.userInfo?.userId || 1, auditRemark: auditForm.auditRemark
    })
    ElMessage.success(auditForm.auditStatus === '1' ? '审批通过，卡片已添加到知识库' : '已拒绝该卡片')
    dialogVisible.value = false; fetchData(); fetchPendingCount()
  } catch (error) { console.error(error); ElMessage.error('审批失败') }
  finally { auditLoading.value = false }
}

onMounted(() => { fetchData(); fetchPendingCount() })
</script>

<style scoped lang="scss">
.card-audit-page {
  .audit-card {
    border-radius: 12px;
    border: 1px solid var(--el-border-color-lighter);
  }

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;

    .header-title-group {
      display: flex;
      align-items: center;
      gap: 10px;
    }

    .header-title {
      font-size: 16px;
      font-weight: 600;
      color: var(--el-text-color-primary);
    }

    .pending-badge {
      margin-right: 12px;
    }
  }

  .search-form {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 8px 0;
    padding: 16px 16px 0;
    margin-bottom: 16px;
    background: var(--el-fill-color-lighter);
    border-radius: 10px;

    .status-select {
      width: 160px;
    }

    .search-actions {
      margin-left: auto;
    }
  }

  .audit-table {
    width: 100%;
    border-radius: 8px;
    overflow: hidden;

    :deep(.el-table__cell) {
      padding: 12px 0;
    }
  }

  .qa-cell {
    display: flex;
    flex-direction: column;
    gap: 6px;
    padding: 0 4px;
  }

  .qa-row {
    display: flex;
    align-items: center;
    gap: 8px;
    min-width: 0;
  }

  .qa-text {
    min-width: 0;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;

    &.front {
      font-size: 14px;
      font-weight: 500;
      color: var(--el-text-color-primary);
    }

    &.back {
      font-size: 12px;
      color: var(--el-text-color-secondary);
    }
  }

  .user-cell {
    display: flex;
    align-items: center;
    gap: 8px;
    min-width: 0;

    .user-avatar {
      width: 26px;
      height: 26px;
      border-radius: 50%;
      background: linear-gradient(135deg, #0ea5e9 0%, #6366f1 100%);
      color: #fff;
      font-size: 12px;
      font-weight: 600;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      flex-shrink: 0;
    }

    .user-name {
      font-weight: 500;
      color: var(--el-text-color-primary);
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }
  }

  .action-btns {
    display: flex;
    justify-content: center;
    align-items: center;
    gap: 6px;

    .el-button {
      padding: 5px 10px;
      margin-left: 0;
    }
  }

  .el-pagination {
    margin-top: 18px;
    justify-content: flex-end;
  }
}

.qa-badge {
  flex-shrink: 0;
  width: 20px;
  height: 20px;
  border-radius: 5px;
  font-size: 11px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;

  &.q {
    background: rgba(64, 158, 255, 0.14);
    color: var(--el-color-primary);
  }

  &.a {
    background: rgba(103, 194, 58, 0.14);
    color: var(--el-color-success);
  }
}

.card-popover-body {
  max-height: 340px;
  overflow-y: auto;
  padding: 2px 4px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.popover-section {
  display: flex;
  align-items: flex-start;
  gap: 8px;

  &.answer {
    padding-top: 10px;
    border-top: 1px solid var(--el-border-color-lighter);
  }
}

.popover-md {
  flex: 1;
  min-width: 0;
  font-size: 13px;
  line-height: 1.6;
  color: var(--el-text-color-primary);
  word-break: break-word;

  :deep(p) {
    margin: 0 0 6px;
    &:last-child { margin-bottom: 0; }
  }

  :deep(.katex-display) {
    margin: 6px 0;
    padding: 6px 8px;
    border-radius: 6px;
    background: var(--el-fill-color-lighter);
    overflow-x: auto;
  }
}

@media screen and (max-width: 768px) {
  .card-audit-page {
    .card-header {
      flex-direction: column;
      gap: 12px;
      align-items: flex-start;
    }

    .search-form .el-form-item {
      width: 100%;

      .el-select {
        width: 100%;
      }
    }
  }
}
</style>
