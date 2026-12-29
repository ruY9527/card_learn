<template>
  <div class="card-area">
    <div class="study-card" :class="{ flipped }" @click="emit('toggle-flip')">
      <div class="card-front">
        <div class="card-header-row">
          <div class="card-subject">{{ card.subjectName }}</div>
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
              {{ card.status === 2 ? '✓ 掌握' : card.status === 1 ? '~ 模糊' : '✗ 未学' }}
            </div>
            <div
              v-if="fsrsEnabled && fsrsPreview"
              class="retention-badge"
              :title="`FSRS 状态 ${fsrsPreview.currentState} · 稳定性 ${fsrsPreview.currentStability ?? 0} · 目标保留率 ${Math.round((fsrsPreview.desiredRetention || 0.9) * 100)}%`"
            >
              记忆保留率 {{ formatRetention(fsrsPreview.currentRetrievabilityPercent) }}%
            </div>
            <el-button link type="primary" size="small" :disabled="!card.cardId" @click.stop="emit('favorite')">
              {{ favorited ? '取消收藏' : '收藏' }}
            </el-button>
            <el-button link type="primary" size="small" :disabled="!card.cardId" @click.stop="emit('deck')">
              加卡组
            </el-button>
          </div>
        </div>
        <div class="card-content" @click="handleClozeClick" v-html="renderFrontContent()"></div>
        <div class="flip-hint"><span>点击卡片或按空格键查看答案</span></div>
      </div>
      <div class="card-back">
        <div class="card-subject">答案</div>
        <div class="card-content" v-html="renderSafeMarkdown(card.backContent)"></div>
        <div class="flip-hint"><span>选择你的掌握程度</span></div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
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
}>()

const emit = defineEmits<{
  (e: 'toggle-flip'): void
  (e: 'favorite'): void
  (e: 'deck'): void
  (e: 'cloze-reset'): void
}>()

const revealedBlankIndexes = ref<Set<number>>(new Set<number>())
const revealAllBlanks = ref(false)

const resetClozeState = () => {
  revealedBlankIndexes.value = new Set<number>()
  revealAllBlanks.value = false
  emit('cloze-reset')
}

const revealAll = () => {
  revealAllBlanks.value = true
}

defineExpose({ resetClozeState, revealAll, isClozeCard: () => String(props.card?.cardType || '').toUpperCase() === 'CLOZE', revealAllBlanks })

watch(() => props.card?.cardId, () => resetClozeState())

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
  max-width: 600px;
  margin: 0 auto;
  padding: 32px 32px 0;
  perspective: 1200px;
}

.study-card {
  width: 100%;
  min-height: 360px;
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
  border-radius: 24px;
  padding: 40px;
  backface-visibility: hidden;
  display: flex;
  flex-direction: column;
}

.card-front {
  background: var(--el-bg-color, #fff);
  box-shadow: 0 8px 40px rgba(0, 0, 0, 0.06);
  border: 1px solid var(--el-border-color-lighter, #f0f0f0);

  .card-content {
    flex: 1;
    font-size: 20px;
    font-weight: 600;
    color: var(--el-text-color-primary, #1a1a2e);
    line-height: 1.7;
    display: flex;
    align-items: center;
    justify-content: center;
    text-align: center;
  }
}

.card-back {
  background: linear-gradient(135deg, #667eea, #764ba2);
  color: #fff;
  transform: rotateY(180deg);
  box-shadow: 0 8px 40px rgba(102, 126, 234, 0.2);

  .card-content {
    flex: 1;
    font-size: 15px;
    line-height: 1.8;
    opacity: 0.95;
    overflow-y: auto;
    white-space: pre-wrap;
    word-break: break-word;
  }
}

.card-subject {
  font-size: 12px;
  font-weight: 600;
  padding: 4px 14px;
  border-radius: 12px;
  display: inline-block;
  width: fit-content;
  margin-bottom: 20px;
}

.card-header-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 20px;
}

.card-header-row .card-subject {
  margin-bottom: 0;
}

.status-badge,
.risk-badge,
.retention-badge {
  font-size: 11px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 10px;
}

.status-badge {
  &.status-0 { color: #9e9e9e; background: #9e9e9e15; }
  &.status-1 { color: #e6a23c; background: #e6a23c15; }
  &.status-2 { color: #67c23a; background: #67c23a15; }
}

.risk-badge {
  &.risk-high { color: #f56c6c; background: #f56c6c15; }
  &.risk-medium { color: #e6a23c; background: #e6a23c15; }
  &.risk-low { color: #4f63f0; background: #4f63f015; }
}

.retention-badge {
  color: var(--el-color-primary, #4f63f0);
  background: var(--el-color-primary-light-9, #eef1ff);
  border: 1px solid var(--el-color-primary-light-7, #d9def0);
}

.card-badges {
  display: flex;
  align-items: center;
  gap: 8px;
}

.card-front .card-subject {
  color: #667eea;
  background: linear-gradient(135deg, #667eea15, #764ba215);
}

.card-back .card-subject {
  color: #fff;
  background: rgba(255, 255, 255, 0.2);
}

.flip-hint {
  text-align: center;
  margin-top: 16px;

  span {
    font-size: 12px;
    opacity: 0.5;
  }
}

@media (max-width: 640px) {
  .card-area { padding: 24px 16px 0; }
  .study-card { min-height: 300px; }
  .card-front .card-content { font-size: 17px; }
  .card-front, .card-back { padding: 28px 24px; }
}
</style>
