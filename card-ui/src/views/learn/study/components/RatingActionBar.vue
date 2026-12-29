<template>
  <div class="rating-action-bar">
    <div class="action-buttons">
      <button
        v-for="item in ratingOptions"
        :key="item.status"
        class="action-btn"
        :class="item.tone"
        :disabled="submitting"
        @click="emit('rate', item.status)"
      >
        <span class="btn-emoji">{{ item.symbol }}</span>
        <span class="btn-label">{{ item.label }}</span>
        <span v-if="fsrsEnabled && previewInterval(item.grade)" class="btn-interval">
          {{ formatIntervalDays(previewInterval(item.grade)) }}
        </span>
        <span class="btn-key">{{ item.key }}</span>
      </button>
    </div>

    <!-- FSRS 启用时，评分按钮下方实时展示四档预计下次间隔 -->
    <div v-if="fsrsEnabled && fsrsPreview" class="fsrs-interval-strip">
      <span class="fsrs-strip-label">FSRS 预计下次间隔</span>
      <span
        v-for="opt in fsrsPreview.options"
        :key="opt.grade"
        class="fsrs-interval-item"
      >
        {{ opt.label }} <strong>{{ formatIntervalDays(opt.intervalDays) }}</strong>
      </span>
      <span class="fsrs-strip-meta">目标保留率 {{ retentionPercent }}%</span>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { FsrsCardPreviewVO } from '@/api/fsrsRoadmap'
import { useStudyFormatters } from '../composables/useStudyFormatters'

const props = defineProps<{
  submitting: boolean
  fsrsPreview: FsrsCardPreviewVO | null
}>()

const emit = defineEmits<{ (e: 'rate', status: number): void }>()

const { formatIntervalDays } = useStudyFormatters()

const fsrsEnabled = computed(() => props.fsrsPreview?.schedulerAlgorithm === 'FSRS')

const ratingOptions = [
  { status: 0, grade: 1, symbol: '✗', label: '不熟', tone: 'again', key: '1' },
  { status: 1, grade: 2, symbol: '~', label: '模糊', tone: 'fuzzy', key: '2' },
  { status: 2, grade: 3, symbol: '✓', label: '掌握', tone: 'mastered', key: '3' }
]

const previewInterval = (grade: number): number | undefined =>
  props.fsrsPreview?.options?.find((opt) => opt.grade === grade)?.intervalDays

const retentionPercent = computed(() => {
  const r = props.fsrsPreview?.desiredRetention
  return r == null ? 90 : Math.round(r * 100)
})
</script>

<style scoped lang="scss">
.rating-action-bar {
  max-width: 600px;
  margin: 0 auto;
}

.action-buttons {
  padding: 32px;
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
}

.action-btn {
  background: #fff;
  border: 2px solid #f0f0f0;
  border-radius: 16px;
  padding: 16px 12px;
  cursor: pointer;
  transition: all 0.3s;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  position: relative;

  &:hover {
    transform: translateY(-2px);
    box-shadow: 0 8px 24px rgba(0, 0, 0, 0.06);
  }

  &:disabled {
    opacity: 0.5;
    cursor: not-allowed;
    transform: none;
  }

  .btn-emoji {
    font-size: 28px;
  }

  .btn-label {
    font-size: 14px;
    font-weight: 600;
    color: #333;
  }

  .btn-interval {
    font-size: 11px;
    font-weight: 600;
    color: #4f63f0;
    background: #eef1ff;
    padding: 2px 8px;
    border-radius: 8px;
  }

  .btn-key {
    position: absolute;
    top: 8px;
    right: 10px;
    font-size: 10px;
    color: #ccc;
    background: #f5f5f5;
    width: 20px;
    height: 20px;
    border-radius: 6px;
    display: flex;
    align-items: center;
    justify-content: center;
    font-weight: 600;
  }

  &.again {
    border-color: #f56c6c30;
    &:hover { border-color: #f56c6c60; background: #f56c6c08; }
  }

  &.fuzzy {
    border-color: #e6a23c30;
    &:hover { border-color: #e6a23c60; background: #e6a23c08; }
  }

  &.mastered {
    border-color: #67c23a30;
    &:hover { border-color: #67c23a60; background: #67c23a08; }
  }
}

.fsrs-interval-strip {
  margin: -14px 32px 0;
  padding: 10px 14px;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 14px;
  background: var(--el-color-primary-light-9, #eef1ff);
  border: 1px solid var(--el-color-primary-light-7, #d9def0);
  border-radius: 12px;
  font-size: 12px;
  color: var(--el-text-color-regular, #525866);

  .fsrs-strip-label {
    font-weight: 600;
    color: var(--el-color-primary, #4f63f0);
  }

  .fsrs-interval-item strong {
    color: var(--el-text-color-primary, #1a1d26);
  }

  .fsrs-strip-meta {
    margin-left: auto;
    color: var(--el-text-color-secondary, #8c93a3);
  }
}

@media (max-width: 640px) {
  .action-buttons {
    padding: 24px 16px;
    gap: 8px;
  }

  .action-btn {
    padding: 12px 8px;

    .btn-emoji {
      font-size: 22px;
    }

    .btn-label {
      font-size: 12px;
    }
  }

  .fsrs-interval-strip {
    margin: -8px 16px 0;
  }
}
</style>
