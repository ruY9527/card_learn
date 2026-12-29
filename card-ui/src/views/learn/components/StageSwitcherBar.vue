<template>
  <section class="stage-bar">
    <div class="stage-tabs" role="tablist" aria-label="切换学习学段">
      <button
        type="button"
        class="stage-tab"
        :class="{ active: !modelValue }"
        @click="$emit('update:modelValue', '')"
      >
        全部学段
      </button>
      <button
        v-for="stage in stages"
        :key="stage.stageCode"
        type="button"
        class="stage-tab"
        :class="{ active: modelValue === stage.stageCode }"
        @click="$emit('update:modelValue', stage.stageCode)"
      >
        {{ stage.stageName }}
      </button>
    </div>

    <div class="stage-meta">
      <span class="stage-tip">
        建议每日：<strong>{{ goalTemplate.dailyNewCards }}</strong> 张新卡 ·
        <strong>{{ goalTemplate.dailyReviewLimit }}</strong> 次复习 ·
        <strong>{{ goalTemplate.focusMinutes }}</strong> 分钟专注（{{ goalTemplate.tip }}）
      </span>
      <span v-if="majors.length > 0" class="stage-majors">
        包含方向：{{ majors.map((m) => m.majorName).join(' / ') }}
      </span>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { LEARNING_STAGES } from '@/utils/learningStage'
import { getStageGoalTemplate } from '@/utils/stageWorkspace'

const props = defineProps<{
  modelValue: string
  majors: Array<{ majorId: number; majorName: string }>
}>()

defineEmits<{
  (e: 'update:modelValue', value: string): void
}>()

const stages = LEARNING_STAGES
const goalTemplate = computed(() => getStageGoalTemplate(props.modelValue || 'POSTGRAD'))
</script>

<style scoped lang="scss">
.stage-bar {
  max-width: 1200px;
  margin: 16px auto 0;
  padding: 14px 18px;
  border-radius: 14px;
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);
}

.stage-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.stage-tab {
  padding: 6px 14px;
  border-radius: 999px;
  border: 1px solid var(--el-border-color);
  background: var(--el-fill-color-blank);
  color: var(--el-text-color-regular);
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.2s;

  &:hover {
    color: var(--el-color-primary);
    border-color: var(--el-color-primary-light-5);
  }

  &.active {
    background: var(--el-color-primary);
    border-color: var(--el-color-primary);
    color: #fff;
  }
}

.stage-meta {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 8px;
  margin-top: 10px;
  font-size: 12.5px;
  color: var(--el-text-color-secondary);
}

.stage-tip strong {
  color: var(--el-color-primary);
}
</style>
