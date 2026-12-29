<template>
  <div class="comment-page">
    <el-card shadow="never" class="comment-card">
      <template #header>
        <div class="card-header">
          <div class="header-title-group">
            <span class="header-title">评论管理</span>
            <el-tag size="small" type="info" effect="plain" round>共 {{ total }} 条</el-tag>
          </div>
        </div>
      </template>

      <!-- 搜索区域 -->
      <el-form :inline="true" class="search-form">
        <el-form-item label="评论类型">
          <el-select v-model="queryParams.commentType" placeholder="全部类型" clearable class="filter-select">
            <el-option label="优质内容" value="QUALITY" />
            <el-option label="劣质内容" value="POOR" />
            <el-option label="中性评价" value="NEUTRAL" />
          </el-select>
        </el-form-item>
        <el-form-item label="处理状态">
          <el-select v-model="queryParams.status" placeholder="全部状态" clearable class="filter-select">
            <el-option label="正常" value="0" />
            <el-option label="已处理" value="1" />
            <el-option label="已隐藏" value="2" />
          </el-select>
        </el-form-item>
        <el-form-item class="search-actions">
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <!-- 表格 -->
      <el-table :data="commentList" v-loading="loading" border stripe class="comment-table">
        <el-table-column prop="commentId" label="ID" width="72" align="center" />

        <el-table-column prop="subjectName" label="科目" width="128" align="center" show-overflow-tooltip>
          <template #default="{ row }">
            <el-tag size="small" effect="light" round>{{ row.subjectName || '未分类' }}</el-tag>
          </template>
        </el-table-column>

        <el-table-column label="关联卡片" min-width="220">
          <template #default="{ row }">
            <el-tooltip
              v-if="row.cardFrontContent"
              :content="row.cardFrontContent"
              placement="top-start"
              :show-after="350"
            >
              <div class="card-ref-cell">
                <el-tag size="small" type="info" effect="plain" class="card-id-chip">#{{ row.cardId }}</el-tag>
                <span class="two-line-text muted">{{ row.cardFrontContent }}</span>
              </div>
            </el-tooltip>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>

        <el-table-column prop="userNickname" label="用户" width="152" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="user-cell">
              <span class="user-avatar">{{ (row.userNickname || '未').slice(0, 1) }}</span>
              <span class="user-name">{{ row.userNickname || '未知用户' }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column prop="content" label="评论内容" min-width="240">
          <template #default="{ row }">
            <div class="content-cell">
              <el-tooltip
                v-if="row.content"
                :content="row.content"
                placement="top-start"
                :show-after="350"
              >
                <span class="two-line-text primary">{{ row.content }}</span>
              </el-tooltip>
              <span v-else class="text-muted">—</span>
              <div class="content-meta-row">
                <el-tag v-if="row.isNote === 1" type="success" size="small" effect="plain" round>笔记</el-tag>
                <el-tag v-if="row.adminReply" type="primary" size="small" effect="plain" round>已回复</el-tag>
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column prop="rating" label="评分" width="128" align="center">
          <template #default="{ row }">
            <el-rate v-if="row.rating" :model-value="row.rating" disabled :max="5" size="small" />
            <span v-else class="text-muted">未评分</span>
          </template>
        </el-table-column>

        <el-table-column prop="commentTypeText" label="类型" width="96" align="center">
          <template #default="{ row }">
            <el-tag
              :type="row.commentType === 'QUALITY' ? 'success' : row.commentType === 'POOR' ? 'danger' : 'info'"
              size="small"
              effect="light"
              round
            >
              {{ row.commentTypeText || row.commentType }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column prop="statusText" label="状态" width="92" align="center">
          <template #default="{ row }">
            <el-tag
              :type="row.status === '0' ? 'success' : row.status === '1' ? 'warning' : 'info'"
              size="small"
              effect="light"
              round
            >
              {{ row.statusText || row.status }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="互动" width="104" align="center">
          <template #default="{ row }">
            <div class="interact-cell">
              <span class="interact-item" title="点赞数">赞 {{ row.likeCount ?? 0 }}</span>
              <span class="interact-item" title="回复数">评 {{ row.replyCount ?? 0 }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column prop="createTime" label="时间" width="166" align="center" />

        <el-table-column label="操作" width="236" fixed="right" align="center">
          <template #default="{ row }">
            <div class="action-btns">
              <el-button type="primary" size="small" plain @click="handleReply(row)">回复</el-button>
              <el-button
                v-if="row.commentType === 'POOR' && row.feedbackId"
                type="warning"
                size="small"
                plain
                @click="handleFeedback(row)"
              >
                处理反馈
              </el-button>
              <el-button type="danger" size="small" plain @click="handleDelete(row)">删除</el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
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

    <!-- 回复弹窗 -->
    <el-dialog v-model="replyDialogVisible" title="回复评论" width="520px">
      <div v-if="currentComment" class="dialog-quote">
        <div class="quote-user">{{ currentComment.userNickname || '未知用户' }}：</div>
        <div class="quote-content">{{ currentComment.content }}</div>
      </div>
      <el-form label-position="top">
        <el-form-item label="管理员回复">
          <el-input
            v-model="replyContent"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            placeholder="请输入回复内容"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="replyDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="submitReply">发送回复</el-button>
      </template>
    </el-dialog>

    <!-- 反馈处理弹窗 -->
    <el-dialog v-model="feedbackDialogVisible" title="处理劣质内容反馈" width="560px">
      <div v-if="currentFeedbackComment" class="dialog-quote">
        <div class="quote-user">{{ currentFeedbackComment.userNickname || '未知用户' }} 的反馈：</div>
        <div class="quote-content">{{ currentFeedbackComment.content }}</div>
      </div>
      <el-form label-position="top">
        <el-form-item label="处理结果">
          <el-radio-group v-model="feedbackStatus">
            <el-radio value="1">采纳（修正卡片）</el-radio>
            <el-radio value="2">忽略（内容无误）</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="处理说明">
          <el-input
            v-model="feedbackReply"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            placeholder="请输入处理说明"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="feedbackDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="submitFeedback">保存处理</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh } from '@element-plus/icons-vue'
import request from '@/api/request'

interface Comment {
  commentId: number
  cardId: number
  cardFrontContent: string
  subjectName: string
  userId: number
  userNickname: string
  content: string
  rating: number
  commentType: string
  commentTypeText: string
  status: string
  statusText: string
  adminReply: string
  feedbackId: number
  isNote: number
  likeCount: number
  replyCount: number
  createTime: string
}

const queryParams = reactive({
  commentType: undefined as string | undefined,
  status: undefined as string | undefined,
  pageNum: 1,
  pageSize: 10
})

const commentList = ref<Comment[]>([])
const total = ref(0)
const loading = ref(false)

const replyDialogVisible = ref(false)
const replyContent = ref('')
const currentComment = ref<Comment | null>(null)

const feedbackDialogVisible = ref(false)
const feedbackStatus = ref('1')
const feedbackReply = ref('')
const currentFeedbackComment = ref<Comment | null>(null)

const fetchData = async () => {
  loading.value = true
  try {
    const res = await request.get('/admin/comment/page', { params: queryParams })
    commentList.value = res.data.records
    total.value = res.data.total
  } catch (error) {
    ElMessage.error('获取数据失败')
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  queryParams.pageNum = 1
  fetchData()
}

const handleReset = () => {
  queryParams.commentType = undefined
  queryParams.status = undefined
  queryParams.pageNum = 1
  fetchData()
}

const handleReply = (row: Comment) => {
  currentComment.value = row
  replyContent.value = row.adminReply || ''
  replyDialogVisible.value = true
}

const submitReply = async () => {
  if (!replyContent.value.trim()) {
    ElMessage.warning('请输入回复内容')
    return
  }
  try {
    await request.post(`/admin/comment/reply/${currentComment.value?.commentId}`, replyContent.value, {
      headers: { 'Content-Type': 'text/plain;charset=UTF-8' }
    })
    ElMessage.success('回复成功')
    replyDialogVisible.value = false
    fetchData()
  } catch (error) {
    ElMessage.error('回复失败')
  }
}

const handleFeedback = (row: Comment) => {
  currentFeedbackComment.value = row
  feedbackStatus.value = '1'
  feedbackReply.value = ''
  feedbackDialogVisible.value = true
}

const submitFeedback = async () => {
  if (!feedbackReply.value.trim()) {
    ElMessage.warning('请输入处理说明')
    return
  }
  try {
    await request.post(`/admin/comment/handle/${currentFeedbackComment.value?.commentId}`, null, {
      params: { status: feedbackStatus.value }
    })
    if (currentFeedbackComment.value?.feedbackId) {
      await request.put(`/feedback/${currentFeedbackComment.value.feedbackId}/process`, null, {
        params: {
          status: feedbackStatus.value,
          adminReply: feedbackReply.value
        }
      })
    }
    ElMessage.success('处理成功')
    feedbackDialogVisible.value = false
    fetchData()
  } catch (error) {
    ElMessage.error('处理失败')
  }
}

const handleDelete = (row: Comment) => {
  ElMessageBox.confirm('确认删除该评论？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(async () => {
    try {
      await request.delete(`/admin/comment/${row.commentId}`)
      ElMessage.success('删除成功')
      fetchData()
    } catch (error) {
      ElMessage.error('删除失败')
    }
  }).catch(() => {
    // 用户取消，无需处理
  })
}

onMounted(() => {
  fetchData()
})
</script>

<style scoped lang="scss">
.comment-page {
  .comment-card {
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

    .filter-select {
      width: 160px;
    }

    .search-actions {
      margin-left: auto;
    }
  }

  .comment-table {
    width: 100%;
    border-radius: 8px;
    overflow: hidden;

    :deep(.el-table__cell) {
      padding: 12px 0;
    }
  }

  .card-ref-cell {
    display: flex;
    align-items: flex-start;
    gap: 8px;
    padding: 0 4px;

    .card-id-chip {
      flex-shrink: 0;
      margin-top: 2px;
    }
  }

  .two-line-text {
    font-size: 13px;
    line-height: 1.5;
    display: -webkit-box;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;

    &.primary {
      color: var(--el-text-color-primary);
    }

    &.muted {
      color: var(--el-text-color-regular);
    }
  }

  .content-cell {
    display: flex;
    flex-direction: column;
    gap: 6px;
    padding: 0 4px;
  }

  .content-meta-row {
    display: flex;
    gap: 6px;
    flex-wrap: wrap;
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
      background: linear-gradient(135deg, #10b981 0%, #0ea5e9 100%);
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

  .interact-cell {
    display: flex;
    flex-direction: column;
    gap: 2px;
    font-size: 12px;
    color: var(--el-text-color-secondary);
    font-variant-numeric: tabular-nums;
  }

  .action-btns {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 6px;

    .el-button {
      margin-left: 0;
      padding: 5px 10px;
    }
  }

  .text-muted {
    font-size: 12px;
    color: var(--el-text-color-placeholder);
  }

  .el-pagination {
    margin-top: 18px;
    justify-content: flex-end;
  }
}

.dialog-quote {
  margin-bottom: 16px;
  padding: 12px 14px;
  border-radius: 8px;
  background: var(--el-fill-color-lighter);
  border-left: 3px solid var(--el-color-primary);

  .quote-user {
    font-size: 12px;
    font-weight: 600;
    color: var(--el-text-color-secondary);
    margin-bottom: 4px;
  }

  .quote-content {
    font-size: 13px;
    line-height: 1.5;
    color: var(--el-text-color-primary);
    white-space: pre-wrap;
    word-break: break-word;
  }
}
</style>
