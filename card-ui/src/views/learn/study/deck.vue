<template>
  <div class="deck-study-page" :class="{ 'zen-mode': zenMode }">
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
        <el-button :type="shuffled ? 'primary' : 'default'" plain size="small" @click="toggleShuffle">
          {{ shuffled ? '已乱序' : '乱序' }}
        </el-button>
        <el-button plain size="small" :disabled="cards.length === 0" @click="goQuiz">快测</el-button>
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

    <!-- 刷卡舞台 -->
    <div v-else-if="currentCard" class="stage">
      <div v-if="zenMode" class="zen-exit-bar">
        <el-button size="small" round @click="zenMode = false">退出专注模式 (Esc)</el-button>
      </div>
      <el-progress :percentage="progressPercent" :show-text="false" :stroke-width="6" style="margin-bottom: 18px" />
      <el-card class="flashcard" shadow="hover" @click="toggleFlip">
        <div class="card-meta">
          <el-tag size="small" type="info">{{ currentCard.subjectName || '知识点' }}</el-tag>
          <span class="hint-text">点击卡片或按 Space 翻转</span>
        </div>
        <div class="card-body markdown-body" v-html="renderSafeMarkdown(currentCard.frontContent)" />
        <template v-if="flipped">
          <el-divider />
          <div class="answer-label">参考答案</div>
          <div class="card-body answer-body markdown-body" v-html="renderSafeMarkdown(currentCard.backContent || '（暂无参考答案）')" />
        </template>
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
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getDeckCards } from '@/api/deepStudy'
import type { DeckCardVO } from '@/api/deepStudy'
import { submitSimpleReview } from '@/api/learn'
import { useUserStore } from '@/store/user'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'
import { saveLastStudySession } from '@/utils/stageWorkspace'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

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
const stats = reactive({ total: 0, mastered: 0, fuzzy: 0, again: 0 })

const currentCard = computed(() => cards.value[currentIndex.value] || null)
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
  if (e.key === 'f' || e.key === 'F') { zenMode.value = !zenMode.value; return }
  if (e.key === 'Escape' && zenMode.value) { zenMode.value = false; return }
  if (finished.value || !currentCard.value || e.ctrlKey || e.metaKey || e.altKey) return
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
.deck-study-page { min-height: 100vh; background: var(--el-bg-color-page, #f5f7fb); padding-bottom: 48px; }
.deck-study-page.zen-mode { background: #0f172a; padding-top: 24px; }
.zen-exit-bar { display: flex; justify-content: center; margin-bottom: 12px; }
.study-nav { position: sticky; top: 0; z-index: 20; background: rgba(255, 255, 255, 0.92); backdrop-filter: blur(10px); border-bottom: 1px solid #eef0f4; max-width: min(1680px, 94vw); margin: 0 auto 20px; padding: 14px 24px; border-radius: 0 0 14px 14px; display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.nav-title { display: flex; align-items: baseline; gap: 12px; h2 { margin: 0; font-size: 20px; color: var(--el-text-color-primary, #1a1a2e); } }
.nav-ops { display: flex; gap: 8px; flex-wrap: wrap; }
.progress-text { font-size: 13px; color: var(--el-text-color-secondary, #606266); }
.state-box, .stage, .summary-card { max-width: min(1160px, 92vw); margin: 0 auto; padding: 0 24px; }
.state-box { padding-top: 60px; text-align: center; color: var(--el-text-color-secondary, #606266); }
.flashcard { min-height: 360px; cursor: pointer; border-radius: 16px; padding: 16px; }
.card-meta { display: flex; justify-content: space-between; align-items: center; margin-bottom: 18px; }
.hint-text { font-size: 12px; color: var(--el-text-color-secondary, #909399); }
.card-body { font-size: 17px; line-height: 1.85; color: var(--el-text-color-primary, #1f2937); }
.answer-label { font-size: 12px; font-weight: 600; color: var(--el-color-primary, #4f63f0); margin-bottom: 8px; }
.answer-body { color: var(--el-text-color-regular, #374151); }
.rate-bar { display: flex; justify-content: center; gap: 16px; margin-top: 24px; flex-wrap: wrap; }
.summary-card { text-align: center; padding: 28px; margin-top: 20px; h3 { margin: 0 0 20px; font-size: 20px; } }
.summary-stats { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; }
.summary-actions { display: flex; justify-content: center; gap: 12px; flex-wrap: wrap; }
@media (max-width: 768px) {
  .study-nav, .state-box, .stage, .summary-card { padding-left: 12px; padding-right: 12px; }
  .summary-stats { grid-template-columns: repeat(2, 1fr); }
}
</style>
