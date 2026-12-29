<template>
  <div class="smart-review-wrap" v-if="queue">
    <div class="smart-review-banner" :class="{ overload: queue.overloadCount > 0 }">
      <div class="smart-review-info">
        <span class="smart-review-title">今日智能复习</span>
        <span class="smart-review-desc">
          共到期 {{ queue.totalDueCount }} 张 · 每日上限 {{ queue.dailyCap }} 张 · 已优先推荐 {{ queue.recommendedCards.length }} 张
        </span>
        <span class="smart-review-overload" v-if="queue.overloadCount > 0">
          仍有 {{ queue.overloadCount }} 张积压，建议分散到未来几天避免堆积
        </span>
      </div>
      <div class="smart-review-actions">
        <span class="risk-legend" v-if="highRiskCount > 0">高危 {{ highRiskCount }} 张</span>
        <el-button v-if="queue.overloadCount > 0" type="primary" size="small" :loading="rebalancing" @click="emit('rebalance')">
          一键分散到未来 5 天
        </el-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import type { SmartReviewQueueVO } from '@/api/learn'

defineProps<{
  queue: SmartReviewQueueVO | null
  highRiskCount: number
  rebalancing: boolean
}>()
const emit = defineEmits<{ (e: 'rebalance'): void }>()
</script>

<style scoped lang="scss">
.smart-review-wrap { width: 100%; margin: 16px auto 0; box-sizing: border-box; }
.smart-review-banner {
  display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap;
  padding: 12px 18px; border-radius: 14px; background: var(--el-bg-color, #fff); border: 1px solid var(--el-border-color-lighter, #e8ebf5);
  box-shadow: 0 4px 16px rgba(26, 29, 38, 0.04);
  &.overload { border-color: #f3d19e; background: #fdf6ec; }
  .smart-review-info { display: flex; flex-direction: column; gap: 4px; min-width: 0; }
  .smart-review-title { font-size: 13px; font-weight: 600; color: var(--el-text-color-primary, #1a1d26); }
  .smart-review-desc { font-size: 12px; color: var(--el-text-color-secondary, #606266); }
  .smart-review-overload { font-size: 12px; color: #b8741a; }
  .smart-review-actions { display: flex; align-items: center; gap: 10px; flex-shrink: 0; }
  .risk-legend { font-size: 12px; font-weight: 600; color: #f56c6c; }
}
</style>
