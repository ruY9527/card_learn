<template>
  <el-drawer
    :model-value="visible"
    :title="title"
    direction="btt"
    size="60%"
    @update:model-value="emit('update:visible', $event)"
  >
    <div class="drawer-content" v-if="dayDetail">
      <div class="day-stats">
        <div class="day-stat-item">
          <span class="day-stat-value">{{ dayDetail.totalCount }}</span>
          <span class="day-stat-label">总学习次数</span>
        </div>
        <div class="day-stat-item mastered">
          <span class="day-stat-value">{{ dayDetail.masteredCount }}</span>
          <span class="day-stat-label">掌握</span>
        </div>
        <div class="day-stat-item fuzzy">
          <span class="day-stat-value">{{ dayDetail.fuzzyCount }}</span>
          <span class="day-stat-label">模糊</span>
        </div>
        <div class="day-stat-item again">
          <span class="day-stat-value">{{ dayDetail.againCount }}</span>
          <span class="day-stat-label">不熟</span>
        </div>
      </div>

      <div class="day-cards" v-if="dayDetail.cards && dayDetail.cards.length > 0">
        <div v-for="(card, idx) in dayDetail.cards" :key="idx" class="day-card-item">
          <div class="day-card-top">
            <span class="day-card-subject">{{ card.subjectName }}</span>
            <span class="day-card-time">{{ card.studyTime }}</span>
          </div>
          <div class="day-card-content">{{ card.frontContent }}</div>
          <div class="day-card-bottom">
            <span class="day-card-status" :class="`status-${card.status}`">
              {{ card.status === 2 ? '✓ 掌握' : card.status === 1 ? '~ 模糊' : '✗ 不熟' }}
            </span>
            <span v-if="card.source" class="day-card-source">{{ sourceLabel(card.source) }}</span>
          </div>
        </div>
      </div>
      <div class="empty-hint" v-else>
        <p>当日暂无学习记录</p>
      </div>
    </div>
    <div class="drawer-loading" v-else-if="loading">
      <div class="loading-spinner"></div>
      <p>加载中...</p>
    </div>
  </el-drawer>
</template>

<script setup lang="ts">
defineProps<{
  visible: boolean
  title: string
  loading: boolean
  dayDetail: any
}>()

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
}>()

const sourceLabel = (source: string) => {
  const map: Record<string, string> = { web: '网页端', ios: 'iOS', mini: '小程序' }
  return map[source] || source
}
</script>

<style scoped lang="scss">
.drawer-content { padding: 0 4px; }
.day-stats { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; margin-bottom: 24px; }

.day-stat-item {
  background: #f8f9fd; border-radius: 12px; padding: 16px; text-align: center;
  .day-stat-value { display: block; font-size: 24px; font-weight: 700; color: #1a1a2e; }
  .day-stat-label { display: block; font-size: 12px; color: #999; margin-top: 4px; }
  &.mastered .day-stat-value { color: #67c23a; }
  &.fuzzy .day-stat-value { color: #e6a23c; }
  &.again .day-stat-value { color: #f56c6c; }
}

.day-cards { display: flex; flex-direction: column; gap: 12px; }
.day-card-item { background: #fff; border: 1px solid #f0f0f0; border-radius: 14px; padding: 16px; }
.day-card-top { display: flex; align-items: center; justify-content: space-between; margin-bottom: 10px; }
.day-card-subject {
  font-size: 12px; font-weight: 600; color: #667eea;
  background: linear-gradient(135deg, #667eea15, #764ba215); padding: 3px 10px; border-radius: 8px;
}
.day-card-time { font-size: 12px; color: #bbb; }
.day-card-content {
  font-size: 14px; color: #333; line-height: 1.6; margin-bottom: 10px;
  display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden;
}
.day-card-bottom { display: flex; align-items: center; gap: 10px; }
.day-card-status {
  font-size: 11px; font-weight: 600; padding: 2px 8px; border-radius: 6px;
  &.status-0 { color: #9e9e9e; background: #9e9e9e15; }
  &.status-1 { color: #e6a23c; background: #e6a23c15; }
  &.status-2 { color: #67c23a; background: #67c23a15; }
}
.day-card-source { font-size: 11px; color: #bbb; }
.empty-hint { text-align: center; padding: 40px 0; color: #999; }
.drawer-loading {
  display: flex; flex-direction: column; align-items: center; justify-content: center; padding: 60px 0;
  p { font-size: 14px; color: #999; margin-top: 16px; }
}
.loading-spinner {
  width: 36px; height: 36px; border: 3px solid #f0f0f0; border-top-color: #667eea;
  border-radius: 50%; animation: spin 0.8s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }
@media (max-width: 640px) { .day-stats { grid-template-columns: repeat(2, 1fr); } }
</style>
