<template>
  <section v-if="resources.length > 0" class="external-resource-bar">
    <div class="bar-head">
      <div class="bar-title-wrap">
        <span class="bar-title">本卡延伸资料（{{ resources.length }}）</span>
        <span v-if="highlightRecommend" class="recommend-badge">
          高危/易忘 · 建议分屏对照讲解攻克盲区
        </span>
      </div>
      <span class="bar-hint">点击任意资料在右侧分屏同步查看</span>
    </div>

    <div class="chip-list">
      <button
        v-for="item in resources"
        :key="item.resourceId"
        type="button"
        class="resource-chip"
        :class="{ broken: item.linkStatus === 'BROKEN' }"
        @click="emit('open-split', item)"
      >
        <span class="type-pill" :class="`type-${String(item.resourceType || 'ARTICLE').toLowerCase()}`">
          {{ resourceTypeLabel(item.resourceType) }}
        </span>
        <span class="platform-pill">{{ platformLabel(item.platform) }}</span>
        <span v-if="item.startSeconds" class="time-pill">
          {{ formatResourceTimestamp(item.startSeconds) }}
        </span>
        <span class="chip-title">{{ item.title }}</span>
      </button>
    </div>
  </section>
</template>

<script setup lang="ts">
import type { CardResourceVO } from '@/api/cardResource'
import {
  formatResourceTimestamp,
  platformLabel,
  resourceTypeLabel
} from '@/utils/cardResourceFormat'

defineProps<{
  resources: CardResourceVO[]
  highlightRecommend?: boolean
}>()

const emit = defineEmits<{
  (e: 'open-split', item: CardResourceVO): void
}>()
</script>

<style scoped lang="scss">
.external-resource-bar {
  margin-top: 14px;
  padding: 12px 16px;
  border-radius: 16px;
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
}

.bar-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 10px;
}

.bar-title-wrap {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.bar-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.recommend-badge {
  font-size: 11px;
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--el-color-warning-light-9);
  color: var(--el-color-warning-dark-2);
  border: 1px solid var(--el-color-warning-light-5);
}

.bar-hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.chip-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.resource-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  max-width: 100%;
  padding: 6px 12px;
  border-radius: 10px;
  border: 1px solid var(--el-border-color-lighter);
  background: var(--el-fill-color-lighter);
  color: var(--el-text-color-primary);
  font-size: 12.5px;
  cursor: pointer;
  transition: all 0.16s ease;

  &:hover {
    border-color: var(--el-color-primary-light-5);
    background: var(--el-color-primary-light-9);
    color: var(--el-color-primary);
  }

  &.broken {
    border-color: var(--el-color-danger-light-5);
  }
}

.type-pill,
.platform-pill,
.time-pill {
  font-size: 11px;
  padding: 1px 6px;
  border-radius: 4px;
  flex-shrink: 0;
}

.type-pill.type-video {
  background: var(--el-color-warning-light-9);
  color: var(--el-color-warning-dark-2);
}

.type-pill.type-article {
  background: var(--el-color-primary-light-9);
  color: var(--el-color-primary);
}

.type-pill.type-doc {
  background: var(--el-color-success-light-9);
  color: var(--el-color-success-dark-2);
}

.platform-pill,
.time-pill {
  background: var(--el-bg-color);
  color: var(--el-text-color-secondary);
}

.chip-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
