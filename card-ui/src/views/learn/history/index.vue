<template>
  <div class="learn-subpage-shell">
    <LearnSubpageHeader title="学习历史与个人笔记">
      <template #actions>
        <el-button
          v-if="activeTab === 'notes'"
          plain
          :disabled="noteTotal === 0"
          :loading="exporting"
          @click="handleExportNotes"
        >
          导出 Markdown
        </el-button>
        <el-button type="primary" @click="reloadActive">刷新</el-button>
      </template>
    </LearnSubpageHeader>

    <div class="learn-subpage">
      <el-card shadow="never">
        <el-tabs v-model="activeTab" @tab-change="handleTabChange">
          <el-tab-pane label="学习历史记录" name="history">
            <el-table :data="historyList" v-loading="loading" border stripe>
              <el-table-column prop="cardId" label="卡片ID" width="90" align="center" />
              <el-table-column prop="frontContent" label="题目" min-width="260" show-overflow-tooltip />
              <el-table-column prop="subjectName" label="科目" width="130" />
              <el-table-column label="状态" width="100" align="center">
                <template #default="{ row }">
                  <el-tag :type="row.status === 2 ? 'success' : row.status === 1 ? 'warning' : 'danger'" size="small">
                    {{ row.status === 2 ? '掌握' : row.status === 1 ? '模糊' : '不熟' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="updateTime" label="学习时间" width="170" />
              <el-table-column label="操作" width="110" align="center">
                <template #default="{ row }">
                  <el-button link type="primary" size="small" @click="goStudyCard(row.cardId)">
                    去复习
                  </el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-tab-pane>

          <el-tab-pane name="notes">
            <template #label>
              <span>我的个人笔记</span>
              <el-tag v-if="noteTotal > 0" size="small" type="success" effect="light" round class="tab-count-tag">
                {{ noteTotal }}
              </el-tag>
            </template>

            <!-- 笔记筛选工具栏 -->
            <div class="note-filter-bar">
              <el-select
                v-model="noteQuery.subjectId"
                placeholder="全部科目"
                clearable
                class="filter-subject"
                @change="handleSearchNotes"
              >
                <el-option
                  v-for="s in subjects"
                  :key="s.subjectId"
                  :label="s.subjectName"
                  :value="s.subjectId"
                />
              </el-select>
              <el-input
                v-model="noteQuery.keyword"
                placeholder="搜索笔记内容或关联卡片题目"
                clearable
                class="filter-keyword"
                @keyup.enter="handleSearchNotes"
                @clear="handleSearchNotes"
              />
              <el-date-picker
                v-model="dateRange"
                type="daterange"
                range-separator="至"
                start-placeholder="开始日期"
                end-placeholder="结束日期"
                value-format="YYYY-MM-DD"
                class="filter-date"
                @change="handleSearchNotes"
              />
              <el-button type="primary" @click="handleSearchNotes">筛选</el-button>
              <el-button @click="handleResetNotes">重置</el-button>
            </div>

            <el-table :data="noteList" v-loading="loading" border stripe>
              <el-table-column prop="cardId" label="卡片" width="84" align="center">
                <template #default="{ row }">
                  <el-tag size="small" type="info" effect="plain">#{{ row.cardId }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="subjectName" label="科目" width="126" align="center">
                <template #default="{ row }">
                  <el-tag size="small" effect="light" round>{{ row.subjectName || '未分类' }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="cardFrontContent" label="关联题目" min-width="210" show-overflow-tooltip />
              <el-table-column label="笔记内容" min-width="320">
                <template #default="{ row }">
                  <div class="note-cell-preview markdown-body" v-html="renderSafeMarkdown(row.content)" />
                </template>
              </el-table-column>
              <el-table-column label="更新时间" width="166">
                <template #default="{ row }">
                  {{ row.updateTime || row.createTime || '—' }}
                </template>
              </el-table-column>
              <el-table-column label="操作" width="190" align="center" fixed="right">
                <template #default="{ row }">
                  <el-button link type="primary" size="small" @click="goStudyCard(row.cardId)">
                    去复习
                  </el-button>
                  <el-button link type="primary" size="small" @click="openEditDialog(row)">
                    编辑
                  </el-button>
                  <el-popconfirm
                    title="确定删除这条笔记吗？"
                    confirm-button-text="删除"
                    cancel-button-text="取消"
                    @confirm="handleDeleteNote(row.commentId)"
                  >
                    <template #reference>
                      <el-button link type="danger" size="small">删除</el-button>
                    </template>
                  </el-popconfirm>
                </template>
              </el-table-column>
            </el-table>

            <div v-if="noteTotal > 0" class="note-pagination">
              <el-pagination
                v-model:current-page="noteQuery.pageNum"
                v-model:page-size="noteQuery.pageSize"
                :total="noteTotal"
                :page-sizes="[10, 20, 50]"
                layout="total, sizes, prev, pager, next"
                @current-change="loadNotes"
                @size-change="handleSearchNotes"
              />
            </div>
          </el-tab-pane>
        </el-tabs>
      </el-card>
    </div>

    <!-- 在线编辑个人笔记弹窗 -->
    <el-dialog v-model="editDialogVisible" title="编辑个人笔记" width="580px" append-to-body>
      <div v-if="editingNote" class="edit-card-ref">
        <el-tag size="small" effect="plain">{{ editingNote.subjectName || '未分类' }}</el-tag>
        <span class="edit-ref-text">{{ editingNote.cardFrontContent || `卡片 #${editingNote.cardId}` }}</span>
      </div>
      <div class="edit-mode-row">
        <el-radio-group v-model="editPreviewMode" size="small">
          <el-radio-button value="edit">编辑</el-radio-button>
          <el-radio-button value="preview">Markdown 预览</el-radio-button>
        </el-radio-group>
      </div>
      <el-input
        v-if="editPreviewMode === 'edit'"
        v-model="editContent"
        type="textarea"
        :rows="7"
        maxlength="2000"
        show-word-limit
        placeholder="支持 Markdown 语法记录易错点、口诀与拓展思路…"
      />
      <div
        v-else
        class="dialog-markdown-preview markdown-body"
        v-html="editContent.trim() ? renderSafeMarkdown(editContent) : '<p>暂无内容</p>'"
      />
      <template #footer>
        <el-button @click="editDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingEdit" :disabled="!editContent.trim()" @click="submitEditNote">
          保存修改
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '@/api/request'
import { getSubjectList } from '@/api/learn'
import {
  deleteCardNote,
  exportMyNotes,
  getMyNotes,
  updateCardNote,
  type NoteQueryParams,
  type NoteVO
} from '@/api/cardNote'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'
import LearnSubpageHeader from '../components/LearnSubpageHeader.vue'

const route = useRoute()
const router = useRouter()

const activeTab = ref(route.query.tab === 'notes' ? 'notes' : 'history')
const loading = ref(false)
const exporting = ref(false)
const historyList = ref<any[]>([])
const subjects = ref<Array<{ subjectId: number; subjectName: string }>>([])

const noteList = ref<NoteVO[]>([])
const noteTotal = ref(0)
const dateRange = ref<[string, string] | null>(null)
const noteQuery = reactive<NoteQueryParams>({
  pageNum: 1,
  pageSize: 20,
  subjectId: undefined,
  keyword: ''
})

const editDialogVisible = ref(false)
const editPreviewMode = ref<'edit' | 'preview'>('edit')
const editingNote = ref<NoteVO | null>(null)
const editContent = ref('')
const savingEdit = ref(false)

const buildNoteParams = (): NoteQueryParams => ({
  pageNum: noteQuery.pageNum,
  pageSize: noteQuery.pageSize,
  subjectId: noteQuery.subjectId || undefined,
  keyword: noteQuery.keyword?.trim() || undefined,
  startDate: dateRange.value?.[0] || undefined,
  endDate: dateRange.value?.[1] || undefined
})

const loadSubjects = async () => {
  try {
    const res: any = await getSubjectList()
    subjects.value = res.data || []
  } catch {
    subjects.value = []
  }
}

const loadHistory = async () => {
  loading.value = true
  try {
    const res: any = await request.get('/learning/studied-cards', { params: { pageNum: 1, pageSize: 50 } })
    historyList.value = res.data?.records || res.data || []
  } catch {
    historyList.value = []
  } finally {
    loading.value = false
  }
}

const loadNotes = async () => {
  loading.value = true
  try {
    const res = await getMyNotes(buildNoteParams())
    noteList.value = res.data?.records || []
    noteTotal.value = Number(res.data?.total ?? noteList.value.length)
  } catch {
    noteList.value = []
    noteTotal.value = 0
  } finally {
    loading.value = false
  }
}

const handleSearchNotes = () => {
  noteQuery.pageNum = 1
  loadNotes()
}

const handleResetNotes = () => {
  noteQuery.subjectId = undefined
  noteQuery.keyword = ''
  dateRange.value = null
  noteQuery.pageNum = 1
  loadNotes()
}

const reloadActive = () => {
  if (activeTab.value === 'history') {
    loadHistory()
  } else {
    loadNotes()
  }
}

const handleTabChange = () => {
  router.replace({ query: activeTab.value === 'notes' ? { tab: 'notes' } : {} })
  reloadActive()
}

const openEditDialog = (note: NoteVO) => {
  editingNote.value = note
  editContent.value = note.content || ''
  editPreviewMode.value = 'edit'
  editDialogVisible.value = true
}

const submitEditNote = async () => {
  if (!editingNote.value || !editContent.value.trim()) return
  savingEdit.value = true
  try {
    await updateCardNote(editingNote.value.commentId, editContent.value)
    ElMessage.success('笔记已保存')
    editDialogVisible.value = false
    await loadNotes()
  } finally {
    savingEdit.value = false
  }
}

const handleDeleteNote = async (noteId: number) => {
  await deleteCardNote(noteId)
  ElMessage.success('笔记已删除')
  await loadNotes()
}

const handleExportNotes = async () => {
  exporting.value = true
  try {
    const res = await exportMyNotes(buildNoteParams())
    const md = typeof res.data === 'string' ? res.data : ''
    if (!md.trim()) {
      ElMessage.info('当前筛选条件下没有可导出的笔记')
      return
    }
    const blob = new Blob([md], { type: 'text/markdown;charset=utf-8' })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `card-learn-notes-${new Date().toISOString().slice(0, 10)}.md`
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    URL.revokeObjectURL(url)
    ElMessage.success('已导出 Markdown 个人笔记')
  } finally {
    exporting.value = false
  }
}

const goStudyCard = (cardId?: number) => {
  if (!cardId) return
  router.push({ path: '/learn/study', query: { cardId: String(cardId) } })
}

onMounted(async () => {
  await loadSubjects()
  if (activeTab.value === 'notes') {
    await loadNotes()
  } else {
    await loadHistory()
    // 静默拉取个人笔记总数以展示标签角标
    getMyNotes({ pageNum: 1, pageSize: 1 })
      .then((res) => { noteTotal.value = Number(res.data?.total ?? 0) })
      .catch(() => {})
  }
})
</script>

<style scoped lang="scss">
.learn-subpage-shell {
  min-height: 100vh;
  background: var(--el-bg-color-page, #f5f7fb);
}

.learn-subpage {
  max-width: min(1680px, 94vw);
  margin: 0 auto;
  padding: 20px 28px 40px;
}

.tab-count-tag {
  margin-left: 6px;
}

.note-filter-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-bottom: 16px;
}

.filter-subject {
  width: 170px;
}

.filter-keyword {
  width: 240px;
}

.filter-date {
  width: 260px;
}

.note-cell-preview {
  font-size: 13px;
  line-height: 1.6;
  max-height: 120px;
  overflow-y: auto;
  word-break: break-word;

  :deep(p) {
    margin: 0 0 4px;
    &:last-child {
      margin-bottom: 0;
    }
  }
}

.note-pagination {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}

.edit-card-ref {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  margin-bottom: 12px;
  border-radius: 8px;
  background: var(--el-fill-color-lighter);
}

.edit-ref-text {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.edit-mode-row {
  margin-bottom: 10px;
}

.dialog-markdown-preview {
  min-height: 160px;
  max-height: 300px;
  overflow-y: auto;
  padding: 12px 14px;
  border-radius: 8px;
  border: 1px dashed var(--el-border-color);
  font-size: 13.5px;
  line-height: 1.75;
}
</style>
