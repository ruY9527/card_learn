<template>
  <section v-if="briefing" class="briefing-section">
    <div class="briefing-card">
      <div class="briefing-head">
        <div class="briefing-title-wrap">
          <span class="briefing-badge">今日备考晨报</span>
          <span class="briefing-date">{{ briefing.date }}</span>
          <span v-if="briefing.hasActiveRoadmap" class="briefing-roadmap">
            {{ briefing.roadmapTitle || '活跃路线图' }} · 距考 {{ briefing.daysToExam }} 天
          </span>
        </div>
        <el-button type="primary" size="small" class="briefing-go" @click="router.push('/learn/study')">
          一键开刷
        </el-button>
      </div>
      <div class="briefing-metrics">
        <div class="briefing-metric" @click="router.push('/learn/study?status=review')">
          <span class="briefing-metric-value">{{ briefing.todayDueReviewCount }}</span>
          <span class="briefing-metric-label">今日到期复习</span>
        </div>
        <div class="briefing-metric" @click="router.push('/learn/roadmap')">
          <span class="briefing-metric-value">{{ briefing.todayNewCardCount }}</span>
          <span class="briefing-metric-label">路线图待新学</span>
        </div>
        <div class="briefing-metric" @click="router.push('/learn/sprint')">
          <span class="briefing-metric-value">{{ briefing.highRiskCards.length }}</span>
          <span class="briefing-metric-label">考前高危卡</span>
        </div>
        <div class="briefing-metric" @click="router.push('/learn/wrong-book')">
          <span class="briefing-metric-value">{{ briefing.recentWrongCount }}</span>
          <span class="briefing-metric-label">近 7 天错题</span>
        </div>
        <div class="briefing-metric">
          <span class="briefing-metric-value">{{ briefing.currentStreak }}</span>
          <span class="briefing-metric-label">连续打卡(天)</span>
        </div>
      </div>
      <div class="briefing-advice">{{ briefing.advice }}</div>
      <div v-if="briefing.highRiskCards.length > 0" class="briefing-risk-row">
        <span class="briefing-risk-label">优先抢救：</span>
        <span
          v-for="riskCard in briefing.highRiskCards"
          :key="riskCard.cardId"
          class="briefing-risk-chip"
          @click="router.push('/learn/study')"
        >{{ riskCard.frontContent }}</span>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { useRouter } from 'vue-router'
import type { DailyBriefingVO } from '@/api/briefing'

defineProps<{ briefing: DailyBriefingVO | null }>()
const router = useRouter()
</script>

<style scoped lang="scss">
.briefing-section {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 24px 32px 0;
}
.briefing-card {
  background: #fff;
  border-radius: 20px;
  padding: 24px 28px;
  border: 1px solid #e8ebf5;
  box-shadow: 0 6px 24px rgba(26, 29, 38, 0.04);
}
.briefing-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 18px;
  flex-wrap: wrap;
}
.briefing-title-wrap {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.briefing-badge {
  font-size: 14px;
  font-weight: 700;
  color: #4F63F0;
  background: #4F63F015;
  padding: 4px 12px;
  border-radius: 10px;
}
.briefing-date, .briefing-roadmap {
  font-size: 12px;
  color: #909399;
}
.briefing-metrics {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 12px;
}
.briefing-metric {
  background: #f8f9fd;
  border-radius: 12px;
  padding: 14px 12px;
  text-align: center;
  cursor: pointer;
  transition: background 0.2s;
  &:hover { background: #eef1fc; }
}
.briefing-metric-value {
  display: block;
  font-size: 24px;
  font-weight: 800;
  color: #1a1a2e;
  line-height: 1.2;
}
.briefing-metric-label {
  display: block;
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
}
.briefing-advice {
  margin-top: 16px;
  padding: 10px 14px;
  border-radius: 10px;
  background: #4F63F00d;
  color: #3d4b8c;
  font-size: 13px;
  line-height: 1.6;
}
.briefing-risk-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 12px;
}
.briefing-risk-label {
  font-size: 12px;
  color: #909399;
  flex-shrink: 0;
}
.briefing-risk-chip {
  font-size: 12px;
  color: #c45656;
  background: #fef0f0;
  border-radius: 8px;
  padding: 4px 10px;
  max-width: 260px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  cursor: pointer;
}
@media (max-width: 768px) {
  .briefing-metrics { grid-template-columns: repeat(2, 1fr); }
  .briefing-section { padding: 24px 16px 0; }
}
</style>
