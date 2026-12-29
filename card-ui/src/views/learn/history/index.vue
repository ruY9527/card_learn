<template>
  <div class="learn-subpage-shell">
    <LearnSubpageHeader title="学习历史与个人笔记">
      <template #actions>
        <el-button type="primary" @click="reloadActive">刷新</el-button>
      </template>
    </LearnSubpageHeader>

    <div class="learn-subpage">
    <el-card>
      <el-tabs v-model="activeTab" @tab-change="reloadActive">
        <el-tab-pane label="学习历史记录" name="history">
          <el-table :data="historyList" v-loading="loading" border>
            <el-table-column prop="cardId" label="卡片ID" width="90" />
            <el-table-column prop="frontContent" label="题目" min-width="260" show-overflow-tooltip />
            <el-table-column prop="subjectName" label="科目" width="130" />
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="row.status === 2 ? 'success' : row.status === 1 ? 'warning' : 'danger'" size="small">
                  {{ row.status === 2 ? '掌握' : row.status === 1 ? '模糊' : '不熟' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="updateTime" label="学习时间" width="170" />
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="我的个人笔记" name="notes">
          <el-table :data="noteList" v-loading="loading" border>
            <el-table-column prop="cardId" label="卡片ID" width="90" />
            <el-table-column prop="cardFront" label="关联题目" min-width="200" show-overflow-tooltip />
            <el-table-column prop="content" label="笔记内容" min-width="280" show-overflow-tooltip />
            <el-table-column prop="updateTime" label="更新时间" width="170" />
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </el-card>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import request from '@/api/request'
import LearnSubpageHeader from '../components/LearnSubpageHeader.vue'

const activeTab = ref('history')
const loading = ref(false)
const historyList = ref<any[]>([])
const noteList = ref<any[]>([])

const loadHistory = async () => {
  loading.value = true
  try {
    const res: any = await request.get('/learning/studied-cards', { params: { pageNum: 1, pageSize: 50 } })
    historyList.value = res.data?.records || res.data || []
  } catch {
    historyList.value = []
  } finally {
    loading.value = false
  }
}

const loadNotes = async () => {
  loading.value = true
  try {
    const res: any = await request.get('/miniprogram/note/list', { params: { pageNum: 1, pageSize: 50 } })
    noteList.value = res.data?.records || res.data || []
  } catch {
    noteList.value = []
  } finally {
    loading.value = false
  }
}

const reloadActive = () => {
  if (activeTab.value === 'history') {
    loadHistory()
  } else {
    loadNotes()
  }
}

onMounted(loadHistory)
</script>

<style scoped>
.learn-subpage-shell {
  min-height: 100vh;
  background: var(--el-bg-color-page, #f5f7fb);
}
.learn-subpage {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 20px 28px 40px;
}
</style>
