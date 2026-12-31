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
        <CardThemePicker v-model="cardThemeId" v-model:texture="cardTextureId" />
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
          type="button"
          class="tool-btn"
          :class="{ 'has-note': (noteCount || 0) > 0 }"
          title="查看或记录本卡个人笔记 (N)"
          @click="emit('open-notes')"
        >
          <el-icon><EditPen /></el-icon>
          <span>{{ (noteCount || 0) > 0 ? `笔记 (${noteCount})` : '笔记' }}</span>
        </button>
        <button
          type="button"
          class="tool-btn"
          :class="{ 'has-question': (questionCount || 0) > 0 }"
          title="做本卡关联真题与练习题 (Q)"
          @click="emit('open-questions')"
        >
          <el-icon><Tickets /></el-icon>
          <span>{{ (questionCount || 0) > 0 ? `练题 (${questionCount})` : '练题' }}</span>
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
    <div
      class="study-card"
      :class="[
        { flipped },
        `tone-${resolvedTheme.tone}`,
        `theme-${resolvedTheme.id}`,
        `tex-${cardTextureId}`
      ]"
      :style="cardThemeVars"
      @click="emit('toggle-flip')"
    >
      <div class="card-front">
        <div class="card-header-row">
          <div class="card-subject">{{ card.subjectName || '未分类' }}</div>
          <div class="card-badges">
            <button
              v-if="examMeta && examMeta.realExamCount > 0"
              type="button"
              class="exam-heat-badge"
              :title="`共关联 ${examMeta.totalCount} 题，其中真题 ${examMeta.realExamCount} 次${examMeta.examYears?.length ? '（' + examMeta.examYears.join('/') + '年）' : ''}，点击立即练题`"
              @click.stop="emit('open-questions')"
            >
              🔥 真题 {{ examMeta.realExamCount }} 次{{ examMeta.latestExamYear ? ` · ${examMeta.latestExamYear}` : '' }}
            </button>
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
import { computed, ref, watch, onBeforeUnmount } from 'vue'
import { Microphone, ChatDotRound, Star, StarFilled, FolderAdd, EditPen, Tickets } from '@element-plus/icons-vue'
import { renderSafeMarkdown, renderClozeMarkdown } from '@/utils/safeMarkdown'
import {
  buildCardThemeCssVars,
  loadStoredCardTexture,
  loadStoredCardTheme,
  resolveCardTheme,
  type CardTextureId,
  type CardThemeId
} from '@/utils/cardTheme'
import CardThemePicker from './CardThemePicker.vue'
import type { SmartReviewCardVO } from '@/api/learn'
import type { FsrsCardPreviewVO } from '@/api/fsrsRoadmap'
import type { CardExamMetaVO } from '@/api/questionBank'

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
  noteCount?: number
  questionCount?: number
  examMeta?: CardExamMetaVO | null
  themeId?: CardThemeId
  textureId?: CardTextureId
}>()

const emit = defineEmits<{
  (e: 'toggle-flip'): void
  (e: 'favorite'): void
  (e: 'deck'): void
  (e: 'cloze-reset'): void
  (e: 'open-ai'): void
  (e: 'open-notes'): void
  (e: 'open-questions'): void
  (e: 'toggle-split'): void
  (e: 'update:themeId', value: CardThemeId): void
  (e: 'update:textureId', value: CardTextureId): void
}>()

const revealedBlankIndexes = ref<Set<number>>(new Set<number>())
const revealAllBlanks = ref(false)
const fontScale = ref(1)
const speaking = ref(false)
const internalThemeId = ref<CardThemeId>(loadStoredCardTheme('paper'))
const internalTextureId = ref<CardTextureId>(loadStoredCardTexture('none'))

const cardThemeId = computed<CardThemeId>({
  get: () => props.themeId ?? internalThemeId.value,
  set: (val) => {
    internalThemeId.value = val
    emit('update:themeId', val)
  }
})

const cardTextureId = computed<CardTextureId>({
  get: () => props.textureId ?? internalTextureId.value,
  set: (val) => {
    internalTextureId.value = val
    emit('update:textureId', val)
  }
})

const resolvedTheme = computed(() => resolveCardTheme(cardThemeId.value, props.card))
const cardThemeVars = computed(() => buildCardThemeCssVars(resolvedTheme.value))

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
    background: var(--zen-surface-bg, var(--el-color-primary-light-9, #eef1ff));
    color: var(--zen-text, var(--el-color-primary, #4f63f0));
    border: 1px solid var(--zen-surface-border, transparent);
  }

  &.diff {
    background: var(--zen-surface-bg, var(--el-fill-color-lighter, #f3f4f6));
    color: var(--zen-muted, var(--el-text-color-secondary, #6b7280));
    border: 1px solid var(--zen-surface-border, var(--el-border-color-lighter, #e5e7eb));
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

  &.has-note {
    color: #059669;
    border-color: rgba(16, 185, 129, 0.35);
    background: rgba(16, 185, 129, 0.08);

    &:hover {
      background: rgba(16, 185, 129, 0.14);
      color: #047857;
    }
  }

  &.has-question {
    color: #d97706;
    border-color: rgba(245, 158, 11, 0.4);
    background: rgba(245, 158, 11, 0.1);

    &:hover {
      background: rgba(245, 158, 11, 0.18);
      color: #b45309;
    }
  }

  &.ai {
    color: #6d28d9;
    border-color: rgba(124, 58, 237, 0.28);
    background: rgba(124, 58, 237, 0.08);

    &:hover {
      background: rgba(124, 58, 237, 0.14);
    }
  }
}

.exam-heat-badge {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 10px;
  border-radius: 999px;
  border: 1px solid rgba(239, 68, 68, 0.35);
  background: linear-gradient(135deg, rgba(254, 226, 226, 0.92), rgba(254, 243, 199, 0.92));
  color: #b91c1c;
  font-size: 11.5px;
  font-weight: 700;
  cursor: pointer;
  transition: transform 0.15s ease, box-shadow 0.15s ease;

  &:hover {
    transform: translateY(-1px);
    box-shadow: 0 4px 10px rgba(239, 68, 68, 0.18);
  }
}

.font-stepper {
  display: inline-flex;
  border: 1px solid var(--zen-surface-border, var(--el-border-color-lighter, #e5e7eb));
  border-radius: 8px;
  overflow: hidden;
  background: var(--zen-surface-bg, var(--el-bg-color, #fff));
  backdrop-filter: blur(8px);

  .step-btn {
    border: none;
    background: transparent;
    padding: 5px 9px;
    font-size: 11.5px;
    font-weight: 600;
    color: var(--zen-text, var(--el-text-color-regular, #4b5563));
    cursor: pointer;

    &:hover {
      background: var(--zen-key-bg, var(--el-fill-color-lighter, #f3f4f6));
      color: var(--el-color-primary, #4f63f0);
    }

    & + .step-btn {
      border-left: 1px solid var(--zen-surface-border, var(--el-border-color-lighter, #e5e7eb));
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
  overflow: hidden;
  transition: background 0.28s ease, border-color 0.28s ease, box-shadow 0.28s ease, color 0.22s ease;

  &::before {
    content: '';
    position: absolute;
    top: 0;
    left: 0;
    right: 0;
    height: 4px;
    background: var(--fc-front-accent, linear-gradient(90deg, #5b6ef5 0%, #8b5cf6 100%));
    pointer-events: none;
  }
}

.card-front {
  background: var(--fc-front-bg, #ffffff);
  box-shadow: 0 10px 36px rgba(15, 23, 42, 0.07);
  border: 1px solid var(--fc-front-border, #e8ebf5);

  .card-content {
    flex: 1;
    font-weight: 600;
    color: var(--fc-front-text, #1a1a2e);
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
  background: var(--fc-back-bg, linear-gradient(145deg, #fffdf7 0%, #faf0da 100%));
  color: var(--fc-back-text, #2d2316);
  border: 1px solid var(--fc-back-border, #e8d7b4);
  transform: rotateY(180deg);
  box-shadow: var(--fc-back-shadow, 0 12px 34px rgba(180, 130, 50, 0.14));

  .card-content {
    flex: 1;
    line-height: 1.85;
    overflow-y: auto;
    word-break: break-word;
    padding: 8px 0;

    :deep(code) {
      background: var(--fc-back-code-bg, rgba(146, 64, 14, 0.08));
      color: var(--fc-back-code-color, #7c2d12);
      padding: 2px 6px;
      border-radius: 5px;
      font-size: 0.92em;
    }

    :deep(pre) {
      background: var(--fc-back-code-bg, rgba(146, 64, 14, 0.08));
      color: var(--fc-back-code-color, #7c2d12);
      padding: 12px 14px;
      border-radius: 10px;
      overflow-x: auto;
    }

    :deep(pre code) {
      background: transparent;
      padding: 0;
    }

    :deep(blockquote) {
      margin: 10px 0;
      padding: 8px 14px;
      border-left: 3px solid var(--fc-back-quote-border, #d97706);
      background: var(--fc-back-quote-bg, rgba(217, 119, 6, 0.07));
      border-radius: 0 8px 8px 0;
    }

    :deep(strong) {
      font-weight: 700;
    }
  }

  .back-ai-btn {
    color: var(--fc-back-badge-color, #92400e);
    opacity: 0.92;
    &:hover { opacity: 1; }
  }
}

/* 纸面底纹叠层：浅色与深色主题分别用柔和透明点阵/方格 */
.study-card.tex-dots .card-front,
.study-card.tex-dots .card-back {
  background-image: radial-gradient(rgba(15, 23, 42, 0.08) 1px, transparent 1px), var(--fc-back-bg);
  background-size: 18px 18px, 100% 100%;
}

.study-card.tex-dots .card-front {
  background-image: radial-gradient(rgba(15, 23, 42, 0.07) 1px, transparent 1px), var(--fc-front-bg);
}

.study-card.tone-dark.tex-dots .card-back,
.study-card.theme-midnight.tex-dots .card-front {
  background-image: radial-gradient(rgba(255, 255, 255, 0.12) 1px, transparent 1px), var(--fc-back-bg);
}

.study-card.theme-midnight.tex-dots .card-front {
  background-image: radial-gradient(rgba(255, 255, 255, 0.1) 1px, transparent 1px), var(--fc-front-bg);
}

.study-card.tex-grid .card-back {
  background-image:
    linear-gradient(rgba(15, 23, 42, 0.05) 1px, transparent 1px),
    linear-gradient(90deg, rgba(15, 23, 42, 0.05) 1px, transparent 1px),
    var(--fc-back-bg);
  background-size: 22px 22px, 22px 22px, 100% 100%;
}

.study-card.tex-grid .card-front {
  background-image:
    linear-gradient(rgba(15, 23, 42, 0.045) 1px, transparent 1px),
    linear-gradient(90deg, rgba(15, 23, 42, 0.045) 1px, transparent 1px),
    var(--fc-front-bg);
  background-size: 22px 22px, 22px 22px, 100% 100%;
}

.study-card.tone-dark.tex-grid .card-back {
  background-image:
    linear-gradient(rgba(255, 255, 255, 0.07) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.07) 1px, transparent 1px),
    var(--fc-back-bg);
}

.study-card.theme-midnight.tex-grid .card-front {
  background-image:
    linear-gradient(rgba(255, 255, 255, 0.06) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.06) 1px, transparent 1px),
    var(--fc-front-bg);
}

/* 暗夜主题正面辅助按钮提亮 */
.study-card.theme-midnight .card-front :deep(.el-button.is-link) {
  color: #7dd3fc;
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
  color: var(--fc-front-badge-color, #4f63f0);
  background: var(--fc-front-badge-bg, #eef1ff);
}

.card-back .card-subject {
  color: var(--fc-back-badge-color, #92400e);
  background: var(--fc-back-badge-bg, rgba(180, 83, 9, 0.11));
}

.flip-footer {
  display: flex;
  justify-content: center;
  margin-top: 12px;
}

.flip-cta {
  padding: 7px 20px;
  border-radius: 999px;
  border: 1px solid var(--fc-front-border, #a5b4fc);
  background: var(--fc-front-badge-bg, #eef1ff);
  color: var(--fc-front-badge-color, #4f63f0);
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.16s ease;

  &:hover {
    filter: brightness(0.96);
    transform: translateY(-1px);
  }

  &.back {
    border-color: var(--fc-back-cta-border, rgba(180, 83, 9, 0.28));
    background: var(--fc-back-cta-bg, rgba(180, 83, 9, 0.08));
    color: var(--fc-back-cta-color, #92400e);

    &:hover {
      background: var(--fc-back-cta-hover-bg, rgba(180, 83, 9, 0.16));
      filter: none;
    }
  }
}

@media (max-width: 640px) {
  .study-card { min-height: 320px; }
  .card-front, .card-back { padding: 22px 18px 18px; }
}
</style>
