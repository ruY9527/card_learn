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
            <span class="editor-hint">语法 {{ clozeSyntaxHint }}</span>
          </div>
          <el-input
            ref="frontInputRef"
            v-model="formData.frontContent"
            type="textarea"
            :rows="5"
            placeholder="支持Markdown/LaTeX格式；挖空卡至少一个 {{c1::答案}}"
          />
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
        <el-input
          v-model="formData.backContent"
          type="textarea"
          :rows="5"
          placeholder="答案/解析，支持Markdown/LaTeX格式"
        />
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
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import type { Card, Subject, Tag } from '@/api/types'
import type { ChapterTreeVO } from '@/api/deepStudy'
import type { CardResourceVO } from '@/api/cardResource'
import { renderClozeMarkdown } from '@/utils/safeMarkdown'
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
</style>
