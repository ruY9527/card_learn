<template>
  <div class="wrongbook-page">
    <header class="page-nav">
      <el-button text @click="$router.push('/learn')">
        <el-icon><ArrowLeft /></el-icon>返回
      </el-button>
      <h1>错题本与我的卡组</h1>
      <el-button type="primary" @click="ocrDialogVisible = true">快速拍题 / 文本制卡</el-button>
    </header>

    <OcrQuickDraftDialog v-model="ocrDialogVisible" @saved="loadWrong" />

    <div class="page-body">
      <el-tabs v-model="activeTab" @tab-change="handleTabChange">
        <!-- 错题本 -->
        <el-tab-pane label="自动错题本" name="wrong">
          <el-card v-if="digest" class="digest-card" shadow="never">
            <template #header>
              <div class="digest-head">
                <span>本周错题复盘摘要（{{ digest.rangeStart }} ~ {{ digest.rangeEnd }}）</span>
                <el-button link type="primary" @click="loadDigest">刷新</el-button>
              </div>
            </template>
            <div class="digest-metrics">
              <el-statistic title="近7天错题" :value="digest.recentWrongCount" />
              <el-statistic title="连续失败≥2" :value="digest.repeatFailCount" />
              <el-statistic title="下周建议每日攻克" :value="digest.suggestedDailyCards" suffix="张" />
            </div>
            <p class="digest-advice">{{ digest.advice }}</p>
            <el-row :gutter="16">
              <el-col :span="12">
                <div class="digest-subtitle">按科目占比</div>
                <div v-if="digest.subjectShares.length === 0" class="digest-empty">暂无错题分布</div>
                <div v-for="s in digest.subjectShares" :key="s.subjectId" class="digest-share-row">
                  <span>{{ s.subjectName }}</span>
                  <el-progress :percentage="s.percent" :stroke-width="6" style="flex: 1; margin: 0 10px" />
                  <span class="digest-share-num">{{ s.count }} 张 · {{ s.percent }}%</span>
                </div>
              </el-col>
              <el-col :span="12">
                <div class="digest-subtitle">重复失败 Top-5</div>
                <div v-if="digest.topRepeatCards.length === 0" class="digest-empty">暂无连续失败卡片</div>
                <el-table v-else :data="digest.topRepeatCards" size="small" border max-height="220">
                  <el-table-column prop="subjectName" label="科目" width="90" />
                  <el-table-column prop="frontContent" label="题目" show-overflow-tooltip />
                  <el-table-column prop="failStreak" label="连败" width="60" />
                </el-table>
              </el-col>
            </el-row>
          </el-card>
          <div class="summary-row">
            <el-statistic title="当前错题" :value="summary.totalCount" />
            <el-statistic title="今日已消灭" :value="summary.todayDismissed" />
            <div class="subject-chips">
              <el-tag v-for="item in summary.subjectCounts" :key="item.subjectId" size="small" type="warning">
                {{ item.subjectName }} {{ item.count }}
              </el-tag>
            </div>
          </div>
          <div class="filter-row">
            <el-select v-model="wrongQuery.subjectId" placeholder="全部科目" clearable style="width: 180px" @change="loadWrong">
              <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
            </el-select>
            <el-select v-model="wrongQuery.sortBy" style="width: 150px" @change="loadWrong">
              <el-option label="连续失败优先" value="failStreak" />
              <el-option label="最近学习优先" value="recent" />
            </el-select>
          </div>
          <div class="batch-bar">
            <el-button type="danger" plain :disabled="selectedWrongIds.length === 0" @click="handleBatchDismiss">
              批量移出错题本（{{ selectedWrongIds.length }}）
            </el-button>
            <el-button @click="handleExportWrongBook">导出错题 Markdown</el-button>
            <el-button type="primary" plain @click="handlePackWrongToDeck">打包为专项卡组</el-button>
          </div>
          <el-table :data="wrongCards" v-loading="loading" border :row-class-name="wrongRowClassName" @row-click="handleRowClick" @selection-change="handleSelectionChange">
            <el-table-column type="selection" width="46" />
            <el-table-column prop="cardId" label="ID" width="80" />
            <el-table-column prop="subjectName" label="科目" width="120" />
            <el-table-column prop="frontContent" label="题目" show-overflow-tooltip />
            <el-table-column prop="failStreak" label="连续失败" width="100" />
            <el-table-column prop="lastStudyTime" label="上次学习" width="170" />
            <el-table-column label="操作" width="160" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="dismiss(row)">已掌握·移出</el-button>
                <el-button link type="primary" @click="openDeckPicker(row.cardId)">加卡组</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination
            v-model:current-page="wrongQuery.pageNum"
            :page-size="wrongQuery.pageSize"
            :total="wrongTotal"
            layout="total, prev, pager, next"
            @current-change="loadWrong"
          />
        </el-tab-pane>

        <!-- 我的卡组 -->
        <el-tab-pane label="我的卡组" name="deck">
          <div class="toolbar">
            <el-button type="primary" @click="createDialogVisible = true">新建卡组</el-button>
            <el-input v-model="shareCode" placeholder="输入他人分享码预览/克隆" style="width: 260px" />
            <el-button @click="handleSharePreview">预览</el-button>
            <el-button type="primary" @click="handleClone">克隆</el-button>
          </div>
          <div class="deck-grid">
            <el-card v-for="deck in decks" :key="deck.deckId" class="deck-card" shadow="hover">
              <template #header>
                <div class="deck-head">
                  <span>{{ deck.deckName }}</span>
                  <el-tag v-if="deck.isPublic === 1" size="small" type="success">公开</el-tag>
                </div>
              </template>
              <div class="deck-desc">{{ deck.description || '暂无简介' }}</div>
              <div class="deck-stats">
                卡片 {{ deck.cardCount }} 张 · 已掌握 {{ deck.masteredCount }} 张
              </div>
              <div v-if="deck.shareCode" class="deck-share">分享码 {{ deck.shareCode }}</div>
              <div class="deck-actions">
                <el-button link type="primary" @click="openDeckCards(deck)">查看卡片</el-button>
                <el-button link type="success" @click="handleExportDeck(deck, 'MARKDOWN')">导出MD</el-button>
                <el-button link type="warning" @click="handleExportDeck(deck, 'ANKI_TSV')">导出Anki</el-button>
                <el-button link type="danger" @click="handleDeleteDeck(deck)">删除</el-button>
              </div>
            </el-card>
          </div>
        </el-tab-pane>

        <!-- 收藏夹 -->
        <el-tab-pane label="我的收藏" name="favorite">
          <div class="batch-bar">
            <el-button @click="handleExportFavorites">导出收藏 Markdown</el-button>
            <el-button type="primary" plain @click="handlePackFavoritesToDeck">打包为专项卡组</el-button>
          </div>
          <el-table :data="favorites" v-loading="loading" border>
            <el-table-column prop="cardId" label="ID" width="80" />
            <el-table-column prop="subjectName" label="科目" width="120" />
            <el-table-column prop="frontContent" label="题目" show-overflow-tooltip />
            <el-table-column prop="remark" label="备注" width="160" />
            <el-table-column prop="favoriteTime" label="收藏时间" width="170" />
            <el-table-column label="操作" width="120" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openRemarkDialog(row)">编辑备注</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- 新建卡组 -->
    <el-dialog v-model="createDialogVisible" title="新建卡组" width="460px">
      <el-form :model="deckForm" label-width="90px">
        <el-form-item label="名称"><el-input v-model="deckForm.deckName" maxlength="64" /></el-form-item>
        <el-form-item label="简介"><el-input v-model="deckForm.description" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="公开分享">
          <el-switch v-model="deckForm.isPublic" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleCreateDeck">创建</el-button>
      </template>
    </el-dialog>

    <!-- 加入卡组 -->
    <el-dialog v-model="pickerVisible" title="加入卡组" width="420px">
      <el-select v-model="targetDeckId" placeholder="请选择卡组" style="width: 100%">
        <el-option v-for="deck in decks" :key="deck.deckId" :label="deck.deckName" :value="deck.deckId" />
      </el-select>
      <template #footer>
        <el-button @click="pickerVisible = false">取消</el-button>
        <el-button type="primary" @click="handleAddToDeck">确定</el-button>
      </template>
    </el-dialog>

    <!-- 卡组卡片 -->
    <el-dialog v-model="cardsVisible" title="卡组内卡片" width="720px">
      <el-table :data="deckCards" border max-height="420">
        <el-table-column prop="cardId" label="ID" width="80" />
        <el-table-column prop="subjectName" label="科目" width="120" />
        <el-table-column prop="frontContent" label="正面" show-overflow-tooltip />
        <el-table-column prop="status" label="状态" width="90" />
      </el-table>
    </el-dialog>

    <!-- 分享预览 -->
    <el-dialog v-model="shareVisible" title="分享卡组预览" width="640px">
      <div v-if="sharePreview">
        <h3>{{ sharePreview.deckName }}</h3>
        <p class="share-desc">{{ sharePreview.description || '暂无简介' }}</p>
        <p>共 {{ sharePreview.cardCount }} 张 · 被克隆 {{ sharePreview.cloneCount }} 次</p>
        <el-table :data="sharePreview.sampleCards" border size="small" max-height="320">
          <el-table-column prop="cardId" label="ID" width="80" />
          <el-table-column prop="frontContent" label="正面" show-overflow-tooltip />
        </el-table>
      </div>
    </el-dialog>

    <!-- 收藏备注 -->
    <el-dialog v-model="remarkVisible" title="编辑收藏备注" width="440px">
      <el-input
        v-model="remarkForm.remark"
        type="textarea"
        :rows="3"
        maxlength="200"
        show-word-limit
        placeholder="写下一句话记忆锚点（最多 200 字）"
      />
      <template #footer>
        <el-button @click="remarkVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSaveRemark">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref, onMounted, onUnmounted } from 'vue'
import { ArrowLeft } from '@element-plus/icons-vue'
import OcrQuickDraftDialog from '@/components/OcrQuickDraftDialog.vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getSubjectList } from '@/api/content'
import {
  getWrongBookSummary, getWrongBookList, getWrongWeeklyDigest, dismissWrongCard,
  batchDismissWrongCards, exportWrongBook, exportFavorites, updateFavoriteRemark,
  getDeckList, createDeck, createDeckFromWrongBook, createDeckFromFavorites, deleteDeck, getDeckCards, addDeckCards,
  previewDeckShare, cloneDeck, getFavoriteList
} from '@/api/deepStudy'
import { downloadUserDeckExport } from '@/api/contentPipeline'
import { downloadTextFile } from '@/utils/commonHelpers'
import type {
  WrongBookSummaryVO, WrongCardVO, WrongWeeklyDigestVO, UserDeckVO, DeckCardVO, DeckShareVO, FavoriteCardVO
} from '@/api/deepStudy'

const activeTab = ref('wrong')
const ocrDialogVisible = ref(false)
const subjects = ref<any[]>([])
const summary = ref<WrongBookSummaryVO>({ totalCount: 0, todayDismissed: 0, subjectCounts: [] })
const digest = ref<WrongWeeklyDigestVO | null>(null)
const wrongCards = ref<WrongCardVO[]>([])
const wrongTotal = ref(0)
const wrongQuery = reactive({
  subjectId: undefined as number | undefined,
  sortBy: 'failStreak' as 'failStreak' | 'recent',
  pageNum: 1,
  pageSize: 20
})
const decks = ref<UserDeckVO[]>([])
const favorites = ref<FavoriteCardVO[]>([])
const loading = ref(false)
const createDialogVisible = ref(false)
const deckForm = reactive({ deckName: '', description: '', isPublic: 0 })
const pickerVisible = ref(false)
const pendingCardId = ref<number | null>(null)
const targetDeckId = ref<number | undefined>(undefined)
const cardsVisible = ref(false)
const deckCards = ref<DeckCardVO[]>([])
const shareCode = ref('')
const shareVisible = ref(false)
const sharePreview = ref<DeckShareVO | null>(null)
const activeWrongRow = ref(-1)
const selectedWrongIds = ref<number[]>([])
const remarkVisible = ref(false)
const remarkForm = reactive({ remark: '' })
const editingFavoriteCardId = ref<number | null>(null)

const wrongRowClassName = ({ rowIndex }: { rowIndex: number }) => activeWrongRow.value === rowIndex ? 'active-wrong-row' : ''
const handleRowClick = (row: WrongCardVO) => {
  const idx = wrongCards.value.findIndex((c) => c.cardId === row.cardId)
  activeWrongRow.value = idx
}

const isTypingTarget = (target: EventTarget | null): boolean => {
  const el = target as HTMLElement | null
  if (!el || !el.tagName) return false
  const tag = el.tagName.toUpperCase()
  return tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT' || el.isContentEditable
}

const handleKeydown = (e: KeyboardEvent) => {
  if (e.ctrlKey || e.metaKey || e.altKey || isTypingTarget(e.target)) return
  const key = e.key.toLowerCase()
  if (key === 'escape') {
    if (ocrDialogVisible.value) ocrDialogVisible.value = false
    else if (createDialogVisible.value) createDialogVisible.value = false
    else if (pickerVisible.value) pickerVisible.value = false
    else if (cardsVisible.value) cardsVisible.value = false
    else if (shareVisible.value) shareVisible.value = false
    return
  }
  if (activeTab.value !== 'wrong' || wrongCards.value.length === 0) return
  if (key === 'j') {
    activeWrongRow.value = Math.min(wrongCards.value.length - 1, activeWrongRow.value + 1)
    e.preventDefault()
  } else if (key === 'k') {
    activeWrongRow.value = Math.max(0, activeWrongRow.value - 1)
    e.preventDefault()
  }
}

onMounted(() => window.addEventListener('keydown', handleKeydown))
onUnmounted(() => window.removeEventListener('keydown', handleKeydown))

const loadDigest = async () => {
  try {
    const res = await getWrongWeeklyDigest()
    digest.value = res.data
  } catch {
    digest.value = null
  }
}

const loadWrong = async () => {
  loading.value = true
  try {
    const [summaryRes, listRes] = await Promise.all([
      getWrongBookSummary(),
      getWrongBookList(wrongQuery)
    ])
    summary.value = summaryRes.data
    wrongCards.value = listRes.data?.records || []
    wrongTotal.value = listRes.data?.total || 0
    loadDigest()
  } finally {
    loading.value = false
  }
}

const loadDecks = async () => {
  try {
    const res = await getDeckList()
    decks.value = res.data || []
  } catch {
    decks.value = []
  }
}

const loadFavorites = async () => {
  loading.value = true
  try {
    const res = await getFavoriteList({ pageSize: 100 })
    favorites.value = res.data?.records || []
  } finally {
    loading.value = false
  }
}

const handleTabChange = (name: string) => {
  if (name === 'wrong') loadWrong()
  if (name === 'deck') loadDecks()
  if (name === 'favorite') loadFavorites()
}

const dismiss = async (row: WrongCardVO) => {
  await dismissWrongCard(row.cardId)
  ElMessage.success('已标记为掌握并移出错题本')
  loadWrong()
}

const handleSelectionChange = (rows: WrongCardVO[]) => {
  selectedWrongIds.value = rows.map((r) => r.cardId)
}

const handleBatchDismiss = async () => {
  const ids = selectedWrongIds.value
  if (ids.length === 0) return
  if (ids.length > 100) {
    ElMessage.warning('单次最多批量移出 100 张错题')
    return
  }
  if (!(await ElMessageBox.confirm(`确定将选中的 ${ids.length} 张错题标记为已掌握并移出错题本？`, '提示', { type: 'warning' }).catch(() => false))) return
  const res = await batchDismissWrongCards(ids)
  ElMessage.success(`已移出 ${res.data} 张错题`)
  selectedWrongIds.value = []
  activeWrongRow.value = -1
  loadWrong()
}

const handleExportWrongBook = async () => {
  const res = await exportWrongBook(wrongQuery.subjectId)
  downloadTextFile(res.data.content, res.data.fileName, res.data.mimeType || 'text/markdown;charset=utf-8')
  ElMessage.success(`已导出 ${res.data.cardCount} 张错题 Markdown`)
}

const handleExportFavorites = async () => {
  const res = await exportFavorites()
  downloadTextFile(res.data.content, res.data.fileName, res.data.mimeType || 'text/markdown;charset=utf-8')
  ElMessage.success(`已导出 ${res.data.cardCount} 张收藏 Markdown`)
}

const handlePackWrongToDeck = async () => {
  const { value } = await ElMessageBox.prompt('请输入新卡组名称（默认将当前筛选条件下的错题打包为私密卡组）', '打包错题为专项卡组', {
    inputValue: '错题专项复习卡组',
    confirmButtonText: '创建',
    cancelButtonText: '取消'
  }).catch(() => ({ value: '' }))
  if (!value || !value.trim()) return
  const res = await createDeckFromWrongBook({
    subjectId: wrongQuery.subjectId,
    deckName: value.trim()
  })
  ElMessage.success(`已创建卡组「${res.data.deckName}」（共 ${res.data.cardCount} 张）`)
  loadDecks()
}

const handlePackFavoritesToDeck = async () => {
  const { value } = await ElMessageBox.prompt('请输入新卡组名称（默认将当前收藏卡片打包为私密卡组）', '打包收藏为专项卡组', {
    inputValue: '收藏专项卡组',
    confirmButtonText: '创建',
    cancelButtonText: '取消'
  }).catch(() => ({ value: '' }))
  if (!value || !value.trim()) return
  const res = await createDeckFromFavorites({ deckName: value.trim() })
  ElMessage.success(`已创建卡组「${res.data.deckName}」（共 ${res.data.cardCount} 张）`)
  loadDecks()
}

const openRemarkDialog = (row: FavoriteCardVO) => {
  editingFavoriteCardId.value = row.cardId
  remarkForm.remark = row.remark || ''
  remarkVisible.value = true
}

const handleSaveRemark = async () => {
  if (editingFavoriteCardId.value == null) return
  if (remarkForm.remark.length > 200) {
    ElMessage.warning('收藏备注不能超过 200 字')
    return
  }
  await updateFavoriteRemark(editingFavoriteCardId.value, remarkForm.remark.trim())
  ElMessage.success('备注已更新')
  remarkVisible.value = false
  loadFavorites()
}

const handleCreateDeck = async () => {
  if (!deckForm.deckName) {
    ElMessage.warning('请输入卡组名称')
    return
  }
  await createDeck({ ...deckForm })
  ElMessage.success('卡组已创建')
  createDialogVisible.value = false
  deckForm.deckName = ''
  deckForm.description = ''
  loadDecks()
}

const handleDeleteDeck = async (deck: UserDeckVO) => {
  if (!(await ElMessageBox.confirm(`确定删除「${deck.deckName}」？`, '提示', { type: 'warning' }).catch(() => false))) return
  await deleteDeck(deck.deckId)
  ElMessage.success('已删除')
  loadDecks()
}

const handleExportDeck = async (deck: UserDeckVO, format: 'MARKDOWN' | 'ANKI_TSV' | 'JSON') => {
  await downloadUserDeckExport(deck.deckId, format)
  ElMessage.success('卡组导出已开始下载')
}

const openDeckPicker = (cardId: number) => {
  pendingCardId.value = cardId
  targetDeckId.value = decks.value.length > 0 ? decks.value[0].deckId : undefined
  pickerVisible.value = true
}

const handleAddToDeck = async () => {
  if (!targetDeckId.value || pendingCardId.value == null) return
  const count = await addDeckCards(targetDeckId.value, [pendingCardId.value])
  ElMessage.success(`已加入 ${count.data} 张卡片`)
  pickerVisible.value = false
  loadDecks()
}

const openDeckCards = async (deck: UserDeckVO) => {
  const res = await getDeckCards(deck.deckId)
  deckCards.value = res.data || []
  cardsVisible.value = true
}

const handleSharePreview = async () => {
  if (!shareCode.value) return
  const res = await previewDeckShare(shareCode.value.trim())
  sharePreview.value = res.data
  shareVisible.value = true
}

const handleClone = async () => {
  if (!shareCode.value) return
  await cloneDeck(shareCode.value.trim())
  ElMessage.success('已克隆到我的卡组')
  loadDecks()
}

onMounted(async () => {
  try {
    const res = await getSubjectList()
    subjects.value = res.data || []
  } catch {
    subjects.value = []
  }
  loadWrong()
  loadDecks()
})
</script>

<style scoped lang="scss">
.wrongbook-page { min-height: 100vh; background: #f5f7fb; }
.page-nav {
  max-width: 1100px; margin: 0 auto; padding: 20px 24px;
  display: flex; align-items: center; gap: 18px;
  h1 { flex: 1; margin: 0; font-size: 20px; color: #1a1a2e; }
}
.page-body { max-width: 1100px; margin: 0 auto; padding: 0 24px 48px; }
.summary-row { display: flex; align-items: center; gap: 48px; padding: 16px 20px; background: #fff; border-radius: 14px; margin-bottom: 16px; }
.subject-chips { display: flex; gap: 8px; flex-wrap: wrap; }
.filter-row, .toolbar { display: flex; gap: 10px; align-items: center; margin-bottom: 16px; }
.batch-bar { display: flex; gap: 10px; align-items: center; margin-bottom: 16px; }
.deck-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); gap: 14px; }
.deck-head { display: flex; justify-content: space-between; align-items: center; }
.deck-desc { font-size: 13px; color: #606266; min-height: 36px; }
.deck-stats { font-size: 12px; color: #909399; margin-top: 8px; }
.deck-share { font-size: 12px; color: #4f63f0; margin-top: 6px; }
.deck-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 10px; }
.share-desc { color: #606266; }
.digest-card { margin-bottom: 16px; }
.digest-head { display: flex; justify-content: space-between; align-items: center; font-weight: 600; }
.digest-metrics { display: flex; gap: 42px; padding: 4px 0 12px; }
.digest-advice { font-size: 13px; color: #606266; margin: 0 0 14px; }
.digest-subtitle { font-size: 13px; font-weight: 600; margin-bottom: 8px; }
.digest-share-row { display: flex; align-items: center; font-size: 12px; margin-bottom: 6px; }
.digest-share-num { min-width: 96px; text-align: right; color: #606266; }
.digest-empty { font-size: 12px; color: #909399; padding: 12px 0; }
:deep(.active-wrong-row) { background: var(--el-fill-color-light); cursor: pointer; }
</style>
