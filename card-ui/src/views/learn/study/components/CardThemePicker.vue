<template>
  <el-popover placement="bottom-end" :width="304" trigger="click" popper-class="card-theme-popover">
    <template #reference>
      <button type="button" class="theme-trigger-btn" title="切换闪卡背景配色与纸张底纹" @click.stop>
        <span class="trigger-dot" :style="{ background: activeOption.swatch }"></span>
        <span>{{ activeOption.name }}</span>
      </button>
    </template>

    <div class="picker-panel">
      <div class="picker-header">
        <span class="picker-title">闪卡配色皮肤</span>
        <span class="picker-sub">自动记住偏好</span>
      </div>

      <div class="theme-grid">
        <button
          v-for="opt in CARD_THEME_OPTIONS"
          :key="opt.id"
          type="button"
          class="theme-chip"
          :class="{ active: modelValue === opt.id }"
          @click="selectTheme(opt.id)"
        >
          <span class="chip-swatch" :style="{ background: opt.swatch }"></span>
          <span class="chip-meta">
            <span class="chip-name">{{ opt.name }}</span>
            <span class="chip-desc">{{ opt.desc }}</span>
          </span>
        </button>
      </div>

      <div class="texture-row">
        <span class="texture-label">纸面底纹</span>
        <div class="texture-pills">
          <button
            v-for="tex in CARD_TEXTURE_OPTIONS"
            :key="tex.id"
            type="button"
            class="texture-pill"
            :class="{ active: texture === tex.id }"
            @click="selectTexture(tex.id)"
          >
            {{ tex.label }}
          </button>
        </div>
      </div>
    </div>
  </el-popover>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import {
  CARD_TEXTURE_OPTIONS,
  CARD_THEME_OPTIONS,
  saveStoredCardTexture,
  saveStoredCardTheme,
  type CardTextureId,
  type CardThemeId
} from '@/utils/cardTheme'

const props = defineProps<{
  modelValue: CardThemeId
  texture: CardTextureId
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: CardThemeId): void
  (e: 'update:texture', value: CardTextureId): void
}>()

const activeOption = computed(() => {
  return CARD_THEME_OPTIONS.find((item) => item.id === props.modelValue) || CARD_THEME_OPTIONS[0]
})

const selectTheme = (id: CardThemeId) => {
  saveStoredCardTheme(id)
  emit('update:modelValue', id)
}

const selectTexture = (id: CardTextureId) => {
  saveStoredCardTexture(id)
  emit('update:texture', id)
}
</script>

<style scoped lang="scss">
.theme-trigger-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 5px 11px;
  border-radius: 8px;
  border: 1px solid var(--zen-surface-border, var(--el-border-color-lighter, #e5e7eb));
  background: var(--zen-surface-bg, var(--el-bg-color, #fff));
  color: var(--zen-text, var(--el-text-color-regular, #4b5563));
  font-size: 12px;
  font-weight: 500;
  cursor: pointer;
  backdrop-filter: blur(8px);
  transition: all 0.16s ease;

  &:hover {
    border-color: var(--el-color-primary-light-5, #a5b4fc);
    color: var(--el-color-primary, #4f63f0);
  }
}

.trigger-dot {
  width: 12px;
  height: 12px;
  border-radius: 999px;
  border: 1px solid rgba(15, 23, 42, 0.16);
  flex-shrink: 0;
}

.picker-panel {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.picker-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.picker-title {
  font-size: 13px;
  font-weight: 700;
  color: #1e293b;
}

.picker-sub {
  font-size: 11px;
  color: #94a3b8;
}

.theme-grid {
  display: grid;
  grid-template-columns: 1fr;
  gap: 6px;
}

.theme-chip {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 7px 9px;
  border-radius: 10px;
  border: 1px solid #e6ebf4;
  background: #fff;
  cursor: pointer;
  text-align: left;
  transition: all 0.14s ease;

  &:hover {
    border-color: #94a3b8;
    background: #f8fafc;
  }

  &.active {
    border-color: #4f63f0;
    background: #eef2ff;
  }
}

.chip-swatch {
  width: 24px;
  height: 24px;
  border-radius: 8px;
  border: 1px solid rgba(15, 23, 42, 0.14);
  flex-shrink: 0;
}

.chip-meta {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.chip-name {
  font-size: 12.5px;
  font-weight: 600;
  color: #1e293b;
  line-height: 1.3;
}

.chip-desc {
  font-size: 11px;
  color: #64748b;
  line-height: 1.35;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.texture-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 8px;
  border-top: 1px solid #eef1f7;
}

.texture-label {
  font-size: 12px;
  font-weight: 600;
  color: #475569;
}

.texture-pills {
  display: inline-flex;
  gap: 4px;
  background: #f1f5f9;
  padding: 3px;
  border-radius: 8px;
}

.texture-pill {
  border: none;
  background: transparent;
  padding: 4px 10px;
  border-radius: 6px;
  font-size: 11.5px;
  font-weight: 500;
  color: #475569;
  cursor: pointer;
  transition: all 0.14s ease;

  &.active {
    background: #fff;
    color: #4f63f0;
    font-weight: 600;
    box-shadow: 0 1px 3px rgba(15, 23, 42, 0.08);
  }
}
</style>
