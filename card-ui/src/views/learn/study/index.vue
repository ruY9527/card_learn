<template>
  <div class="study-page">
    <header class="study-nav">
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
          <el-select v-model="currentSubjectId" placeholder="全部科目" clearable class="subject-filter" @change="handleSubjectChange">
            <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
          </el-select>
          <el-select v-if="chapterOptions.length > 0" v-model="currentChapterId" placeholder="全部章节" clearable class="chapter-filter" @change="loadCards">
            <el-option v-for="c in chapterOptions" :key="c.chapterId" :label="c.chapterName" :value="c.chapterId" />
          </el-select>
          <NotificationBell />
          <el-button size="default" plain @click="openSmartFilterDrawer">
            <el-icon><Filter /></el-icon><span>多维筛卡</span>
          </el-button>
          <el-button size="default" plain @click="openProfileDialog">
            <el-icon><Setting /></el-icon><span>复习设置</span>
          </el-button>
        </div>
      </div>
    </header>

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
          <el-button v-if="smartQueue.overloadCount > 0" type="primary" size="small" :loading="rebalancing" @click="handleRebalance">
            一键分散到未来 5 天
          </el-button>
        </div>
      </div>
    </div>

    <div class="study-body" v-if="cards.length > 0">
      <div class="progress-section">
        <div class="progress-text">
          <span>{{ currentIndex + 1 }} / {{ cards.length }}</span>
          <span class="progress-percent">{{ Math.round(((currentIndex + 1) / cards.length) * 100) }}%</span>
        </div>
        <div class="progress-bar">
          <div class="progress-fill" :style="{ width: `${((currentIndex + 1) / cards.length) * 100}%` }"></div>
        </div>
      </div>

      <FlashcardStage
        ref="stageRef"
        :card="currentCard"
        :flipped="flipped"
        :risk="currentRisk"
        :fsrs-preview="fsrsPreview"
        :fsrs-enabled="fsrsEnabled"
        :favorited="!!favoritedIds[currentCard.cardId]"
        @toggle-flip="flipped = !flipped"
        @favorite="handleFavorite"
        @deck="openDeckPicker"
      />

      <RatingActionBar :submitting="submitting" :fsrs-preview="fsrsPreview" @rate="markStatus" />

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

    <div class="empty-state" v-else-if="!loading">
      <div class="empty-icon">📭</div>
      <h3>暂无卡片</h3>
      <p>该科目下还没有学习卡片</p>
      <el-button type="primary" @click="$router.push('/learn')">返回首页</el-button>
    </div>
    <div class="loading-state" v-if="loading">
      <div class="loading-spinner"></div><p>加载中...</p>
    </div>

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

    <el-dialog v-model="deckPickerVisible" title="加入卡组" width="420px">
      <el-select v-model="targetDeckId" placeholder="请选择卡组" style="width: 100%">
        <el-option v-for="deck in deckList" :key="deck.deckId" :label="deck.deckName" :value="deck.deckId" />
      </el-select>
      <template #footer>
        <el-button @click="deckPickerVisible = false">取消</el-button>
        <el-button type="primary" @click="handleAddToDeck">确定</el-button>
      </template>
    </el-dialog>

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

    <!-- 多维动态筛卡抽屉（v3.3，预设持久化至 localStorage） -->
    <el-drawer v-model="smartFilterVisible" title="多维动态筛卡" size="420px">
      <div class="smart-filter-body">
        <el-form label-width="92px" class="smart-filter-form">
          <el-form-item label="科目">
            <el-select v-model="smartFilterForm.subjectId" placeholder="全部科目" clearable @change="handleSmartFilterSubjectChange">
              <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
            </el-select>
          </el-form-item>
          <el-form-item label="章节">
            <el-select v-model="smartFilterForm.chapterId" placeholder="全部章节" clearable :disabled="!smartFilterForm.subjectId">
              <el-option v-for="c in smartFilterChapters" :key="c.chapterId" :label="c.chapterName" :value="c.chapterId" />
            </el-select>
          </el-form-item>
          <el-form-item label="最低难度">
            <el-select v-model="smartFilterForm.minDifficulty" placeholder="不限" clearable>
              <el-option v-for="d in [1, 2, 3, 4, 5]" :key="d" :label="`难度 ≥ ${d}`" :value="d" />
            </el-select>
          </el-form-item>
          <el-form-item label="题型">
            <el-select v-model="smartFilterForm.cardType" placeholder="全部题型" clearable>
              <el-option label="问答 (QA)" value="QA" />
              <el-option label="挖空 (CLOZE)" value="CLOZE" />
            </el-select>
          </el-form-item>
          <el-form-item label="掌握状态">
            <el-select v-model="smartFilterForm.statusFilter" placeholder="全部">
              <el-option label="全部" value="all" />
              <el-option label="未学" value="unlearned" />
              <el-option label="不熟" value="weak" />
              <el-option label="模糊" value="fuzzy" />
            </el-select>
          </el-form-item>
          <el-form-item label="数量上限">
            <el-input-number v-model="smartFilterForm.limit" :min="1" :max="100" :step="5" />
          </el-form-item>
        </el-form>

        <div class="smart-filter-presets">
          <div class="preset-head">
            <span class="preset-title">常用筛选预设</span>
            <el-button text type="primary" size="small" @click="saveSmartFilterPreset">保存当前条件</el-button>
          </div>
          <div v-if="smartFilterPresets.length === 0" class="preset-empty">暂无预设，设置条件后可保存以便下次一键加载</div>
          <div v-else class="preset-list">
            <div v-for="preset in smartFilterPresets" :key="preset.name" class="preset-item">
              <span class="preset-name" @click="loadSmartFilterPreset(preset)">{{ preset.name }}</span>
              <el-button text type="danger" size="small" @click="removeSmartFilterPreset(preset.name)">删除</el-button>
            </div>
          </div>
        </div>
      </div>
      <template #footer>
        <el-button @click="resetSmartFilter">重置</el-button>
        <el-button type="primary" :loading="smartFilterLoading" @click="applySmartFilter">应用筛选并刷题</el-button>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, watch, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft, ArrowRight, Setting, Filter } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getSubjectList, getCardList, submitSimpleReview, getSmartReviewQueue,
  rebalanceSmartReview, getSmartReviewProfile, updateSmartReviewProfile
} from '@/api/learn'
import type { SmartReviewQueueVO, SmartReviewCardVO, LearningProfileVO } from '@/api/learn'
import { getAiQuota } from '@/api/ai'
import type { AiQuotaVO } from '@/api/ai'
import NotificationBell from '@/components/NotificationBell.vue'
import FlashcardStage from './components/FlashcardStage.vue'
import AiCompanionDrawer from './components/AiCompanionDrawer.vue'
import RatingActionBar from './components/RatingActionBar.vue'
import { useUserStore } from '@/store/user'
import { useStudyShortcuts } from '@/composables/useStudyShortcuts'
import { previewFsrsCard, getFsrsSettings } from '@/api/fsrsRoadmap'
import type { FsrsCardPreviewVO, FsrsSettingsVO } from '@/api/fsrsRoadmap'
import { toggleFavorite, checkFavorites, getDeckList, addDeckCards, getChapterTree } from '@/api/deepStudy'
import type { UserDeckVO, ChapterTreeVO } from '@/api/deepStudy'
import { smartFilterCards } from '@/api/briefing'
import type { SmartFilterParams } from '@/api/briefing'

const route = useRoute()
const userStore = useUserStore()
const stageRef = ref<InstanceType<typeof FlashcardStage> | null>(null)

const loading = ref(true)
const submitting = ref(false)
const subjects = ref<any[]>([])
const cards = ref<any[]>([])
const currentIndex = ref(0)
const flipped = ref(false)
const currentSubjectId = ref<number | undefined>(route.params.subjectId ? Number(route.params.subjectId) : undefined)
const currentStatus = ref<string | undefined>(route.query.status as string | undefined)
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
const shortcutHelpVisible = ref(false)
const aiAction = ref<'explain' | 'compare' | 'feynman' | 'tutor'>('explain')
const aiEnabled = computed(() => !!aiQuota.value?.enabled)
const currentCard = computed(() => cards.value[currentIndex.value] || {})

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
const profileDialogVisible = ref(false)
const profileSaving = ref(false)
const hourOptions = Array.from({ length: 24 }, (_, i) => i)
const profileForm = ref<LearningProfileVO>({
  dailyReviewCap: 30, reminderEnabled: 1, reminderHour: 20,
  quietHourStart: 23, quietHourEnd: 7, emailReminderEnabled: 0, pushReminderEnabled: 1
})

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
const openProfileDialog = async () => {
  try {
    const res = await getSmartReviewProfile()
    if (res.data) profileForm.value = { ...profileForm.value, ...res.data }
  } catch { /* 保留默认值 */ }
  profileDialogVisible.value = true
}
const saveProfile = async () => {
  if (profileSaving.value) return
  profileSaving.value = true
  try {
    const res = await updateSmartReviewProfile(profileForm.value)
    if (res.data) profileForm.value = { ...profileForm.value, ...res.data }
    ElMessage.success('复习设置已保存')
    profileDialogVisible.value = false
    await fetchSmartQueue()
  } finally { profileSaving.value = false }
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
    currentIndex.value = 0
    flipped.value = false
    stageRef.value?.resetClozeState()
    loadFavoriteStates()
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

// ==================== v3.3 多维动态筛卡抽屉 ====================
const SMART_FILTER_PRESETS_KEY = 'card_learn_smart_filter_presets'
interface SmartFilterPreset {
  name: string
  params: SmartFilterParams
}
const smartFilterVisible = ref(false)
const smartFilterLoading = ref(false)
const smartFilterChapters = ref<ChapterTreeVO[]>([])
const smartFilterPresets = ref<SmartFilterPreset[]>([])
const defaultSmartFilterForm = (): SmartFilterParams => ({
  subjectId: undefined,
  chapterId: undefined,
  minDifficulty: undefined,
  cardType: undefined,
  statusFilter: 'all',
  limit: 20
})
const smartFilterForm = ref<SmartFilterParams>(defaultSmartFilterForm())

const loadSmartFilterPresets = () => {
  try {
    const raw = localStorage.getItem(SMART_FILTER_PRESETS_KEY)
    const parsed = raw ? JSON.parse(raw) : []
    smartFilterPresets.value = Array.isArray(parsed) ? parsed : []
  } catch { smartFilterPresets.value = [] }
}
const persistSmartFilterPresets = () => {
  try { localStorage.setItem(SMART_FILTER_PRESETS_KEY, JSON.stringify(smartFilterPresets.value)) } catch { /* 静默 */ }
}
const openSmartFilterDrawer = () => {
  loadSmartFilterPresets()
  smartFilterVisible.value = true
}
const handleSmartFilterSubjectChange = async () => {
  smartFilterForm.value.chapterId = undefined
  if (!smartFilterForm.value.subjectId) { smartFilterChapters.value = []; return }
  try {
    const flatten = (nodes: ChapterTreeVO[]): ChapterTreeVO[] => {
      const result: ChapterTreeVO[] = []
      nodes.forEach((n) => { result.push(n); if (n.children) result.push(...flatten(n.children)) })
      return result
    }
    smartFilterChapters.value = flatten((await getChapterTree(smartFilterForm.value.subjectId)).data || [])
  } catch { smartFilterChapters.value = [] }
}
const applySmartFilter = async () => {
  if (smartFilterLoading.value) return
  smartFilterLoading.value = true
  try {
    const params: SmartFilterParams = { ...smartFilterForm.value }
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
const resetSmartFilter = () => {
  smartFilterForm.value = defaultSmartFilterForm()
  smartFilterChapters.value = []
}
const saveSmartFilterPreset = async () => {
  try {
    const { value } = await ElMessageBox.prompt('请输入预设名称', '保存筛选预设', {
      confirmButtonText: '保存', cancelButtonText: '取消', inputPlaceholder: '如：操作系统难度4+不熟'
    })
    const name = (value || '').trim()
    if (!name) return
    const next = smartFilterPresets.value.filter((p) => p.name !== name)
    next.push({ name, params: { ...smartFilterForm.value } })
    smartFilterPresets.value = next
    persistSmartFilterPresets()
    ElMessage.success('筛选预设已保存')
  } catch { /* 取消 */ }
}
const loadSmartFilterPreset = (preset: SmartFilterPreset) => {
  smartFilterForm.value = { ...defaultSmartFilterForm(), ...preset.params }
  if (smartFilterForm.value.subjectId) handleSmartFilterSubjectChange()
  ElMessage.success(`已加载预设「${preset.name}」`)
}
const removeSmartFilterPreset = (name: string) => {
  smartFilterPresets.value = smartFilterPresets.value.filter((p) => p.name !== name)
  persistSmartFilterPresets()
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
const markStatus = async (status: number) => {
  if (submitting.value) return
  submitting.value = true
  try {
    await submitSimpleReview({
      cardId: currentCard.value.cardId, userId: userStore.userInfo?.userId, status, source: 'web'
    })
    cards.value[currentIndex.value].status = status
    fetchSmartQueue()
    if (currentIndex.value < cards.value.length - 1) goNext()
  } catch { /* 拦截器已处理 */ } finally { submitting.value = false }
}

useStudyShortcuts({
  isDisabled: () => profileDialogVisible.value || deckPickerVisible.value || smartFilterVisible.value,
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
  onToggleHelp: () => { shortcutHelpVisible.value = !shortcutHelpVisible.value }
})

onMounted(async () => {
  await loadFsrsSettings()
  await Promise.all([
    loadSubjects(), loadCards(), fetchAiQuota(), fetchSmartQueue(), loadChapters(), loadDeckList()
  ])
  await loadFsrsPreview(currentCard.value.cardId)
})
</script>

<style scoped lang="scss">
.study-page { min-height: 100vh; background: #f5f7fb; }
.study-nav { background: #fff; border-bottom: 1px solid #f0f0f0; position: sticky; top: 0; z-index: 50; }
.nav-inner { max-width: 1200px; margin: 0 auto; padding: 0 32px; height: 64px; display: flex; align-items: center; justify-content: space-between; }
.nav-left, .nav-right { display: flex; align-items: center; gap: 12px; }
.nav-left { gap: 16px; }
.back-btn { color: #666; font-size: 14px; display: flex; align-items: center; gap: 4px; &:hover { color: #667eea; } }
.page-title { font-size: 18px; font-weight: 600; color: #1a1a2e; margin: 0; }
.subject-filter { width: 200px; }
.chapter-filter { width: 160px; }

.progress-section { max-width: 600px; margin: 0 auto; padding: 24px 32px 0; }
.progress-text { display: flex; justify-content: space-between; margin-bottom: 8px; font-size: 14px; color: #666; .progress-percent { color: #667eea; font-weight: 600; } }
.progress-bar { height: 6px; background: #e8e8e8; border-radius: 3px; overflow: hidden; }
.progress-fill { height: 100%; background: linear-gradient(90deg, #667eea, #764ba2); border-radius: 3px; transition: width 0.4s ease; }

.smart-review-wrap { max-width: 600px; margin: 16px auto 0; padding: 0 32px; }
.smart-review-banner {
  display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap;
  padding: 12px 16px; border-radius: 14px; background: #fff; border: 1px solid #e8ebf5;
  box-shadow: 0 4px 16px rgba(26, 29, 38, 0.04);
  &.overload { border-color: #f3d19e; background: #fdf6ec; }
  .smart-review-info { display: flex; flex-direction: column; gap: 4px; min-width: 0; }
  .smart-review-title { font-size: 13px; font-weight: 600; color: #1a1d26; }
  .smart-review-desc { font-size: 12px; color: #606266; }
  .smart-review-overload { font-size: 12px; color: #b8741a; }
  .smart-review-actions { display: flex; align-items: center; gap: 10px; flex-shrink: 0; }
  .risk-legend { font-size: 12px; font-weight: 600; color: #f56c6c; }
}

.profile-form {
  .form-hint { margin-left: 10px; font-size: 12px; color: #909399; }
  .form-hint-block { display: block; margin-left: 10px; line-height: 1.5; }
  .quiet-sep { margin: 0 8px; font-size: 12px; color: #909399; }
}
.smart-filter-body { display: flex; flex-direction: column; gap: 16px; }
.smart-filter-presets {
  border-top: 1px solid #f0f0f0;
  padding-top: 14px;
  .preset-head { display: flex; align-items: center; justify-content: space-between; }
  .preset-title { font-size: 14px; font-weight: 600; color: #1a1a2e; }
  .preset-empty { font-size: 12px; color: #909399; margin-top: 10px; line-height: 1.5; }
  .preset-list { margin-top: 8px; display: flex; flex-direction: column; gap: 6px; }
  .preset-item { display: flex; align-items: center; justify-content: space-between; background: #f8f9fd; border-radius: 8px; padding: 6px 10px; }
  .preset-name { font-size: 13px; color: #4F63F0; cursor: pointer; }
}
.bottom-nav { max-width: 600px; margin: 0 auto; padding: 0 32px 40px; display: flex; justify-content: space-between; .el-button { border-radius: 12px; font-weight: 500; } }
.empty-state, .loading-state { display: flex; flex-direction: column; align-items: center; justify-content: center; padding: 120px 32px; text-align: center;
  .empty-icon { font-size: 64px; margin-bottom: 20px; }
  h3 { font-size: 20px; font-weight: 600; color: #1a1a2e; margin: 0 0 8px; }
  p { font-size: 14px; color: #999; margin: 0 0 24px; }
}
.loading-spinner { width: 40px; height: 40px; border: 3px solid #f0f0f0; border-top-color: #667eea; border-radius: 50%; animation: spin 0.8s linear infinite; }
@keyframes spin { to { transform: rotate(360deg); } }
@media (max-width: 640px) { .subject-filter { width: 140px; } }
</style>
