<template>
  <div class="progress-section">
    <div class="progress-text">
      <span>{{ currentIndex + 1 }} / {{ total }}</span>
      <span class="progress-percent">{{ Math.round(((currentIndex + 1) / total) * 100) }}%</span>
    </div>
    <div class="progress-bar">
      <div class="progress-fill" :style="{ width: `${((currentIndex + 1) / total) * 100}%` }"></div>
    </div>
  </div>
</template>

<script setup lang="ts">
defineProps<{ currentIndex: number; total: number }>()
</script>

<style scoped lang="scss">
.progress-section { width: 100%; margin: 0 auto; padding: 14px 0 8px; box-sizing: border-box; }
.progress-text {
  display: flex;
  justify-content: space-between;
  margin-bottom: 8px;
  font-size: 13.5px;
  font-weight: 500;
  color: var(--zen-muted, #666);
  .progress-percent { color: var(--zen-text, #4f63f0); font-weight: 700; }
}
.progress-bar { height: 6px; background: var(--zen-track-bg, #e8e8e8); border-radius: 999px; overflow: hidden; }
.progress-fill { height: 100%; background: var(--zen-accent, linear-gradient(90deg, #667eea, #764ba2)); border-radius: 999px; transition: width 0.4s ease; }
</style>
