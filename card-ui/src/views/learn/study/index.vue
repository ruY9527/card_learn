<template>
  <div
    class="study-page"
    :class="{ 'zen-mode': zenMode, 'zen-dark': zenMode && resolvedCardTheme.zenTone === 'dark' }"
    :style="zenBackdropVars"
  >
    <header v-show="!zenMode" class="study-nav">
      <div class="nav-inner">
        <div class="nav-left">
          <el-button text class="back-btn" @click="$router.push('/learn')">
            <el-icon><ArrowLeft /></el-icon><span>返回</span>
          </el-button>
          <h1 class="page-title">刷知识卡片</h1>
        </div>
        <div class="nav-right">
          <el-tag v-if="currentStatus" closable type="primary" @close="clearStatusFilter">
            {{ statusLabelMap[currentStatus] || currentStatus }}
          </el-tag>
          <el-tag v-if="currentWeakTag" closable type="warning" @close="currentWeakTag = undefined">
            特训：{{ currentWeakTag }}
          </el-tag>
          <el-select v-model="currentSubjectId" placeholder="全部科目" clearable class="subject-filter" @change="handleSubjectChange">
            <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
          </el-select>
          <el-select v-if="chapterOptions.length > 0" v-model="currentChapterId" placeholder="全部章节" clearable class="chapter-filter" @change="loadCards">
            <el-option v-for="c in chapterOptions" :key="c.chapterId" :label="c.chapterName" :value="c.chapterId" />
          </el-select>
          <NotificationBell />
          <el-button size="default" plain @click="smartFilterVisible = true">
            <el-icon><Filter /></el-icon><span>多维筛卡</span>
          </el-button>
          <el-button
            size="default"
            :type="splitOpen ? 'primary' : 'default'"
            plain
            @click="toggleSplitPane"
          >
            <span>{{ splitOpen ? '关闭分屏' : (currentCardResources.length > 0 ? `分屏伴读 (${currentCardResources.length})` : '分屏伴读') }}</span>
          </el-button>
          <el-button size="default" plain @click="zenMode = !zenMode">
            <span>{{ zenMode ? '退出专注' : '专注模式 (F)' }}</span>
          </el-button>
          <el-button size="default" plain @click="profileDialogVisible = true">
            <el-icon><Setting /></el-icon><span>复习设置</span>
          </el-button>
        </div>
      </div>
    </header>

    <div
      class="study-workspace"
      :class="{
        'zen-workspace': zenMode && !splitOpen,
        'split-active': splitOpen,
        'split-resizing': splitResizing
      }"
      :style="splitOpen ? { '--split-grid-cols': splitGridTemplate } : undefined"
      v-if="cards.length > 0"
    >
      <div class="study-main-col">
        <StudySmartReviewBanner
          v-show="!zenMode"
          :queue="smartQueue"
          :high-risk-count="highRiskCount"
          :rebalancing="rebalancing"
          @rebalance="handleRebalance"
        />

        <el-alert
          v-if="currentWeakTag"
          type="warning"
          show-icon
          :closable="false"
          style="margin-top: 12px;"
        >
          <template #title>
            <span>正在进行薄弱标签特训：「{{ currentWeakTag }}」</span>
          </template>
          <div style="display: flex; align-items: center; gap: 10px; margin-top: 6px;">
            <el-button size="small" type="warning" @click="aiDrawerVisible = true">打开 AI 伴学追问</el-button>
            <el-button size="small" plain @click="currentWeakTag = undefined">退出特训</el-button>
          </div>
        </el-alert>

        <div v-if="zenMode" class="zen-hud-bar">
          <div class="zen-hud-left">
            <span class="zen-dot"></span>
            <span class="zen-label">专注模式</span>
            <span class="zen-divider">·</span>
            <span class="zen-subject">{{ currentCard.subjectName || '全部科目' }}</span>
            <span class="zen-timer">{{ formattedElapsed }}</span>
          </div>
          <div class="zen-hud-right">
            <div class="zen-mini-stats">
              <span class="mini-stat mastered">掌握 {{ sessionCounts.mastered }}</span>
              <span class="mini-stat fuzzy">模糊 {{ sessionCounts.fuzzy }}</span>
              <span class="mini-stat again">不熟 {{ sessionCounts.again }}</span>
            </div>
            <button
              v-if="ratingHistory.length > 0"
              type="button"
              class="zen-hud-btn"
              title="撤回上一张评分 (Z)"
              @click="handleUndoRating"
            >
              撤回
            </button>
            <button type="button" class="zen-hud-btn exit" @click="zenMode = false">
              退出专注 (Esc)
            </button>
          </div>
        </div>

        <StudyProgressHeader :current-index="currentIndex" :total="cards.length" />

        <FlashcardStage
          ref="stageRef"
          :card="currentCard"
          :flipped="flipped"
          :risk="currentRisk"
          :fsrs-preview="fsrsPreview"
          :fsrs-enabled="fsrsEnabled"
          :favorited="!!favoritedIds[currentCard.cardId]"
          :ai-enabled="aiEnabled"
          :split-open="splitOpen"
          :resource-count="currentCardResources.length"
          :note-count="currentCardNoteCount"
          :question-count="currentCardQuestionCount"
          :exam-meta="currentCardExamMeta"
          v-model:theme-id="cardThemeId"
          v-model:texture-id="cardTextureId"
          @toggle-flip="flipped = !flipped"
          @favorite="handleFavorite"
          @deck="openDeckPicker"
          @open-ai="openAi('explain')"
          @open-notes="openNoteDrawer"
          @open-questions="openQuestionDrawer"
          @toggle-split="toggleSplitPane"
        />

        <el-alert
          v-if="verifyPrompt"
          type="warning"
          show-icon
          class="verify-prompt-alert"
          @close="verifyPrompt = null"
        >
          <template #title>
            <span>🔥 刚标记「掌握」的卡片关联了 {{ verifyPrompt.count }} 道真题/练习题，顺手 1 题验真防假会？</span>
            <el-button type="warning" size="small" style="margin-left: 10px" @click="openVerifyPromptDrawer">
              立即 1 题验真 →
            </el-button>
          </template>
        </el-alert>

        <RatingActionBar :submitting="submitting" :fsrs-preview="fsrsPreview" @rate="markStatus" />

        <CardResourceStrip
          v-if="!splitOpen && currentCardResources.length > 0"
          :resources="currentCardResources"
          :highlight-recommend="Boolean(currentRisk?.riskLevel === 'HIGH' || currentRisk?.riskLevel === 'CRITICAL' || currentCard?.status === 0)"
          @open-split="handleOpenSplitResource"
        />

        <AiCompanionDrawer
          v-model="aiDrawerVisible"
          :card-id="currentCard.cardId || null"
          :action="aiAction"
          :show-toolbar="flipped && aiEnabled"
          :ai-quota="aiQuota"
          @open-action="openAi"
          @adopt-status="handleAdoptStatus"
          @jump-card="handleJumpCard"
        />

        <div class="bottom-nav">
          <el-button :disabled="currentIndex <= 0" @click="goPrev">
            <el-icon><ArrowLeft /></el-icon> 上一张
          </el-button>
          <el-button :disabled="currentIndex >= cards.length - 1" @click="goNext">
            下一张 <el-icon><ArrowRight /></el-icon>
          </el-button>
        </div>
      </div>

      <SplitResizeHandle
        v-if="splitOpen"
        v-model="splitLeftPercent"
        @dragging-change="splitResizing = $event"
      />

      <ResourceSplitPane
        v-if="splitOpen"
        :card-id="currentCard.cardId"
        :resources="currentCardResources"
        :active-resource="activeSplitResource"
        :ratio="splitRatio"
        :left-percent="splitLeftPercent"
        v-model:pinned="splitPinned"
        @update:ratio="applySplitRatioPreset"
        @select="activeSplitResource = $event"
        @updated="handleSplitResourceUpdated"
        @reload="reloadCurrentCardResources"
        @close="splitOpen = false"
      />

      <StudySidePanel
        v-else-if="!zenMode"
        :cards="cards"
        :current-index="currentIndex"
        :elapsed-seconds="elapsedSeconds"
        :session-counts="sessionCounts"
        :can-undo="ratingHistory.length > 0"
        @jump="jumpToIndex"
        @shuffle="handleShuffleCards"
        @undo="handleUndoRating"
        @help="shortcutHelpVisible = true"
      />
    </div>

    <div class="empty-state" v-else-if="!loading">
      <div class="empty-icon">📭</div>
      <h3>暂无卡片</h3>
      <p>该科目下还没有学习卡片</p>
      <el-button type="primary" @click="$router.push('/learn')">返回首页</el-button>
    </div>
    <div class="loading-state" v-if="loading">
      <div class="loading-spinner"></div><p>加载中...</p>
    </div>

    <StudyProfileDialog v-model="profileDialogVisible" @saved="fetchSmartQueue" />

    <el-dialog v-model="deckPickerVisible" title="加入卡组" width="420px">
      <el-select v-model="targetDeckId" placeholder="请选择卡组" style="width: 100%">
        <el-option v-for="deck in deckList" :key="deck.deckId" :label="deck.deckName" :value="deck.deckId" />
      </el-select>
      <template #footer>
        <el-button @click="deckPickerVisible = false">取消</el-button>
        <el-button type="primary" @click="handleAddToDeck">确定</el-button>
      </template>
    </el-dialog>

    <StudyShortcutHelpDialog v-model="shortcutHelpVisible" />

    <StudySmartFilterDrawer
      v-model="smartFilterVisible"
      :subjects="subjects"
      :loading="smartFilterLoading"
      @apply="applySmartFilter"
    />

    <CardNoteDrawer
      v-model="noteDrawerVisible"
      :card-id="currentCard.cardId || null"
      :card-front="currentCard.frontContent"
      :subject-name="currentCard.subjectName"
      @count-change="currentCardNoteCount = $event"
    />

    <CardQuestionDrawer
      v-model="questionDrawerVisible"
      :card-id="currentCard.cardId || null"
      :card-front="currentCard.frontContent"
      :subject-name="currentCard.subjectName"
      @count-change="currentCardQuestionCount = $event"
      @jump-card="handleJumpCard"
      @demoted="handleCardDemoted"
    />
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, watch, onMounted, onBeforeUnmount } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft, ArrowRight, Setting, Filter } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import {
  getSubjectList, getCardList, getCardDetail, submitSimpleReview, getSmartReviewQueue, rebalanceSmartReview
} from '@/api/learn'
import type { SmartReviewQueueVO, SmartReviewCardVO } from '@/api/learn'
import { getAiQuota } from '@/api/ai'
import type { AiQuotaVO } from '@/api/ai'
import NotificationBell from '@/components/NotificationBell.vue'
import FlashcardStage from './components/FlashcardStage.vue'
import AiCompanionDrawer from './components/AiCompanionDrawer.vue'
import RatingActionBar from './components/RatingActionBar.vue'
import StudySmartReviewBanner from './components/StudySmartReviewBanner.vue'
import StudyProgressHeader from './components/StudyProgressHeader.vue'
import StudyProfileDialog from './components/StudyProfileDialog.vue'
import StudyShortcutHelpDialog from './components/StudyShortcutHelpDialog.vue'
import StudySmartFilterDrawer from './components/StudySmartFilterDrawer.vue'
import StudySidePanel from './components/StudySidePanel.vue'
import CardResourceStrip from './components/CardResourceStrip.vue'
import CardNoteDrawer from './components/CardNoteDrawer.vue'
import CardQuestionDrawer from './components/CardQuestionDrawer.vue'
import ResourceSplitPane from './components/ResourceSplitPane.vue'
import SplitResizeHandle from './components/SplitResizeHandle.vue'
import { getCardResources } from '@/api/cardResource'
import type { CardResourceVO } from '@/api/cardResource'
import { getLearnerCardExamMeta } from '@/api/questionBank'
import type { CardExamMetaVO } from '@/api/questionBank'
import {
  SPLIT_RATIO_TO_PERCENT,
  buildSplitGridTemplate,
  loadStoredSplitPercent,
  matchSplitRatioKey,
  saveStoredSplitPercent
} from '@/utils/cardResourceFormat'
import type { SplitRatioKey } from '@/utils/cardResourceFormat'
import { useUserStore } from '@/store/user'
import { useStudyShortcuts } from '@/composables/useStudyShortcuts'
import { previewFsrsCard, getFsrsSettings } from '@/api/fsrsRoadmap'
import type { FsrsCardPreviewVO, FsrsSettingsVO } from '@/api/fsrsRoadmap'
import { toggleFavorite, checkFavorites, getDeckList, addDeckCards, getChapterTree } from '@/api/deepStudy'
import type { UserDeckVO, ChapterTreeVO } from '@/api/deepStudy'
import { smartFilterCards } from '@/api/briefing'
import type { SmartFilterParams } from '@/api/briefing'
import { saveLastStudySession } from '@/utils/stageWorkspace'
import {
  buildZenBackdropCssVars,
  loadStoredCardTexture,
  loadStoredCardTheme,
  resolveCardTheme,
  type CardTextureId,
  type CardThemeId
} from '@/utils/cardTheme'

const route = useRoute()
const userStore = useUserStore()
const stageRef = ref<InstanceType<typeof FlashcardStage> | null>(null)

const loading = ref(true)
const submitting = ref(false)
const subjects = ref<any[]>([])
const cards = ref<any[]>([])
const currentIndex = ref(0)
const flipped = ref(false)
const elapsedSeconds = ref(0)
let sessionTimer: ReturnType<typeof setInterval> | null = null
const sessionCounts = reactive({ mastered: 0, fuzzy: 0, again: 0 })
const ratingHistory = ref<Array<{ index: number; prevStatus: number | undefined; newStatus: number }>>([])
const currentSubjectId = ref<number | undefined>(
  route.params.subjectId
    ? Number(route.params.subjectId)
    : route.query.subjectId && Number(route.query.subjectId) > 0
      ? Number(route.query.subjectId)
      : undefined
)
const currentStatus = ref<string | undefined>(route.query.status as string | undefined)
const currentWeakTag = ref<string | undefined>(
  typeof route.query.weakTag === 'string' && route.query.weakTag.trim() ? route.query.weakTag.trim() : undefined
)
const currentChapterId = ref<number | undefined>(
  route.query.chapterId && Number(route.query.chapterId) > 0 ? Number(route.query.chapterId) : undefined
)
const chapterOptions = ref<ChapterTreeVO[]>([])
const favoritedIds = reactive<Record<number, boolean>>({})
const deckList = ref<UserDeckVO[]>([])
const deckPickerVisible = ref(false)
const targetDeckId = ref<number | undefined>(undefined)

const aiQuota = ref<AiQuotaVO | null>(null)
const aiDrawerVisible = ref(false)
const noteDrawerVisible = ref(false)
const currentCardNoteCount = ref(0)
const openNoteDrawer = () => {
  if (!currentCard.value?.cardId) return
  noteDrawerVisible.value = true
}
const questionDrawerVisible = ref(false)
const currentCardQuestionCount = ref(0)
const verifyPrompt = ref<{ index: number; cardId: number; count: number } | null>(null)

const openVerifyPromptDrawer = () => {
  if (!verifyPrompt.value) return
  const targetIdx = verifyPrompt.value.index
  verifyPrompt.value = null
  if (targetIdx >= 0 && targetIdx < cards.value.length) {
    currentIndex.value = targetIdx
  }
  questionDrawerVisible.value = true
}
const cardExamMetaMap = ref<Record<string, CardExamMetaVO>>({})
const currentCardExamMeta = computed<CardExamMetaVO | null>(() => {
  const cid = currentCard.value?.cardId
  return cid ? cardExamMetaMap.value[String(cid)] || null : null
})
const openQuestionDrawer = () => {
  if (!currentCard.value?.cardId) return
  questionDrawerVisible.value = true
}
const loadCardExamMeta = async () => {
  const ids = cards.value.map((c) => c.cardId).filter((id) => id != null).slice(0, 200)
  if (ids.length === 0) {
    cardExamMetaMap.value = {}
    return
  }
  try {
    const res = await getLearnerCardExamMeta(ids)
    cardExamMetaMap.value = res.data || {}
  } catch {
    cardExamMetaMap.value = {}
  }
}
const handleCardDemoted = (cardId: number) => {
  const target = cards.value.find((c) => Number(c.cardId) === Number(cardId))
  if (target) {
    target.status = 0
  }
  fetchSmartQueue()
}
const shortcutHelpVisible = ref(false)
const zenMode = ref(false)
const cardThemeId = ref<CardThemeId>(loadStoredCardTheme('paper'))
const cardTextureId = ref<CardTextureId>(loadStoredCardTexture('none'))
const resolvedCardTheme = computed(() => resolveCardTheme(cardThemeId.value, currentCard.value))
const zenBackdropVars = computed(() => (zenMode.value ? buildZenBackdropCssVars(resolvedCardTheme.value) : undefined))
const formattedElapsed = computed(() => {
  const m = String(Math.floor(elapsedSeconds.value / 60)).padStart(2, '0')
  const s = String(elapsedSeconds.value % 60).padStart(2, '0')
  return `${m}:${s}`
})
const splitOpen = ref(false)
const splitPinned = ref(false)
const splitResizing = ref(false)
const splitLeftPercent = ref<number>(loadStoredSplitPercent())
const splitRatio = computed<SplitRatioKey | ''>(() => matchSplitRatioKey(splitLeftPercent.value))
const currentCardResources = ref<CardResourceVO[]>([])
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
  if (splitOpen.value && !activeSplitResource.value && currentCardResources.value.length > 0) {
    activeSplitResource.value = currentCardResources.value[0]
  }
}

const handleOpenSplitResource = (item: CardResourceVO) => {
  activeSplitResource.value = item
  splitOpen.value = true
}

const handleCardResourcesLoaded = (items: CardResourceVO[], preferred?: CardResourceVO) => {
  currentCardResources.value = items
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

const reloadCurrentCardResources = async (preferred?: CardResourceVO) => {
  const cardId = currentCard.value?.cardId
  if (!cardId) {
    handleCardResourcesLoaded([])
    return
  }
  try {
    const res = await getCardResources(cardId)
    handleCardResourcesLoaded(res.data || [], preferred)
  } catch {
    handleCardResourcesLoaded([])
  }
}

const handleSplitResourceUpdated = (updated: CardResourceVO) => {
  currentCardResources.value = currentCardResources.value.map((r) =>
    r.resourceId === updated.resourceId ? updated : r
  )
  if (activeSplitResource.value?.resourceId === updated.resourceId) {
    activeSplitResource.value = updated
  }
}
const profileDialogVisible = ref(false)
const smartFilterVisible = ref(false)
const smartFilterLoading = ref(false)
const aiAction = ref<'explain' | 'compare' | 'feynman' | 'tutor'>('explain')
const aiEnabled = computed(() => !!aiQuota.value?.enabled)
const currentCard = computed(() => cards.value[currentIndex.value] || {})
watch(() => currentCard.value?.cardId, () => {
  reloadCurrentCardResources()
}, { immediate: true })

const fsrsSettings = ref<FsrsSettingsVO | null>(null)
const fsrsPreview = ref<FsrsCardPreviewVO | null>(null)
const fsrsEnabled = computed(() => fsrsSettings.value?.schedulerAlgorithm === 'FSRS')

const loadFsrsSettings = async () => {
  if (!userStore.token) { fsrsSettings.value = null; return }
  try { fsrsSettings.value = (await getFsrsSettings()).data } catch { fsrsSettings.value = null }
}
const loadFsrsPreview = async (cardId?: number) => {
  if (!fsrsEnabled.value || !cardId || !userStore.token) { fsrsPreview.value = null; return }
  try { fsrsPreview.value = (await previewFsrsCard(cardId)).data || null } catch { fsrsPreview.value = null }
}
watch(() => currentCard.value.cardId, (cardId) => loadFsrsPreview(cardId), { immediate: true })

const smartQueue = ref<SmartReviewQueueVO | null>(null)
const rebalancing = ref(false)
const riskMap = computed<Record<number, SmartReviewCardVO>>(() => {
  const map: Record<number, SmartReviewCardVO> = {}
  ;(smartQueue.value?.recommendedCards || []).forEach((card) => { map[card.cardId] = card })
  return map
})
const currentRisk = computed(() => {
  const cardId = currentCard.value.cardId
  return cardId ? riskMap.value[cardId] : undefined
})
const highRiskCount = computed(() => (smartQueue.value?.recommendedCards || []).filter((c) => c.riskLevel === 'HIGH').length)

const fetchSmartQueue = async () => {
  if (!userStore.token) { smartQueue.value = null; return }
  try { smartQueue.value = (await getSmartReviewQueue()).data } catch { smartQueue.value = null }
}
const handleRebalance = async () => {
  if (rebalancing.value) return
  rebalancing.value = true
  try {
    const res = await rebalanceSmartReview(5)
    const loads = res.data || []
    ElMessage.success(`已顺延分散到未来 5 天，今日剩余 ${loads.length > 0 ? loads[0].loadCount : 0} 张`)
    await fetchSmartQueue()
  } finally { rebalancing.value = false }
}

const fetchAiQuota = async () => {
  if (!userStore.token) { aiQuota.value = null; return }
  try { aiQuota.value = (await getAiQuota()).data } catch { aiQuota.value = null }
}
const openAi = (action: 'explain' | 'compare' | 'feynman' | 'tutor') => {
  if (!currentCard.value.cardId) return
  aiAction.value = action
  aiDrawerVisible.value = true
}
const handleAdoptStatus = (status: number) => markStatus(status)
const handleJumpCard = (cardId: number) => {
  const idx = cards.value.findIndex((c) => c.cardId === cardId)
  if (idx < 0) {
    ElMessage.info('引用卡片不在当前卡组中')
    return
  }
  currentIndex.value = idx
  aiDrawerVisible.value = false
  questionDrawerVisible.value = false
}
watch(aiDrawerVisible, (visible) => { if (!visible) fetchAiQuota() })

const statusLabelMap: Record<string, string> = { learned: '已学习', mastered: '已掌握', review: '待复习', unlearned: '未学习' }
const clearStatusFilter = () => { currentStatus.value = undefined; loadCards() }

const loadSubjects = async () => {
  try { subjects.value = (await getSubjectList()).data || [] } catch { /* 静默 */ }
}
const loadCards = async () => {
  loading.value = true
  try {
    const params: any = { pageSize: 200, userId: userStore.userInfo?.userId }
    if (currentSubjectId.value) params.subjectId = currentSubjectId.value
    if (currentStatus.value) params.status = currentStatus.value
    if (currentChapterId.value) params.chapterId = currentChapterId.value
    const res = await getCardList(params)
    cards.value = res.data?.records || res.data || []
    const targetCardId = route.query.cardId ? Number(route.query.cardId) : 0
    let matchedIdx = targetCardId > 0 ? cards.value.findIndex((c) => Number(c.cardId) === targetCardId) : -1
    if (targetCardId > 0 && matchedIdx < 0) {
      try {
        const singleRes = await getCardDetail(targetCardId)
        if (singleRes.data && singleRes.data.cardId) {
          cards.value.unshift(singleRes.data)
          matchedIdx = 0
        }
      } catch {
        // 单卡兜底失败时保持默认队列首位
      }
    }
    currentIndex.value = matchedIdx >= 0 ? matchedIdx : 0
    flipped.value = false
    stageRef.value?.resetClozeState()
    loadFavoriteStates()
    loadCardExamMeta()
  } catch { cards.value = [] } finally { loading.value = false }
}
const loadFavoriteStates = async () => {
  if (!userStore.token || cards.value.length === 0) return
  const ids = cards.value.map((c) => c.cardId).filter((id) => id != null).slice(0, 200)
  try {
    const res = await checkFavorites(ids)
    res.data.forEach((item) => { favoritedIds[item.cardId] = item.favorited })
  } catch { /* 静默 */ }
}
const handleFavorite = async () => {
  const cardId = currentCard.value.cardId
  if (!cardId || !userStore.token) return
  const res = await toggleFavorite({ cardId })
  favoritedIds[cardId] = res.data.favorited
  ElMessage.success(res.data.favorited ? '已加入收藏' : '已取消收藏')
}
const loadDeckList = async () => {
  if (!userStore.token) return
  try { deckList.value = (await getDeckList()).data || [] } catch { deckList.value = [] }
}
const openDeckPicker = () => {
  targetDeckId.value = deckList.value.length > 0 ? deckList.value[0].deckId : undefined
  deckPickerVisible.value = true
}
const handleAddToDeck = async () => {
  const cardId = currentCard.value.cardId
  if (!cardId || !targetDeckId.value) return
  const res = await addDeckCards(targetDeckId.value, [cardId])
  ElMessage.success(`已加入卡组（本次 ${res.data} 张）`)
  deckPickerVisible.value = false
}
const loadChapters = async () => {
  if (!currentSubjectId.value) { chapterOptions.value = []; return }
  try {
    const flatten = (nodes: ChapterTreeVO[]): ChapterTreeVO[] => {
      const result: ChapterTreeVO[] = []
      nodes.forEach((n) => { result.push(n); if (n.children) result.push(...flatten(n.children)) })
      return result
    }
    chapterOptions.value = flatten((await getChapterTree(currentSubjectId.value)).data || [])
  } catch { chapterOptions.value = [] }
}
const handleSubjectChange = () => { loadChapters(); loadCards() }

const applySmartFilter = async (params: SmartFilterParams) => {
  if (smartFilterLoading.value) return
  smartFilterLoading.value = true
  try {
    const res = await smartFilterCards(params)
    cards.value = res.data || []
    currentIndex.value = 0
    flipped.value = false
    stageRef.value?.resetClozeState()
    loadFavoriteStates()
    smartFilterVisible.value = false
    ElMessage.success(`筛选到 ${cards.value.length} 张卡片`)
  } catch { /* 拦截器已处理 */ } finally { smartFilterLoading.value = false }
}

const goNext = () => {
  if (currentIndex.value < cards.value.length - 1) {
    currentIndex.value++
    flipped.value = false
    stageRef.value?.resetClozeState()
  }
}
const goPrev = () => {
  if (currentIndex.value > 0) {
    currentIndex.value--
    flipped.value = false
    stageRef.value?.resetClozeState()
  }
}
const jumpToIndex = (index: number) => {
  if (index < 0 || index >= cards.value.length) return
  currentIndex.value = index
  flipped.value = false
  stageRef.value?.resetClozeState()
}

const handleShuffleCards = () => {
  if (cards.value.length <= 1) return
  const arr = [...cards.value]
  for (let i = arr.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1))
    ;[arr[i], arr[j]] = [arr[j], arr[i]]
  }
  cards.value = arr
  currentIndex.value = 0
  flipped.value = false
  stageRef.value?.resetClozeState()
  ElMessage.success('已随机打乱当前卡片顺序')
}

const handleUndoRating = () => {
  const last = ratingHistory.value.pop()
  if (!last) return
  if (last.newStatus === 2 && sessionCounts.mastered > 0) sessionCounts.mastered--
  else if (last.newStatus === 1 && sessionCounts.fuzzy > 0) sessionCounts.fuzzy--
  else if (last.newStatus === 0 && sessionCounts.again > 0) sessionCounts.again--
  if (cards.value[last.index]) {
    cards.value[last.index].status = last.prevStatus
  }
  jumpToIndex(last.index)
  ElMessage.info('已撤回上一张的评分状态，请重新评分')
}

const markStatus = async (status: number) => {
  if (submitting.value) return
  submitting.value = true
  const prevStatus = cards.value[currentIndex.value]?.status
  const ratedIndex = currentIndex.value
  try {
    await submitSimpleReview({
      cardId: currentCard.value.cardId, userId: userStore.userInfo?.userId, status, source: 'web'
    })
    cards.value[ratedIndex].status = status
    ratingHistory.value.push({ index: ratedIndex, prevStatus, newStatus: status })
    if (status === 2) sessionCounts.mastered++
    else if (status === 1) sessionCounts.fuzzy++
    else sessionCounts.again++
    fetchSmartQueue()
    if (status === 2 && currentCardQuestionCount.value > 0) {
      verifyPrompt.value = {
        index: ratedIndex,
        cardId: currentCard.value.cardId,
        count: currentCardQuestionCount.value
      }
    } else {
      verifyPrompt.value = null
    }
    if (currentIndex.value < cards.value.length - 1) goNext()
  } catch { /* 拦截器已处理 */ } finally { submitting.value = false }
}

useStudyShortcuts({
  isDisabled: () => profileDialogVisible.value || deckPickerVisible.value || smartFilterVisible.value || noteDrawerVisible.value || questionDrawerVisible.value,
  onFlipOrReveal: () => {
    if (stageRef.value?.isClozeCard() && !stageRef.value?.revealAllBlanks) {
      stageRef.value?.revealAll()
      return
    }
    flipped.value = !flipped.value
  },
  onRate: (status) => markStatus(status),
  onPrev: () => goPrev(),
  onNext: () => goNext(),
  onToggleFavorite: async () => {
    const cardId = currentCard.value.cardId
    if (!cardId) return
    const res = await toggleFavorite(cardId)
    favoritedIds[cardId] = Boolean(res.data?.favorited)
    ElMessage.success(favoritedIds[cardId] ? '已收藏' : '已取消收藏')
  },
  onToggleAi: () => {
    if (aiEnabled.value && currentCard.value.cardId) aiDrawerVisible.value = !aiDrawerVisible.value
  },
  onToggleNote: () => {
    if (currentCard.value.cardId) noteDrawerVisible.value = !noteDrawerVisible.value
  },
  onToggleQuestions: () => {
    if (currentCard.value.cardId) questionDrawerVisible.value = !questionDrawerVisible.value
  },
  onToggleHelp: () => { shortcutHelpVisible.value = !shortcutHelpVisible.value }
})

const handleZenKeydown = (e: KeyboardEvent) => {
  const tag = (e.target as HTMLElement | null)?.tagName
  if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return
  if (e.key === 'f' || e.key === 'F') {
    zenMode.value = !zenMode.value
  } else if ((e.key === 'z' || e.key === 'Z') && !e.ctrlKey && !e.metaKey) {
    handleUndoRating()
  } else if (e.key === 'Escape' && zenMode.value) {
    zenMode.value = false
  }
}

onMounted(async () => {
  window.addEventListener('keydown', handleZenKeydown)
  sessionTimer = setInterval(() => { elapsedSeconds.value++ }, 1000)
  await loadFsrsSettings()
  await Promise.all([
    loadSubjects(), loadCards(), fetchAiQuota(), fetchSmartQueue(), loadChapters(), loadDeckList()
  ])
  const matchedSubject = subjects.value.find((s) => s.subjectId === currentSubjectId.value)
  saveLastStudySession({
    subjectId: currentSubjectId.value,
    subjectName: matchedSubject?.subjectName,
    route: route.fullPath || '/learn/study'
  })
  await loadFsrsPreview(currentCard.value.cardId)
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleZenKeydown)
  if (sessionTimer) {
    clearInterval(sessionTimer)
    sessionTimer = null
  }
})
</script>

<style scoped lang="scss">
.study-page {
  min-height: 100vh;
  background: var(--el-bg-color-page, #f5f7fb);
  transition: background 0.35s ease;
}
.study-page.zen-mode {
  background: var(--zen-page-bg, radial-gradient(circle at 50% 0%, #fcf7eb 0%, #f4ebda 58%, #ece0ca 100%));
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 20px 0 32px;
  box-sizing: border-box;
}
.zen-hud-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding: 10px 16px;
  margin-bottom: 6px;
  border-radius: 14px;
  background: var(--zen-surface-bg, rgba(255, 255, 255, 0.85));
  border: 1px solid var(--zen-surface-border, #e5e7eb);
  backdrop-filter: blur(12px);
  box-shadow: 0 4px 18px rgba(15, 23, 42, 0.05);
}
.zen-hud-left,
.zen-hud-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.zen-dot {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  background: #10b981;
  box-shadow: 0 0 0 4px rgba(16, 185, 129, 0.18);
}
.zen-label {
  font-size: 13px;
  font-weight: 700;
  color: var(--zen-text, #1f2937);
}
.zen-divider {
  color: var(--zen-muted, #94a3b8);
}
.zen-subject {
  font-size: 13px;
  font-weight: 500;
  color: var(--zen-muted, #64748b);
}
.zen-timer {
  font-size: 12px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  padding: 2px 9px;
  border-radius: 999px;
  background: var(--zen-key-bg, rgba(15, 23, 42, 0.06));
  color: var(--zen-text, #334155);
}
.zen-mini-stats {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 12px;
  font-weight: 600;

  .mini-stat {
    &.mastered { color: #10b981; }
    &.fuzzy { color: #f59e0b; }
    &.again { color: #ef4444; }
  }
}
.zen-hud-btn {
  padding: 5px 12px;
  border-radius: 999px;
  border: 1px solid var(--zen-surface-border, #d1d5db);
  background: var(--zen-key-bg, rgba(15, 23, 42, 0.05));
  color: var(--zen-text, #334155);
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.16s ease;

  &:hover {
    filter: brightness(0.95);
    transform: translateY(-1px);
  }
}
.study-nav { background: var(--el-bg-color, #fff); border-bottom: 1px solid var(--el-border-color-lighter, #f0f0f0); position: sticky; top: 0; z-index: 50; }
.nav-inner { width: 100%; max-width: min(1680px, 94vw); box-sizing: border-box; margin: 0 auto; padding: 0 24px; height: 64px; display: flex; align-items: center; justify-content: space-between; }
.nav-left, .nav-right { display: flex; align-items: center; gap: 12px; }
.nav-left { gap: 16px; }
.back-btn { color: var(--el-text-color-regular, #666); font-size: 14px; display: flex; align-items: center; gap: 4px; &:hover { color: var(--el-color-primary, #667eea); } }
.page-title { font-size: 18px; font-weight: 600; color: var(--el-text-color-primary, #1a1a2e); margin: 0; }
.subject-filter { width: 200px; }
.chapter-filter { width: 160px; }

.study-workspace {
  width: 100%;
  max-width: min(1680px, 94vw);
  box-sizing: border-box;
  margin: 0 auto;
  padding: 12px 24px 48px;
  display: grid;
  grid-template-columns: minmax(0, 1fr) clamp(300px, 23vw, 380px);
  gap: 28px;
  align-items: start;

  &.zen-workspace {
    max-width: min(980px, 92vw);
    grid-template-columns: minmax(0, 1fr);
  }

  &.split-active {
    max-width: min(1920px, 98vw);
    grid-template-columns: var(--split-grid-cols, minmax(0, 50fr) 12px minmax(0, 50fr));
    gap: 8px;
  }

  &.split-resizing :deep(iframe) {
    pointer-events: none !important;
  }
}
.study-main-col {
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.bottom-nav {
  width: 100%;
  margin: 8px auto 0;
  display: flex;
  justify-content: space-between;
  .el-button {
    border-radius: 12px;
    font-weight: 500;
    background: var(--zen-surface-bg, var(--el-bg-color, #fff));
    border-color: var(--zen-surface-border, var(--el-border-color, #dcdfe6));
    color: var(--zen-text, var(--el-text-color-regular, #606266));
    backdrop-filter: blur(8px);

    &:hover:not(.is-disabled) {
      border-color: var(--el-color-primary, #4f63f0);
      color: var(--el-color-primary, #4f63f0);
    }

    &.is-disabled {
      opacity: 0.45;
    }
  }
}
@media (max-width: 1024px) {
  .study-workspace,
  .study-workspace.split-active {
    grid-template-columns: minmax(0, 1fr);
    padding: 8px 16px 32px;
  }
}
.empty-state, .loading-state { display: flex; flex-direction: column; align-items: center; justify-content: center; padding: 120px 32px; text-align: center;
  .empty-icon { font-size: 64px; margin-bottom: 20px; }
  h3 { font-size: 20px; font-weight: 600; color: var(--el-text-color-primary, #1a1a2e); margin: 0 0 8px; }
  p { font-size: 14px; color: var(--el-text-color-secondary, #999); margin: 0 0 24px; }
}
.loading-spinner { width: 40px; height: 40px; border: 3px solid #f0f0f0; border-top-color: #667eea; border-radius: 50%; animation: spin 0.8s linear infinite; }
@keyframes spin { to { transform: rotate(360deg); } }
@media (max-width: 640px) { .subject-filter { width: 140px; } }
</style>
