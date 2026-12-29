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
.progress-section { width: 100%; margin: 0 auto; padding: 16px 0 6px; box-sizing: border-box; }
.progress-text { display: flex; justify-content: space-between; margin-bottom: 8px; font-size: 14px; color: #666; .progress-percent { color: #667eea; font-weight: 600; } }
.progress-bar { height: 6px; background: #e8e8e8; border-radius: 3px; overflow: hidden; }
.progress-fill { height: 100%; background: linear-gradient(90deg, #667eea, #764ba2); border-radius: 3px; transition: width 0.4s ease; }
</style>
