<template>
  <section v-if="session" class="resume-bar">
    <div class="resume-left">
      <div class="resume-icon">
        <el-icon><VideoPlay /></el-icon>
      </div>
      <div class="resume-copy">
        <div class="resume-title-row">
          <span class="resume-badge">继续上次学习</span>
          <span class="resume-subject">{{ label }}</span>
        </div>
        <span class="resume-sub">随时回到上次进度，保持连贯的复习节奏</span>
      </div>
    </div>

    <div class="resume-actions">
      <el-button type="primary" round class="resume-cta" @click="$emit('resume', session.route)">
        继续学习
        <el-icon class="el-icon--right"><ArrowRight /></el-icon>
      </el-button>
      <el-button text round class="resume-dismiss" @click="$emit('dismiss')">
        忽略
      </el-button>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { VideoPlay, ArrowRight } from '@element-plus/icons-vue'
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
  width: 100%;
  box-sizing: border-box;
  margin-top: 16px;
  padding: 14px 22px;
  border-radius: 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  background: linear-gradient(90deg, rgba(79, 110, 247, 0.08) 0%, rgba(118, 75, 162, 0.05) 100%);
  border: 1px solid rgba(79, 110, 247, 0.22);
  box-shadow: 0 2px 10px rgba(79, 110, 247, 0.06);
  transition: border-color 0.2s ease, box-shadow 0.2s ease;

  &:hover {
    border-color: rgba(79, 110, 247, 0.38);
    box-shadow: 0 6px 18px rgba(79, 110, 247, 0.1);
  }
}

.resume-left {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}

.resume-icon {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  background: linear-gradient(135deg, #4f6ef7 0%, #764ba2 100%);
  color: #fff;
  font-size: 20px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  box-shadow: 0 4px 12px rgba(79, 110, 247, 0.28);
}

.resume-copy {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.resume-title-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.resume-badge {
  font-size: 11px;
  font-weight: 700;
  padding: 2px 8px;
  border-radius: 999px;
  background: rgba(79, 110, 247, 0.14);
  color: #4f63f0;
}

.resume-subject {
  font-size: 14.5px;
  font-weight: 600;
  color: var(--el-text-color-primary, #1a1a2e);
}

.resume-sub {
  font-size: 12px;
  color: var(--el-text-color-secondary, #6b7280);
}

.resume-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.resume-cta {
  padding: 8px 18px;
  font-weight: 600;
}

.resume-dismiss {
  color: var(--el-text-color-secondary, #6b7280);

  &:hover {
    color: var(--el-text-color-primary, #1f2937);
  }
}

@media (max-width: 640px) {
  .resume-bar {
    padding: 14px 16px;
  }

  .resume-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
