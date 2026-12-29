<template>
  <div class="study-history-page">
    <el-card shadow="never" class="history-card">
      <template #header>
        <div class="card-header">
          <div class="header-title-group">
            <span class="header-title">学习记录</span>
            <el-tag size="small" type="info" effect="plain" round>共 {{ total }} 条</el-tag>
          </div>
          <span class="header-hint">点击行尾「记录详情」在右侧抽屉分页查看完整复习轨迹</span>
        </div>
      </template>

      <!-- 筛选栏 -->
      <el-form :inline="true" class="search-form">
        <el-form-item label="学习用户">
          <el-select
            v-model="selectedUserId"
            placeholder="全部用户"
            clearable
            filterable
            class="filter-select"
            @change="handleSearch"
          >
            <el-option
              v-for="user in userList"
              :key="user.userId"
              :label="user.nickname"
              :value="user.userId!"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="卡片关键词">
          <el-input
            v-model="searchKeyword"
            placeholder="搜索卡片正面内容"
            clearable
            class="filter-input"
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          >
            <template #prefix>
              <el-icon><Search /></el-icon>
            </template>
          </el-input>
        </el-form-item>
        <el-form-item class="search-actions">
          <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
          <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <!-- 卡片列表（不再使用会撑爆表格的内联展开） -->
      <el-table
        :data="cardList"
        v-loading="loading"
        border
        stripe
        class="history-table"
      >
        <el-table-column prop="nickname" label="学习用户" width="156" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="user-cell">
              <span class="user-avatar">{{ (row.nickname || '未').slice(0, 1) }}</span>
              <span class="user-name">{{ row.nickname || '未知用户' }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column prop="cardId" label="卡片" width="84" align="center">
          <template #default="{ row }">
            <el-tag size="small" type="info" effect="plain" round>#{{ row.cardId }}</el-tag>
          </template>
        </el-table-column>

        <el-table-column prop="subjectName" label="科目" width="150" align="center" show-overflow-tooltip>
          <template #default="{ row }">
            <el-tag size="small" effect="light" round class="subject-tag">
              {{ row.subjectName || '未分类' }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column prop="frontContent" label="卡片内容" min-width="280" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="front-text">{{ row.frontContent || '—' }}</span>
          </template>
        </el-table-column>

        <el-table-column prop="difficultyLevel" label="难度" width="128" align="center">
          <template #default="{ row }">
            <el-rate :model-value="row.difficultyLevel || 1" disabled :max="5" size="small" />
          </template>
        </el-table-column>

        <el-table-column prop="studyCount" label="学习次数" width="96" align="center">
          <template #default="{ row }">
            <el-tag type="info" size="small" effect="plain" round>{{ row.studyCount }} 次</el-tag>
          </template>
        </el-table-column>

        <el-table-column prop="lastStatus" label="最近状态" width="96" align="center">
          <template #default="{ row }">
            <el-tag :type="getStatusType(row.lastStatus)" size="small" effect="light" round>
              {{ getStatusText(row.lastStatus) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column prop="lastStudyTime" label="最近学习时间" width="170" align="center">
          <template #default="{ row }">
            {{ formatTime(row.lastStudyTime) }}
          </template>
        </el-table-column>

        <el-table-column label="操作" width="116" align="center" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" size="small" plain :icon="Clock" @click="openHistoryDrawer(row)">
              轨迹
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
      <el-pagination
        v-model:current-page="pageNum"
        v-model:page-size="pageSize"
        :total="total"
        :page-sizes="[20, 50, 100]"
        layout="total, sizes, prev, pager, next"
        class="history-pagination"
        @size-change="handleSearch"
        @current-change="fetchData"
      />
    </el-card>

    <!-- 右侧独立分页复习轨迹抽屉：即使上万条记录也不会撑爆列表 -->
    <el-drawer
      v-model="drawerVisible"
      size="460px"
      direction="rtl"
      :title="drawerTitle"
      destroy-on-close
    >
      <div v-if="activeRow" class="drawer-body">
        <!-- 卡片摘要 -->
        <div class="drawer-summary">
          <div class="summary-meta">
            <el-tag size="small" effect="light" round>{{ activeRow.subjectName || '未分类' }}</el-tag>
            <el-tag size="small" type="info" effect="plain" round>卡片 #{{ activeRow.cardId }}</el-tag>
            <el-tag size="small" :type="getStatusType(activeRow.lastStatus)" effect="light" round>
              最近：{{ getStatusText(activeRow.lastStatus) }}
            </el-tag>
          </div>
          <div class="summary-question">{{ activeRow.frontContent }}</div>
          <div class="summary-stats">
            <span>学习者：<strong>{{ activeRow.nickname || '未知用户' }}</strong></span>
            <span>累计复习：<strong>{{ activeRow.studyCount }}</strong> 次</span>
          </div>
        </div>

        <!-- 状态快速筛选（仅筛选当前页或配合分页查看） -->
        <div class="drawer-toolbar">
          <span class="toolbar-title">复习时间轴（共 {{ drawerTotal }} 条）</span>
          <el-radio-group v-model="drawerStatusFilter" size="small">
            <el-radio-button value="all">全部</el-radio-button>
            <el-radio-button :value="2">掌握</el-radio-button>
            <el-radio-button :value="1">模糊</el-radio-button>
            <el-radio-button :value="0">未学</el-radio-button>
          </el-radio-group>
        </div>

        <!-- 固定滚动区域时间轴 -->
        <div class="drawer-timeline-wrap" v-loading="drawerLoading">
          <el-timeline v-if="filteredDrawerRecords.length > 0">
            <el-timeline-item
              v-for="record in filteredDrawerRecords"
              :key="record.id"
              :timestamp="formatTime(record.createTime)"
              placement="top"
              :type="getStatusType(record.status)"
            >
              <div class="timeline-item-card">
                <span class="record-user">{{ record.nickname || activeRow.nickname || '未知用户' }}</span>
                <el-tag :type="getStatusType(record.status)" size="small" effect="light" round>
                  {{ getStatusText(record.status) }}
                </el-tag>
              </div>
            </el-timeline-item>
          </el-timeline>
          <el-empty v-else description="当前筛选下暂无复习记录" :image-size="64" />
        </div>

        <!-- 抽屉内独立分页 -->
        <div v-if="drawerTotal > drawerPageSize" class="drawer-pagination">
          <el-pagination
            v-model:current-page="drawerPageNum"
            :page-size="drawerPageSize"
            :total="drawerTotal"
            small
            background
            layout="total, prev, pager, next"
            @current-change="fetchDrawerHistory"
          />
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Search, Refresh, Clock } from '@element-plus/icons-vue'
import { getStudiedCards, getCardStudyHistory, getUserList } from '@/api/content'
import type { StudiedCard, StudyHistoryRecord, SysUser } from '@/api/types'

const loading = ref(false)
const cardList = ref<StudiedCard[]>([])
const userList = ref<SysUser[]>([])
const selectedUserId = ref<number | undefined>(undefined)
const searchKeyword = ref('')
const pageNum = ref(1)
const pageSize = ref(20)
const total = ref(0)

// 抽屉状态
const drawerVisible = ref(false)
const drawerLoading = ref(false)
const activeRow = ref<StudiedCard | null>(null)
const drawerRecords = ref<StudyHistoryRecord[]>([])
const drawerPageNum = ref(1)
const drawerPageSize = 15
const drawerTotal = ref(0)
const drawerStatusFilter = ref<'all' | 0 | 1 | 2>('all')

const drawerTitle = computed(() => {
  if (!activeRow.value) return '复习轨迹'
  return `复习轨迹 · ${activeRow.value.nickname || '未知用户'}`
})

const filteredDrawerRecords = computed(() => {
  if (drawerStatusFilter.value === 'all') return drawerRecords.value
  return drawerRecords.value.filter(r => r.status === drawerStatusFilter.value)
})

const fetchUsers = async () => {
  try {
    userList.value = await getUserList()
  } catch {
    // ignore
  }
}

const fetchData = async () => {
  loading.value = true
  try {
    const res = await getStudiedCards({
      userId: selectedUserId.value,
      keyword: searchKeyword.value || undefined,
      pageNum: pageNum.value,
      pageSize: pageSize.value
    })
    const data = res.data
    cardList.value = data.records || []
    total.value = data.total || 0
  } catch (err: any) {
    ElMessage.error(err.message || '获取数据失败')
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  pageNum.value = 1
  fetchData()
}

const handleReset = () => {
  selectedUserId.value = undefined
  searchKeyword.value = ''
  pageNum.value = 1
  fetchData()
}

const openHistoryDrawer = (row: StudiedCard) => {
  activeRow.value = row
  drawerPageNum.value = 1
  drawerStatusFilter.value = 'all'
  drawerRecords.value = []
  drawerTotal.value = row.studyCount || 0
  drawerVisible.value = true
  fetchDrawerHistory()
}

const fetchDrawerHistory = async () => {
  if (!activeRow.value) return
  drawerLoading.value = true
  try {
    const res = await getCardStudyHistory({
      cardId: activeRow.value.cardId,
      userId: activeRow.value.userId,
      pageNum: drawerPageNum.value,
      pageSize: drawerPageSize
    })
    drawerRecords.value = res.data.records || []
    drawerTotal.value = res.data.total ?? drawerRecords.value.length
  } catch (err: any) {
    ElMessage.error(err.message || '获取历史记录失败')
    drawerRecords.value = []
  } finally {
    drawerLoading.value = false
  }
}

const getStatusText = (status: number) => {
  switch (status) {
    case 0: return '未学'
    case 1: return '模糊'
    case 2: return '掌握'
    default: return '未知'
  }
}

const getStatusType = (status: number): '' | 'success' | 'warning' | 'info' | 'danger' => {
  switch (status) {
    case 0: return 'info'
    case 1: return 'warning'
    case 2: return 'success'
    default: return 'info'
  }
}

const formatTime = (time: string | null) => {
  if (!time) return '-'
  const date = new Date(time)
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  const hours = String(date.getHours()).padStart(2, '0')
  const minutes = String(date.getMinutes()).padStart(2, '0')
  const seconds = String(date.getSeconds()).padStart(2, '0')
  return `${year}-${month}-${day} ${hours}:${minutes}:${seconds}`
}

onMounted(() => {
  fetchUsers()
  fetchData()
})
</script>

<style scoped lang="scss">
.study-history-page {
  .history-card {
    border-radius: 12px;
    border: 1px solid var(--el-border-color-lighter);
  }

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;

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

    .header-hint {
      font-size: 12px;
      color: var(--el-text-color-secondary);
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
      width: 200px;
    }

    .filter-input {
      width: 240px;
    }

    .search-actions {
      margin-left: auto;
    }
  }

  .history-table {
    width: 100%;
    border-radius: 8px;
    overflow: hidden;

    :deep(.el-table__cell) {
      padding: 12px 0;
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
      background: linear-gradient(135deg, #3b82f6 0%, #6366f1 100%);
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

  .subject-tag {
    max-width: 100%;
    white-space: nowrap;
  }

  .front-text {
    font-size: 13px;
    color: var(--el-text-color-primary);
  }

  .history-pagination {
    margin-top: 18px;
    justify-content: flex-end;
  }
}

.drawer-body {
  height: 100%;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.drawer-summary {
  padding: 14px 16px;
  border-radius: 10px;
  background: var(--el-fill-color-lighter);
  border: 1px solid var(--el-border-color-lighter);
  display: flex;
  flex-direction: column;
  gap: 10px;

  .summary-meta {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }

  .summary-question {
    font-size: 14px;
    font-weight: 600;
    line-height: 1.5;
    color: var(--el-text-color-primary);
  }

  .summary-stats {
    display: flex;
    justify-content: space-between;
    font-size: 12px;
    color: var(--el-text-color-secondary);

    strong {
      color: var(--el-text-color-primary);
    }
  }
}

.drawer-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;

  .toolbar-title {
    font-size: 13px;
    font-weight: 600;
    color: var(--el-text-color-primary);
  }
}

.drawer-timeline-wrap {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 4px 6px 8px 2px;
}

.timeline-item-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 12px;
  border-radius: 8px;
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);

  .record-user {
    font-size: 13px;
    font-weight: 500;
    color: var(--el-text-color-primary);
  }
}

.drawer-pagination {
  padding-top: 10px;
  border-top: 1px solid var(--el-border-color-lighter);
  display: flex;
  justify-content: flex-end;
}
</style>
