<template>
  <div class="card-page">
    <el-card shadow="never" class="card-panel">
      <template #header>
        <div class="card-header">
          <div class="header-title-group">
            <span class="header-title">知识点卡片管理</span>
            <el-tag size="small" type="info" effect="plain" round>共 {{ total }} 张</el-tag>
          </div>
          <div class="header-actions">
            <el-button type="info" plain @click="stageGuideVisible = true">示范卡包引导</el-button>
            <el-button type="warning" plain @click="ocrDialogVisible = true">快速拍题 / 文本制卡</el-button>
            <el-button type="primary" :icon="Plus" @click="handleAdd">新增卡片</el-button>
          </div>
        </div>
      </template>

      <CardFilterToolbar
        v-model:query-chapter-path="queryChapterPath"
        :query-params="queryParams"
        :subject-list="subjectList"
        :chapter-options="chapterCascaderOptions"
        @search="handleSearch"
        @reset="handleReset"
      />

      <div v-if="selectedCardIds.length > 0" class="batch-bar">
        <span class="batch-info">已选中 <strong>{{ selectedCardIds.length }}</strong> 张卡片</span>
        <el-button size="small" type="primary" plain @click="openBatchDialog('SET_CHAPTER')">批量归类章节</el-button>
        <el-button size="small" type="warning" plain @click="openBatchDialog('SET_DIFFICULTY')">批量改难度</el-button>
        <el-button size="small" type="success" plain @click="openBatchDialog('ADD_TAGS')">批量追加标签</el-button>
        <el-button size="small" type="info" plain @click="openBatchDialog('REPLACE_TAGS')">批量覆盖标签</el-button>
        <el-button size="small" type="danger" plain @click="handleBatchDelete">批量删除</el-button>
      </div>

      <el-table :data="tableData" border stripe class="card-table" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="44" align="center" />
        <el-table-column prop="cardId" label="ID" width="76" align="center" />
        <el-table-column prop="subjectName" label="科目名称" width="136" align="center" show-overflow-tooltip>
          <template #default="{ row }">
            <el-tag size="small" effect="light" round class="subject-tag">
              {{ row.subjectName || '未分类' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="frontContent" label="正面内容 / 答案摘要" min-width="340">
          <template #default="{ row }">
            <el-popover
              placement="top-start"
              :width="440"
              trigger="hover"
              :show-after="300"
              :hide-after="120"
              popper-class="card-preview-popover"
              :disabled="!row.frontContent && !row.backContent"
            >
              <template #reference>
                <div class="content-cell">
                  <div class="front-text">{{ stripPreviewText(row.frontContent, 90) || '—' }}</div>
                  <div v-if="row.backContent" class="back-snippet">
                    {{ stripPreviewText(row.backContent, 110) }}
                  </div>
                </div>
              </template>
              <div class="card-popover-body">
                <div class="popover-section">
                  <span class="popover-label q">问</span>
                  <div class="popover-md" v-html="renderSafeMarkdown(row.frontContent)"></div>
                </div>
                <div v-if="row.backContent" class="popover-section answer">
                  <span class="popover-label a">答</span>
                  <div class="popover-md" v-html="renderSafeMarkdown(row.backContent)"></div>
                </div>
              </div>
            </el-popover>
          </template>
        </el-table-column>
        <el-table-column label="标签" width="240">
          <template #default="{ row }">
            <div class="tag-cell">
              <template v-if="row.tags && row.tags.length > 0">
                <el-tag
                  v-for="(tag, idx) in row.tags.slice(0, 3)"
                  :key="tag.tagId"
                  :type="getTagColor(idx)"
                  size="small"
                  effect="light"
                  round
                  class="tag-item"
                >
                  {{ tag.tagName }}
                </el-tag>
                <el-tooltip
                  v-if="row.tags.length > 3"
                  :content="row.tags.slice(3).map((t: Tag) => t.tagName).join('、')"
                  placement="top"
                >
                  <el-tag size="small" type="info" effect="plain" round class="tag-item">
                    +{{ row.tags.length - 3 }}
                  </el-tag>
                </el-tooltip>
              </template>
              <span v-else class="tag-empty">未打标签</span>
              <el-button
                type="primary"
                size="small"
                plain
                class="tag-config-btn"
                @click="handleEditTags(row)"
              >
                配置
              </el-button>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="题型" width="88" align="center">
          <template #default="{ row }">
            <el-tag :type="row.cardType === 'CLOZE' ? 'warning' : 'info'" size="small" effect="plain" round>
              {{ row.cardType === 'CLOZE' ? '挖空卡' : '问答卡' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="difficultyLevel" label="难度" width="76" align="center">
          <template #default="{ row }">
            <el-tag :type="getDifficultyType(row.difficultyLevel)" size="small" round>
              {{ row.difficultyLevel }}级
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="关联题目" width="106" align="center">
          <template #default="{ row }">
            <el-button
              size="small"
              :type="(cardQuestionCounts[row.cardId] || 0) > 0 ? 'primary' : 'info'"
              plain
              @click="router.push({ path: '/admin/question-bank', query: { cardId: String(row.cardId) } })"
            >
              {{ (cardQuestionCounts[row.cardId] || 0) > 0 ? `${cardQuestionCounts[row.cardId]} 题` : '去关联' }}
            </el-button>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="168" align="center" />
        <el-table-column label="操作" width="150" align="center" fixed="right">
          <template #default="{ row }">
            <div class="action-btns">
              <el-button type="primary" size="small" plain @click="handleEdit(row)">编辑</el-button>
              <el-button type="danger" size="small" plain @click="handleDelete(row)">删除</el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="queryParams.pageNum"
        v-model:page-size="queryParams.pageSize"
        :total="total"
        :page-sizes="[10, 20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        @size-change="fetchData"
        @current-change="fetchData"
      />
    </el-card>

    <CardEditDialog
      v-model:visible="dialogVisible"
      v-model:form-chapter-path="formChapterPath"
      :title="dialogTitle"
      :loading="loading"
      :form-data="formData"
      :subject-list="subjectList"
      :chapter-options="chapterCascaderOptions"
      :all-tag-list="allTagList"
      @submit="handleSubmit"
    />

    <CardTagDialog
      v-model:visible="tagDialogVisible"
      v-model:selected-tag-ids="selectedTagIds"
      :loading="tagLoading"
      :current-card="currentCard"
      :all-tag-list="allTagList"
      @save="handleSaveTags"
    />

    <StagePackGuideDialog v-model="stageGuideVisible" />

    <OcrQuickDraftDialog
      v-model="ocrDialogVisible"
      :subject-id="queryParams.subjectId"
      @saved="fetchData"
    />

    <!-- 批量治理弹窗 -->
    <el-dialog v-model="batchDialogVisible" :title="batchDialogTitle" width="460px">
      <el-form label-width="88px">
        <el-form-item v-if="batchAction === 'SET_CHAPTER'" label="目标章节">
          <el-cascader
            v-model="batchChapterPath"
            :options="chapterCascaderOptions"
            :props="{ checkStrictly: true, value: 'chapterId', label: 'chapterName', emitPath: true }"
            clearable
            placeholder="留空则移出章节（需先按科目筛选加载章节）"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item v-else-if="batchAction === 'SET_DIFFICULTY'" label="目标难度">
          <el-rate v-model="batchDifficulty" :max="5" show-text :texts="['1级', '2级', '3级', '4级', '5级']" />
        </el-form-item>
        <el-form-item v-else label="选择标签">
          <el-select v-model="batchTagIds" multiple filterable clearable placeholder="请选择标签" style="width: 100%">
            <el-option v-for="t in allTagList" :key="t.tagId" :label="t.tagName" :value="t.tagId!" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="batchDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="batchLoading" @click="submitBatchOperate">确认应用</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, watch, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { getAdminCardQuestionCounts } from '@/api/questionBank'
import {
  getCardPage,
  getCardById,
  getCardTags,
  createCard,
  updateCard,
  setCardTags,
  deleteCard,
  batchOperateCards,
  getSubjectList,
  getTagList
} from '@/api/content'
import type { Card, Subject, Tag } from '@/api/types'
import { getChapterTree } from '@/api/deepStudy'
import type { ChapterTreeVO } from '@/api/deepStudy'
import { flattenTree, getDifficultyTagType } from '@/utils/commonHelpers'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'
import OcrQuickDraftDialog from '@/components/OcrQuickDraftDialog.vue'
import CardFilterToolbar from './components/CardFilterToolbar.vue'
import type { CardQueryParams } from './components/CardFilterToolbar.vue'
import CardEditDialog from './components/CardEditDialog.vue'
import type { CardFormData } from './components/CardEditDialog.vue'
import CardTagDialog from './components/CardTagDialog.vue'
import StagePackGuideDialog from './components/StagePackGuideDialog.vue'

const router = useRouter()
const stageGuideVisible = ref(false)
const cardQuestionCounts = ref<Record<string, number>>({})
const selectedCardIds = ref<number[]>([])
const batchDialogVisible = ref(false)
const batchLoading = ref(false)
const batchAction = ref<'SET_CHAPTER' | 'SET_DIFFICULTY' | 'ADD_TAGS' | 'REPLACE_TAGS'>('SET_DIFFICULTY')
const batchChapterPath = ref<number[]>([])
const batchDifficulty = ref(3)
const batchTagIds = ref<number[]>([])
const batchDialogTitle = computed(() => {
  const map: Record<string, string> = {
    SET_CHAPTER: `批量归类章节（${selectedCardIds.value.length} 张）`,
    SET_DIFFICULTY: `批量修改难度（${selectedCardIds.value.length} 张）`,
    ADD_TAGS: `批量追加标签（${selectedCardIds.value.length} 张）`,
    REPLACE_TAGS: `批量覆盖标签（${selectedCardIds.value.length} 张）`
  }
  return map[batchAction.value] || '批量治理'
})

const handleSelectionChange = (rows: CardWithTags[]) => {
  selectedCardIds.value = rows.map((r) => r.cardId!).filter(Boolean)
}

const openBatchDialog = (action: 'SET_CHAPTER' | 'SET_DIFFICULTY' | 'ADD_TAGS' | 'REPLACE_TAGS') => {
  batchAction.value = action
  batchChapterPath.value = []
  batchDifficulty.value = 3
  batchTagIds.value = []
  batchDialogVisible.value = true
}

const submitBatchOperate = async () => {
  if (selectedCardIds.value.length === 0) return
  batchLoading.value = true
  try {
    const chapterId = batchChapterPath.value.length > 0
      ? batchChapterPath.value[batchChapterPath.value.length - 1]
      : null
    const res = await batchOperateCards({
      cardIds: selectedCardIds.value,
      action: batchAction.value,
      chapterId,
      difficultyLevel: batchDifficulty.value,
      tagIds: batchTagIds.value
    })
    ElMessage.success(`批量治理完成，已更新 ${res.data || selectedCardIds.value.length} 张卡片`)
    batchDialogVisible.value = false
    selectedCardIds.value = []
    fetchData()
  } finally {
    batchLoading.value = false
  }
}

const handleBatchDelete = async () => {
  if (selectedCardIds.value.length === 0) return
  await ElMessageBox.confirm(`确认批量删除选中的 ${selectedCardIds.value.length} 张卡片吗？`, '批量删除', {
    type: 'warning'
  })
  const res = await batchOperateCards({
    cardIds: selectedCardIds.value,
    action: 'DELETE'
  })
  ElMessage.success(`已删除 ${res.data || selectedCardIds.value.length} 张卡片`)
  selectedCardIds.value = []
  fetchData()
}

interface CardWithTags extends Card {
  tags: Tag[]
}

const loading = ref(false)
const ocrDialogVisible = ref(false)
const dialogVisible = ref(false)
const dialogTitle = ref('新增卡片')
const tableData = ref<CardWithTags[]>([])
const subjectList = ref<Subject[]>([])
const allTagList = ref<Tag[]>([])
const total = ref(0)

const tagDialogVisible = ref(false)
const tagLoading = ref(false)
const currentCard = ref<Card | null>(null)
const selectedTagIds = ref<number[]>([])

const queryParams = reactive<CardQueryParams>({
  subjectId: undefined,
  chapterId: undefined,
  frontContent: undefined,
  pageNum: 1,
  pageSize: 10
})

const queryChapterPath = ref<number[]>([])
const formChapterPath = ref<number[]>([])
const chapterTrees = ref<ChapterTreeVO[]>([])

const chapterCascaderOptions = computed(() => chapterTrees.value)
const getDifficultyType = getDifficultyTagType

const formData = reactive<CardFormData>({
  cardId: undefined,
  subjectId: undefined as unknown as number,
  chapterId: undefined,
  cardType: 'QA',
  frontContent: '',
  backContent: '',
  difficultyLevel: 1,
  tagIds: []
})

const loadChapters = async (subjectId?: number) => {
  chapterTrees.value = []
  if (!subjectId) return
  try {
    const res = await getChapterTree(subjectId)
    chapterTrees.value = res.data || []
  } catch {
    chapterTrees.value = []
  }
}

const handleSearch = () => {
  queryParams.pageNum = 1
  fetchData()
}

const handleReset = () => {
  queryParams.subjectId = undefined
  queryParams.chapterId = undefined
  queryParams.frontContent = undefined
  queryChapterPath.value = []
  queryParams.pageNum = 1
  fetchData()
}

const formatInlineLatex = (expr: string): string => {
  return expr
    .replace(/\\(?:l|c|v|d)?dots/g, '…')
    .replace(/\\times/g, '×')
    .replace(/\\div/g, '÷')
    .replace(/\\cdot/g, '·')
    .replace(/\\(?:leq|le)\b/g, '≤')
    .replace(/\\(?:geq|ge)\b/g, '≥')
    .replace(/\\(?:neq|ne)\b/g, '≠')
    .replace(/\\approx/g, '≈')
    .replace(/\\infty/g, '∞')
    .replace(/\\to\b|\\rightarrow/g, '→')
    .replace(/\\leftarrow/g, '←')
    .replace(/\\leftrightarrow/g, '↔')
    .replace(/\\in\b/g, '∈')
    .replace(/\\notin\b/g, '∉')
    .replace(/\\subseteq/g, '⊆')
    .replace(/\\subset/g, '⊂')
    .replace(/\\cup/g, '∪')
    .replace(/\\cap/g, '∩')
    .replace(/\\emptyset/g, '∅')
    .replace(/\\alpha/g, 'α')
    .replace(/\\beta/g, 'β')
    .replace(/\\gamma/g, 'γ')
    .replace(/\\delta/g, 'δ')
    .replace(/\\theta/g, 'θ')
    .replace(/\\lambda/g, 'λ')
    .replace(/\\pi/g, 'π')
    .replace(/\\sigma/g, 'σ')
    .replace(/\\omega/g, 'ω')
    .replace(/\\text\{([^{}]*)\}/g, '$1')
    .replace(/\\frac\{([^{}]*)\}\{([^{}]*)\}/g, '$1/$2')
    .replace(/\\[a-zA-Z]+/g, '')
    .replace(/[{}]/g, '')
    .replace(/_([a-zA-Z0-9])/g, '$1')
    .replace(/\s+/g, ' ')
    .trim()
}

const stripPreviewText = (raw?: string, maxLen = 100): string => {
  if (!raw) return ''
  const cleaned = raw
    .replace(/```[\s\S]*?```/g, ' [代码] ')
    .replace(/\$\$([\s\S]+?)\$\$/g, (_m, expr: string) => ` ${formatInlineLatex(expr)} `)
    .replace(/\$([^$\n]+?)\$/g, (_m, expr: string) => formatInlineLatex(expr))
    .replace(/[#>*_`~]+/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
  return cleaned.length > maxLen ? `${cleaned.slice(0, maxLen)}…` : cleaned
}

const getTagColor = (idx: number): '' | 'success' | 'warning' | 'info' => {
  const palette: Array<'' | 'success' | 'warning' | 'info'> = ['', 'success', 'warning']
  return palette[idx % palette.length]
}

const fetchData = async () => {
  try {
    queryParams.chapterId = queryChapterPath.value.length > 0
      ? queryChapterPath.value[queryChapterPath.value.length - 1] : undefined
    const res = await getCardPage(queryParams)
    const cards = res.data.records
    tableData.value = await Promise.all(
      cards.map(async (card) => {
        try {
          const tagRes = await getCardTags(card.cardId!)
          return { ...card, tags: tagRes.data || [] }
        } catch {
          return { ...card, tags: [] }
        }
      })
    )
    total.value = res.data.total
    const ids = cards.map((c) => c.cardId!).filter(Boolean)
    if (ids.length > 0) {
      try {
        const cntRes = await getAdminCardQuestionCounts(ids)
        cardQuestionCounts.value = cntRes.data || {}
      } catch {
        cardQuestionCounts.value = {}
      }
    } else {
      cardQuestionCounts.value = {}
    }
  } catch (error) {
    console.error(error)
  }
}

const fetchSubjectList = async () => {
  try {
    const res = await getSubjectList()
    subjectList.value = res.data
  } catch (error) {
    console.error(error)
  }
}

const fetchTagList = async () => {
  try {
    const res = await getTagList()
    allTagList.value = res.data
  } catch (error) {
    console.error(error)
  }
}

const handleAdd = () => {
  dialogTitle.value = '新增卡片'
  formData.cardId = undefined
  formData.subjectId = undefined as unknown as number
  formData.frontContent = ''
  formData.backContent = ''
  formData.cardType = 'QA'
  formData.chapterId = undefined
  formChapterPath.value = []
  formData.difficultyLevel = 1
  formData.tagIds = []
  dialogVisible.value = true
}

const handleEdit = async (row: Card) => {
  dialogTitle.value = '编辑卡片'
  try {
    const res = await getCardById(row.cardId!)
    formData.cardId = res.data.cardId
    formData.subjectId = res.data.subjectId
    formData.frontContent = res.data.frontContent
    formData.backContent = res.data.backContent
    formData.cardType = res.data.cardType || 'QA'
    formData.chapterId = res.data.chapterId
    formChapterPath.value = []
    if (res.data.chapterId) {
      const chain = flattenTree(chapterTrees.value).find((c) => c.chapterId === res.data.chapterId)
      if (chain) formChapterPath.value = [chain.chapterId]
    }
    formData.difficultyLevel = res.data.difficultyLevel || 1
    try {
      const tagRes = await getCardTags(row.cardId!)
      formData.tagIds = tagRes.data.map((tag: Tag) => tag.tagId!)
    } catch {
      formData.tagIds = []
    }
    dialogVisible.value = true
  } catch (error) {
    console.error(error)
  }
}

const handleEditTags = async (row: Card) => {
  currentCard.value = row
  try {
    const res = await getCardTags(row.cardId!)
    selectedTagIds.value = res.data.map((tag: Tag) => tag.tagId!)
  } catch {
    selectedTagIds.value = []
  }
  tagDialogVisible.value = true
}

const handleSaveTags = async () => {
  if (!currentCard.value?.cardId) return
  tagLoading.value = true
  try {
    await setCardTags(currentCard.value.cardId, selectedTagIds.value)
    ElMessage.success('标签配置成功')
    tagDialogVisible.value = false
    fetchData()
  } catch (error) {
    console.error(error)
  } finally {
    tagLoading.value = false
  }
}

const handleDelete = async (row: Card) => {
  if (!(await ElMessageBox.confirm('确定删除该卡片？', '提示', { type: 'warning' }).catch(() => false))) return
  try {
    await deleteCard(row.cardId!)
    ElMessage.success('删除成功')
    fetchData()
  } catch (error) {
    console.error(error)
  }
}

watch(() => queryParams.subjectId, (subjectId) => {
  queryChapterPath.value = []
  loadChapters(subjectId)
  fetchData()
})

watch(() => formData.subjectId, (subjectId) => {
  formChapterPath.value = []
  loadChapters(subjectId)
})

const handleSubmit = async () => {
  formData.chapterId = formChapterPath.value.length > 0
    ? formChapterPath.value[formChapterPath.value.length - 1] : undefined
  loading.value = true
  try {
    let cardId: number | undefined = formData.cardId
    if (formData.cardId) {
      await updateCard(formData)
      ElMessage.success('更新成功')
    } else {
      const res = await createCard(formData)
      cardId = res.data
      ElMessage.success('创建成功')
    }
    if (cardId) {
      await setCardTags(cardId, formData.tagIds)
    }
    dialogVisible.value = false
    fetchData()
  } catch (error) {
    console.error(error)
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  fetchData()
  fetchSubjectList()
  fetchTagList()
})
</script>

<style scoped lang="scss">
.card-page {
  .card-panel {
    border-radius: 12px;
    border: 1px solid var(--el-border-color-lighter);
  }

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    gap: 12px;

    .header-title-group {
      display: flex;
      align-items: center;
      gap: 10px;
    }

    .header-title {
      font-size: 16px;
      font-weight: 600;
      color: var(--el-text-color-primary);
    }

    .header-actions {
      display: flex;
      align-items: center;
      gap: 8px;
      flex-wrap: wrap;
    }
  }

  .card-table {
    width: 100%;
    border-radius: 8px;
    overflow: hidden;

    :deep(.el-table__cell) {
      padding: 12px 0;
    }
  }

  .subject-tag {
    max-width: 100%;
    white-space: nowrap;
  }

  .content-cell {
    display: flex;
    flex-direction: column;
    gap: 4px;
    line-height: 1.45;
    padding: 0 4px;

    .front-text {
      font-size: 14px;
      font-weight: 500;
      color: var(--el-text-color-primary);
      display: -webkit-box;
      -webkit-line-clamp: 1;
      -webkit-box-orient: vertical;
      overflow: hidden;
    }

    .back-snippet {
      font-size: 12px;
      color: var(--el-text-color-secondary);
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }
  }

  .tag-cell {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    align-items: center;
    padding: 0 4px;

    .tag-item {
      margin: 0;
    }

    .tag-empty {
      font-size: 12px;
      color: var(--el-text-color-placeholder);
      background: var(--el-fill-color-lighter);
      border: 1px dashed var(--el-border-color);
      border-radius: 10px;
      padding: 1px 8px;
    }

    .tag-config-btn {
      margin-left: auto;
      padding: 3px 10px;
      height: 24px;
      font-size: 12px;
      border-radius: 6px;
    }
  }

  .action-btns {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 8px;
  }

  .el-pagination {
    margin-top: 18px;
    justify-content: flex-end;
  }
}

.card-popover-body {
  max-height: 360px;
  overflow-y: auto;
  padding: 2px 4px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.popover-section {
  display: flex;
  align-items: flex-start;
  gap: 8px;

  &.answer {
    padding-top: 10px;
    border-top: 1px solid var(--el-border-color-lighter);
  }
}

.popover-label {
  flex-shrink: 0;
  width: 22px;
  height: 22px;
  border-radius: 6px;
  font-size: 12px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  margin-top: 1px;

  &.q {
    background: rgba(64, 158, 255, 0.14);
    color: var(--el-color-primary);
  }

  &.a {
    background: rgba(103, 194, 58, 0.14);
    color: var(--el-color-success);
  }
}

.popover-md {
  flex: 1;
  min-width: 0;
  font-size: 13px;
  line-height: 1.6;
  color: var(--el-text-color-primary);
  word-break: break-word;

  :deep(p) {
    margin: 0 0 6px;

    &:last-child {
      margin-bottom: 0;
    }
  }

  :deep(.katex-display) {
    margin: 6px 0;
    padding: 6px 8px;
    border-radius: 6px;
    background: var(--el-fill-color-lighter);
    overflow-x: auto;
  }

  :deep(ul),
  :deep(ol) {
    margin: 4px 0;
    padding-left: 18px;
  }

  :deep(pre) {
    margin: 6px 0;
    padding: 8px 10px;
    border-radius: 6px;
    background: var(--el-fill-color-light);
    overflow-x: auto;
    font-size: 12px;
  }

  :deep(code) {
    font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
    font-size: 12px;
  }
}

.batch-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding: 10px 14px;
  margin-bottom: 12px;
  border-radius: 10px;
  background: linear-gradient(90deg, #eff6ff, #f5f3ff);
  border: 1px solid #c7d2fe;

  .batch-info {
    font-size: 13px;
    color: #3730a3;
    margin-right: 6px;
  }
}
</style>
