<template>
  <div
    ref="handleRef"
    class="split-resize-handle"
    :class="{ dragging }"
    role="separator"
    aria-orientation="vertical"
    :aria-valuenow="Math.round(modelValue)"
    :aria-valuemin="SPLIT_PERCENT_MIN"
    :aria-valuemax="SPLIT_PERCENT_MAX"
    tabindex="0"
    title="左右拖拽调整分屏大小（双击恢复 5:5）"
    @pointerdown="onPointerDown"
    @dblclick="resetToCenter"
    @keydown="onKeydown"
  >
    <div class="handle-line">
      <div class="handle-grip">
        <span></span>
        <span></span>
        <span></span>
      </div>
    </div>
    <div v-if="dragging" class="ratio-tooltip">
      {{ Math.round(modelValue) }}% : {{ Math.round(100 - modelValue) }}%
    </div>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, ref } from 'vue'
import {
  SPLIT_PERCENT_DEFAULT,
  SPLIT_PERCENT_MAX,
  SPLIT_PERCENT_MIN,
  clampSplitPercent,
  saveStoredSplitPercent
} from '@/utils/cardResourceFormat'

const props = defineProps<{
  modelValue: number
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: number): void
  (e: 'dragging-change', dragging: boolean): void
}>()

const handleRef = ref<HTMLElement | null>(null)
const dragging = ref(false)
let containerRect: DOMRect | null = null

const updatePercent = (next: number) => {
  const clamped = clampSplitPercent(next)
  emit('update:modelValue', clamped)
}

const onPointerMove = (e: PointerEvent) => {
  if (!dragging.value || !containerRect || containerRect.width <= 0) return
  const relativeX = e.clientX - containerRect.left
  const percent = (relativeX / containerRect.width) * 100
  updatePercent(percent)
}

const stopDragging = () => {
  if (!dragging.value) return
  dragging.value = false
  emit('dragging-change', false)
  document.body.style.cursor = ''
  document.body.style.userSelect = ''
  window.removeEventListener('pointermove', onPointerMove)
  window.removeEventListener('pointerup', stopDragging)
  window.removeEventListener('pointercancel', stopDragging)
  saveStoredSplitPercent(props.modelValue)
}

const onPointerDown = (e: PointerEvent) => {
  if (e.button !== 0 && e.pointerType === 'mouse') return
  const parent = handleRef.value?.parentElement
  if (!parent) return
  e.preventDefault()
  containerRect = parent.getBoundingClientRect()
  dragging.value = true
  emit('dragging-change', true)
  document.body.style.cursor = 'col-resize'
  document.body.style.userSelect = 'none'
  window.addEventListener('pointermove', onPointerMove)
  window.addEventListener('pointerup', stopDragging)
  window.addEventListener('pointercancel', stopDragging)
}

const resetToCenter = () => {
  updatePercent(SPLIT_PERCENT_DEFAULT)
  saveStoredSplitPercent(SPLIT_PERCENT_DEFAULT)
}

const onKeydown = (e: KeyboardEvent) => {
  if (e.key === 'ArrowLeft') {
    e.preventDefault()
    const next = clampSplitPercent(props.modelValue - 2)
    emit('update:modelValue', next)
    saveStoredSplitPercent(next)
  } else if (e.key === 'ArrowRight') {
    e.preventDefault()
    const next = clampSplitPercent(props.modelValue + 2)
    emit('update:modelValue', next)
    saveStoredSplitPercent(next)
  } else if (e.key === 'Home' || e.key === 'Enter') {
    e.preventDefault()
    resetToCenter()
  }
}

onBeforeUnmount(() => {
  stopDragging()
})
</script>

<style scoped lang="scss">
.split-resize-handle {
  position: relative;
  width: 12px;
  min-height: 420px;
  align-self: stretch;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: col-resize;
  touch-action: none;
  user-select: none;
  outline: none;
  z-index: 15;

  &:hover,
  &:focus-visible,
  &.dragging {
    .handle-line {
      background: rgba(79, 99, 240, 0.22);
    }

    .handle-grip {
      background: #4f63f0;
      box-shadow: 0 4px 12px rgba(79, 99, 240, 0.32);

      span {
        background: #ffffff;
      }
    }
  }
}

.handle-line {
  width: 4px;
  height: 100%;
  border-radius: 999px;
  background: transparent;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: background 0.16s ease;
}

.handle-grip {
  position: sticky;
  top: 50vh;
  width: 8px;
  height: 44px;
  border-radius: 999px;
  background: #d8deec;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  transition: all 0.16s ease;

  span {
    width: 3px;
    height: 3px;
    border-radius: 999px;
    background: #64748b;
    transition: background 0.16s ease;
  }
}

.ratio-tooltip {
  position: fixed;
  top: 78px;
  left: 50%;
  transform: translateX(-50%);
  padding: 5px 12px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.88);
  color: #f8fafc;
  font-size: 12px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
  pointer-events: none;
  box-shadow: 0 6px 18px rgba(15, 23, 42, 0.22);
  z-index: 999;
}

@media (max-width: 1024px) {
  .split-resize-handle {
    display: none;
  }
}
</style>
