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
        <el-icon class="btn-icon"><component :is="item.icon" /></el-icon>
        <span class="btn-label">{{ item.label }}</span>
        <span v-if="fsrsEnabled && previewInterval(item.grade)" class="btn-interval">
          {{ formatIntervalDays(previewInterval(item.grade)) }}
        </span>
        <span v-else class="btn-sub">{{ item.hint }}</span>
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
import { CloseBold, QuestionFilled, Select } from '@element-plus/icons-vue'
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
  { status: 0, grade: 1, icon: CloseBold, label: '不熟', hint: '稍后重看', tone: 'again', key: '1' },
  { status: 1, grade: 2, icon: QuestionFilled, label: '模糊', hint: '加强记忆', tone: 'fuzzy', key: '2' },
  { status: 2, grade: 3, icon: Select, label: '掌握', hint: '拉长间隔', tone: 'mastered', key: '3' }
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
  width: 100%;
  margin: 0 auto;
}

.action-buttons {
  padding: 20px 0 12px;
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
}

.action-btn {
  background: var(--zen-surface-bg, var(--el-bg-color, #fff));
  border: 1.5px solid var(--zen-surface-border, var(--el-border-color-lighter, #e8ebf5));
  border-radius: 16px;
  padding: 16px 12px;
  cursor: pointer;
  transition: all 0.2s ease;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 5px;
  position: relative;
  backdrop-filter: blur(8px);
  box-shadow: 0 4px 14px rgba(15, 23, 42, 0.04);

  &:hover {
    transform: translateY(-2px);
    box-shadow: 0 10px 24px rgba(15, 23, 42, 0.08);
  }

  &:disabled {
    opacity: 0.5;
    cursor: not-allowed;
    transform: none;
  }

  .btn-icon {
    font-size: 22px;
  }

  .btn-label {
    font-size: 14px;
    font-weight: 700;
    color: var(--zen-text, var(--el-text-color-primary, #1f2937));
  }

  .btn-sub {
    font-size: 11px;
    color: var(--zen-muted, var(--el-text-color-secondary, #8c93a3));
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
    color: var(--zen-muted, var(--el-text-color-secondary, #9ca3af));
    background: var(--zen-key-bg, var(--el-fill-color-lighter, #f3f4f6));
    width: 20px;
    height: 20px;
    border-radius: 6px;
    display: flex;
    align-items: center;
    justify-content: center;
    font-weight: 700;
  }

  &.again {
    border-color: rgba(239, 68, 68, 0.28);
    .btn-icon { color: #ef4444; }
    &:hover { border-color: #ef4444; background: rgba(239, 68, 68, 0.06); }
  }

  &.fuzzy {
    border-color: rgba(245, 158, 11, 0.32);
    .btn-icon { color: #f59e0b; }
    &:hover { border-color: #f59e0b; background: rgba(245, 158, 11, 0.07); }
  }

  &.mastered {
    border-color: rgba(16, 185, 129, 0.32);
    .btn-icon { color: #10b981; }
    &:hover { border-color: #10b981; background: rgba(16, 185, 129, 0.07); }
  }
}

.fsrs-interval-strip {
  margin: 0 0 8px;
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
    gap: 8px;
  }

  .action-btn {
    padding: 12px 8px;

    .btn-icon { font-size: 18px; }
    .btn-label { font-size: 12px; }
  }
}
</style>
