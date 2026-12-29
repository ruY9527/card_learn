<template>
  <section v-if="cards.length > 0" class="recommend-section">
    <div class="section-header">
      <h2>今日推荐</h2>
      <p>每个科目随机推荐一张卡片</p>
    </div>
    <div class="recommend-grid">
      <div
        v-for="card in cards"
        :key="card.cardId"
        class="recommend-card"
        @click="$router.push(`/learn/study/${card.subjectId}`)"
      >
        <div class="recommend-top-row">
          <div class="recommend-subject">{{ card.subjectName }}</div>
          <div v-if="card.status != null" class="recommend-status" :class="`status-${card.status}`">
            {{ card.status === 2 ? '✓ 掌握' : card.status === 1 ? '~ 模糊' : '✗ 未学' }}
          </div>
        </div>
        <div class="recommend-content">{{ card.frontContent }}</div>
        <div class="recommend-footer">
          <span class="difficulty" :class="`level-${card.difficultyLevel}`">
            {{ ['', '简单', '中等', '困难'][card.difficultyLevel] || '未知' }}
          </span>
          <span class="go-study">去学习 →</span>
        </div>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
defineProps<{
  cards: any[]
}>()
</script>

<style scoped lang="scss">
.recommend-section {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 40px 32px 0;
}

.section-header {
  margin-bottom: 24px;

  h2 {
    font-size: 22px;
    font-weight: 700;
    color: #1a1a2e;
    margin: 0 0 4px;
  }

  p {
    font-size: 14px;
    color: #999;
    margin: 0;
  }
}

.recommend-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 16px;
}

.recommend-card {
  background: #fff;
  border-radius: 16px;
  padding: 24px;
  border: 1px solid #f0f0f0;
  cursor: pointer;
  transition: all 0.3s;

  &:hover {
    transform: translateY(-4px);
    box-shadow: 0 12px 40px rgba(0, 0, 0, 0.06);
  }
}

.recommend-top-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}

.recommend-subject {
  font-size: 12px;
  font-weight: 600;
  color: #667eea;
  background: linear-gradient(135deg, #667eea15, #764ba215);
  padding: 4px 12px;
  border-radius: 10px;
  display: inline-block;
}

.recommend-status {
  font-size: 11px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 10px;

  &.status-0 { color: #9e9e9e; background: #9e9e9e15; }
  &.status-1 { color: #e6a23c; background: #e6a23c15; }
  &.status-2 { color: #67c23a; background: #67c23a15; }
}

.recommend-content {
  font-size: 15px;
  color: #333;
  line-height: 1.6;
  margin-bottom: 16px;
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.recommend-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.difficulty {
  font-size: 12px;
  padding: 2px 10px;
  border-radius: 8px;

  &.level-1 { background: #67c23a15; color: #67c23a; }
  &.level-2 { background: #e6a23c15; color: #e6a23c; }
  &.level-3 { background: #f56c6c15; color: #f56c6c; }
}

.go-study {
  font-size: 13px;
  color: #667eea;
  font-weight: 500;
}

@media (max-width: 768px) {
  .recommend-grid { grid-template-columns: 1fr; }
}
</style>
