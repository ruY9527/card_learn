<template>
  <div class="learn-subpage">
    <div class="subpage-header">
      <el-button link @click="$router.push('/learn/home')">返回学习中心</el-button>
      <h2>学习报告与激励总览</h2>
      <el-button type="primary" @click="loadAll">刷新</el-button>
    </div>

    <el-row :gutter="14" style="margin-bottom: 16px">
      <el-col :span="6"><el-card><el-statistic title="当前等级" :value="levelInfo.level || 1" prefix="Lv." /></el-card></el-col>
      <el-col :span="6"><el-card><el-statistic title="总经验值" :value="levelInfo.totalExp || 0" /></el-card></el-col>
      <el-col :span="6"><el-card><el-statistic title="连续学习天数" :value="streakInfo.currentStreak || 0" suffix="天" /></el-card></el-col>
      <el-col :span="6"><el-card><el-statistic title="薄弱知识点" :value="weakPoints.length" suffix="个" /></el-card></el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :span="14">
        <el-card>
          <template #header><span>薄弱知识点（优先攻克）</span></template>
          <el-table :data="weakPoints" v-loading="loading" border size="small" max-height="360">
            <el-table-column prop="cardId" label="ID" width="75" />
            <el-table-column prop="frontContent" label="题目" min-width="220" show-overflow-tooltip />
            <el-table-column prop="failCount" label="遗忘次数" width="90" />
            <el-table-column label="操作" width="90">
              <template #default="{ row }">
                <el-button link type="primary" @click="$router.push(row.subjectId ? `/learn/study/${row.subjectId}` : '/learn/study')">
                  去攻克
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
      <el-col :span="10">
        <el-card>
          <template #header><span>已解锁成就 ({{ achievements.length }})</span></template>
          <div class="badge-list">
            <el-tag
              v-for="a in achievements"
              :key="a.achievementId || a.id"
              :type="a.unlocked ? 'success' : 'info'"
              style="margin: 4px"
            >
              {{ a.name || a.achievementName }}
            </el-tag>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import request from '@/api/request'

const loading = ref(false)
const levelInfo = ref<any>({})
const streakInfo = ref<any>({})
const weakPoints = ref<any[]>([])
const achievements = ref<any[]>([])

const loadAll = async () => {
  loading.value = true
  try {
    const [lvRes, streakRes, weakRes, achRes]: any[] = await Promise.allSettled([
      request.get('/incentive/level'),
      request.get('/incentive/streak'),
      request.get('/report/weak-points'),
      request.get('/incentive/achievements')
    ])
    if (lvRes.status === 'fulfilled') levelInfo.value = lvRes.value.data || {}
    if (streakRes.status === 'fulfilled') streakInfo.value = streakRes.value.data || {}
    if (weakRes.status === 'fulfilled') weakPoints.value = weakRes.value.data?.records || weakRes.value.data || []
    if (achRes.status === 'fulfilled') achievements.value = achRes.value.data || []
  } finally {
    loading.value = false
  }
}

onMounted(loadAll)
</script>

<style scoped>
.learn-subpage {
  max-width: 1120px;
  margin: 0 auto;
  padding: 20px;
}
.subpage-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
}
.badge-list {
  display: flex;
  flex-wrap: wrap;
}
</style>
