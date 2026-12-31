<template>
  <el-drawer
    :model-value="modelValue"
    size="480px"
    direction="rtl"
    append-to-body
    class="card-note-drawer"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <template #header>
      <div class="drawer-head">
        <div class="head-title-row">
          <span class="head-title">卡片个人笔记</span>
          <el-tag size="small" type="success" effect="light" round>
            {{ notes.length }} 条
          </el-tag>
        </div>
        <span class="head-sub">支持 Markdown 语法 · 仅自己可见 · 随时同步至个人笔记库</span>
      </div>
    </template>

    <div class="drawer-body">
      <!-- 当前关联卡片速览 -->
      <div v-if="cardFront" class="card-ref-banner">
        <div class="ref-meta">
          <el-tag v-if="subjectName" size="small" effect="plain">{{ subjectName }}</el-tag>
          <span class="ref-id">卡片 #{{ cardId }}</span>
        </div>
        <div class="ref-front">{{ cardFront }}</div>
      </div>

      <!-- 未登录提示 -->
      <div v-if="!isLoggedIn" class="login-hint-box">
        <el-empty :image-size="64" description="登录后即可为每张卡片记录专属个人笔记" />
      </div>

      <template v-else>
        <!-- 新建笔记编辑器 -->
        <div class="composer-card">
          <div class="composer-top">
            <div class="template-chips">
              <button
                v-for="tpl in NOTE_TEMPLATES"
                :key="tpl.label"
                type="button"
                class="tpl-chip"
                @click="insertTemplate(tpl.snippet)"
              >
                + {{ tpl.label }}
              </button>
            </div>
            <el-radio-group v-model="composeTab" size="small">
              <el-radio-button value="edit">编辑</el-radio-button>
              <el-radio-button value="preview">预览</el-radio-button>
            </el-radio-group>
          </div>

          <el-input
            v-if="composeTab === 'edit'"
            v-model="draftContent"
            type="textarea"
            :rows="4"
            maxlength="2000"
            show-word-limit
            resize="vertical"
            placeholder="记下你的理解、易错点、记忆口诀或错题反思…（Ctrl + Enter 快捷保存）"
            @keydown.ctrl.enter.prevent="handleCreate"
            @keydown.meta.enter.prevent="handleCreate"
          />
          <div
            v-else
            class="markdown-preview markdown-body"
            v-html="draftContent.trim() ? renderSafeMarkdown(draftContent) : '<p class=&quot;empty-preview&quot;>暂无内容可预览</p>'"
          />

          <div class="composer-footer">
            <span class="shortcut-tip">Ctrl + Enter 快速保存</span>
            <el-button
              type="primary"
              size="small"
              :loading="saving"
              :disabled="!draftContent.trim() || !cardId"
              @click="handleCreate"
            >
              保存笔记
            </el-button>
          </div>
        </div>

        <!-- 当前卡片历史笔记列表 -->
        <div class="notes-section">
          <div class="section-header">
            <span class="section-title">本卡历史笔记</span>
            <el-button link type="primary" size="small" @click="goNotesCenter">
              全部笔记与导出 →
            </el-button>
          </div>

          <div v-if="loading" class="loading-box">正在加载本卡笔记…</div>
          <el-empty
            v-else-if="notes.length === 0"
            :image-size="60"
            description="这张卡片还没有写过笔记，在上方记录你的第一条心得吧"
          />
          <div v-else class="note-list">
            <article v-for="note in notes" :key="note.commentId" class="note-item">
              <template v-if="editingId === note.commentId">
                <el-input
                  v-model="editingContent"
                  type="textarea"
                  :rows="4"
                  maxlength="2000"
                  show-word-limit
                  resize="vertical"
                  @keydown.ctrl.enter.prevent="handleSaveEdit(note.commentId)"
                />
                <div class="edit-actions">
                  <el-button size="small" @click="cancelEdit">取消</el-button>
                  <el-button
                    size="small"
                    type="primary"
                    :loading="updating"
                    :disabled="!editingContent.trim()"
                    @click="handleSaveEdit(note.commentId)"
                  >
                    保存修改
                  </el-button>
                </div>
              </template>
              <template v-else>
                <div class="note-content markdown-body" v-html="renderSafeMarkdown(note.content)" />
                <div class="note-meta-bar">
                  <span class="note-time">{{ note.updateTime || note.createTime || '刚刚' }}</span>
                  <div class="note-ops">
                    <el-button link type="primary" size="small" @click="startEdit(note)">编辑</el-button>
                    <el-popconfirm
                      title="确定删除这条笔记吗？"
                      confirm-button-text="删除"
                      cancel-button-text="取消"
                      @confirm="handleDelete(note.commentId)"
                    >
                      <template #reference>
                        <el-button link type="danger" size="small">删除</el-button>
                      </template>
                    </el-popconfirm>
                  </div>
                </div>
              </template>
            </article>
          </div>
        </div>

        <!-- 关联真题解题心得互通（v7.4 闭环） -->
        <div v-if="questionNotes.length > 0" class="notes-section q-notes-bridge">
          <div class="section-header">
            <span class="section-title">🔗 关联真题解题心得（{{ questionNotes.length }}）</span>
            <el-button
              link
              type="primary"
              size="small"
              @click="router.push({ path: '/learn/question-bank', query: cardId ? { cardId: String(cardId) } : undefined })"
            >
              去题库复盘 →
            </el-button>
          </div>
          <div class="note-list">
            <article v-for="qn in questionNotes" :key="qn.questionId" class="note-item qn-item">
              <div class="qn-head">
                <el-tag size="small" type="warning" effect="light">{{ qn.sourceBadge }}</el-tag>
                <el-tag
                  v-if="qn.lastIsCorrect === 0"
                  size="small"
                  type="danger"
                  effect="plain"
                >
                  曾做错
                </el-tag>
                <el-tag
                  v-else-if="qn.lastIsCorrect === 1"
                  size="small"
                  type="success"
                  effect="plain"
                >
                  曾做对
                </el-tag>
              </div>
              <div class="qn-stem">{{ qn.stemSummary }}</div>
              <div class="qn-body">{{ qn.personalNote }}</div>
            </article>
          </div>
        </div>
      </template>
    </div>
  </el-drawer>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'
import { renderSafeMarkdown } from '@/utils/safeMarkdown'
import {
  createCardNote,
  deleteCardNote,
  getMyNotes,
  updateCardNote,
  type NoteVO
} from '@/api/cardNote'
import { getCardQuestionNotesBridge, type CardQuestionNoteVO } from '@/api/questionBank'

const NOTE_TEMPLATES = [
  { label: '易错点', snippet: '**易错点**：\n- ' },
  { label: '记忆口诀', snippet: '**记忆口诀**：\n> ' },
  { label: '对比总结', snippet: '**易混对比**：\n- A：\n- B：' },
  { label: '补充例题', snippet: '**补充例题/真题思路**：\n1. ' }
]

const props = defineProps<{
  modelValue: boolean
  cardId?: number | null
  cardFront?: string
  subjectName?: string
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'count-change', count: number): void
}>()

const router = useRouter()
const userStore = useUserStore()
const isLoggedIn = computed(() => Boolean(userStore.token))

const loading = ref(false)
const saving = ref(false)
const updating = ref(false)
const notes = ref<NoteVO[]>([])
const questionNotes = ref<CardQuestionNoteVO[]>([])
const composeTab = ref<'edit' | 'preview'>('edit')
const draftContent = ref('')
const editingId = ref<number | null>(null)
const editingContent = ref('')

const loadCardNotes = async () => {
  if (!props.cardId || !isLoggedIn.value) {
    notes.value = []
    questionNotes.value = []
    emit('count-change', 0)
    return
  }
  loading.value = true
  try {
    const [res, qNoteRes] = await Promise.all([
      getMyNotes({ cardId: props.cardId, pageNum: 1, pageSize: 50 }),
      getCardQuestionNotesBridge(props.cardId).catch(() => ({ data: [] as CardQuestionNoteVO[] }))
    ])
    const records = res.data?.records || []
    notes.value = records
    questionNotes.value = qNoteRes.data || []
    emit('count-change', Number(res.data?.total ?? records.length))
  } catch {
    notes.value = []
    questionNotes.value = []
  } finally {
    loading.value = false
  }
}

watch(
  () => props.cardId,
  () => {
    editingId.value = null
    editingContent.value = ''
    draftContent.value = ''
    composeTab.value = 'edit'
    loadCardNotes()
  },
  { immediate: true }
)

watch(
  () => props.modelValue,
  (open) => {
    if (open) {
      loadCardNotes()
    }
  }
)

const insertTemplate = (snippet: string) => {
  composeTab.value = 'edit'
  if (!draftContent.value.trim()) {
    draftContent.value = snippet
  } else {
    draftContent.value = draftContent.value.trimEnd() + '\n\n' + snippet
  }
}

const handleCreate = async () => {
  if (!props.cardId) return
  const text = draftContent.value.trim()
  if (!text) {
    ElMessage.warning('请先输入笔记内容')
    return
  }
  saving.value = true
  try {
    await createCardNote(props.cardId, text)
    draftContent.value = ''
    composeTab.value = 'edit'
    ElMessage.success('笔记已保存')
    await loadCardNotes()
  } finally {
    saving.value = false
  }
}

const startEdit = (note: NoteVO) => {
  editingId.value = note.commentId
  editingContent.value = note.content || ''
}

const cancelEdit = () => {
  editingId.value = null
  editingContent.value = ''
}

const handleSaveEdit = async (noteId: number) => {
  const text = editingContent.value.trim()
  if (!text) {
    ElMessage.warning('笔记内容不能为空')
    return
  }
  updating.value = true
  try {
    await updateCardNote(noteId, text)
    ElMessage.success('笔记已更新')
    cancelEdit()
    await loadCardNotes()
  } finally {
    updating.value = false
  }
}

const handleDelete = async (noteId: number) => {
  await deleteCardNote(noteId)
  ElMessage.success('笔记已删除')
  if (editingId.value === noteId) {
    cancelEdit()
  }
  await loadCardNotes()
}

const goNotesCenter = () => {
  emit('update:modelValue', false)
  router.push({ path: '/learn/history', query: { tab: 'notes' } })
}
</script>

<style scoped lang="scss">
.drawer-head {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.head-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.head-title {
  font-size: 16px;
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.head-sub {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.drawer-body {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.card-ref-banner {
  padding: 12px 14px;
  border-radius: 12px;
  background: var(--el-fill-color-lighter);
  border: 1px solid var(--el-border-color-lighter);
}

.ref-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.ref-id {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.ref-front {
  font-size: 13.5px;
  font-weight: 600;
  line-height: 1.5;
  color: var(--el-text-color-primary);
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.composer-card {
  padding: 12px 14px;
  border-radius: 12px;
  border: 1px solid var(--el-border-color-light);
  background: var(--el-bg-color);
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.composer-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
}

.template-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.tpl-chip {
  padding: 2px 8px;
  border-radius: 999px;
  border: 1px solid var(--el-border-color);
  background: var(--el-fill-color-lighter);
  color: var(--el-text-color-regular);
  font-size: 11.5px;
  cursor: pointer;
  transition: all 0.15s ease;

  &:hover {
    border-color: var(--el-color-primary);
    color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
  }
}

.markdown-preview {
  min-height: 98px;
  max-height: 220px;
  overflow-y: auto;
  padding: 10px 12px;
  border-radius: 8px;
  border: 1px dashed var(--el-border-color);
  background: var(--el-fill-color-blank);
  font-size: 13.5px;
  line-height: 1.7;

  :deep(.empty-preview) {
    color: var(--el-text-color-placeholder);
    margin: 0;
  }
}

.composer-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.shortcut-tip {
  font-size: 11.5px;
  color: var(--el-text-color-placeholder);
}

.notes-section {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.section-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.section-title {
  font-size: 13.5px;
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.loading-box {
  padding: 28px 0;
  text-align: center;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.note-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.note-item {
  padding: 12px 14px;
  border-radius: 12px;
  border: 1px solid var(--el-border-color-lighter);
  background: var(--el-bg-color);
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.03);
}

.note-content {
  font-size: 13.5px;
  line-height: 1.75;
  color: var(--el-text-color-primary);
  word-break: break-word;

  :deep(p) {
    margin: 0 0 6px;
    &:last-child {
      margin-bottom: 0;
    }
  }

  :deep(blockquote) {
    margin: 6px 0;
    padding: 4px 10px;
    border-left: 3px solid var(--el-color-primary);
    background: var(--el-fill-color-lighter);
    border-radius: 0 6px 6px 0;
  }

  :deep(ul),
  :deep(ol) {
    margin: 4px 0;
    padding-left: 18px;
  }
}

.note-meta-bar {
  margin-top: 10px;
  padding-top: 8px;
  border-top: 1px dashed var(--el-border-color-lighter);
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.note-time {
  font-size: 11.5px;
  color: var(--el-text-color-secondary);
}

.note-ops {
  display: flex;
  align-items: center;
  gap: 8px;
}

.edit-actions {
  margin-top: 8px;
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>
