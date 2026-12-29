<template>
  <section v-if="session" class="resume-bar">
    <div class="resume-info">
      <span class="resume-badge">续学</span>
      <span class="resume-text">上次停留在 <strong>{{ label }}</strong></span>
    </div>
    <div class="resume-actions">
      <el-button type="primary" size="small" @click="$emit('resume', session.route)">
        继续学习
      </el-button>
      <el-button size="small" text @click="$emit('dismiss')">
        忽略
      </el-button>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { formatResumeLabel } from '@/utils/stageWorkspace'
import type { LastStudySession } from '@/utils/stageWorkspace'

const props = defineProps<{
  session: LastStudySession | null
}>()

defineEmits<{
  (e: 'resume', route: string): void
  (e: 'dismiss'): void
}>()

const label = computed(() => formatResumeLabel(props.session))
</script>

<style scoped lang="scss">
.resume-bar {
  max-width: 1200px;
  margin: 12px auto 0;
  padding: 10px 18px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  background: var(--el-color-primary-light-9);
  border: 1px solid var(--el-color-primary-light-7);
}

.resume-info {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 13.5px;
  color: var(--el-text-color-primary);
}

.resume-badge {
  font-size: 11px;
  font-weight: 700;
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--el-color-primary);
  color: #fff;
}

.resume-actions {
  display: flex;
  align-items: center;
  gap: 6px;
}
</style>
