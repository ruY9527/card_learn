<template>
  <div class="study-page">
    <!-- 顶部导航 -->
    <header class="study-nav">
      <div class="nav-inner">
        <div class="nav-left">
          <el-button text class="back-btn" @click="$router.push('/learn')">
            <el-icon><ArrowLeft /></el-icon>
            <span>返回</span>
          </el-button>
          <h1 class="page-title">刷知识卡片</h1>
        </div>
        <div class="nav-right">
          <el-tag
            v-if="currentStatus"
            closable
            type="primary"
            @close="clearStatusFilter"
          >
            {{ statusLabelMap[currentStatus] || currentStatus }}
          </el-tag>
          <el-select
            v-model="currentSubjectId"
            placeholder="全部科目"
            clearable
            size="default"
            class="subject-filter"
            @change="handleSubjectChange"
          >
            <el-option
              v-for="s in subjects"
              :key="s.subjectId"
              :label="s.subjectName"
              :value="s.subjectId"
            />
          </el-select>
          <el-select
            v-if="chapterOptions.length > 0"
            v-model="currentChapterId"
            placeholder="全部章节"
            clearable
            size="default"
            class="chapter-filter"
            @change="loadCards"
          >
            <el-option v-for="c in chapterOptions" :key="c.chapterId" :label="c.chapterName" :value="c.chapterId" />
          </el-select>
          <NotificationBell />
          <el-button size="default" plain @click="openProfileDialog">
            <el-icon><Setting /></el-icon>
            <span>复习设置</span>
          </el-button>
        </div>
      </div>
    </header>

    <!-- 智能复习负荷提示条 -->
    <div class="smart-review-wrap" v-if="smartQueue">
      <div class="smart-review-banner" :class="{ overload: smartQueue.overloadCount > 0 }">
        <div class="smart-review-info">
          <span class="smart-review-title">今日智能复习</span>
          <span class="smart-review-desc">
            共到期 {{ smartQueue.totalDueCount }} 张 · 每日上限 {{ smartQueue.dailyCap }} 张 · 已优先推荐 {{ smartQueue.recommendedCards.length }} 张
          </span>
          <span class="smart-review-overload" v-if="smartQueue.overloadCount > 0">
            仍有 {{ smartQueue.overloadCount }} 张积压，建议分散到未来几天避免堆积
          </span>
        </div>
        <div class="smart-review-actions">
          <span class="risk-legend" v-if="highRiskCount > 0">高危 {{ highRiskCount }} 张</span>
          <el-button
            v-if="smartQueue.overloadCount > 0"
            type="primary"
            size="small"
            :loading="rebalancing"
            @click="handleRebalance"
          >
            一键分散到未来 5 天
          </el-button>
        </div>
      </div>
    </div>

    <!-- 主体区域 -->
    <div class="study-body" v-if="cards.length > 0">
      <!-- 进度条 -->
      <div class="progress-section">
        <div class="progress-text">
          <span>{{ currentIndex + 1 }} / {{ cards.length }}</span>
          <span class="progress-percent">{{ Math.round(((currentIndex + 1) / cards.length) * 100) }}%</span>
        </div>
        <div class="progress-bar">
          <div class="progress-fill" :style="{ width: `${((currentIndex + 1) / cards.length) * 100}%` }"></div>
        </div>
      </div>

      <!-- 卡片区域 -->
      <div class="card-area">
        <div class="study-card" :class="{ flipped }" @click="flipped = !flipped">
          <div class="card-front">
            <div class="card-header-row">
              <div class="card-subject">{{ currentCard.subjectName }}</div>
              <div class="card-badges">
                <div
                  v-if="currentRisk"
                  class="risk-badge"
                  :class="`risk-${(currentRisk.riskLevel || 'LOW').toLowerCase()}`"
                  :title="`遗忘风险优先级 ${currentRisk.priorityScore ?? 0}`"
                >
                  {{ riskLevelText(currentRisk.riskLevel) }} · {{ Math.round(currentRisk.priorityScore || 0) }} 分
                </div>
                <div v-if="currentCard.status != null" class="status-badge" :class="`status-${currentCard.status}`">
                  {{ currentCard.status === 2 ? '✓ 掌握' : currentCard.status === 1 ? '~ 模糊' : '✗ 未学' }}
                </div>
                <el-button link type="primary" size="small" :disabled="!currentCard.cardId" @click.stop="handleFavorite">
                  {{ favoritedIds[currentCard.cardId] ? '取消收藏' : '收藏' }}
                </el-button>
                <el-button link type="primary" size="small" :disabled="!currentCard.cardId" @click.stop="openDeckPicker">
                  加卡组
                </el-button>
              </div>
            </div>
            <div class="card-content" @click="handleClozeClick" v-html="renderFrontContent()"></div>
            <div class="flip-hint">
              <span>点击卡片或按空格键查看答案</span>
            </div>
          </div>
          <div class="card-back">
            <div class="card-subject">答案</div>
            <div class="card-content" v-html="renderSafeMarkdown(currentCard.backContent)"></div>
            <div class="flip-hint">
              <span>选择你的掌握程度</span>
            </div>
          </div>
        </div>
      </div>

      <!-- 操作按钮 -->
      <div class="action-buttons">
        <button class="action-btn again" @click="markStatus(0)" :disabled="submitting">
          <span class="btn-emoji">✗</span>
          <span class="btn-label">不熟</span>
          <span class="btn-key">1</span>
        </button>
        <button class="action-btn fuzzy" @click="markStatus(1)" :disabled="submitting">
          <span class="btn-emoji">~</span>
          <span class="btn-label">模糊</span>
          <span class="btn-key">2</span>
        </button>
        <button class="action-btn mastered" @click="markStatus(2)" :disabled="submitting">
          <span class="btn-emoji">✓</span>
          <span class="btn-label">掌握</span>
          <span class="btn-key">3</span>
        </button>
      </div>

      <!-- AI 伴学工具条（翻转到背面且 AI 已开启时显示） -->
      <div class="ai-companion-bar" v-if="flipped && aiEnabled && currentCard.cardId">
        <div class="ai-companion-actions">
          <button class="ai-companion-btn" @click="openAi('explain')">
            <span class="ai-dot"></span>
            <span>深入讲解</span>
          </button>
          <button class="ai-companion-btn" @click="openAi('compare')">
            <span class="ai-dot"></span>
            <span>易混对比</span>
          </button>
          <button class="ai-companion-btn" @click="openAi('feynman')">
            <span class="ai-dot"></span>
            <span>费曼自测</span>
          </button>
        </div>
        <span class="ai-quota" v-if="aiQuota">
          {{ aiQuota.dailyQuota <= 0 ? '今日 AI 不限次' : `今日剩余 ${aiQuota.remainingToday} / ${aiQuota.dailyQuota} 次` }}
        </span>
      </div>

      <!-- 底部导航 -->
      <div class="bottom-nav">
        <el-button :disabled="currentIndex <= 0" @click="goPrev">
          <el-icon><ArrowLeft /></el-icon> 上一张
        </el-button>
        <el-button :disabled="currentIndex >= cards.length - 1" @click="goNext">
          下一张 <el-icon><ArrowRight /></el-icon>
        </el-button>
      </div>
    </div>

    <!-- 空状态 -->
    <div class="empty-state" v-else-if="!loading">
      <div class="empty-icon">📭</div>
      <h3>暂无卡片</h3>
      <p>该科目下还没有学习卡片</p>
      <el-button type="primary" @click="$router.push('/learn')">返回首页</el-button>
    </div>

    <!-- 加载状态 -->
    <div class="loading-state" v-if="loading">
      <div class="loading-spinner"></div>
      <p>加载中...</p>
    </div>

    <!-- AI 伴学抽屉 -->
    <AiCompanionDrawer
      v-model="aiDrawerVisible"
      :card-id="currentCard.cardId || null"
      :action="aiAction"
      @adopt-status="handleAdoptStatus"
    />

    <!-- 复习设置弹窗 -->
    <el-dialog v-model="profileDialogVisible" title="复习设置" width="480px" :close-on-click-modal="false">
      <el-form label-width="112px" class="profile-form">
        <el-form-item label="每日复习上限">
          <el-input-number v-model="profileForm.dailyReviewCap" :min="10" :max="200" :step="5" />
          <span class="form-hint">超出上限的卡片可一键顺延分散</span>
        </el-form-item>
        <el-form-item label="复习提醒">
          <el-switch v-model="profileForm.reminderEnabled" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="提醒时间">
          <el-select v-model="profileForm.reminderHour" style="width: 130px">
            <el-option v-for="h in hourOptions" :key="h" :label="`${h}:00`" :value="h" />
          </el-select>
        </el-form-item>
        <el-form-item label="免打扰时段">
          <el-select v-model="profileForm.quietHourStart" style="width: 118px">
            <el-option v-for="h in hourOptions" :key="`qs-${h}`" :label="`${h}:00`" :value="h" />
          </el-select>
          <span class="quiet-sep">至</span>
          <el-select v-model="profileForm.quietHourEnd" style="width: 118px">
            <el-option v-for="h in hourOptions" :key="`qe-${h}`" :label="`${h}:00`" :value="h" />
          </el-select>
        </el-form-item>
        <el-form-item label="邮件提醒">
          <el-switch v-model="profileForm.emailReminderEnabled" :active-value="1" :inactive-value="0" />
          <span class="form-hint form-hint-block">开启后将发送 HTML 复习摘要邮件</span>
        </el-form-item>
        <el-form-item label="站内/推送提醒">
          <el-switch v-model="profileForm.pushReminderEnabled" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="profileDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="profileSaving" @click="saveProfile">保存</el-button>
      </template>
    </el-dialog>

    <!-- 加入卡组弹窗 -->
    <el-dialog v-model="deckPickerVisible" title="加入卡组" width="420px">
      <el-select v-model="targetDeckId" placeholder="请选择卡组" style="width: 100%">
        <el-option v-for="deck in deckList" :key="deck.deckId" :label="deck.deckName" :value="deck.deckId" />
      </el-select>
      <template #footer>
        <el-button @click="deckPickerVisible = false">取消</el-button>
        <el-button type="primary" @click="handleAddToDeck">确定</el-button>
      </template>
    </el-dialog>

    <!-- 快捷键帮助浮层 (v1.8) -->
    <el-dialog v-model="shortcutHelpVisible" title="PC 键盘快捷键" width="420px">
      <el-descriptions :column="1" border size="small">
        <el-descriptions-item label="Space / Enter">翻转卡片 / 揭晓挖空</el-descriptions-item>
        <el-descriptions-item label="1 / 2 / 3">标记 不熟 / 模糊 / 掌握</el-descriptions-item>
        <el-descriptions-item label="← / → 或 K / J">上一张 / 下一张卡片</el-descriptions-item>
        <el-descriptions-item label="F">收藏 / 取消收藏当前卡片</el-descriptions-item>
        <el-descriptions-item label="A">打开 / 关闭 AI 伴学抽屉</el-descriptions-item>
        <el-descriptions-item label="?">打开 / 关闭本快捷键提示</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, watch, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft, ArrowRight, Setting } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import {
  getSubjectList,
  getCardList,
  submitSimpleReview,
  getSmartReviewQueue,
  rebalanceSmartReview,
  getSmartReviewProfile,
  updateSmartReviewProfile
} from '@/api/learn'
import type { SmartReviewQueueVO, SmartReviewCardVO, LearningProfileVO } from '@/api/learn'
import { getAiQuota } from '@/api/ai'
import type { AiQuotaVO } from '@/api/ai'
import AiCompanionDrawer from '@/components/AiCompanionDrawer.vue'
import NotificationBell from '@/components/NotificationBell.vue'
import { useUserStore } from '@/store/user'
import { renderSafeMarkdown, renderClozeMarkdown } from '@/utils/safeMarkdown'
import { useStudyShortcuts } from '@/composables/useStudyShortcuts'
import {
  toggleFavorite, checkFavorites, getDeckList, addDeckCards, getChapterTree
} from '@/api/deepStudy'
import type { UserDeckVO, ChapterTreeVO } from '@/api/deepStudy'

const route = useRoute()
const userStore = useUserStore()

const loading = ref(true)
const submitting = ref(false)
const subjects = ref<any[]>([])
const cards = ref<any[]>([])
const currentIndex = ref(0)
const flipped = ref(false)
const currentSubjectId = ref<number | undefined>(
  route.params.subjectId ? Number(route.params.subjectId) : undefined
)
const currentStatus = ref<string | undefined>(
  route.query.status as string | undefined
)
const currentChapterId = ref<number | undefined>(
  route.query.chapterId && Number(route.query.chapterId) > 0
    ? Number(route.query.chapterId) : undefined
)
const chapterOptions = ref<ChapterTreeVO[]>([])

// v1.6 收藏 / 卡组 / 挖空揭晓状态
const favoritedIds = reactive<Record<number, boolean>>({})
const deckList = ref<UserDeckVO[]>([])
const deckPickerVisible = ref(false)
const targetDeckId = ref<number | undefined>(undefined)
const revealedBlankIndexes = ref<Set<number>>(new Set<number>())
const revealAllBlanks = ref(false)

// AI 伴学状态
const aiQuota = ref<AiQuotaVO | null>(null)
const aiDrawerVisible = ref(false)
const shortcutHelpVisible = ref(false)
const aiAction = ref<'explain' | 'compare' | 'feynman'>('explain')
const aiEnabled = computed(() => !!aiQuota.value?.enabled)

const currentCard = computed(() => cards.value[currentIndex.value] || {})

// 智能复习队列状态
const smartQueue = ref<SmartReviewQueueVO | null>(null)
const rebalancing = ref(false)
const profileDialogVisible = ref(false)
const profileSaving = ref(false)
const hourOptions = Array.from({ length: 24 }, (_, index) => index)
const profileForm = ref<LearningProfileVO>({
  dailyReviewCap: 30,
  reminderEnabled: 1,
  reminderHour: 20,
  quietHourStart: 23,
  quietHourEnd: 7,
  emailReminderEnabled: 0,
  pushReminderEnabled: 1
})

const riskMap = computed<Record<number, SmartReviewCardVO>>(() => {
  const map: Record<number, SmartReviewCardVO> = {}
  const recommended = smartQueue.value?.recommendedCards || []
  recommended.forEach((card) => {
    map[card.cardId] = card
  })
  return map
})

const currentRisk = computed(() => {
  const cardId = currentCard.value.cardId
  return cardId ? riskMap.value[cardId] : undefined
})

const highRiskCount = computed(() => {
  const recommended = smartQueue.value?.recommendedCards || []
  return recommended.filter((card) => card.riskLevel === 'HIGH').length
})

const riskLevelText = (level?: string) => {
  if (level === 'HIGH') return '高危'
  if (level === 'MEDIUM') return '中危'
  return '常规'
}

const fetchSmartQueue = async () => {
  if (!userStore.token) {
    smartQueue.value = null
    return
  }
  try {
    const res = await getSmartReviewQueue()
    smartQueue.value = res.data
  } catch {
    smartQueue.value = null
  }
}

const handleRebalance = async () => {
  if (rebalancing.value) return
  rebalancing.value = true
  try {
    const res = await rebalanceSmartReview(5)
    const loads = res.data || []
    const todayLoad = loads.length > 0 ? loads[0].loadCount : 0
    ElMessage.success(`已顺延分散到未来 5 天，今日剩余 ${todayLoad} 张`)
    await fetchSmartQueue()
  } catch {
    // 错误已由拦截器提示
  } finally {
    rebalancing.value = false
  }
}

const openProfileDialog = async () => {
  try {
    const res = await getSmartReviewProfile()
    if (res.data) {
      profileForm.value = { ...profileForm.value, ...res.data }
    }
  } catch {
    // 读取失败时保留默认值
  }
  profileDialogVisible.value = true
}

const saveProfile = async () => {
  if (profileSaving.value) return
  profileSaving.value = true
  try {
    const res = await updateSmartReviewProfile(profileForm.value)
    if (res.data) {
      profileForm.value = { ...profileForm.value, ...res.data }
    }
    ElMessage.success('复习设置已保存')
    profileDialogVisible.value = false
    await fetchSmartQueue()
  } catch {
    // 错误已由拦截器提示
  } finally {
    profileSaving.value = false
  }
}

const fetchAiQuota = async () => {
  if (!userStore.token) {
    aiQuota.value = null
    return
  }
  try {
    const res = await getAiQuota()
    aiQuota.value = res.data
  } catch {
    aiQuota.value = null
  }
}

const openAi = (action: 'explain' | 'compare' | 'feynman') => {
  if (!currentCard.value.cardId) return
  aiAction.value = action
  aiDrawerVisible.value = true
}

const handleAdoptStatus = (status: number) => {
  markStatus(status)
}

watch(aiDrawerVisible, (visible) => {
  if (!visible) {
    fetchAiQuota()
  }
})

const statusLabelMap: Record<string, string> = {
  learned: '已学习',
  mastered: '已掌握',
  review: '待复习',
  unlearned: '未学习'
}

const clearStatusFilter = () => {
  currentStatus.value = undefined
  loadCards()
}

const loadSubjects = async () => {
  try {
    const res = await getSubjectList()
    subjects.value = res.data || []
  } catch {
    // 静默
  }
}

const loadCards = async () => {
  loading.value = true
  try {
    const params: any = { pageSize: 200, userId: userStore.userInfo?.userId }
    if (currentSubjectId.value) {
      params.subjectId = currentSubjectId.value
    }
    if (currentStatus.value) {
      params.status = currentStatus.value
    }
    if (currentChapterId.value) {
      params.chapterId = currentChapterId.value
    }
    const res = await getCardList(params)
    cards.value = res.data?.records || res.data || []
    currentIndex.value = 0
    flipped.value = false
    resetClozeState()
    loadFavoriteStates()
  } catch {
    cards.value = []
  } finally {
    loading.value = false
  }
}

const resetClozeState = () => {
  revealedBlankIndexes.value = new Set<number>()
  revealAllBlanks.value = false
}

const isClozeCard = () => String(currentCard.value.cardType || '').toUpperCase() === 'CLOZE'

const renderFrontContent = () => {
  if (isClozeCard()) {
    return renderClozeMarkdown(currentCard.value.frontContent, revealedBlankIndexes.value, revealAllBlanks.value)
  }
  return renderSafeMarkdown(currentCard.value.frontContent)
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

const loadFavoriteStates = async () => {
  if (!userStore.token || cards.value.length === 0) return
  const ids = cards.value.map((c) => c.cardId).filter((id) => id != null).slice(0, 200)
  try {
    const res = await checkFavorites(ids)
    res.data.forEach((item) => { favoritedIds[item.cardId] = item.favorited })
  } catch {
    // 静默：收藏状态不影响刷卡主流程
  }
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
  try {
    const res = await getDeckList()
    deckList.value = res.data || []
  } catch {
    deckList.value = []
  }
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
  if (!currentSubjectId.value) {
    chapterOptions.value = []
    return
  }
  try {
    const res = await getChapterTree(currentSubjectId.value)
    const flatten = (nodes: ChapterTreeVO[]): ChapterTreeVO[] => {
      const result: ChapterTreeVO[] = []
      nodes.forEach((n) => {
        result.push(n)
        if (n.children) result.push(...flatten(n.children))
      })
      return result
    }
    chapterOptions.value = flatten(res.data || [])
  } catch {
    chapterOptions.value = []
  }
}

const handleSubjectChange = () => {
  loadChapters()
  loadCards()
}

const goNext = () => {
  if (currentIndex.value < cards.value.length - 1) {
    currentIndex.value++
    flipped.value = false
    resetClozeState()
  }
}

const goPrev = () => {
  if (currentIndex.value > 0) {
    currentIndex.value--
    flipped.value = false
    resetClozeState()
  }
}

const markStatus = async (status: number) => {
  if (submitting.value) return
  submitting.value = true
  try {
    await submitSimpleReview({
      cardId: currentCard.value.cardId,
      userId: userStore.userInfo?.userId,
      status,
      source: 'web'
    })
    // 更新本地卡片状态
    cards.value[currentIndex.value].status = status
    fetchSmartQueue()
    // 自动下一张
    if (currentIndex.value < cards.value.length - 1) {
      currentIndex.value++
      flipped.value = false
      resetClozeState()
    }
  } catch {
    // 错误已由拦截器处理
  } finally {
    submitting.value = false
  }
}

// v1.8 键盘快捷键（弹窗打开或输入框聚焦时自动禁用）
useStudyShortcuts({
  isDisabled: () => profileDialogVisible.value || deckPickerVisible.value,
  onFlipOrReveal: () => {
    if (isClozeCard() && !revealAllBlanks.value) {
      revealAllBlanks.value = true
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
    if (aiEnabled.value && currentCard.value.cardId) {
      aiDrawerVisible.value = !aiDrawerVisible.value
    }
  },
  onToggleHelp: () => {
    shortcutHelpVisible.value = !shortcutHelpVisible.value
  }
})

onMounted(async () => {
  await Promise.all([
    loadSubjects(), loadCards(), fetchAiQuota(), fetchSmartQueue(),
    loadChapters(), loadDeckList()
  ])
})

onUnmounted(() => {
  // shortcuts cleaned up automatically by useStudyShortcuts
})
</script>

<style scoped lang="scss">
.study-page {
  min-height: 100vh;
  background: #f5f7fb;
}

// ========== 顶部导航 ==========
.study-nav {
  background: #fff;
  border-bottom: 1px solid #f0f0f0;
  position: sticky;
  top: 0;
  z-index: 50;
}

.nav-inner {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 32px;
  height: 64px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.nav-left {
  display: flex;
  align-items: center;
  gap: 16px;
}

.nav-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.back-btn {
  color: #666;
  font-size: 14px;
  display: flex;
  align-items: center;
  gap: 4px;

  &:hover {
    color: #667eea;
  }
}

.page-title {
  font-size: 18px;
  font-weight: 600;
  color: #1a1a2e;
  margin: 0;
}

.subject-filter {
  width: 200px;
}

.chapter-filter {
  width: 160px;
}

// ========== 进度条 ==========
.progress-section {
  max-width: 600px;
  margin: 0 auto;
  padding: 24px 32px 0;
}

.progress-text {
  display: flex;
  justify-content: space-between;
  margin-bottom: 8px;
  font-size: 14px;
  color: #666;

  .progress-percent {
    color: #667eea;
    font-weight: 600;
  }
}

.progress-bar {
  height: 6px;
  background: #e8e8e8;
  border-radius: 3px;
  overflow: hidden;
}

.progress-fill {
  height: 100%;
  background: linear-gradient(90deg, #667eea, #764ba2);
  border-radius: 3px;
  transition: width 0.4s ease;
}

// ========== 卡片区域 ==========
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
  background: #fff;
  box-shadow: 0 8px 40px rgba(0, 0, 0, 0.06);
  border: 1px solid #f0f0f0;

  .card-content {
    flex: 1;
    font-size: 20px;
    font-weight: 600;
    color: #1a1a2e;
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

.status-badge {
  font-size: 11px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 10px;
  &.status-0 {
    color: #9e9e9e;
    background: #9e9e9e15;
  }

  &.status-1 {
    color: #e6a23c;
    background: #e6a23c15;
  }

  &.status-2 {
    color: #67c23a;
    background: #67c23a15;
  }
}

.card-badges {
  display: flex;
  align-items: center;
  gap: 8px;
}

.risk-badge {
  font-size: 11px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 10px;

  &.risk-high {
    color: #f56c6c;
    background: #f56c6c15;
  }

  &.risk-medium {
    color: #e6a23c;
    background: #e6a23c15;
  }

  &.risk-low {
    color: #4f63f0;
    background: #4f63f015;
  }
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

// ========== 操作按钮 ==========
.action-buttons {
  max-width: 600px;
  margin: 0 auto;
  padding: 32px;
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
}

.action-btn {
  background: #fff;
  border: 2px solid #f0f0f0;
  border-radius: 16px;
  padding: 16px 12px;
  cursor: pointer;
  transition: all 0.3s;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  position: relative;

  &:hover {
    transform: translateY(-2px);
    box-shadow: 0 8px 24px rgba(0, 0, 0, 0.06);
  }

  &:disabled {
    opacity: 0.5;
    cursor: not-allowed;
    transform: none;
  }

  .btn-emoji {
    font-size: 28px;
  }

  .btn-label {
    font-size: 14px;
    font-weight: 600;
    color: #333;
  }

  .btn-key {
    position: absolute;
    top: 8px;
    right: 10px;
    font-size: 10px;
    color: #ccc;
    background: #f5f5f5;
    width: 20px;
    height: 20px;
    border-radius: 6px;
    display: flex;
    align-items: center;
    justify-content: center;
    font-weight: 600;
  }

  &.again {
    border-color: #f56c6c30;
    &:hover { border-color: #f56c6c60; background: #f56c6c08; }
  }

  &.fuzzy {
    border-color: #e6a23c30;
    &:hover { border-color: #e6a23c60; background: #e6a23c08; }
  }

  &.mastered {
    border-color: #67c23a30;
    &:hover { border-color: #67c23a60; background: #67c23a08; }
  }
}

// ========== AI 伴学工具条 ==========
.ai-companion-bar {
  max-width: 600px;
  margin: 0 auto 8px;
  padding: 0 32px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;

  .ai-companion-actions {
    display: flex;
    align-items: center;
    gap: 10px;
    flex-wrap: wrap;
  }

  .ai-companion-btn {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    padding: 8px 14px;
    border-radius: 999px;
    border: 1px solid #d9def0;
    background: #fff;
    color: #4f63f0;
    font-size: 13px;
    font-weight: 500;
    cursor: pointer;
    transition: all 0.2s ease;

    &:hover {
      background: #eef1ff;
      border-color: #4f63f0;
    }

    .ai-dot {
      width: 6px;
      height: 6px;
      border-radius: 50%;
      background: #4f63f0;
    }
  }

  .ai-quota {
    font-size: 12px;
    color: #909399;
  }
}

// ========== 智能复习负荷提示条 ==========
.smart-review-wrap {
  max-width: 600px;
  margin: 16px auto 0;
  padding: 0 32px;
}

.smart-review-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding: 12px 16px;
  border-radius: 14px;
  background: #fff;
  border: 1px solid #e8ebf5;
  box-shadow: 0 4px 16px rgba(26, 29, 38, 0.04);

  &.overload {
    border-color: #f3d19e;
    background: #fdf6ec;
  }

  .smart-review-info {
    display: flex;
    flex-direction: column;
    gap: 4px;
    min-width: 0;
  }

  .smart-review-title {
    font-size: 13px;
    font-weight: 600;
    color: #1a1d26;
  }

  .smart-review-desc {
    font-size: 12px;
    color: #606266;
  }

  .smart-review-overload {
    font-size: 12px;
    color: #b8741a;
  }

  .smart-review-actions {
    display: flex;
    align-items: center;
    gap: 10px;
    flex-shrink: 0;
  }

  .risk-legend {
    font-size: 12px;
    font-weight: 600;
    color: #f56c6c;
  }
}

// ========== 复习设置弹窗 ==========
.profile-form {
  .form-hint {
    margin-left: 10px;
    font-size: 12px;
    color: #909399;
  }

  .form-hint-block {
    display: block;
    margin-left: 10px;
    line-height: 1.5;
  }

  .quiet-sep {
    margin: 0 8px;
    font-size: 12px;
    color: #909399;
  }
}

// ========== 底部导航 ==========
.bottom-nav {
  max-width: 600px;
  margin: 0 auto;
  padding: 0 32px 40px;
  display: flex;
  justify-content: space-between;

  .el-button {
    border-radius: 12px;
    font-weight: 500;
  }
}

// ========== 空状态 ==========
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 120px 32px;
  text-align: center;

  .empty-icon {
    font-size: 64px;
    margin-bottom: 20px;
  }

  h3 {
    font-size: 20px;
    font-weight: 600;
    color: #1a1a2e;
    margin: 0 0 8px;
  }

  p {
    font-size: 14px;
    color: #999;
    margin: 0 0 24px;
  }
}

// ========== 加载状态 ==========
.loading-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 120px 32px;

  p {
    font-size: 14px;
    color: #999;
    margin-top: 16px;
  }
}

.loading-spinner {
  width: 40px;
  height: 40px;
  border: 3px solid #f0f0f0;
  border-top-color: #667eea;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}

// ========== 响应式 ==========
@media (max-width: 640px) {
  .card-area {
    padding: 24px 16px 0;
  }

  .study-card {
    min-height: 300px;
  }

  .card-front .card-content {
    font-size: 17px;
  }

  .card-front,
  .card-back {
    padding: 28px 24px;
  }

  .action-buttons {
    padding: 24px 16px;
    gap: 8px;
  }

  .action-btn {
    padding: 12px 8px;

    .btn-emoji {
      font-size: 22px;
    }

    .btn-label {
      font-size: 12px;
    }
  }

  .subject-filter {
    width: 140px;
  }
}
</style>
