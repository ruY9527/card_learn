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

    <div class="stage-divider" />

    <div class="stage-meta">
      <div class="stage-goal-row">
        <span class="meta-label">建议每日</span>
        <span class="goal-chip"><strong>{{ goalTemplate.dailyNewCards }}</strong> 张新卡</span>
        <span class="goal-chip"><strong>{{ goalTemplate.dailyReviewLimit }}</strong> 次复习</span>
        <span class="goal-chip"><strong>{{ goalTemplate.focusMinutes }}</strong> 分钟专注</span>
        <span class="stage-tip-text">{{ goalTemplate.tip }}</span>
      </div>

      <div v-if="majors.length > 0" class="stage-majors-row">
        <span class="meta-label">包含方向</span>
        <div class="major-chips">
          <span
            v-for="major in majors"
            :key="major.majorId"
            class="major-chip"
          >
            {{ major.majorName }}
          </span>
        </div>
      </div>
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
  width: 100%;
  box-sizing: border-box;
  padding: 16px 22px;
  border-radius: 16px;
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);
  box-shadow: 0 2px 10px rgba(15, 23, 42, 0.03);
}

.stage-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.stage-tab {
  padding: 7px 16px;
  border-radius: 999px;
  border: 1px solid var(--el-border-color);
  background: var(--el-fill-color-blank);
  color: var(--el-text-color-regular);
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.2s ease;

  &:hover {
    color: var(--el-color-primary);
    border-color: var(--el-color-primary-light-5);
    background: var(--el-color-primary-light-9);
  }

  &.active {
    background: linear-gradient(135deg, #4f6ef7 0%, #667eea 100%);
    border-color: transparent;
    color: #fff;
    box-shadow: 0 3px 10px rgba(79, 110, 247, 0.28);
  }
}

.stage-divider {
  height: 1px;
  margin: 14px 0 12px;
  background: var(--el-border-color-extra-light);
}

.stage-meta {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.stage-goal-row,
.stage-majors-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
}

.meta-label {
  color: var(--el-text-color-secondary);
  font-weight: 500;
  min-width: 52px;
}

.goal-chip {
  padding: 2px 10px;
  border-radius: 999px;
  background: var(--el-color-primary-light-9);
  color: var(--el-color-primary);
  font-weight: 500;

  strong {
    font-weight: 700;
  }
}

.stage-tip-text {
  color: var(--el-text-color-secondary);
  margin-left: 2px;
}

.major-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.major-chip {
  padding: 2px 10px;
  border-radius: 6px;
  background: var(--el-fill-color-lighter);
  border: 1px solid var(--el-border-color-lighter);
  color: var(--el-text-color-regular);
  font-size: 12px;
}
</style>
