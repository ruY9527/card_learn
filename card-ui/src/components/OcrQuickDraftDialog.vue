<template>
  <el-dialog
    :model-value="modelValue"
    title="快速拍题 / 文本制卡"
    width="760px"
    :close-on-click-modal="false"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div class="ocr-form">
      <el-form label-width="88px">
        <el-form-item label="目标科目" required>
          <el-select v-model="selectedSubjectId" placeholder="请选择科目" style="width: 220px">
            <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
          </el-select>
        </el-form-item>
        <el-form-item label="题目图片">
          <input type="file" accept="image/*" style="display: none" ref="fileRef" @change="handleImage" />
          <el-button :loading="reading" @click="fileRef?.click()">选择图片（≤4MB）</el-button>
          <span class="ocr-hint" v-if="imageBase64">已选择图片，将优先尝试多模态识别</span>
        </el-form-item>
        <el-form-item label="题目文本">
          <el-input
            v-model="rawText"
            type="textarea"
            :rows="5"
            maxlength="20000"
            show-word-limit
            placeholder="可直接粘贴题目/讲义文本；未配置多模态模型时也会无缝继续制卡"
          />
        </el-form-item>
        <el-form-item label="生成上限">
          <el-input-number v-model="maxCards" :min="1" :max="30" />
        </el-form-item>
      </el-form>
      <div class="ocr-actions">
        <el-button type="primary" :loading="extracting" @click="handleExtract">提取为可编辑草稿</el-button>
        <el-button v-if="drafts.length > 0" type="success" :loading="saving" @click="handleSave">批量保存草稿</el-button>
      </div>
      <el-alert v-if="notice" :title="notice" :type="needsText ? 'warning' : 'info'" :closable="false" style="margin-top: 12px" />
      <div v-if="drafts.length > 0" class="draft-list">
        <el-card v-for="(card, idx) in drafts" :key="idx" size="small" style="margin-bottom: 10px">
          <template #header><span>草稿 #{{ idx + 1 }} · 质检 {{ card.qualityScore ?? '-' }} 分</span></template>
          <el-input v-model="card.frontContent" placeholder="正面（问题）" style="margin-bottom: 8px" />
          <el-input v-model="card.backContent" type="textarea" :rows="3" placeholder="反面（答案）" />
        </el-card>
      </div>
    </div>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { getSubjectList } from '@/api/content'
import { batchSaveAiCards } from '@/api/ai'
import type { AiCardDTO } from '@/api/ai'
import { extractOcrDrafts } from '@/api/memoryBackup'

const props = defineProps<{
  modelValue: boolean
  subjectId?: number
}>()
const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'saved', count: number): void
}>()

const subjects = ref<any[]>([])
const selectedSubjectId = ref<number | undefined>(props.subjectId)
const fileRef = ref<HTMLInputElement | null>(null)
const imageBase64 = ref('')
const rawText = ref('')
const maxCards = ref(10)
const reading = ref(false)
const extracting = ref(false)
const saving = ref(false)
const drafts = ref<AiCardDTO[]>([])
const notice = ref('')
const needsText = ref(false)

watch(() => props.modelValue, (visible) => {
  if (visible) {
    if (props.subjectId) selectedSubjectId.value = props.subjectId
    if (subjects.value.length === 0) {
      getSubjectList().then((res) => { subjects.value = res.data || [] }).catch(() => {})
    }
  }
})

const handleImage = async (event: Event) => {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  if (file.size > 4 * 1024 * 1024) {
    ElMessage.error('图片不能超过 4MB')
    input.value = ''
    return
  }
  reading.value = true
  try {
    imageBase64.value = await new Promise<string>((resolve, reject) => {
      const reader = new FileReader()
      reader.onload = () => resolve(String(reader.result || ''))
      reader.onerror = () => reject(new Error('读取失败'))
      reader.readAsDataURL(file)
    })
    ElMessage.success('图片已就绪')
  } catch {
    ElMessage.error('图片读取失败')
  } finally {
    reading.value = false
    input.value = ''
  }
}

const handleExtract = async () => {
  if (!selectedSubjectId.value) {
    ElMessage.warning('请选择目标科目')
    return
  }
  extracting.value = true
  try {
    const res = await extractOcrDrafts({
      subjectId: selectedSubjectId.value,
      imageBase64: imageBase64.value || undefined,
      rawText: rawText.value || undefined,
      maxCards: maxCards.value
    })
    drafts.value = res.data?.drafts || []
    notice.value = res.data?.notice || ''
    needsText.value = !!res.data?.needsText
  } finally {
    extracting.value = false
  }
}

const handleSave = async () => {
  if (!selectedSubjectId.value || drafts.value.length === 0) return
  saving.value = true
  try {
    await batchSaveAiCards(selectedSubjectId.value, drafts.value, 'AUDIT')
    ElMessage.success(`已保存 ${drafts.value.length} 张卡片草稿`)
    emit('saved', drafts.value.length)
    emit('update:modelValue', false)
    drafts.value = []
    notice.value = ''
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.ocr-form {
  padding: 4px 8px;
}
.ocr-hint {
  margin-left: 10px;
  font-size: 12px;
  color: #909399;
}
.ocr-actions {
  display: flex;
  gap: 10px;
  padding-left: 88px;
  margin-bottom: 12px;
}
.draft-list {
  max-height: 340px;
  overflow-y: auto;
}
</style>
