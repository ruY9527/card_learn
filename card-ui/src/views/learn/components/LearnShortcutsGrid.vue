<template>
  <section class="shortcuts-section">
    <div class="shortcuts-grid">
      <div v-for="item in shortcuts" :key="item.path" class="shortcut-card" :class="{ primary: item.primary }" @click="router.push(item.path)">
        <div class="shortcut-icon">{{ item.icon }}</div>
        <div class="shortcut-info">
          <div class="shortcut-title">{{ item.title }}</div>
          <div class="shortcut-desc">{{ item.desc }}</div>
        </div>
        <el-icon class="shortcut-arrow"><ArrowRight /></el-icon>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight } from '@element-plus/icons-vue'
import { useLearnPlatformConfig } from '@/composables/useLearnPlatformConfig'

const router = useRouter()
const { platformConfig, loadPlatformConfig } = useLearnPlatformConfig()

const shortcuts = computed(() =>
  [...(platformConfig.value.shortcuts || [])]
    .filter((item) => item.enabled !== false)
    .sort((a, b) => (a.sortOrder || 0) - (b.sortOrder || 0))
)

onMounted(() => {
  void loadPlatformConfig()
})
</script>

<style scoped lang="scss">
.shortcuts-section {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 0 32px;
}
.shortcuts-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 20px;
}
.shortcut-card {
  background: #fff;
  border-radius: 16px;
  padding: 28px;
  display: flex;
  align-items: center;
  gap: 20px;
  border: 1px solid #f0f0f0;
  cursor: pointer;
  transition: all 0.3s;
  &.primary {
    background: linear-gradient(135deg, #667eea10, #764ba210);
    border-color: #667eea30;
    &:hover {
      transform: translateY(-4px);
      box-shadow: 0 12px 40px rgba(102, 126, 234, 0.15);
      border-color: #667eea60;
    }
  }
  &.disabled {
    opacity: 0.6;
    cursor: not-allowed;
  }
}
.shortcut-icon {
  font-size: 36px;
  width: 56px;
  height: 56px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f8f9fd;
  border-radius: 16px;
  flex-shrink: 0;
}
.shortcut-info { flex: 1; }
.shortcut-title {
  font-size: 17px;
  font-weight: 600;
  color: #1a1a2e;
  margin-bottom: 4px;
}
.shortcut-desc { font-size: 13px; color: #999; }
.shortcut-arrow { color: #667eea; font-size: 20px; }
.coming-soon {
  font-size: 12px;
  color: #bbb;
  background: #f5f5f5;
  padding: 4px 12px;
  border-radius: 10px;
}
@media (max-width: 768px) {
  .shortcuts-section { padding: 0 16px; }
  .shortcuts-grid { grid-template-columns: 1fr; }
}
</style>
