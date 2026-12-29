<template>
  <aside class="study-side-panel">
    <!-- 本次会话统计 -->
    <section class="panel-card">
      <div class="panel-header">
        <span class="panel-title">本次学习看板</span>
        <span class="timer-pill">{{ formattedElapsed }}</span>
      </div>

      <div class="session-stats-grid">
        <div class="mini-stat">
          <span class="stat-num mastered">{{ sessionCounts.mastered }}</span>
          <span class="stat-label">掌握</span>
        </div>
        <div class="mini-stat">
          <span class="stat-num fuzzy">{{ sessionCounts.fuzzy }}</span>
          <span class="stat-label">模糊</span>
        </div>
        <div class="mini-stat">
          <span class="stat-num again">{{ sessionCounts.again }}</span>
          <span class="stat-label">不熟</span>
        </div>
      </div>

      <div class="accuracy-row">
        <div class="accuracy-meta">
          <span>掌握率</span>
          <strong>{{ accuracyPercent }}%</strong>
        </div>
        <el-progress
          :percentage="accuracyPercent"
          :show-text="false"
          :stroke-width="7"
          color="#10b981"
        />
      </div>

      <div class="quick-actions">
        <el-button size="small" plain :icon="Sort" @click="emit('shuffle')">
          随机乱序
        </el-button>
        <el-button
          size="small"
          plain
          :icon="RefreshLeft"
          :disabled="!canUndo"
          @click="emit('undo')"
        >
          撤销评分
        </el-button>
      </div>
    </section>

    <!-- 队列导航 -->
    <section class="panel-card queue-card">
      <div class="panel-header">
        <span class="panel-title">卡片队列</span>
        <span class="queue-counter">{{ currentIndex + 1 }} / {{ cards.length }}</span>
      </div>

      <div class="queue-list">
        <button
          v-for="item in visibleQueue"
          :key="`${item.index}-${item.card.cardId}`"
          type="button"
          class="queue-item"
          :class="{ active: item.index === currentIndex }"
          @click="emit('jump', item.index)"
        >
          <span class="q-idx">{{ item.index + 1 }}</span>
          <span class="q-title">{{ cleanText(item.card.frontContent) }}</span>
          <span class="q-dot" :class="`st-${item.card.status ?? 'none'}`" />
        </button>
      </div>
    </section>

    <!-- 快捷键速查 -->
    <section class="panel-card shortcut-card">
      <div class="panel-header">
        <span class="panel-title">快捷键速查</span>
        <el-button link type="primary" size="small" @click="emit('help')">全部</el-button>
      </div>
      <div class="shortcut-grid">
        <div class="shortcut-row"><kbd>Space</kbd><span>翻面 / 展开挖空</span></div>
        <div class="shortcut-row"><kbd>1 2 3</kbd><span>不熟 / 模糊 / 掌握</span></div>
        <div class="shortcut-row"><kbd>← →</kbd><span>切换上下张</span></div>
        <div class="shortcut-row"><kbd>Z</kbd><span>撤销上一次评分</span></div>
        <div class="shortcut-row"><kbd>F</kbd><span>专注模式开关</span></div>
      </div>
    </section>
  </aside>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { Sort, RefreshLeft } from '@element-plus/icons-vue'

const props = defineProps<{
  cards: any[]
  currentIndex: number
  elapsedSeconds: number
  sessionCounts: { mastered: number; fuzzy: number; again: number }
  canUndo: boolean
}>()

const emit = defineEmits<{
  (e: 'jump', index: number): void
  (e: 'shuffle'): void
  (e: 'undo'): void
  (e: 'help'): void
}>()

const formattedElapsed = computed(() => {
  const s = Math.max(0, props.elapsedSeconds)
  const mins = String(Math.floor(s / 60)).padStart(2, '0')
  const secs = String(s % 60).padStart(2, '0')
  return `${mins}:${secs}`
})

const totalRated = computed(
  () => props.sessionCounts.mastered + props.sessionCounts.fuzzy + props.sessionCounts.again
)

const accuracyPercent = computed(() => {
  if (totalRated.value === 0) return 0
  return Math.round((props.sessionCounts.mastered / totalRated.value) * 100)
})

const visibleQueue = computed(() => {
  const start = Math.max(0, props.currentIndex - 2)
  const end = Math.min(props.cards.length, start + 7)
  const adjustedStart = Math.max(0, end - 7)
  return props.cards.slice(adjustedStart, end).map((card, offset) => ({
    card,
    index: adjustedStart + offset
  }))
})

const cleanText = (raw?: string): string => {
  if (!raw) return '未命名卡片'
  return raw
    .replace(/\$\$?[\s\S]*?\$\$?/g, '[公式]')
    .replace(/[#>*_`~]+/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, 34)
}
</script>

<style scoped lang="scss">
.study-side-panel {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.panel-card {
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
  border-radius: 16px;
  padding: 16px;
  box-shadow: 0 4px 16px rgba(15, 23, 42, 0.04);
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.panel-title {
  font-size: 13.5px;
  font-weight: 700;
  color: var(--el-text-color-primary, #1a1d26);
}

.timer-pill {
  font-size: 12px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: var(--el-color-primary, #4f63f0);
  background: var(--el-color-primary-light-9, #eef1ff);
  padding: 2px 10px;
  border-radius: 999px;
}

.session-stats-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
}

.mini-stat {
  border-radius: 10px;
  padding: 10px 6px;
  background: var(--el-fill-color-lighter, #f5f7fb);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;

  .stat-num {
    font-size: 20px;
    font-weight: 800;
    font-variant-numeric: tabular-nums;
    line-height: 1.1;

    &.mastered { color: #10b981; }
    &.fuzzy { color: #f59e0b; }
    &.again { color: #ef4444; }
  }

  .stat-label {
    font-size: 11px;
    color: var(--el-text-color-secondary, #6b7280);
  }
}

.accuracy-row {
  margin-top: 12px;

  .accuracy-meta {
    display: flex;
    justify-content: space-between;
    font-size: 12px;
    color: var(--el-text-color-secondary, #6b7280);
    margin-bottom: 5px;

    strong {
      color: var(--el-text-color-primary, #1a1d26);
      font-variant-numeric: tabular-nums;
    }
  }
}

.quick-actions {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 8px;
  margin-top: 12px;

  .el-button {
    margin-left: 0;
  }
}

.queue-counter {
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  color: var(--el-text-color-secondary, #8c93a3);
}

.queue-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.queue-item {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border-radius: 10px;
  border: 1px solid transparent;
  background: var(--el-fill-color-lighter, #f7f8fc);
  color: var(--el-text-color-regular, #374151);
  cursor: pointer;
  text-align: left;
  transition: all 0.16s ease;

  &:hover {
    border-color: var(--el-color-primary-light-5, #a5b4fc);
    background: var(--el-color-primary-light-9, #eef1ff);
  }

  &.active {
    border-color: var(--el-color-primary, #4f63f0);
    background: var(--el-color-primary-light-9, #eef1ff);
    color: var(--el-color-primary, #4f63f0);
    font-weight: 600;
  }
}

.q-idx {
  width: 22px;
  height: 22px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 700;
  background: var(--el-bg-color, #fff);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  font-variant-numeric: tabular-nums;
}

.q-title {
  flex: 1;
  min-width: 0;
  font-size: 12.5px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.q-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  flex-shrink: 0;
  background: #cbd5e1;

  &.st-0 { background: #ef4444; }
  &.st-1 { background: #f59e0b; }
  &.st-2 { background: #10b981; }
}

.shortcut-grid {
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.shortcut-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: var(--el-text-color-secondary, #6b7280);

  kbd {
    font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
    font-size: 11px;
    font-weight: 600;
    color: var(--el-text-color-primary, #1f2937);
    background: var(--el-fill-color-lighter, #f3f4f6);
    border: 1px solid var(--el-border-color, #d1d5db);
    border-radius: 5px;
    padding: 1px 6px;
  }
}
</style>
