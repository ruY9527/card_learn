<template>
  <header class="learn-sub-nav">
    <div class="nav-inner">
      <div class="nav-left">
        <el-button
          text
          :icon="ArrowLeft"
          class="back-btn"
          @click="handleBack"
        >
          {{ backText }}
        </el-button>
        <h1>{{ title }}</h1>
      </div>
      <div v-if="$slots.actions" class="nav-right">
        <slot name="actions" />
      </div>
    </div>
  </header>
</template>

<script setup lang="ts">
import { useRouter } from 'vue-router'
import { ArrowLeft } from '@element-plus/icons-vue'

const props = withDefaults(defineProps<{
  title: string
  backText?: string
  backTo?: string
}>(), {
  backText: '返回学习中心',
  backTo: '/learn/home'
})

const router = useRouter()
const handleBack = () => {
  router.push(props.backTo)
}
</script>

<style scoped lang="scss">
.learn-sub-nav {
  position: sticky;
  top: 0;
  z-index: 40;
  background: var(--el-bg-color, #fff);
  border-bottom: 1px solid var(--el-border-color-lighter, #e8ebf5);
}

.nav-inner {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 0 28px;
  min-height: 64px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.nav-left {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;

  h1 {
    margin: 0;
    font-size: 19px;
    font-weight: 700;
    color: var(--el-text-color-primary, #1a1a2e);
    white-space: nowrap;
  }
}

.back-btn {
  padding: 7px 14px;
  border-radius: 8px;
  background: var(--el-fill-color-light, #f4f6fb);
  color: var(--el-text-color-regular, #4b5563);
  font-weight: 500;
  transition: background-color 0.18s ease, color 0.18s ease;

  &:hover {
    background: #eef2ff;
    color: var(--el-color-primary, #4f6ef7);
  }
}

.nav-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

@media (max-width: 768px) {
  .nav-inner {
    padding: 10px 16px;
    min-height: 56px;
  }

  .nav-left h1 {
    font-size: 17px;
  }
}
</style>
