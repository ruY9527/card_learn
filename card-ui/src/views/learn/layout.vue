<template>
  <div class="learn-layout">
    <div v-if="!isOnline" class="offline-banner" role="status">
      当前处于离线状态，仅可查看已缓存内容，恢复网络后自动同步
    </div>
    <router-view />
    <CommandPalette />
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onUnmounted } from 'vue'
import CommandPalette from '@/components/CommandPalette/index.vue'

const isOnline = ref(true)
const handleOnline = () => { isOnline.value = true }
const handleOffline = () => { isOnline.value = false }

onMounted(() => {
  isOnline.value = navigator.onLine
  window.addEventListener('online', handleOnline)
  window.addEventListener('offline', handleOffline)
})

onUnmounted(() => {
  window.removeEventListener('online', handleOnline)
  window.removeEventListener('offline', handleOffline)
})
</script>

<style scoped>
.learn-layout {
  min-height: 100vh;
  background: #f5f7fb;
}

.offline-banner {
  position: sticky;
  top: 0;
  z-index: 100;
  padding: 8px 16px;
  text-align: center;
  font-size: 13px;
  color: #8a6d1b;
  background: #fff7db;
  border-bottom: 1px solid #f5dfa0;
}
</style>
