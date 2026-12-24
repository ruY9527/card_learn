<template>
  <div class="learn-layout">
    <router-view />
    <CommandPalette />
  </div>
</template>

<script setup lang="ts">
import CommandPalette from '@/components/CommandPalette/index.vue'
</script>

<style scoped>
.learn-layout {
  min-height: 100vh;
  background: #f5f7fb;
}
</style>
