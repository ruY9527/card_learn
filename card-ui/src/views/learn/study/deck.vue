<template>
  <div
    class="deck-study-page"
    :class="{ 'zen-mode': zenMode, 'zen-dark': zenMode && resolvedTheme.zenTone === 'dark' }"
    :style="zenBackdropVars"
  >
    <header v-show="!zenMode" class="study-nav">
      <el-button text @click="router.push('/learn/wrong-book')">
        <el-icon><ArrowLeft /></el-icon>返回卡组
      </el-button>
      <div class="nav-title">
        <h2>{{ deckName }}</h2>
        <span v-if="cards.length > 0 && !finished" class="progress-text">
          {{ currentIndex + 1 }} / {{ cards.length }}
        </span>
      </div>
      <div class="nav-ops">
        <CardThemePicker v-model="cardThemeId" v-model:texture="cardTextureId" />
        <el-button :type="shuffled ? 'primary' : 'default'" plain size="small" @click="toggleShuffle">
          {{ shuffled ? '已乱序' : '乱序' }}
        </el-button>
        <el-button plain size="small" :disabled="cards.length === 0" @click="goQuiz">快测</el-button>
        <el-button
          :type="splitOpen ? 'primary' : 'default'"
          plain
          size="small"
          :disabled="!currentCard"
          @click="toggleSplitPane"
        >
          {{ splitOpen ? '关闭分屏' : (cardResources.length > 0 ? `分屏伴读 (${cardResources.length})` : '分屏伴读') }}
        </el-button>
        <el-button
          :type="currentCardNoteCount > 0 ? 'success' : 'default'"
          plain
          size="small"
          :disabled="!currentCard"
          @click="noteDrawerVisible = true"
        >
          {{ currentCardNoteCount > 0 ? `笔记 (${currentCardNoteCount})` : '笔记 (N)' }}
        </el-button>
        <el-button
          :type="currentCardQuestionCount > 0 ? 'warning' : 'default'"
          plain
          size="small"
          :disabled="!currentCard"
          @click="questionDrawerVisible = true"
        >
          {{ currentCardQuestionCount > 0 ? `练题 (${currentCardQuestionCount})` : '练题 (Q)' }}
        </el-button>
        <el-button plain size="small" @click="zenMode = !zenMode">
          {{ zenMode ? '退出专注' : '专注模式 (F)' }}
        </el-button>
        <el-button plain size="small" :disabled="cards.length === 0" @click="goPrint">A4 打印</el-button>
      </div>
    </header>

    <div v-if="loading" class="state-box">正在加载卡组卡片…</div>
    <div v-else-if="cards.length === 0" class="state-box">
      <el-empty description="当前卡组暂无可刷卡片">
        <el-button type="primary" @click="router.push('/learn/wrong-book')">返回错题本与卡组</el-button>
      </el-empty>
    </div>

    <!-- 本轮完成总结 -->
    <el-card v-else-if="finished" class="summary-card">
      <h3>本轮卡组专项复习完成</h3>
      <div class="summary-stats">
        <el-statistic title="已刷卡片" :value="stats.total" />
        <el-statistic title="掌握" :value="stats.mastered" />
        <el-statistic title="模糊" :value="stats.fuzzy" />
        <el-statistic title="不熟" :value="stats.again" />
      </div>
      <el-progress :percentage="masteryPercent" :stroke-width="10" style="margin: 20px 0" />
      <div class="summary-actions">
        <el-button v-if="weakCards.length > 0" type="warning" @click="retryWeakOnly">
          只重刷不熟/模糊（{{ weakCards.length }} 张）
        </el-button>
        <el-button type="primary" @click="restartAll">再刷全组</el-button>
        <el-button @click="router.push('/learn/wrong-book')">返回卡组列表</el-button>
      </div>
    </el-card>

    <!-- 刷卡舞台（支持左右分屏伴读/伴看视频） -->
    <div
      v-else-if="currentCard"
      class="stage"
      :class="{ 'split-active': splitOpen, 'split-resizing': splitResizing }"
      :style="splitOpen ? { '--split-grid-cols': splitGridTemplate } : undefined"
    >
      <div class="stage-main">
        <div v-if="zenMode" class="zen-hud-bar">
          <div class="zen-hud-left">
            <span class="zen-dot"></span>
            <span class="zen-label">专注模式</span>
            <span class="zen-divider">·</span>
            <span class="zen-subject">{{ deckName }}</span>
            <span class="zen-timer">{{ currentIndex + 1 }} / {{ cards.length }}</span>
          </div>
          <div class="zen-hud-right">
            <CardThemePicker v-model="cardThemeId" v-model:texture="cardTextureId" />
            <button type="button" class="zen-hud-btn" @click="zenMode = false">退出专注 (Esc)</button>
          </div>
        </div>
        <el-progress :percentage="progressPercent" :show-text="false" :stroke-width="6" style="margin-bottom: 18px" />
        <el-card
          class="flashcard"
          :class="[`tone-${resolvedTheme.tone}`, `theme-${resolvedTheme.id}`, `tex-${cardTextureId}`]"
          :style="cardThemeVars"
          shadow="hover"
          @click="toggleFlip"
        >
          <div class="card-meta">
            <span class="deck-subject-chip">{{ currentCard.subjectName || '知识点' }}</span>
            <span class="hint-text">点击卡片或按 Space 翻转</span>
          </div>
          <div class="card-body markdown-body" v-html="renderSafeMarkdown(currentCard.frontContent)" />
          <div v-if="flipped" class="answer-panel">
            <div class="answer-label">参考答案</div>
            <div class="card-body answer-body markdown-body" v-html="renderSafeMarkdown(currentCard.backContent || '（暂无参考答案）')" />
          </div>
        </el-card>

        <div class="rate-bar">
          <template v-if="!flipped">
            <el-button type="primary" size="large" @click="flipped = true">显示答案（Space）</el-button>
          </template>
          <template v-else>
            <el-button type="danger" size="large" :loading="submitting" @click="rate(0)">不熟（1）</el-button>
            <el-button type="warning" size="large" :loading="submitting" @click="rate(1)">模糊（2）</el-button>
            <el-button type="success" size="large" :loading="submitting" @click="rate(2)">掌握（3）</el-button>
          </template>
        </div>

        <CardResourceStrip
          v-if="!splitOpen && cardResources.length > 0"
          :resources="cardResources"
          @open-split="handleOpenSplitResource"
        />
      </div>

      <SplitResizeHandle
        v-if="splitOpen"
        v-model="splitLeftPercent"
        @dragging-change="splitResizing = $event"
      />

      <ResourceSplitPane
        v-if="splitOpen"
        :card-id="currentCard.cardId"
        :resources="cardResources"
        :active-resource="activeSplitResource"
        :ratio="splitRatio"
        :left-percent="splitLeftPercent"
        v-model:pinned="splitPinned"
        @update:ratio="applySplitRatioPreset"
        @select="activeSplitResource = $event"
        @updated="handleSplitResourceUpdated"
        @reload="reloadCardResources"
        @close="splitOpen = false"
      />
    </div>

    <CardNoteDrawer
      v-model="noteDrawerVisible"
      :card-id="currentCard?.cardId || null"
      :card-front="currentCard?.frontContent"
      :subject-name="currentCard?.subjectName"
      @count-change="currentCardNoteCount = $event"
    />

    <CardQuestionDrawer
      v-model="questionDrawerVisible"
      :card-id="currentCard?.cardId || null"
      :card-front="currentCard?.frontContent"
      :subject-name="currentCard?.subjectName"
      @count-change="currentCardQuestionCount = $event"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getDeckCards } from '@/api/deepStudy'
import type { DeckCardVO } from '@/api/deepStudy'
import { submitSimpleReview } from '@/api/learn'
import { useUserStore } from '@/store/user'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'
import { saveLastStudySession } from '@/utils/stageWorkspace'
import { getCardResources } from '@/api/cardResource'
import type { CardResourceVO } from '@/api/cardResource'
import {
  SPLIT_RATIO_TO_PERCENT,
  buildSplitGridTemplate,
  loadStoredSplitPercent,
  matchSplitRatioKey,
  saveStoredSplitPercent
} from '@/utils/cardResourceFormat'
import type { SplitRatioKey } from '@/utils/cardResourceFormat'
import {
  buildCardThemeCssVars,
  buildZenBackdropCssVars,
  loadStoredCardTexture,
  loadStoredCardTheme,
  resolveCardTheme,
  type CardTextureId,
  type CardThemeId
} from '@/utils/cardTheme'
import CardResourceStrip from './components/CardResourceStrip.vue'
import CardNoteDrawer from './components/CardNoteDrawer.vue'
import CardQuestionDrawer from './components/CardQuestionDrawer.vue'
import CardThemePicker from './components/CardThemePicker.vue'
import ResourceSplitPane from './components/ResourceSplitPane.vue'
import SplitResizeHandle from './components/SplitResizeHandle.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const cardThemeId = ref<CardThemeId>(loadStoredCardTheme('paper'))
const cardTextureId = ref<CardTextureId>(loadStoredCardTexture('none'))
const resolvedTheme = computed(() => resolveCardTheme(cardThemeId.value, currentCard.value))
const cardThemeVars = computed(() => buildCardThemeCssVars(resolvedTheme.value))
const zenBackdropVars = computed(() => (zenMode.value ? buildZenBackdropCssVars(resolvedTheme.value) : undefined))

const deckId = computed(() => Number(route.params.deckId))
const deckName = computed(() => (typeof route.query.deckName === 'string' ? route.query.deckName : '卡组专项刷卡'))

const loading = ref(false)
const submitting = ref(false)
const allCards = ref<DeckCardVO[]>([])
const cards = ref<DeckCardVO[]>([])
const weakCards = ref<DeckCardVO[]>([])
const shuffled = ref(false)
const currentIndex = ref(0)
const flipped = ref(false)
const finished = ref(false)
const zenMode = ref(false)
const noteDrawerVisible = ref(false)
const currentCardNoteCount = ref(0)
const questionDrawerVisible = ref(false)
const currentCardQuestionCount = ref(0)
const splitOpen = ref(false)
const splitPinned = ref(false)
const splitResizing = ref(false)
const splitLeftPercent = ref<number>(loadStoredSplitPercent())
const splitRatio = computed<SplitRatioKey | ''>(() => matchSplitRatioKey(splitLeftPercent.value))
const cardResources = ref<CardResourceVO[]>([])
const activeSplitResource = ref<CardResourceVO | null>(null)
const splitGridTemplate = computed(() => buildSplitGridTemplate(splitLeftPercent.value))

const applySplitRatioPreset = (preset: SplitRatioKey) => {
  const target = SPLIT_RATIO_TO_PERCENT[preset]
  if (target != null) {
    splitLeftPercent.value = target
    saveStoredSplitPercent(target)
  }
}

const toggleSplitPane = () => {
  splitOpen.value = !splitOpen.value
  if (splitOpen.value && !activeSplitResource.value && cardResources.value.length > 0) {
    activeSplitResource.value = cardResources.value[0]
  }
}

const handleOpenSplitResource = (item: CardResourceVO) => {
  activeSplitResource.value = item
  splitOpen.value = true
}

const handleResourcesLoaded = (items: CardResourceVO[], preferred?: CardResourceVO) => {
  cardResources.value = items
  if (preferred) {
    activeSplitResource.value = items.find((i) => i.resourceId === preferred.resourceId) || preferred
    return
  }
  if (!splitPinned.value) {
    if (items.length > 0) {
      const stillExists = activeSplitResource.value && items.find((i) => i.resourceId === activeSplitResource.value?.resourceId)
      activeSplitResource.value = stillExists || items[0]
    } else {
      activeSplitResource.value = null
    }
  }
}

const reloadCardResources = async (preferred?: CardResourceVO) => {
  const cardId = currentCard.value?.cardId
  if (!cardId) {
    handleResourcesLoaded([])
    return
  }
  try {
    const res = await getCardResources(cardId)
    handleResourcesLoaded(res.data || [], preferred)
  } catch {
    handleResourcesLoaded([])
  }
}

const handleSplitResourceUpdated = (updated: CardResourceVO) => {
  cardResources.value = cardResources.value.map((r) =>
    r.resourceId === updated.resourceId ? updated : r
  )
  if (activeSplitResource.value?.resourceId === updated.resourceId) {
    activeSplitResource.value = updated
  }
}
const stats = reactive({ total: 0, mastered: 0, fuzzy: 0, again: 0 })

const currentCard = computed(() => cards.value[currentIndex.value] || null)
watch(() => currentCard.value?.cardId, () => {
  reloadCardResources()
}, { immediate: true })
const progressPercent = computed(() =>
  cards.value.length === 0 ? 0 : Math.round((currentIndex.value / cards.value.length) * 100)
)
const masteryPercent = computed(() =>
  stats.total === 0 ? 0 : Math.round((stats.mastered / stats.total) * 100)
)

const shuffleArray = (list: DeckCardVO[]): DeckCardVO[] => {
  const arr = list.slice()
  for (let i = arr.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1))
    const tmp = arr[i]
    arr[i] = arr[j]
    arr[j] = tmp
  }
  return arr
}

const resetSession = (source: DeckCardVO[]) => {
  cards.value = shuffled.value ? shuffleArray(source) : source.slice()
  weakCards.value = []
  currentIndex.value = 0
  flipped.value = false
  finished.value = false
  stats.total = 0
  stats.mastered = 0
  stats.fuzzy = 0
  stats.again = 0
}

const loadCards = async () => {
  if (!deckId.value) return
  loading.value = true
  try {
    allCards.value = (await getDeckCards(deckId.value)).data || []
    resetSession(allCards.value)
  } catch {
    allCards.value = []
    cards.value = []
    ElMessage.error('加载卡组卡片失败')
  } finally {
    loading.value = false
  }
}

const toggleShuffle = () => {
  shuffled.value = !shuffled.value
  resetSession(allCards.value)
  ElMessage.success(shuffled.value ? '已开启乱序刷卡并重开' : '已恢复顺序刷卡并重开')
}

const toggleFlip = () => { flipped.value = !flipped.value }

const rate = async (status: 0 | 1 | 2) => {
  if (!currentCard.value || submitting.value) return
  const userId = userStore.userInfo?.userId
  if (!userId) { ElMessage.warning('请先登录'); return }
  submitting.value = true
  try {
    const card = currentCard.value
    await submitSimpleReview({ cardId: card.cardId, userId, status, source: 'web_deck' })
    stats.total++
    if (status === 2) {
      stats.mastered++
    } else if (status === 1) {
      stats.fuzzy++
      weakCards.value.push(card)
    } else {
      stats.again++
      weakCards.value.push(card)
    }
    flipped.value = false
    if (currentIndex.value + 1 >= cards.value.length) finished.value = true
    else currentIndex.value++
  } finally {
    submitting.value = false
  }
}

const retryWeakOnly = () => {
  const retryList = weakCards.value.slice()
  if (retryList.length === 0) return
  resetSession(retryList)
}

const restartAll = () => resetSession(allCards.value)
const goQuiz = () => {
  if (cards.value.length === 0) {
    ElMessage.warning('当前卡组暂无可测卡片')
    return
  }
  router.push({ path: '/learn/quiz', query: { mode: 'DECK', deckId: String(deckId.value) } })
}
const goPrint = () => {
  if (cards.value.length === 0) {
    ElMessage.warning('当前卡组暂无可打印卡片')
    return
  }
  router.push({ path: '/learn/wrong-book/print', query: { mode: 'deck', deckId: String(deckId.value), deckName: deckName.value } })
}

const handleKeydown = (e: KeyboardEvent) => {
  const tag = (e.target as HTMLElement | null)?.tagName
  if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return
  if (noteDrawerVisible.value || questionDrawerVisible.value) return
  if (e.key === 'f' || e.key === 'F') { zenMode.value = !zenMode.value; return }
  if (e.key === 'Escape' && zenMode.value) { zenMode.value = false; return }
  if (finished.value || !currentCard.value || e.ctrlKey || e.metaKey || e.altKey) return
  if (e.key === 'n' || e.key === 'N') { e.preventDefault(); noteDrawerVisible.value = true; return }
  if (e.key === 'q' || e.key === 'Q') { e.preventDefault(); questionDrawerVisible.value = true; return }
  if (e.code === 'Space') { e.preventDefault(); toggleFlip() }
  else if (flipped.value && e.key === '1') rate(0)
  else if (flipped.value && e.key === '2') rate(1)
  else if (flipped.value && e.key === '3') rate(2)
}

onMounted(() => {
  window.addEventListener('keydown', handleKeydown)
  saveLastStudySession({
    deckId: deckId.value || undefined,
    deckName: deckName.value,
    route: route.fullPath || `/learn/study/deck/${deckId.value}`
  })
  loadCards()
})
onUnmounted(() => window.removeEventListener('keydown', handleKeydown))
</script>

<style scoped lang="scss">
.deck-study-page { min-height: 100vh; background: var(--el-bg-color-page, #f5f7fb); padding-bottom: 48px; transition: background 0.35s ease; }
.deck-study-page.zen-mode {
  background: var(--zen-page-bg, radial-gradient(circle at 50% 0%, #fcf7eb 0%, #f4ebda 58%, #ece0ca 100%));
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 24px 0 40px;
  box-sizing: border-box;
}
.zen-hud-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding: 10px 16px;
  margin-bottom: 14px;
  border-radius: 14px;
  background: var(--zen-surface-bg, rgba(255, 255, 255, 0.85));
  border: 1px solid var(--zen-surface-border, #e5e7eb);
  backdrop-filter: blur(12px);
}
.zen-hud-left,
.zen-hud-right { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.zen-dot { width: 8px; height: 8px; border-radius: 999px; background: #10b981; box-shadow: 0 0 0 4px rgba(16, 185, 129, 0.18); }
.zen-label { font-size: 13px; font-weight: 700; color: var(--zen-text, #1f2937); }
.zen-divider { color: var(--zen-muted, #94a3b8); }
.zen-subject { font-size: 13px; color: var(--zen-muted, #64748b); }
.zen-timer { font-size: 12px; font-weight: 700; padding: 2px 9px; border-radius: 999px; background: var(--zen-key-bg, rgba(15, 23, 42, 0.06)); color: var(--zen-text, #334155); }
.zen-hud-btn {
  padding: 5px 12px;
  border-radius: 999px;
  border: 1px solid var(--zen-surface-border, #d1d5db);
  background: var(--zen-key-bg, rgba(15, 23, 42, 0.05));
  color: var(--zen-text, #334155);
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}
.study-nav { position: sticky; top: 0; z-index: 20; background: rgba(255, 255, 255, 0.92); backdrop-filter: blur(10px); border-bottom: 1px solid #eef0f4; max-width: min(1680px, 94vw); margin: 0 auto 20px; padding: 14px 24px; border-radius: 0 0 14px 14px; display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.nav-title { display: flex; align-items: baseline; gap: 12px; h2 { margin: 0; font-size: 20px; color: var(--el-text-color-primary, #1a1a2e); } }
.nav-ops { display: flex; gap: 8px; flex-wrap: wrap; }
.progress-text { font-size: 13px; color: var(--el-text-color-secondary, #606266); }
.state-box, .stage, .summary-card { max-width: min(1160px, 92vw); margin: 0 auto; padding: 0 24px; }
.stage.split-active {
  max-width: min(1920px, 98vw);
  display: grid;
  grid-template-columns: var(--split-grid-cols, minmax(0, 50fr) 12px minmax(0, 50fr));
  gap: 8px;
  align-items: start;
}
.stage.split-resizing :deep(iframe) {
  pointer-events: none !important;
}
.stage-main { min-width: 0; }
.state-box { padding-top: 60px; text-align: center; color: var(--el-text-color-secondary, #606266); }
.flashcard {
  position: relative;
  min-height: 360px;
  cursor: pointer;
  border-radius: 18px;
  padding: 16px;
  overflow: hidden;
  background: var(--fc-front-bg, #ffffff);
  border: 1px solid var(--fc-front-border, #e8ebf5);
  transition: background 0.28s ease, border-color 0.28s ease;

  &::before {
    content: '';
    position: absolute;
    top: 0;
    left: 0;
    right: 0;
    height: 4px;
    background: var(--fc-front-accent, linear-gradient(90deg, #5b6ef5 0%, #8b5cf6 100%));
  }
}
.flashcard.tex-dots {
  background-image: radial-gradient(rgba(15, 23, 42, 0.07) 1px, transparent 1px), var(--fc-front-bg);
  background-size: 18px 18px, 100% 100%;
}
.flashcard.tex-grid {
  background-image:
    linear-gradient(rgba(15, 23, 42, 0.045) 1px, transparent 1px),
    linear-gradient(90deg, rgba(15, 23, 42, 0.045) 1px, transparent 1px),
    var(--fc-front-bg);
  background-size: 22px 22px, 22px 22px, 100% 100%;
}
.deck-subject-chip {
  font-size: 12px;
  font-weight: 600;
  padding: 3px 11px;
  border-radius: 999px;
  background: var(--fc-front-badge-bg, #eef1ff);
  color: var(--fc-front-badge-color, #4f63f0);
}
.card-meta { display: flex; justify-content: space-between; align-items: center; margin-bottom: 18px; }
.hint-text { font-size: 12px; color: var(--fc-back-muted, #909399); }
.card-body { font-size: 17px; line-height: 1.85; color: var(--fc-front-text, #1f2937); }
.answer-panel {
  margin-top: 20px;
  padding: 18px 20px;
  border-radius: 14px;
  background: var(--fc-back-bg, linear-gradient(145deg, #fffdf7 0%, #faf0da 100%));
  border: 1px solid var(--fc-back-border, #e8d7b4);
  box-shadow: var(--fc-back-shadow, none);
}
.answer-label {
  display: inline-block;
  font-size: 12px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 999px;
  background: var(--fc-back-badge-bg, rgba(180, 83, 9, 0.11));
  color: var(--fc-back-badge-color, #92400e);
  margin-bottom: 10px;
}
.answer-body {
  color: var(--fc-back-text, #2d2316);
  :deep(code) {
    background: var(--fc-back-code-bg, rgba(146, 64, 14, 0.08));
    color: var(--fc-back-code-color, #7c2d12);
    padding: 2px 6px;
    border-radius: 5px;
  }
  :deep(blockquote) {
    margin: 10px 0;
    padding: 8px 14px;
    border-left: 3px solid var(--fc-back-quote-border, #d97706);
    background: var(--fc-back-quote-bg, rgba(217, 119, 6, 0.07));
    border-radius: 0 8px 8px 0;
  }
}
.rate-bar { display: flex; justify-content: center; gap: 16px; margin-top: 24px; flex-wrap: wrap; }
.summary-card { text-align: center; padding: 28px; margin-top: 20px; h3 { margin: 0 0 20px; font-size: 20px; } }
.summary-stats { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; }
.summary-actions { display: flex; justify-content: center; gap: 12px; flex-wrap: wrap; }
@media (max-width: 1024px) {
  .stage.split-active { grid-template-columns: minmax(0, 1fr); }
}
@media (max-width: 768px) {
  .study-nav, .state-box, .stage, .summary-card { padding-left: 12px; padding-right: 12px; }
  .summary-stats { grid-template-columns: repeat(2, 1fr); }
}
</style>
