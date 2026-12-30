<template>
  <div class="card-area">
    <!-- 卡片上方常驻快捷工具栏（正反面均可直接操作） -->
    <div class="card-toolbar">
      <div class="toolbar-meta">
        <span class="meta-chip type">{{ isClozeCard() ? '挖空卡' : '问答卡' }}</span>
        <span v-if="card.difficultyLevel" class="meta-chip diff">
          难度 {{ card.difficultyLevel }} 级
        </span>
      </div>
      <div class="toolbar-actions">
        <button
          type="button"
          class="tool-btn"
          :class="{ active: speaking }"
          :title="speaking ? '停止朗读' : '语音朗读'"
          @click="toggleSpeech"
        >
          <el-icon><Microphone /></el-icon>
          <span>{{ speaking ? '停止' : '朗读' }}</span>
        </button>
        <div class="font-stepper">
          <button type="button" class="step-btn" title="缩小字号" @click="changeFont(-0.1)">A-</button>
          <button type="button" class="step-btn" title="放大字号" @click="changeFont(0.1)">A+</button>
        </div>
        <button
          type="button"
          class="tool-btn"
          :class="{ active: splitOpen, 'has-res': (resourceCount || 0) > 0 && !splitOpen }"
          title="左右分屏查看或补充文章/视频资料"
          @click="emit('toggle-split')"
        >
          <span>{{ (resourceCount || 0) > 0 ? `资料 (${resourceCount})` : '资料' }}</span>
        </button>
        <button
          v-if="aiEnabled"
          type="button"
          class="tool-btn ai"
          title="打开 AI 伴学追问"
          @click="emit('open-ai')"
        >
          <el-icon><ChatDotRound /></el-icon>
          <span>AI 助教</span>
        </button>
      </div>
    </div>

    <!-- 翻转主卡片 -->
    <div class="study-card" :class="{ flipped }" @click="emit('toggle-flip')">
      <div class="card-front">
        <div class="card-header-row">
          <div class="card-subject">{{ card.subjectName || '未分类' }}</div>
          <div class="card-badges">
            <div
              v-if="risk"
              class="risk-badge"
              :class="`risk-${(risk.riskLevel || 'LOW').toLowerCase()}`"
              :title="`遗忘风险优先级 ${risk.priorityScore ?? 0}`"
            >
              {{ riskLevelText(risk.riskLevel) }} · {{ Math.round(risk.priorityScore || 0) }} 分
            </div>
            <div v-if="card.status != null" class="status-badge" :class="`status-${card.status}`">
              {{ card.status === 2 ? '已掌握' : card.status === 1 ? '模糊' : '待巩固' }}
            </div>
            <div
              v-if="fsrsEnabled && fsrsPreview"
              class="retention-badge"
              :title="`FSRS 状态 ${fsrsPreview.currentState} · 稳定性 ${fsrsPreview.currentStability ?? 0} · 目标保留率 ${Math.round((fsrsPreview.desiredRetention || 0.9) * 100)}%`"
            >
              保留率 {{ formatRetention(fsrsPreview.currentRetrievabilityPercent) }}%
            </div>
            <el-button
              link
              type="primary"
              size="small"
              :icon="favorited ? StarFilled : Star"
              :disabled="!card.cardId"
              @click.stop="emit('favorite')"
            >
              {{ favorited ? '已收藏' : '收藏' }}
            </el-button>
            <el-button
              link
              type="primary"
              size="small"
              :icon="FolderAdd"
              :disabled="!card.cardId"
              @click.stop="emit('deck')"
            >
              加卡组
            </el-button>
          </div>
        </div>
        <div
          class="card-content"
          :style="{ fontSize: `${fontScale * 20}px` }"
          @click="handleClozeClick"
          v-html="renderFrontContent()"
        ></div>
        <div class="flip-footer">
          <button type="button" class="flip-cta" @click.stop="emit('toggle-flip')">
            查看答案 (Space)
          </button>
        </div>
      </div>

      <div class="card-back">
        <div class="card-header-row">
          <div class="card-subject">参考答案</div>
          <div class="card-badges">
            <el-button
              v-if="aiEnabled"
              link
              size="small"
              class="back-ai-btn"
              @click.stop="emit('open-ai')"
            >
              <el-icon><ChatDotRound /></el-icon>&nbsp;深入追问
            </el-button>
          </div>
        </div>
        <div
          class="card-content"
          :style="{ fontSize: `${fontScale * 15}px` }"
          v-html="renderSafeMarkdown(card.backContent)"
        ></div>
        <div class="flip-footer">
          <button type="button" class="flip-cta back" @click.stop="emit('toggle-flip')">
            翻回正面 (Space)
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, watch, onBeforeUnmount } from 'vue'
import { Microphone, ChatDotRound, Star, StarFilled, FolderAdd } from '@element-plus/icons-vue'
import { renderSafeMarkdown, renderClozeMarkdown } from '@/utils/safeMarkdown'
import type { SmartReviewCardVO } from '@/api/learn'
import type { FsrsCardPreviewVO } from '@/api/fsrsRoadmap'

const props = defineProps<{
  card: any
  flipped: boolean
  risk?: SmartReviewCardVO
  fsrsPreview?: FsrsCardPreviewVO | null
  fsrsEnabled: boolean
  favorited: boolean
  aiEnabled?: boolean
  splitOpen?: boolean
  resourceCount?: number
}>()

const emit = defineEmits<{
  (e: 'toggle-flip'): void
  (e: 'favorite'): void
  (e: 'deck'): void
  (e: 'cloze-reset'): void
  (e: 'open-ai'): void
  (e: 'toggle-split'): void
}>()

const revealedBlankIndexes = ref<Set<number>>(new Set<number>())
const revealAllBlanks = ref(false)
const fontScale = ref(1)
const speaking = ref(false)

const changeFont = (delta: number) => {
  fontScale.value = Math.min(1.4, Math.max(0.85, Number((fontScale.value + delta).toFixed(2))))
}

const stopSpeech = () => {
  if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
    window.speechSynthesis.cancel()
  }
  speaking.value = false
}

const stripForSpeech = (raw?: string): string => {
  if (!raw) return ''
  return raw
    .replace(/\$\$?[\s\S]*?\$\$?/g, '公式')
    .replace(/[#>*_`~-]+/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
}

const toggleSpeech = () => {
  if (typeof window === 'undefined' || !('speechSynthesis' in window)) return
  if (speaking.value) {
    stopSpeech()
    return
  }
  const text = stripForSpeech(props.flipped ? props.card?.backContent : props.card?.frontContent)
  if (!text) return
  stopSpeech()
  const utter = new SpeechSynthesisUtterance(text)
  utter.lang = 'zh-CN'
  utter.rate = 1.0
  utter.onend = () => { speaking.value = false }
  utter.onerror = () => { speaking.value = false }
  speaking.value = true
  window.speechSynthesis.speak(utter)
}

const resetClozeState = () => {
  revealedBlankIndexes.value = new Set<number>()
  revealAllBlanks.value = false
  emit('cloze-reset')
}

const revealAll = () => {
  revealAllBlanks.value = true
}

defineExpose({ resetClozeState, revealAll, isClozeCard: () => String(props.card?.cardType || '').toUpperCase() === 'CLOZE', revealAllBlanks })

watch(() => props.card?.cardId, () => {
  resetClozeState()
  stopSpeech()
})

watch(() => props.flipped, () => stopSpeech())

onBeforeUnmount(() => stopSpeech())

const formatRetention = (percent?: number) => percent == null ? '--' : percent.toFixed(1)
const riskLevelText = (level?: string) => level === 'HIGH' ? '高危' : level === 'MEDIUM' ? '中危' : '常规'
const isClozeCard = () => String(props.card?.cardType || '').toUpperCase() === 'CLOZE'

const renderFrontContent = () => {
  if (isClozeCard()) {
    return renderClozeMarkdown(props.card?.frontContent, revealedBlankIndexes.value, revealAllBlanks.value)
  }
  return renderSafeMarkdown(props.card?.frontContent)
}

const handleClozeClick = (event: MouseEvent) => {
  if (!isClozeCard()) return
  const target = event.target as HTMLElement
  if (!target || !target.classList.contains('cloze-blank')) return
  const idx = Number(target.getAttribute('data-cloze-idx'))
  if (Number.isNaN(idx)) return
  const next = new Set(revealedBlankIndexes.value)
  if (next.has(idx)) next.delete(idx)
  else next.add(idx)
  revealedBlankIndexes.value = next
}
</script>

<style scoped lang="scss">
.card-area {
  width: 100%;
  margin: 0 auto;
  padding-top: 10px;
  perspective: 1200px;
}

.card-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}

.toolbar-meta {
  display: flex;
  align-items: center;
  gap: 8px;
}

.meta-chip {
  font-size: 11.5px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 999px;

  &.type {
    background: var(--el-color-primary-light-9, #eef1ff);
    color: var(--el-color-primary, #4f63f0);
  }

  &.diff {
    background: var(--el-fill-color-lighter, #f3f4f6);
    color: var(--el-text-color-secondary, #6b7280);
    border: 1px solid var(--el-border-color-lighter, #e5e7eb);
  }
}

.toolbar-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.tool-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 5px 11px;
  border-radius: 8px;
  border: 1px solid var(--el-border-color-lighter, #e5e7eb);
  background: var(--el-bg-color, #fff);
  color: var(--el-text-color-regular, #4b5563);
  font-size: 12px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.16s ease;

  &:hover {
    border-color: var(--el-color-primary-light-5, #a5b4fc);
    color: var(--el-color-primary, #4f63f0);
  }

  &.active {
    background: var(--el-color-primary, #4f63f0);
    border-color: var(--el-color-primary, #4f63f0);
    color: #fff;
  }

  &.has-res {
    color: var(--el-color-primary, #4f63f0);
    border-color: var(--el-color-primary-light-5, #a5b4fc);
    background: var(--el-color-primary-light-9, #eef1ff);
  }

  &.ai {
    color: #6d28d9;
    border-color: rgba(124, 58, 237, 0.28);
    background: rgba(124, 58, 237, 0.06);

    &:hover {
      background: rgba(124, 58, 237, 0.12);
    }
  }
}

.font-stepper {
  display: inline-flex;
  border: 1px solid var(--el-border-color-lighter, #e5e7eb);
  border-radius: 8px;
  overflow: hidden;
  background: var(--el-bg-color, #fff);

  .step-btn {
    border: none;
    background: transparent;
    padding: 5px 9px;
    font-size: 11.5px;
    font-weight: 600;
    color: var(--el-text-color-regular, #4b5563);
    cursor: pointer;

    &:hover {
      background: var(--el-fill-color-lighter, #f3f4f6);
      color: var(--el-color-primary, #4f63f0);
    }

    & + .step-btn {
      border-left: 1px solid var(--el-border-color-lighter, #e5e7eb);
    }
  }
}

.study-card {
  width: 100%;
  min-height: clamp(390px, 50vh, 560px);
  position: relative;
  cursor: pointer;
  transform-style: preserve-3d;
  transition: transform 0.6s cubic-bezier(0.4, 0, 0.2, 1);

  &.flipped {
    transform: rotateY(180deg);
  }
}

.card-front,
.card-back {
  position: absolute;
  inset: 0;
  border-radius: 22px;
  padding: 28px 34px 24px;
  backface-visibility: hidden;
  display: flex;
  flex-direction: column;
}

.card-front {
  background: var(--el-bg-color, #fff);
  box-shadow: 0 10px 36px rgba(15, 23, 42, 0.07);
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);

  .card-content {
    flex: 1;
    font-weight: 600;
    color: var(--el-text-color-primary, #1a1a2e);
    line-height: 1.75;
    display: flex;
    align-items: center;
    justify-content: center;
    text-align: center;
    overflow-y: auto;
    padding: 12px 0;
  }
}

.card-back {
  background: linear-gradient(135deg, #5b6ef5 0%, #764ba2 100%);
  color: #fff;
  transform: rotateY(180deg);
  box-shadow: 0 12px 36px rgba(102, 126, 234, 0.28);

  .card-content {
    flex: 1;
    line-height: 1.8;
    opacity: 0.96;
    overflow-y: auto;
    word-break: break-word;
    padding: 8px 0;
  }

  .back-ai-btn {
    color: #fff;
    opacity: 0.9;
    &:hover { opacity: 1; }
  }
}

.card-subject {
  font-size: 12px;
  font-weight: 600;
  padding: 4px 12px;
  border-radius: 999px;
  display: inline-block;
  width: fit-content;
}

.card-header-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.status-badge,
.risk-badge,
.retention-badge {
  font-size: 11px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 999px;
}

.status-badge {
  &.status-0 { color: #6b7280; background: rgba(107, 114, 128, 0.12); }
  &.status-1 { color: #d97706; background: rgba(245, 158, 11, 0.14); }
  &.status-2 { color: #059669; background: rgba(16, 185, 129, 0.14); }
}

.risk-badge {
  &.risk-high { color: #ef4444; background: rgba(239, 68, 68, 0.12); }
  &.risk-medium { color: #d97706; background: rgba(245, 158, 11, 0.12); }
  &.risk-low { color: #4f63f0; background: rgba(79, 99, 240, 0.12); }
}

.retention-badge {
  color: var(--el-color-primary, #4f63f0);
  background: var(--el-color-primary-light-9, #eef1ff);
  border: 1px solid var(--el-color-primary-light-7, #d9def0);
}

.card-badges {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.card-front .card-subject {
  color: #4f63f0;
  background: #eef1ff;
}

.card-back .card-subject {
  color: #fff;
  background: rgba(255, 255, 255, 0.22);
}

.flip-footer {
  display: flex;
  justify-content: center;
  margin-top: 12px;
}

.flip-cta {
  padding: 7px 20px;
  border-radius: 999px;
  border: 1px solid var(--el-color-primary-light-5, #a5b4fc);
  background: var(--el-color-primary-light-9, #eef1ff);
  color: var(--el-color-primary, #4f63f0);
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.16s ease;

  &:hover {
    background: var(--el-color-primary, #4f63f0);
    color: #fff;
  }

  &.back {
    border-color: rgba(255, 255, 255, 0.45);
    background: rgba(255, 255, 255, 0.18);
    color: #fff;

    &:hover {
      background: rgba(255, 255, 255, 0.28);
    }
  }
}

@media (max-width: 640px) {
  .study-card { min-height: 320px; }
  .card-front, .card-back { padding: 22px 18px 18px; }
}
</style>
