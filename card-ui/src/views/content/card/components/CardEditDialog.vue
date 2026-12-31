<template>
  <el-dialog
    :model-value="visible"
    :title="title"
    width="800px"
    @update:model-value="emit('update:visible', $event)"
  >
    <el-form ref="formRef" :model="formData" :rules="rules" label-width="100px">
      <el-form-item label="科目" prop="subjectId">
        <el-select
          v-model="formData.subjectId"
          placeholder="请选择科目"
          style="width: 100%"
          popper-class="subject-select-popper"
        >
          <el-option
            v-for="item in subjectList"
            :key="item.subjectId"
            :label="item.subjectName"
            :value="item.subjectId"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="卡片类型">
        <el-radio-group v-model="formData.cardType">
          <el-radio-button value="QA">问答卡</el-radio-button>
          <el-radio-button value="CLOZE">挖空卡</el-radio-button>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="所属章节">
        <el-cascader
          :model-value="formChapterPath"
          :options="chapterOptions"
          :props="{ checkStrictly: true, value: 'chapterId', label: 'chapterName', emitPath: true }"
          clearable
          placeholder="不归类"
          style="width: 100%"
          popper-class="chapter-select-popper"
          @update:model-value="emit('update:formChapterPath', ($event as number[]) || [])"
        />
      </el-form-item>
      <el-form-item label="正面内容" prop="frontContent">
        <div class="front-editor">
          <div class="editor-toolbar">
            <el-button
              v-if="formData.cardType === 'CLOZE'"
              size="small"
              type="primary"
              plain
              @click="handleWrapCloze"
            >
              一键设为挖空
            </el-button>
            <el-switch
              v-model="showMdPreview"
              size="small"
              inline-prompt
              active-text="预览开"
              inactive-text="预览关"
            />
            <span class="editor-hint">语法 {{ clozeSyntaxHint }} · 支持 Markdown / KaTeX</span>
          </div>
          <el-input
            ref="frontInputRef"
            v-model="formData.frontContent"
            type="textarea"
            :rows="5"
            placeholder="支持Markdown/LaTeX格式；挖空卡至少一个 {{c1::答案}}"
          />
          <div v-if="showMdPreview && formData.cardType !== 'CLOZE'" class="live-md-preview markdown-body">
            <div class="preview-cap">正面渲染预览</div>
            <div v-html="renderSafeMarkdown(formData.frontContent || '（暂无内容）')" />
          </div>
        </div>
      </el-form-item>
      <el-form-item v-if="formData.cardType === 'CLOZE'" label="实时预览">
        <div class="cloze-preview">
          <div class="preview-block" v-html="renderClozeMarkdown(formData.frontContent, emptyRevealed, false)" />
          <div class="preview-block revealed" v-html="renderClozeMarkdown(formData.frontContent, emptyRevealed, true)" />
          <span class="preview-legend">左：遮罩态　右：揭晓态</span>
        </div>
      </el-form-item>
      <el-form-item label="反面内容" prop="backContent">
        <div class="front-editor">
          <el-input
            v-model="formData.backContent"
            type="textarea"
            :rows="5"
            placeholder="答案/解析，支持Markdown/LaTeX格式"
          />
          <div v-if="showMdPreview" class="live-md-preview answer markdown-body">
            <div class="preview-cap">反面渲染预览</div>
            <div v-html="renderSafeMarkdown(formData.backContent || '（暂无内容）')" />
          </div>
        </div>
      </el-form-item>
      <el-form-item label="标签" prop="tagIds">
        <el-select
          v-model="formData.tagIds"
          multiple
          clearable
          placeholder="请选择标签"
          style="width: 100%"
          popper-class="tag-select-popper"
        >
          <el-option
            v-for="item in allTagList"
            :key="item.tagId"
            :label="item.tagName"
            :value="item.tagId!"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="难度等级" prop="difficultyLevel">
        <el-rate v-model="formData.difficultyLevel" :max="5" />
      </el-form-item>
      <el-form-item label="扩展资料">
        <CardResourceEditor
          :card-id="formData.cardId"
          @change="attachedResources = $event"
        />
      </el-form-item>
      <el-form-item v-if="formData.cardId" label="关联题目">
        <div class="card-questions-editor">
          <div class="cq-bind-row">
            <el-select
              v-model="pickedQuestionId"
              filterable
              remote
              clearable
              size="small"
              placeholder="搜索统一题库题目并直接绑定到本卡"
              :remote-method="searchQuestionsToBind"
              :loading="searchingQuestions"
              style="flex: 1"
            >
              <el-option
                v-for="q in candidateQuestions"
                :key="q.questionId"
                :label="`#${q.questionId} [${getQuestionTypeLabel(q.questionType)}] ${stripInline(q.stem, 38)}`"
                :value="q.questionId"
              />
            </el-select>
            <el-select v-model="pickedRelRole" size="small" style="width: 112px">
              <el-option v-for="r in RELATION_ROLE_OPTIONS" :key="r.value" :label="r.label" :value="r.value" />
            </el-select>
            <el-button size="small" type="primary" plain :loading="bindingQuestion" @click="handleBindQuestion">
              绑定
            </el-button>
            <el-button size="small" type="warning" plain :loading="aiGeneratingQ" @click="handleAiGenerateQuestions">
              AI 依卡出题
            </el-button>
          </div>
          <div v-if="linkedQuestions.length === 0" class="cq-empty-tip">
            本卡暂未绑定题目，可上方搜索关联或点击「AI 依卡出题」自动生成巩固题。
          </div>
          <div v-else class="cq-list">
            <div v-for="q in linkedQuestions" :key="q.questionId" class="cq-row">
              <el-tag size="small" :type="getSourceTypeMeta(q.sourceType).tagType" effect="light">
                {{ formatSourceBadge(q) }}
              </el-tag>
              <span class="cq-stem">#{{ q.questionId }} {{ stripInline(q.stem, 46) }}</span>
              <el-button size="small" link type="danger" @click="handleUnbindQuestion(q)">解绑</el-button>
            </div>
          </div>
        </div>
      </el-form-item>
    </el-form>
    <template #footer>
      <div class="dialog-footer-bar">
        <el-button type="warning" plain @click="optimizeVisible = true">
          AI 结合外链优化本卡
        </el-button>
        <div class="footer-right">
          <el-button @click="emit('update:visible', false)">取消</el-button>
          <el-button type="primary" :loading="loading" @click="onConfirm">确定</el-button>
        </div>
      </div>
    </template>

    <CardOptimizeDialog
      v-model:visible="optimizeVisible"
      :card-id="formData.cardId"
      :front-content="formData.frontContent || ''"
      :back-content="formData.backContent || ''"
      :attached-count="attachedResources.length"
      @apply="handleApplyOptimize"
    />
  </el-dialog>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import type { Card, Subject, Tag } from '@/api/types'
import type { ChapterTreeVO } from '@/api/deepStudy'
import type { CardResourceVO } from '@/api/cardResource'
import { renderClozeMarkdown, renderSafeMarkdown } from '@/utils/safeMarkdown'
import {
  RELATION_ROLE_OPTIONS,
  deleteAdminQuestionCardRel,
  formatSourceBadge,
  generateAdminQuestionsFromCard,
  getQuestionTypeLabel,
  getQuestionsByCard,
  getSourceTypeMeta,
  pageAdminQuestions,
  upsertAdminQuestionCardRel
} from '@/api/questionBank'
import type { QuestionVO, RelationRole } from '@/api/questionBank'
import CardResourceEditor from './CardResourceEditor.vue'
import CardOptimizeDialog from './CardOptimizeDialog.vue'

export interface CardFormData extends Card {
  tagIds: number[]
}

const props = defineProps<{
  visible: boolean
  title: string
  loading: boolean
  formData: CardFormData
  formChapterPath: number[]
  subjectList: Subject[]
  chapterOptions: ChapterTreeVO[]
  allTagList: Tag[]
}>()

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
  (e: 'update:formChapterPath', value: number[]): void
  (e: 'submit'): void
}>()

const formRef = ref<FormInstance>()
const frontInputRef = ref<any>(null)
const clozeSyntaxHint = '{{c1::答案::提示}} 或 {{答案}}'
const emptyRevealed = new Set<number>()
const attachedResources = ref<CardResourceVO[]>([])
const optimizeVisible = ref(false)
const showMdPreview = ref(false)
const linkedQuestions = ref<QuestionVO[]>([])
const candidateQuestions = ref<QuestionVO[]>([])
const searchingQuestions = ref(false)
const pickedQuestionId = ref<number | null>(null)
const pickedRelRole = ref<RelationRole>('PRIMARY')
const bindingQuestion = ref(false)
const aiGeneratingQ = ref(false)

const stripInline = (text?: string, maxLen = 44) => {
  if (!text) return ''
  const s = text.replace(/[#*`>$\n\r]/g, ' ').replace(/\s+/g, ' ').trim()
  return s.length > maxLen ? `${s.slice(0, maxLen)}…` : s
}

const loadLinkedQuestions = async (cardId?: number) => {
  if (!cardId) {
    linkedQuestions.value = []
    return
  }
  try {
    const res = await getQuestionsByCard(cardId)
    linkedQuestions.value = res.data?.questions || []
  } catch {
    linkedQuestions.value = []
  }
}

const searchQuestionsToBind = async (keyword: string) => {
  searchingQuestions.value = true
  try {
    const res = await pageAdminQuestions({
      subjectId: props.formData.subjectId || undefined,
      keyword: keyword || undefined,
      pageNum: 1,
      pageSize: 20
    })
    candidateQuestions.value = res.data?.records || []
  } catch {
    candidateQuestions.value = []
  } finally {
    searchingQuestions.value = false
  }
}

const handleBindQuestion = async () => {
  if (!props.formData.cardId || !pickedQuestionId.value) {
    ElMessage.warning('请先选择一道题目')
    return
  }
  bindingQuestion.value = true
  try {
    await upsertAdminQuestionCardRel(pickedQuestionId.value, {
      cardId: props.formData.cardId,
      relationRole: pickedRelRole.value,
      linkSource: 'MANUAL',
      auditStatus: 'APPROVED'
    })
    ElMessage.success('题目关联成功')
    pickedQuestionId.value = null
    await loadLinkedQuestions(props.formData.cardId)
  } finally {
    bindingQuestion.value = false
  }
}

const handleUnbindQuestion = async (q: QuestionVO) => {
  const rel = (q.cardLinks || []).find((lk) => lk.cardId === props.formData.cardId)
  if (!rel?.relId) {
    ElMessage.warning('未找到关联记录 ID，请在统一题库中解绑')
    return
  }
  await deleteAdminQuestionCardRel(rel.relId)
  ElMessage.success('已解绑题目')
  await loadLinkedQuestions(props.formData.cardId)
}

const handleAiGenerateQuestions = async () => {
  if (!props.formData.cardId) return
  aiGeneratingQ.value = true
  try {
    const res = await generateAdminQuestionsFromCard({
      cardId: props.formData.cardId,
      questionType: 'SINGLE',
      count: 2,
      persist: true
    })
    const cnt = (res.data || []).length
    ElMessage.success(`AI 已基于本卡生成并绑定 ${cnt} 道巩固题`)
    await loadLinkedQuestions(props.formData.cardId)
  } finally {
    aiGeneratingQ.value = false
  }
}

watch(
  () => [props.visible, props.formData.cardId],
  ([vis, cid]) => {
    if (vis && cid) {
      loadLinkedQuestions(Number(cid))
      searchQuestionsToBind('')
    } else if (!vis) {
      pickedQuestionId.value = null
    }
  }
)

const handleApplyOptimize = (payload: { frontContent: string; backContent: string }) => {
  props.formData.frontContent = payload.frontContent
  props.formData.backContent = payload.backContent
}

const rules: FormRules = {
  subjectId: [{ required: true, message: '请选择科目', trigger: 'change' }],
  frontContent: [{ required: true, message: '请输入正面内容', trigger: 'blur' }],
  backContent: [{ required: true, message: '请输入反面内容', trigger: 'blur' }]
}

const handleWrapCloze = () => {
  const textarea = frontInputRef.value?.$el?.querySelector('textarea') as HTMLTextAreaElement | null
  const value = props.formData.frontContent || ''
  const start = textarea ? textarea.selectionStart : value.length
  const end = textarea ? textarea.selectionEnd : value.length
  const selected = value.slice(start, end).trim()
  if (!selected) {
    ElMessage.warning('请先在正面内容中选中要挖空的文本')
    return
  }
  props.formData.frontContent = `${value.slice(0, start)}{{c1::${selected}}}${value.slice(end)}`
  ElMessage.success('已设为挖空，可修改答案与提示词')
}

const onConfirm = async () => {
  await formRef.value?.validate()
  emit('submit')
}
</script>

<style scoped lang="scss">
.front-editor {
  width: 100%;

  .editor-toolbar {
    display: flex;
    align-items: center;
    gap: 12px;
    margin-bottom: 8px;
  }

  .editor-hint {
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }
}

.dialog-footer-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.footer-right {
  display: flex;
  gap: 8px;
}

.cloze-preview {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  align-items: flex-start;

  .preview-block {
    flex: 1;
    min-width: 240px;
    padding: 12px;
    border: 1px dashed var(--el-border-color);
    border-radius: 8px;
    background: var(--el-fill-color-lighter);
    font-size: 13px;

    &.revealed {
      background: var(--el-color-success-light-9);
    }
  }

  .preview-legend {
    width: 100%;
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }
}

.live-md-preview {
  margin-top: 8px;
  padding: 10px 12px;
  border-radius: 8px;
  border: 1px dashed var(--el-border-color);
  background: #f8fafc;
  font-size: 13.5px;
  line-height: 1.65;

  &.answer {
    background: #f0fdf4;
    border-color: #bbf7d0;
  }

  .preview-cap {
    font-size: 11px;
    color: #64748b;
    margin-bottom: 4px;
    font-weight: 600;
  }
}

.card-questions-editor {
  width: 100%;
  background: #f8fafc;
  border: 1px dashed #dcdfe6;
  border-radius: 8px;
  padding: 10px 12px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.cq-bind-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.cq-empty-tip {
  font-size: 12px;
  color: #909399;
}

.cq-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.cq-row {
  display: flex;
  align-items: center;
  gap: 8px;
  background: #fff;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 5px 8px;

  .cq-stem {
    flex: 1;
    font-size: 12.5px;
    color: #303133;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}
</style>
