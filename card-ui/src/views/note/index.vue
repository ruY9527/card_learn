<template>
  <div class="note-page">
    <el-card shadow="never" class="note-card">
      <template #header>
        <div class="card-header">
          <div class="header-title-group">
            <span class="header-title">笔记管理</span>
            <el-tag size="small" type="info" effect="plain" round>共 {{ total }} 篇</el-tag>
          </div>
          <el-button type="primary" plain :icon="Download" :disabled="total === 0" @click="handleExport">导出笔记</el-button>
        </div>
      </template>

      <!-- 搜索区域 -->
      <el-form :inline="true" class="search-form">
        <el-form-item label="用户名">
          <el-input
            v-model="queryParams.username"
            placeholder="请输入用户名"
            clearable
            class="filter-input"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="科目">
          <el-select v-model="queryParams.subjectId" placeholder="全部科目" clearable class="filter-select">
            <el-option v-for="s in subjectList" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键词">
          <el-input
            v-model="queryParams.keyword"
            placeholder="搜索笔记内容"
            clearable
            class="filter-input"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="日期范围">
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            value-format="YYYY-MM-DD"
            class="filter-date"
          />
        </el-form-item>
        <el-form-item class="search-actions">
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <!-- 表格 -->
      <el-table :data="noteList" v-loading="loading" border stripe class="note-table">
        <el-table-column prop="commentId" label="ID" width="72" align="center" />

        <el-table-column prop="subjectName" label="科目" width="128" align="center" show-overflow-tooltip>
          <template #default="{ row }">
            <el-tag size="small" effect="light" round>{{ row.subjectName || '未分类' }}</el-tag>
          </template>
        </el-table-column>

        <el-table-column prop="cardFrontContent" label="关联卡片" min-width="230">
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

        <el-table-column prop="content" label="笔记内容" min-width="280">
          <template #default="{ row }">
            <el-popover
              v-if="row.content"
              placement="top-start"
              :width="420"
              trigger="hover"
              :show-after="300"
              :hide-after="120"
            >
              <template #reference>
                <div class="note-content-text">{{ row.content }}</div>
              </template>
              <div class="note-popover-body" v-html="renderSafeMarkdown(row.content)"></div>
            </el-popover>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>

        <el-table-column prop="rating" label="评分" width="128" align="center">
          <template #default="{ row }">
            <el-rate v-if="row.rating" :model-value="row.rating" disabled :max="5" size="small" />
            <span v-else class="text-muted">未评分</span>
          </template>
        </el-table-column>

        <el-table-column label="互动" width="104" align="center">
          <template #default="{ row }">
            <div class="interact-cell">
              <span>赞 {{ row.likeCount ?? 0 }}</span>
              <span>评 {{ row.replyCount ?? 0 }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column prop="createTime" label="创建时间" width="166" align="center" />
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
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Search, Refresh, Download } from '@element-plus/icons-vue'
import request from '@/api/request'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'

interface Note {
  commentId: number
  cardId: number
  cardFrontContent: string
  subjectName: string
  userId: number
  userNickname: string
  content: string
  rating: number
  likeCount: number
  replyCount: number
  createTime: string
  updateTime: string
}

interface Subject {
  subjectId: number
  subjectName: string
}

const dateRange = ref<[string, string] | null>(null)

const queryParams = reactive({
  username: undefined as string | undefined,
  subjectId: undefined as number | undefined,
  keyword: undefined as string | undefined,
  startDate: undefined as string | undefined,
  endDate: undefined as string | undefined,
  pageNum: 1,
  pageSize: 10
})

const noteList = ref<Note[]>([])
const total = ref(0)
const loading = ref(false)
const subjectList = ref<Subject[]>([])

const syncDateRange = () => {
  if (dateRange.value) {
    queryParams.startDate = dateRange.value[0]
    queryParams.endDate = dateRange.value[1]
  } else {
    queryParams.startDate = undefined
    queryParams.endDate = undefined
  }
}

const fetchData = async () => {
  loading.value = true
  syncDateRange()
  try {
    const res = await request.get<any, { data: { records: Note[]; total: number } }>('/admin/comment/notes', { params: queryParams })
    noteList.value = res.data.records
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
  queryParams.username = undefined
  queryParams.subjectId = undefined
  queryParams.keyword = undefined
  dateRange.value = null
  queryParams.startDate = undefined
  queryParams.endDate = undefined
  queryParams.pageNum = 1
  fetchData()
}

const fetchSubjects = async () => {
  try {
    const res = await request.get<any, { data: Subject[] }>('/miniprogram/subjects')
    subjectList.value = res.data || []
  } catch (error) {
    console.error('获取科目列表失败:', error)
  }
}

const handleExport = async () => {
  syncDateRange()
  try {
    const res = await request.get<any, { data: string }>('/admin/comment/note/export', {
      params: { ...queryParams, pageSize: 1000 }
    })
    const content = res.data || ''
    if (!content) {
      ElMessage.warning('没有可导出的笔记')
      return
    }

    const blob = new Blob([content], { type: 'text/plain;charset=utf-8' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `notes_${new Date().toISOString().slice(0, 10)}.txt`
    a.click()
    URL.revokeObjectURL(url)
    ElMessage.success('导出成功')
  } catch (error) {
    ElMessage.error('导出失败')
  }
}

onMounted(() => {
  fetchSubjects()
  fetchData()
})
</script>

<style scoped lang="scss">
.note-page {
  .note-card {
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

    .filter-input {
      width: 165px;
    }

    .filter-select {
      width: 155px;
    }

    .filter-date {
      width: 250px;
    }

    .search-actions {
      margin-left: auto;
    }
  }

  .note-table {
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

    &.muted {
      color: var(--el-text-color-regular);
    }
  }

  .note-content-text {
    font-size: 13px;
    line-height: 1.55;
    color: var(--el-text-color-primary);
    display: -webkit-box;
    -webkit-line-clamp: 3;
    -webkit-box-orient: vertical;
    overflow: hidden;
    padding: 0 4px;
    cursor: pointer;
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
      background: linear-gradient(135deg, #f59e0b 0%, #ef4444 100%);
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

  .text-muted {
    font-size: 12px;
    color: var(--el-text-color-placeholder);
  }

  .el-pagination {
    margin-top: 18px;
    justify-content: flex-end;
  }
}

.note-popover-body {
  max-height: 320px;
  overflow-y: auto;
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
</style>
