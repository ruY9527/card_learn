<template>
  <div class="card-page">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>知识点卡片管理</span>
          <div style="display: flex; gap: 8px">
            <el-button type="info" plain @click="stageGuideVisible = true">示范卡包引导</el-button>
            <el-button type="warning" @click="ocrDialogVisible = true">快速拍题 / 文本制卡</el-button>
            <el-button type="primary" @click="handleAdd">新增</el-button>
          </div>
        </div>
      </template>

      <CardFilterToolbar
        v-model:query-chapter-path="queryChapterPath"
        :query-params="queryParams"
        :subject-list="subjectList"
        :chapter-options="chapterCascaderOptions"
        @search="handleSearch"
      />

      <el-table :data="tableData" border stripe>
        <el-table-column prop="cardId" label="ID" width="80" />
        <el-table-column prop="subjectName" label="科目名称" width="120" />
        <el-table-column prop="frontContent" label="正面内容" show-overflow-tooltip />
        <el-table-column label="标签" width="150">
          <template #default="{ row }">
            <div class="tag-cell">
              <el-tag
                v-for="tag in row.tags"
                :key="tag.tagId"
                size="small"
                class="tag-item"
              >
                {{ tag.tagName }}
              </el-tag>
              <el-button type="primary" size="small" link @click="handleEditTags(row)">
                配置
              </el-button>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="题型" width="90">
          <template #default="{ row }">
            <el-tag :type="row.cardType === 'CLOZE' ? 'warning' : 'info'" size="small">
              {{ row.cardType === 'CLOZE' ? '挖空卡' : '问答卡' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="difficultyLevel" label="难度" width="80">
          <template #default="{ row }">
            <el-tag :type="getDifficultyType(row.difficultyLevel)">
              {{ row.difficultyLevel }}级
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="180" />
        <el-table-column label="操作" width="150">
          <template #default="{ row }">
            <el-button type="primary" size="small" @click="handleEdit(row)">编辑</el-button>
            <el-button type="danger" size="small" @click="handleDelete(row)">删除</el-button>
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
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, watch, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getCardPage,
  getCardById,
  getCardTags,
  createCard,
  updateCard,
  setCardTags,
  deleteCard,
  getSubjectList,
  getTagList
} from '@/api/content'
import type { Card, Subject, Tag } from '@/api/types'
import { getChapterTree } from '@/api/deepStudy'
import type { ChapterTreeVO } from '@/api/deepStudy'
import { flattenTree, getDifficultyTagType } from '@/utils/commonHelpers'
import OcrQuickDraftDialog from '@/components/OcrQuickDraftDialog.vue'
import CardFilterToolbar from './components/CardFilterToolbar.vue'
import type { CardQueryParams } from './components/CardFilterToolbar.vue'
import CardEditDialog from './components/CardEditDialog.vue'
import type { CardFormData } from './components/CardEditDialog.vue'
import CardTagDialog from './components/CardTagDialog.vue'
import StagePackGuideDialog from './components/StagePackGuideDialog.vue'

const stageGuideVisible = ref(false)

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
  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  .el-pagination {
    margin-top: 16px;
    justify-content: flex-end;
  }

  .tag-cell {
    display: flex;
    flex-wrap: wrap;
    gap: 4px;
    align-items: center;

    .tag-item {
      margin: 2px;
    }
  }
}
</style>
