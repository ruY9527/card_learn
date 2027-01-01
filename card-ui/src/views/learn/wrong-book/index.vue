<template>
  <div class="wrongbook-page">
    <header class="page-nav">
      <div class="nav-inner">
        <div class="nav-left">
          <el-button text :icon="ArrowLeft" @click="$router.push('/learn')">返回</el-button>
          <h1>错题本与我的卡组</h1>
        </div>
        <el-button type="primary" round :icon="Plus" @click="ocrDialogVisible = true">快速拍题 / 文本制卡</el-button>
      </div>
    </header>

    <OcrQuickDraftDialog v-model="ocrDialogVisible" @saved="loadWrong" />

    <div class="page-body">
      <section class="wrongbook-main-card">
        <el-tabs v-model="activeTab" @tab-change="handleTabChange">
          <el-tab-pane label="自动错题本" name="wrong">
            <WrongWeeklyDigestCard :digest="digest" @refresh="loadDigest" />

            <!-- 合并后的简洁统计 + 筛选 + 批量操作条 -->
            <div class="toolbar-panel">
              <div class="toolbar-left">
                <div class="mini-kpi">
                  <span class="mini-lbl">当前错题</span>
                  <strong class="mini-num danger">{{ summary.totalCount }}</strong>
                </div>
                <div class="mini-kpi">
                  <span class="mini-lbl">今日已消灭</span>
                  <strong class="mini-num success">{{ summary.todayDismissed }}</strong>
                </div>
                <el-select v-model="wrongQuery.subjectId" placeholder="全部科目" clearable class="toolbar-select" @change="loadWrong">
                  <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
                </el-select>
                <el-select v-model="wrongQuery.sortBy" class="toolbar-select" @change="loadWrong">
                  <el-option label="连续失败优先" value="failStreak" />
                  <el-option label="最近学习优先" value="recent" />
                </el-select>
              </div>
              <div class="toolbar-right">
                <el-button type="danger" plain size="small" :disabled="selectedWrongIds.length === 0" @click="handleBatchDismiss">
                  批量移出（{{ selectedWrongIds.length }}）
                </el-button>
                <el-button size="small" :disabled="wrongTotal === 0" @click="handleExportWrongBook">导出 Markdown</el-button>
                <el-button size="small" :disabled="wrongTotal === 0" @click="goPrint('wrong')">A4 打印讲义</el-button>
                <el-button type="primary" plain size="small" :disabled="wrongTotal === 0" @click="handlePackWrongToDeck">打包为专项卡组</el-button>
              </div>
            </div>

            <div v-if="summary.subjectCounts && summary.subjectCounts.length > 0" class="subject-chips">
              <el-tag v-for="item in summary.subjectCounts" :key="item.subjectId" size="small" type="warning" effect="light" round>
                {{ item.subjectName }} {{ item.count }}
              </el-tag>
            </div>

            <el-table
              :data="wrongCards"
              v-loading="loading"
              border
              stripe
              class="wb-table"
              :row-class-name="wrongRowClassName"
              @row-click="handleRowClick"
              @selection-change="handleSelectionChange"
            >
              <el-table-column type="selection" width="46" align="center" />
              <el-table-column prop="cardId" label="ID" width="76" align="center" />
              <el-table-column prop="subjectName" label="科目" width="136" align="center" show-overflow-tooltip>
                <template #default="{ row }">
                  <el-tag size="small" effect="light" round>{{ row.subjectName || '未分类' }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="frontContent" label="题目" min-width="280" show-overflow-tooltip />
              <el-table-column prop="failStreak" label="连续失败" width="104" align="center">
                <template #default="{ row }">
                  <el-tag size="small" type="danger" effect="light" round>{{ row.failStreak }} 次</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="lastStudyTime" label="上次学习" width="170" align="center" />
              <el-table-column label="操作" width="210" align="center" fixed="right">
                <template #default="{ row, $index }">
                  <el-button link type="primary" @click.stop="openPreview('wrong', $index)">速览</el-button>
                  <el-button link type="success" @click.stop="dismiss(row)">移出</el-button>
                  <el-button link type="primary" @click.stop="openDeckPicker(row.cardId)">加卡组</el-button>
                </template>
              </el-table-column>
            </el-table>

            <div class="pagination-row">
              <span class="kb-hint">提示：按 <kbd>J</kbd>/<kbd>K</kbd> 上下选择，<kbd>Enter</kbd> 快速预览</span>
              <el-pagination
                v-model:current-page="wrongQuery.pageNum"
                :page-size="wrongQuery.pageSize"
                :total="wrongTotal"
                layout="total, prev, pager, next"
                @current-change="loadWrong"
              />
            </div>
          </el-tab-pane>

          <el-tab-pane name="wrong-questions">
            <template #label>
              <span>错题真题</span>
              <el-badge v-if="wrongQuestionCount > 0" :value="wrongQuestionCount" type="danger" style="margin-left: 6px" />
            </template>
            <WrongQuestionTabPanel
              :subjects="subjects"
              @total-change="wrongQuestionCount = $event"
            />
          </el-tab-pane>

          <el-tab-pane label="我的卡组" name="deck">
            <DeckTabPanel
              v-model:share-code="shareCode"
              :decks="decks"
              @create="openCreateDeck"
              @edit="openEditDeck"
              @merge="openMergeDeck"
              @prune="handlePruneMastered"
              @preview="handleSharePreview"
              @clone="handleClone"
              @open-cards="openDeckCards"
              @export="handleExportDeck"
              @delete="handleDeleteDeck"
              @imported="loadDecks"
            />
          </el-tab-pane>

          <el-tab-pane label="我的收藏" name="favorite">
            <div class="toolbar-panel">
              <div class="toolbar-left">
                <span class="mini-lbl">共收藏 <strong>{{ favorites.length }}</strong> 张卡片</span>
              </div>
              <div class="toolbar-right">
                <el-button size="small" :disabled="favorites.length === 0" @click="handleExportFavorites">导出 Markdown</el-button>
                <el-button size="small" :disabled="favorites.length === 0" @click="goPrint('favorite')">A4 打印讲义</el-button>
                <el-button size="small" :disabled="favorites.length === 0" @click="$router.push({ path: '/learn/quiz', query: { mode: 'DECK', deckId: '-1' } })">收藏快测</el-button>
                <el-button type="primary" plain size="small" :disabled="favorites.length === 0" @click="handlePackFavoritesToDeck">打包为专项卡组</el-button>
              </div>
            </div>
            <el-table :data="favorites" v-loading="loading" border stripe class="wb-table">
              <el-table-column prop="cardId" label="ID" width="76" align="center" />
              <el-table-column prop="subjectName" label="科目" width="136" align="center" show-overflow-tooltip>
                <template #default="{ row }">
                  <el-tag size="small" effect="light" round>{{ row.subjectName || '未分类' }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="frontContent" label="题目" min-width="260" show-overflow-tooltip />
              <el-table-column prop="remark" label="备注" width="180" show-overflow-tooltip />
              <el-table-column prop="favoriteTime" label="收藏时间" width="170" align="center" />
              <el-table-column label="操作" width="160" align="center" fixed="right">
                <template #default="{ row, $index }">
                  <el-button link type="primary" @click="openPreview('favorite', $index)">速览</el-button>
                  <el-button link type="primary" @click="openRemarkDialog(row)">编辑备注</el-button>
                </template>
              </el-table-column>
            </el-table>

            <FavoriteQuestionSection />
          </el-tab-pane>
        </el-tabs>
      </section>
    </div>

    <el-dialog v-model="createDialogVisible" :title="editingDeckId ? '编辑卡组' : '新建卡组'" width="460px">
      <el-form :model="deckForm" label-width="90px">
        <el-form-item label="名称"><el-input v-model="deckForm.deckName" maxlength="64" /></el-form-item>
        <el-form-item label="简介"><el-input v-model="deckForm.description" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="公开分享">
          <el-switch v-model="deckForm.isPublic" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSaveDeck">{{ editingDeckId ? '保存' : '创建' }}</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="mergeVisible" title="合并卡组" width="440px">
      <p style="margin: 0 0 12px; color: #606266">将「{{ mergeSourceDeck?.deckName }}」的卡片去重合并入：</p>
      <el-select v-model="mergeTargetDeckId" placeholder="请选择目标卡组" style="width: 100%">
        <el-option v-for="d in mergeTargets" :key="d.deckId" :label="`${d.deckName}（${d.cardCount} 张）`" :value="d.deckId" />
      </el-select>
      <template #footer>
        <el-button @click="mergeVisible = false">取消</el-button>
        <el-button type="primary" :disabled="!mergeTargetDeckId" @click="handleConfirmMerge">确认合并</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="pickerVisible" title="加入卡组" width="420px">
      <el-select v-model="targetDeckId" placeholder="请选择卡组" style="width: 100%">
        <el-option v-for="deck in decks" :key="deck.deckId" :label="deck.deckName" :value="deck.deckId" />
      </el-select>
      <template #footer>
        <el-button @click="pickerVisible = false">取消</el-button>
        <el-button type="primary" @click="handleAddToDeck">确定</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="cardsVisible" :title="`卡组内卡片（${activeDeckName}）`" width="760px">
      <div class="batch-bar" v-if="deckCards.length > 0">
        <el-button type="danger" plain size="small" :disabled="selectedDeckCardIds.length === 0" @click="handleRemoveDeckCards">
          移出所选（{{ selectedDeckCardIds.length }}）
        </el-button>
      </div>
      <el-table :data="deckCards" border max-height="420" @selection-change="(rows: DeckCardVO[]) => selectedDeckCardIds = rows.map(r => r.cardId)">
        <el-table-column type="selection" width="46" />
        <el-table-column prop="cardId" label="ID" width="80" />
        <el-table-column prop="subjectName" label="科目" width="120" />
        <el-table-column prop="frontContent" label="正面" show-overflow-tooltip />
        <el-table-column prop="status" label="状态" width="90" />
      </el-table>
    </el-dialog>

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

    <el-dialog v-model="remarkVisible" title="编辑收藏备注" width="440px">
      <el-input v-model="remarkForm.remark" type="textarea" :rows="3" maxlength="200" show-word-limit placeholder="写下一句话记忆锚点（最多 200 字）" />
      <template #footer>
        <el-button @click="remarkVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSaveRemark">保存</el-button>
      </template>
    </el-dialog>

    <CardQuickPreviewDrawer
      v-model:visible="previewVisible"
      :mode="previewMode"
      :items="previewMode === 'wrong' ? wrongCards : favorites"
      :index="previewIndex"
      @navigate="(i: number) => previewIndex = i"
      @dismiss="handlePreviewDismiss"
      @edit-remark="(item: any) => openRemarkDialog(item)"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowLeft, Plus } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import OcrQuickDraftDialog from '@/components/OcrQuickDraftDialog.vue'
import WrongWeeklyDigestCard from './components/WrongWeeklyDigestCard.vue'
import DeckTabPanel from './components/DeckTabPanel.vue'
import WrongQuestionTabPanel from './components/WrongQuestionTabPanel.vue'
import FavoriteQuestionSection from './components/FavoriteQuestionSection.vue'
import CardQuickPreviewDrawer from './components/CardQuickPreviewDrawer.vue'
import { getSubjectList } from '@/api/content'
import {
  getWrongBookSummary, getWrongBookList, getWrongWeeklyDigest, dismissWrongCard,
  batchDismissWrongCards, exportWrongBook, exportFavorites, updateFavoriteRemark,
  getDeckList, createDeck, updateDeck, createDeckFromWrongBook, createDeckFromFavorites,
  deleteDeck, getDeckCards, addDeckCards, removeDeckCards, mergeDecks, pruneMasteredFromDeck,
  previewDeckShare, cloneDeck, getFavoriteList
} from '@/api/deepStudy'
import { downloadUserDeckExport } from '@/api/contentPipeline'
import { downloadTextFile } from '@/utils/commonHelpers'
import type {
  WrongBookSummaryVO, WrongCardVO, WrongWeeklyDigestVO, UserDeckVO, DeckCardVO, DeckShareVO, FavoriteCardVO
} from '@/api/deepStudy'

const router = useRouter()
const activeTab = ref('wrong')
const ocrDialogVisible = ref(false)
const subjects = ref<any[]>([])
const summary = ref<WrongBookSummaryVO>({ totalCount: 0, todayDismissed: 0, subjectCounts: [] })
const digest = ref<WrongWeeklyDigestVO | null>(null)
const wrongCards = ref<WrongCardVO[]>([])
const wrongTotal = ref(0)
const wrongQuestionCount = ref(0)
const wrongQuery = reactive({ subjectId: undefined as number | undefined, sortBy: 'failStreak' as 'failStreak' | 'recent', pageNum: 1, pageSize: 20 })
const decks = ref<UserDeckVO[]>([])
const favorites = ref<FavoriteCardVO[]>([])
const loading = ref(false)
const createDialogVisible = ref(false)
const editingDeckId = ref<number | null>(null)
const deckForm = reactive({ deckName: '', description: '', isPublic: 0 })
const mergeVisible = ref(false)
const mergeSourceDeck = ref<UserDeckVO | null>(null)
const mergeTargetDeckId = ref<number | undefined>(undefined)
const mergeTargets = computed(() => decks.value.filter((d) => d.deckId !== mergeSourceDeck.value?.deckId))
const pickerVisible = ref(false)
const pendingCardId = ref<number | null>(null)
const targetDeckId = ref<number | undefined>(undefined)
const cardsVisible = ref(false)
const activeDeckId = ref<number | null>(null)
const activeDeckName = ref('')
const deckCards = ref<DeckCardVO[]>([])
const selectedDeckCardIds = ref<number[]>([])
const shareCode = ref('')
const shareVisible = ref(false)
const sharePreview = ref<DeckShareVO | null>(null)
const activeWrongRow = ref(-1)
const selectedWrongIds = ref<number[]>([])
const remarkVisible = ref(false)
const remarkForm = reactive({ remark: '' })
const editingFavoriteCardId = ref<number | null>(null)
const previewVisible = ref(false)
const previewMode = ref<'wrong' | 'favorite'>('wrong')
const previewIndex = ref(0)

const goPrint = (mode: 'wrong' | 'favorite') => {
  const query: Record<string, string> = { mode }
  if (mode === 'wrong' && wrongQuery.subjectId) query.subjectId = String(wrongQuery.subjectId)
  router.push({ path: '/learn/wrong-book/print', query })
}
const openPreview = (mode: 'wrong' | 'favorite', idx: number) => { previewMode.value = mode; previewIndex.value = idx; previewVisible.value = true }
const handlePreviewDismiss = async (item: any) => {
  await dismiss(item)
  if (wrongCards.value.length === 0) previewVisible.value = false
  else previewIndex.value = Math.min(previewIndex.value, wrongCards.value.length - 1)
}
const wrongRowClassName = ({ rowIndex }: { rowIndex: number }) => (activeWrongRow.value === rowIndex ? 'active-wrong-row' : '')
const handleRowClick = (row: WrongCardVO) => { activeWrongRow.value = wrongCards.value.findIndex((c) => c.cardId === row.cardId) }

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
    ocrDialogVisible.value = false; createDialogVisible.value = false; mergeVisible.value = false
    pickerVisible.value = false; cardsVisible.value = false; shareVisible.value = false
    remarkVisible.value = false; previewVisible.value = false
    return
  }
  if (activeTab.value !== 'wrong' || wrongCards.value.length === 0) return
  if (key === 'j') { activeWrongRow.value = Math.min(wrongCards.value.length - 1, activeWrongRow.value + 1); e.preventDefault() }
  else if (key === 'k') { activeWrongRow.value = Math.max(0, activeWrongRow.value - 1); e.preventDefault() }
  else if (key === 'enter' && activeWrongRow.value >= 0) { openPreview('wrong', activeWrongRow.value); e.preventDefault() }
}

const loadDigest = async () => { try { digest.value = (await getWrongWeeklyDigest()).data } catch { digest.value = null } }
const loadWrong = async () => {
  loading.value = true
  try {
    const [summaryRes, listRes] = await Promise.all([getWrongBookSummary(), getWrongBookList(wrongQuery)])
    summary.value = summaryRes.data; wrongCards.value = listRes.data?.records || []; wrongTotal.value = listRes.data?.total || 0
    loadDigest()
  } finally { loading.value = false }
}
const loadDecks = async () => { try { decks.value = (await getDeckList()).data || [] } catch { decks.value = [] } }
const loadFavorites = async () => {
  loading.value = true
  try { favorites.value = (await getFavoriteList({ pageSize: 100 })).data?.records || [] } finally { loading.value = false }
}
const handleTabChange = (name: string) => { if (name === 'wrong') loadWrong(); if (name === 'deck') loadDecks(); if (name === 'favorite') loadFavorites() }
const dismiss = async (row: WrongCardVO) => { await dismissWrongCard(row.cardId); ElMessage.success('已标记为掌握并移出错题本'); loadWrong() }
const handleSelectionChange = (rows: WrongCardVO[]) => { selectedWrongIds.value = rows.map((r) => r.cardId) }

const handleBatchDismiss = async () => {
  const ids = selectedWrongIds.value
  if (ids.length === 0) return
  if (ids.length > 100) { ElMessage.warning('单次最多批量移出 100 张错题'); return }
  if (!(await ElMessageBox.confirm(`确定将选中的 ${ids.length} 张错题标记为已掌握并移出错题本？`, '提示', { type: 'warning' }).catch(() => false))) return
  const res = await batchDismissWrongCards(ids)
  ElMessage.success(`已移出 ${res.data} 张错题`)
  selectedWrongIds.value = []; activeWrongRow.value = -1; loadWrong()
}
const handleExportWrongBook = async () => {
  if (wrongTotal.value === 0) {
    ElMessage.warning('当前没有可导出的错题')
    return
  }
  const res = await exportWrongBook(wrongQuery.subjectId)
  if (!res.data?.cardCount || !res.data?.content) {
    ElMessage.warning('当前没有可导出的错题')
    return
  }
  downloadTextFile(res.data.content, res.data.fileName, res.data.mimeType || 'text/markdown;charset=utf-8')
  ElMessage.success(`已导出 ${res.data.cardCount} 张错题 Markdown`)
}
const handleExportFavorites = async () => {
  if (favorites.value.length === 0) {
    ElMessage.warning('当前没有可导出的收藏卡片')
    return
  }
  const res = await exportFavorites()
  if (!res.data?.cardCount || !res.data?.content) {
    ElMessage.warning('当前没有可导出的收藏卡片')
    return
  }
  downloadTextFile(res.data.content, res.data.fileName, res.data.mimeType || 'text/markdown;charset=utf-8')
  ElMessage.success(`已导出 ${res.data.cardCount} 张收藏 Markdown`)
}
const handlePackWrongToDeck = async () => {
  if (wrongTotal.value === 0) {
    ElMessage.warning('当前没有可打包的错题')
    return
  }
  const { value } = await ElMessageBox.prompt('请输入新卡组名称', '打包错题为专项卡组', { inputValue: '错题专项复习卡组', confirmButtonText: '创建', cancelButtonText: '取消' }).catch(() => ({ value: '' }))
  if (!value || !value.trim()) return
  const res = await createDeckFromWrongBook({ subjectId: wrongQuery.subjectId, deckName: value.trim() })
  ElMessage.success(`已创建卡组「${res.data.deckName}」（共 ${res.data.cardCount} 张）`); loadDecks()
}
const handlePackFavoritesToDeck = async () => {
  if (favorites.value.length === 0) {
    ElMessage.warning('当前没有可打包的收藏卡片')
    return
  }
  const { value } = await ElMessageBox.prompt('请输入新卡组名称', '打包收藏为专项卡组', { inputValue: '收藏专项卡组', confirmButtonText: '创建', cancelButtonText: '取消' }).catch(() => ({ value: '' }))
  if (!value || !value.trim()) return
  const res = await createDeckFromFavorites({ deckName: value.trim() })
  ElMessage.success(`已创建卡组「${res.data.deckName}」（共 ${res.data.cardCount} 张）`); loadDecks()
}
const openRemarkDialog = (row: FavoriteCardVO) => { editingFavoriteCardId.value = row.cardId; remarkForm.remark = row.remark || ''; remarkVisible.value = true }
const handleSaveRemark = async () => {
  if (editingFavoriteCardId.value == null) return
  if (remarkForm.remark.length > 200) { ElMessage.warning('收藏备注不能超过 200 字'); return }
  await updateFavoriteRemark(editingFavoriteCardId.value, remarkForm.remark.trim())
  ElMessage.success('备注已更新'); remarkVisible.value = false; loadFavorites()
}
const openCreateDeck = () => { editingDeckId.value = null; deckForm.deckName = ''; deckForm.description = ''; deckForm.isPublic = 0; createDialogVisible.value = true }
const openEditDeck = (deck: UserDeckVO) => { editingDeckId.value = deck.deckId; deckForm.deckName = deck.deckName; deckForm.description = deck.description || ''; deckForm.isPublic = deck.isPublic || 0; createDialogVisible.value = true }
const handleSaveDeck = async () => {
  if (!deckForm.deckName.trim()) { ElMessage.warning('请输入卡组名称'); return }
  if (editingDeckId.value) { await updateDeck(editingDeckId.value, { ...deckForm }); ElMessage.success('卡组已更新') }
  else { await createDeck({ ...deckForm }); ElMessage.success('卡组已创建') }
  createDialogVisible.value = false; loadDecks()
}
const openMergeDeck = (deck: UserDeckVO) => { mergeSourceDeck.value = deck; mergeTargetDeckId.value = mergeTargets.value[0]?.deckId; mergeVisible.value = true }
const handleConfirmMerge = async () => {
  if (!mergeSourceDeck.value || !mergeTargetDeckId.value) return
  const res = await mergeDecks(mergeTargetDeckId.value, mergeSourceDeck.value.deckId)
  ElMessage.success(`合并完成，目标卡组当前共 ${res.data.cardCount} 张`)
  mergeVisible.value = false; loadDecks()
}
const handlePruneMastered = async (deck: UserDeckVO) => {
  if (!(await ElMessageBox.confirm(`确认移出「${deck.deckName}」中已掌握的卡片？仅移出关联，不会删除卡片或学习进度。`, '硬骨头瘦身', { type: 'warning' }).catch(() => false))) return
  const res = await pruneMasteredFromDeck(deck.deckId)
  ElMessage.success(`瘦身完成，当前保留 ${res.data.cardCount} 张未掌握卡片`)
  loadDecks()
}
const handleDeleteDeck = async (deck: UserDeckVO) => {
  if (!(await ElMessageBox.confirm(`确定删除「${deck.deckName}」？`, '提示', { type: 'warning' }).catch(() => false))) return
  await deleteDeck(deck.deckId); ElMessage.success('已删除'); loadDecks()
}
const handleExportDeck = async (deck: UserDeckVO, format: 'MARKDOWN' | 'ANKI_TSV' | 'JSON') => {
  await downloadUserDeckExport(deck.deckId, format); ElMessage.success('卡组导出已开始下载')
}
const openDeckPicker = (cardId: number) => { pendingCardId.value = cardId; targetDeckId.value = decks.value[0]?.deckId; pickerVisible.value = true }
const handleAddToDeck = async () => {
  if (!targetDeckId.value || pendingCardId.value == null) return
  const count = await addDeckCards(targetDeckId.value, [pendingCardId.value])
  ElMessage.success(`已加入 ${count.data} 张卡片`); pickerVisible.value = false; loadDecks()
}
const openDeckCards = async (deck: UserDeckVO) => {
  activeDeckId.value = deck.deckId; activeDeckName.value = deck.deckName; selectedDeckCardIds.value = []
  deckCards.value = (await getDeckCards(deck.deckId)).data || []; cardsVisible.value = true
}
const handleRemoveDeckCards = async () => {
  if (!activeDeckId.value || selectedDeckCardIds.value.length === 0) return
  const removed = await removeDeckCards(activeDeckId.value, selectedDeckCardIds.value)
  ElMessage.success(`已移出 ${removed.data} 张卡片`)
  deckCards.value = (await getDeckCards(activeDeckId.value)).data || []
  selectedDeckCardIds.value = []; loadDecks()
}
const handleSharePreview = async () => { if (!shareCode.value) return; sharePreview.value = (await previewDeckShare(shareCode.value.trim())).data; shareVisible.value = true }
const handleClone = async () => { if (!shareCode.value) return; await cloneDeck(shareCode.value.trim()); ElMessage.success('已克隆到我的卡组'); loadDecks() }

onMounted(async () => {
  window.addEventListener('keydown', handleKeydown)
  try { subjects.value = (await getSubjectList()).data || [] } catch { subjects.value = [] }
  loadWrong(); loadDecks()
})
onUnmounted(() => window.removeEventListener('keydown', handleKeydown))
</script>

<style scoped lang="scss">
.wrongbook-page {
  min-height: 100vh;
  background: var(--el-bg-color-page, #f5f7fb);
}

.page-nav {
  position: sticky;
  top: 0;
  z-index: 40;
  background: var(--el-bg-color, #fff);
  border-bottom: 1px solid var(--el-border-color-lighter, #e8ebf5);
}

.nav-inner {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 0 28px;
  height: 64px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.nav-left {
  display: flex;
  align-items: center;
  gap: 12px;

  h1 {
    margin: 0;
    font-size: 19px;
    font-weight: 700;
    color: var(--el-text-color-primary, #1a1a2e);
  }
}

.page-body {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 20px 28px 56px;
}

.wrongbook-main-card {
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #e8ebf5);
  border-radius: 18px;
  padding: 14px 24px 24px;
  box-shadow: 0 6px 24px rgba(15, 23, 42, 0.04);
}

.toolbar-panel {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  padding: 12px 16px;
  margin-bottom: 14px;
  border-radius: 12px;
  background: var(--el-fill-color-lighter, #f7f8fc);
  border: 1px solid var(--el-border-color-extra-light, #edf0f7);
}

.toolbar-left,
.toolbar-right {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.toolbar-select {
  width: 155px;
}

.mini-kpi {
  display: inline-flex;
  align-items: baseline;
  gap: 6px;
  padding: 4px 12px;
  border-radius: 999px;
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #e5e7eb);

  .mini-lbl {
    font-size: 12px;
    color: var(--el-text-color-secondary, #6b7280);
  }

  .mini-num {
    font-size: 15px;
    font-weight: 800;
    font-variant-numeric: tabular-nums;

    &.danger { color: #ef4444; }
    &.success { color: #10b981; }
  }
}

.mini-lbl {
  font-size: 13px;
  color: var(--el-text-color-secondary, #6b7280);

  strong {
    color: var(--el-text-color-primary, #1f2937);
  }
}

.subject-chips {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}

.wb-table {
  width: 100%;
  border-radius: 8px;
  overflow: hidden;
}

.pagination-row {
  margin-top: 16px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.kb-hint {
  font-size: 12px;
  color: var(--el-text-color-secondary, #8c93a3);

  kbd {
    font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
    font-size: 11px;
    padding: 1px 5px;
    border-radius: 4px;
    border: 1px solid var(--el-border-color, #d1d5db);
    background: var(--el-fill-color-lighter, #f3f4f6);
    color: var(--el-text-color-primary, #374151);
  }
}

.batch-bar {
  display: flex;
  gap: 10px;
  align-items: center;
  margin-bottom: 14px;
  flex-wrap: wrap;
}

.share-desc {
  color: var(--el-text-color-regular, #606266);
}

:deep(.active-wrong-row) {
  background: var(--el-fill-color-light);
  cursor: pointer;
}

@media (max-width: 768px) {
  .nav-inner,
  .page-body {
    padding-left: 12px;
    padding-right: 12px;
  }

  .wrongbook-main-card {
    padding: 12px 14px 18px;
  }
}
</style>
