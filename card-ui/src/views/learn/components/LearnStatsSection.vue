<template>
  <section class="stats-section">
    <div class="stats-grid">
      <div class="stat-card clickable" @click="$router.push('/learn/study?status=learned')">
        <div class="stat-icon" style="background: linear-gradient(135deg, #667eea20, #667eea40); color: #667eea;">📖</div>
        <div class="stat-info">
          <div class="stat-value">{{ stats.totalLearnRecords || 0 }}</div>
          <div class="stat-label">已学习</div>
        </div>
      </div>
      <div class="stat-card clickable" @click="$router.push('/learn/study?status=mastered')">
        <div class="stat-icon" style="background: linear-gradient(135deg, #67c23a20, #67c23a40); color: #67c23a;">✅</div>
        <div class="stat-info">
          <div class="stat-value">{{ stats.masteredCount || 0 }}</div>
          <div class="stat-label">已掌握</div>
        </div>
      </div>
      <div class="stat-card clickable" @click="$router.push('/learn/study?status=review')">
        <div class="stat-icon" style="background: linear-gradient(135deg, #e6a23c20, #e6a23c40); color: #e6a23c;">🔄</div>
        <div class="stat-info">
          <div class="stat-value">{{ stats.fuzzyCount || 0 }}</div>
          <div class="stat-label">待复习</div>
        </div>
      </div>
      <div class="stat-card clickable" @click="$router.push('/learn/heatmap')">
        <div class="stat-icon" style="background: linear-gradient(135deg, #f56c6c20, #f56c6c40); color: #f56c6c;">🔥</div>
        <div class="stat-info">
          <div class="stat-value">{{ stats.learnDays || 0 }}</div>
          <div class="stat-label">学习天数</div>
        </div>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
defineProps<{
  stats: Record<string, any>
}>()
</script>

<style scoped lang="scss">
.stats-section { max-width: min(1680px, 94vw); margin: 0 auto; padding: 24px 32px; }
.stats-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 20px; }

.stat-card {
  background: #fff;
  border-radius: 16px;
  padding: 24px;
  display: flex;
  align-items: center;
  gap: 16px;
  border: 1px solid #f0f0f0;
  transition: all 0.3s;

  &:hover {
    box-shadow: 0 8px 30px rgba(0, 0, 0, 0.06);
  }

  &.clickable {
    cursor: pointer;

    &:hover {
      transform: translateY(-2px);
      border-color: #667eea40;
    }
  }
}

.stat-icon {
  width: 48px;
  height: 48px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  flex-shrink: 0;
}

.stat-value {
  font-size: 28px;
  font-weight: 800;
  color: #1a1a2e;
}

.stat-label {
  font-size: 13px;
  color: #999;
  margin-top: 2px;
}

@media (max-width: 768px) {
  .stats-grid { grid-template-columns: repeat(2, 1fr); }
}
</style>
