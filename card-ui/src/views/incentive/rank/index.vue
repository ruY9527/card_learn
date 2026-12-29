<template>
  <div class="rank-page">
    <!-- 顶部概览与榜单切换 -->
    <el-card shadow="never" class="rank-hero-card">
      <div class="rank-hero">
        <div class="hero-left">
          <div class="hero-title-row">
            <span class="hero-title">学习排行榜</span>
            <el-tag size="small" type="warning" effect="light" round>{{ currentTabLabel }}</el-tag>
          </div>
          <p class="hero-subtitle">{{ currentTabDesc }}</p>
        </div>

        <div class="hero-right">
          <el-radio-group v-model="selectedTab" class="tab-switcher" @change="handleTabChange">
            <el-radio-button value="total">总榜</el-radio-button>
            <el-radio-button value="week">周榜</el-radio-button>
            <el-radio-button value="streak">连击榜</el-radio-button>
          </el-radio-group>
        </div>
      </div>

      <!-- 关键指标摘要 -->
      <div class="stats-strip">
        <div class="stat-pill">
          <span class="stat-label">上榜人数</span>
          <span class="stat-val">{{ total }}</span>
        </div>
        <div class="stat-pill">
          <span class="stat-label">榜首{{ metricLabel }}</span>
          <span class="stat-val accent">{{ maxMetricValue }} <small>{{ metricUnit }}</small></span>
        </div>
        <div class="stat-pill">
          <span class="stat-label">本页均值</span>
          <span class="stat-val">{{ avgMetricValue }} <small>{{ metricUnit }}</small></span>
        </div>
      </div>
    </el-card>

    <!-- Top 3 领奖台 -->
    <div v-if="pageNum === 1 && topThree.length > 0" class="podium-grid" :class="`count-${topThree.length}`">
      <div
        v-for="item in orderedPodium"
        :key="`${selectedTab}-${item.rank}-${item.nickname}`"
        class="podium-card"
        :class="`rank-${item.rank}`"
      >
        <div class="podium-crown">
          <span class="rank-ribbon">TOP {{ item.rank }}</span>
        </div>
        <div class="podium-avatar" :style="{ background: getAvatarGradient(item.nickname) }">
          {{ getInitial(item.nickname) }}
        </div>
        <div class="podium-name">{{ item.nickname || '匿名学习者' }}</div>
        <div class="podium-level">
          <el-tag size="small" effect="plain" round>Lv.{{ item.level || 1 }}</el-tag>
          <span class="level-title">{{ item.levelName || '初学阶段' }}</span>
        </div>
        <div class="podium-score">
          <span class="score-num">{{ getMetricValue(item) }}</span>
          <span class="score-unit">{{ metricUnit }}</span>
        </div>
      </div>
    </div>

    <!-- 完整榜单表格 -->
    <el-card shadow="never" class="rank-table-card">
      <template #header>
        <div class="table-header">
          <span class="table-title">完整榜单明细</span>
          <span class="table-hint">共 {{ total }} 位学习者参与排行</span>
        </div>
      </template>

      <el-table :data="rankData" v-loading="loading" stripe class="rank-table">
        <el-table-column label="排名" width="90" align="center">
          <template #default="{ row }">
            <span class="rank-badge" :class="row.rank <= 3 ? `top-${row.rank}` : 'normal'">
              {{ row.rank }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="学习者" min-width="220">
          <template #default="{ row }">
            <div class="user-cell">
              <div class="user-avatar" :style="{ background: getAvatarGradient(row.nickname) }">
                {{ getInitial(row.nickname) }}
              </div>
              <div class="user-meta">
                <span class="user-name">{{ row.nickname || '匿名学习者' }}</span>
                <span v-if="row.rank === 1" class="leader-badge">当前榜首</span>
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="等级" width="180" align="center">
          <template #default="{ row }">
            <div class="level-cell">
              <el-tag size="small" :type="getLevelTagType(row.level)" effect="light" round>
                Lv.{{ row.level || 1 }}
              </el-tag>
              <span class="level-name">{{ row.levelName || '初学阶段' }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column :label="metricLabel" min-width="280">
          <template #default="{ row }">
            <div class="metric-cell">
              <div class="metric-bar-wrap">
                <div
                  class="metric-bar-fill"
                  :class="row.rank <= 3 ? `top-${row.rank}` : 'normal'"
                  :style="{ width: `${getProgressPercent(row)}%` }"
                />
              </div>
              <div class="metric-text">
                <span class="metric-value">{{ getMetricValue(row) }}</span>
                <span class="metric-unit">{{ metricUnit }}</span>
              </div>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="pageNum"
        v-model:page-size="pageSize"
        :total="total"
        layout="total, prev, pager, next"
        class="rank-pagination"
        @current-change="fetchData"
      />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { getTotalRank, getWeekRank, getStreakRank } from '@/api/incentive'
import type { RankItem } from '@/api/types'

const selectedTab = ref<'total' | 'week' | 'streak'>('total')
const loading = ref(false)
const rankData = ref<RankItem[]>([])
const pageNum = ref(1)
const pageSize = ref(20)
const total = ref(0)

const currentTabLabel = computed(() => {
  if (selectedTab.value === 'total') return '累计总榜'
  if (selectedTab.value === 'week') return '本周学习榜'
  return '连续打卡榜'
})

const currentTabDesc = computed(() => {
  if (selectedTab.value === 'total') return '按历史累计总经验值实时排序，记录长期投入与成长'
  if (selectedTab.value === 'week') return '按本周完成复习卡片数量统计，展现近期学习冲劲'
  return '按连续学习打卡天数排行，激励每日坚持习惯养成'
})

const metricLabel = computed(() => {
  if (selectedTab.value === 'total') return '总经验'
  if (selectedTab.value === 'week') return '本周学习数'
  return '连续天数'
})

const metricUnit = computed(() => {
  if (selectedTab.value === 'total') return 'EXP'
  if (selectedTab.value === 'week') return '张'
  return '天'
})

const getMetricValue = (row: RankItem): number => {
  if (selectedTab.value === 'total') return Number(row.totalExp ?? 0)
  if (selectedTab.value === 'week') return Number(row.weekLearnCount ?? 0)
  return Number(row.currentStreak ?? 0)
}

const maxMetricValue = computed(() => {
  if (rankData.value.length === 0) return 0
  return Math.max(...rankData.value.map((item) => getMetricValue(item)), 0)
})

const avgMetricValue = computed(() => {
  if (rankData.value.length === 0) return 0
  const sum = rankData.value.reduce((acc, item) => acc + getMetricValue(item), 0)
  return Math.round(sum / rankData.value.length)
})

const topThree = computed(() => rankData.value.slice(0, 3))

const orderedPodium = computed(() => {
  const list = topThree.value
  if (list.length === 3) {
    // 经典领奖台顺序：第2名在左、第1名居中抬高、第3名在右
    return [list[1], list[0], list[2]]
  }
  return list
})

const getProgressPercent = (row: RankItem): number => {
  const max = maxMetricValue.value
  const val = getMetricValue(row)
  if (max <= 0 || val <= 0) return 4
  return Math.max(Math.round((val / max) * 100), 6)
}

const getInitial = (name?: string): string => {
  const text = (name || '学').trim()
  return text.slice(0, 1).toUpperCase()
}

const AVATAR_GRADIENTS = [
  'linear-gradient(135deg, #6366f1 0%, #8b5cf6 100%)',
  'linear-gradient(135deg, #0ea5e9 0%, #06b6d4 100%)',
  'linear-gradient(135deg, #f59e0b 0%, #f97316 100%)',
  'linear-gradient(135deg, #10b981 0%, #14b8a6 100%)',
  'linear-gradient(135deg, #ec4899 0%, #f43f5e 100%)',
  'linear-gradient(135deg, #3b82f6 0%, #6366f1 100%)'
]

const getAvatarGradient = (name?: string): string => {
  const text = name || ''
  let hash = 0
  for (let i = 0; i < text.length; i++) {
    hash = (hash * 31 + text.charCodeAt(i)) % AVATAR_GRADIENTS.length
  }
  return AVATAR_GRADIENTS[Math.abs(hash) % AVATAR_GRADIENTS.length]
}

const getLevelTagType = (level?: number): '' | 'success' | 'warning' | 'danger' | 'info' => {
  const lv = level || 1
  if (lv >= 8) return 'danger'
  if (lv >= 5) return 'warning'
  if (lv >= 3) return 'success'
  return 'info'
}

const handleTabChange = () => {
  pageNum.value = 1
  fetchData()
}

const fetchData = async () => {
  loading.value = true
  try {
    const params = { pageNum: pageNum.value, pageSize: pageSize.value }
    let res
    if (selectedTab.value === 'total') {
      res = await getTotalRank(params)
    } else if (selectedTab.value === 'week') {
      res = await getWeekRank(params)
    } else {
      res = await getStreakRank(params)
    }
    rankData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch (e) {
    console.error('获取排行榜失败:', e)
  } finally {
    loading.value = false
  }
}

onMounted(() => fetchData())
</script>

<style scoped lang="scss">
.rank-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.rank-hero-card {
  border-radius: 14px;
  border: 1px solid var(--el-border-color-lighter);
  background: linear-gradient(135deg, var(--el-bg-color) 0%, var(--el-fill-color-lighter) 100%);
}

.rank-hero {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
}

.hero-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.hero-title {
  font-size: 20px;
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.hero-subtitle {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.stats-strip {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 18px;
}

.stat-pill {
  min-width: 148px;
  padding: 12px 16px;
  border-radius: 10px;
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);
  display: flex;
  flex-direction: column;
  gap: 4px;

  .stat-label {
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }

  .stat-val {
    font-size: 20px;
    font-weight: 700;
    color: var(--el-text-color-primary);
    font-variant-numeric: tabular-nums;

    &.accent {
      color: var(--el-color-primary);
    }

    small {
      font-size: 12px;
      font-weight: 500;
      color: var(--el-text-color-secondary);
    }
  }
}

.podium-grid {
  display: grid;
  gap: 16px;
  align-items: end;

  &.count-1 {
    grid-template-columns: minmax(260px, 420px);
    justify-content: center;
  }

  &.count-2 {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  &.count-3 {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

.podium-card {
  position: relative;
  border-radius: 14px;
  padding: 22px 20px 20px;
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);
  box-shadow: 0 4px 16px rgba(15, 23, 42, 0.05);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  transition: transform 0.2s ease, box-shadow 0.2s ease;

  &:hover {
    transform: translateY(-2px);
    box-shadow: 0 10px 24px rgba(15, 23, 42, 0.1);
  }

  &.rank-1 {
    padding-top: 28px;
    background: linear-gradient(180deg, rgba(251, 191, 36, 0.16) 0%, var(--el-bg-color) 65%);
    border-color: rgba(245, 158, 11, 0.45);

    .rank-ribbon {
      background: linear-gradient(135deg, #f59e0b 0%, #fbbf24 100%);
      color: #fff;
    }
  }

  &.rank-2 {
    background: linear-gradient(180deg, rgba(148, 163, 184, 0.15) 0%, var(--el-bg-color) 65%);
    border-color: rgba(148, 163, 184, 0.45);

    .rank-ribbon {
      background: linear-gradient(135deg, #64748b 0%, #94a3b8 100%);
      color: #fff;
    }
  }

  &.rank-3 {
    background: linear-gradient(180deg, rgba(217, 119, 6, 0.12) 0%, var(--el-bg-color) 65%);
    border-color: rgba(180, 83, 9, 0.35);

    .rank-ribbon {
      background: linear-gradient(135deg, #b45309 0%, #d97706 100%);
      color: #fff;
    }
  }
}

.rank-ribbon {
  display: inline-block;
  padding: 3px 12px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.5px;
}

.podium-avatar {
  width: 56px;
  height: 56px;
  border-radius: 50%;
  color: #fff;
  font-size: 22px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 6px 14px rgba(15, 23, 42, 0.16);
}

.podium-name {
  font-size: 16px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.podium-level {
  display: flex;
  align-items: center;
  gap: 8px;

  .level-title {
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }
}

.podium-score {
  display: flex;
  align-items: baseline;
  gap: 4px;
  margin-top: 2px;

  .score-num {
    font-size: 26px;
    font-weight: 800;
    color: var(--el-text-color-primary);
    font-variant-numeric: tabular-nums;
  }

  .score-unit {
    font-size: 12px;
    font-weight: 500;
    color: var(--el-text-color-secondary);
  }
}

.rank-table-card {
  border-radius: 14px;
  border: 1px solid var(--el-border-color-lighter);
}

.table-header {
  display: flex;
  justify-content: space-between;
  align-items: center;

  .table-title {
    font-size: 15px;
    font-weight: 600;
    color: var(--el-text-color-primary);
  }

  .table-hint {
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }
}

.rank-table {
  width: 100%;

  :deep(.el-table__cell) {
    padding: 13px 0;
  }
}

.rank-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  border-radius: 50%;
  font-size: 13px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;

  &.top-1 {
    background: linear-gradient(135deg, #f59e0b 0%, #fbbf24 100%);
    color: #fff;
    box-shadow: 0 3px 8px rgba(245, 158, 11, 0.35);
  }

  &.top-2 {
    background: linear-gradient(135deg, #64748b 0%, #94a3b8 100%);
    color: #fff;
  }

  &.top-3 {
    background: linear-gradient(135deg, #b45309 0%, #d97706 100%);
    color: #fff;
  }

  &.normal {
    background: var(--el-fill-color);
    color: var(--el-text-color-regular);
  }
}

.user-cell {
  display: flex;
  align-items: center;
  gap: 12px;
}

.user-avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  color: #fff;
  font-size: 14px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.user-meta {
  display: flex;
  align-items: center;
  gap: 8px;
}

.user-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.leader-badge {
  font-size: 11px;
  font-weight: 600;
  color: #b45309;
  background: rgba(251, 191, 36, 0.2);
  padding: 1px 8px;
  border-radius: 999px;
}

.level-cell {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;

  .level-name {
    font-size: 13px;
    color: var(--el-text-color-secondary);
  }
}

.metric-cell {
  display: flex;
  align-items: center;
  gap: 16px;
  padding-right: 12px;
}

.metric-bar-wrap {
  flex: 1;
  height: 8px;
  border-radius: 999px;
  background: var(--el-fill-color);
  overflow: hidden;
}

.metric-bar-fill {
  height: 100%;
  border-radius: 999px;
  transition: width 0.4s ease;

  &.top-1 {
    background: linear-gradient(90deg, #f59e0b 0%, #fbbf24 100%);
  }

  &.top-2 {
    background: linear-gradient(90deg, #64748b 0%, #94a3b8 100%);
  }

  &.top-3 {
    background: linear-gradient(90deg, #b45309 0%, #d97706 100%);
  }

  &.normal {
    background: linear-gradient(90deg, #3b82f6 0%, #60a5fa 100%);
  }
}

.metric-text {
  min-width: 78px;
  text-align: right;
  font-variant-numeric: tabular-nums;

  .metric-value {
    font-size: 16px;
    font-weight: 700;
    color: var(--el-text-color-primary);
  }

  .metric-unit {
    margin-left: 4px;
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }
}

.rank-pagination {
  margin-top: 18px;
  justify-content: flex-end;
}

@media (max-width: 768px) {
  .podium-grid.count-2,
  .podium-grid.count-3 {
    grid-template-columns: 1fr;
  }

  .stat-pill {
    flex: 1;
    min-width: 110px;
  }
}
</style>
