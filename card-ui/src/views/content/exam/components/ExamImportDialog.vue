<template>
  <el-dialog
    v-model="visible"
    title="批量导入试卷（预演 → 确认）"
    width="920px"
    :close-on-click-modal="false"
  >
    <el-form :inline="true" class="import-toolbar">
      <el-form-item label="文件格式">
        <el-select v-model="importFormat" style="width: 140px">
          <el-option label="自动识别" value="AUTO" />
          <el-option label="JSON 试卷包" value="JSON" />
          <el-option label="Markdown 真题" value="MARKDOWN" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button @click="fillImportExample">填入示例</el-button>
        <el-button type="primary" plain :loading="importPreviewing" @click="runImportPreview">
          执行预演
        </el-button>
      </el-form-item>
    </el-form>
    <el-input
      v-model="importContent"
      type="textarea"
      :rows="9"
      placeholder="粘贴 JSON 试卷包或结构化 Markdown 真题（支持 [SINGLE]/[MULTIPLE]/[ESSAY]、A./B./C./D. 选项、答案、分值与解析）"
    />

    <template v-if="importPreview">
      <div class="import-result-header">
        <span>预演结果：{{ importPreview.detectedFormat }} · {{ importPreview.meta?.title || '未命名试卷' }}</span>
        <span>共 {{ importPreview.totalCount }} 题 · 有效 {{ importPreview.previewItems.length }} 题</span>
        <el-tag v-if="importPreview.errorCount > 0" type="danger" size="small">
          {{ importPreview.errorCount }} 处错误
        </el-tag>
        <el-tag v-else type="success" size="small">校验通过</el-tag>
      </div>
      <el-alert
        v-if="importPreview.errorCount > 0"
        type="warning"
        :closable="false"
        :title="`存在 ${importPreview.errorCount} 处逐题错误，需修正后重新预演`"
        style="margin-bottom: 8px"
      />
      <el-table
        v-if="importPreview.errors && importPreview.errors.length > 0"
        :data="importPreview.errors"
        border
        size="small"
        max-height="140"
      >
        <el-table-column prop="questionNo" label="题号" width="70" />
        <el-table-column prop="field" label="字段" width="130" />
        <el-table-column prop="message" label="错误说明" min-width="260" />
      </el-table>
      <el-table
        v-if="importPreview.previewItems.length > 0"
        :data="importPreview.previewItems"
        border
        size="small"
        max-height="180"
        style="margin-top: 8px"
      >
        <el-table-column prop="questionNo" label="题号" width="70" />
        <el-table-column label="题型" width="90">
          <template #default="{ row }">{{ questionTypeLabel(row.questionType) }}</template>
        </el-table-column>
        <el-table-column prop="stem" label="题干" min-width="240" show-overflow-tooltip />
        <el-table-column prop="answer" label="答案" width="120" show-overflow-tooltip />
        <el-table-column prop="score" label="分值" width="70" />
      </el-table>
    </template>

    <template #footer>
      <el-checkbox
        v-if="importPreview && importPreview.errorCount === 0"
        v-model="importPublishImmediately"
        style="margin-right: auto"
      >导入后立即发布</el-checkbox>
      <el-button @click="visible = false">取消</el-button>
      <el-button
        type="primary"
        :loading="importCommitting"
        :disabled="!importPreview || importPreview.errorCount > 0 || importPreview.previewItems.length === 0"
        @click="commitImportPreview"
      >确认落库</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/api/request'

interface ImportPreviewVO {
  previewToken: string
  detectedFormat: string
  meta?: {
    title?: string
    subjectId?: number
    examYear?: number
    paperType?: string
    durationMinutes?: number
    status?: string
  }
  totalCount: number
  errorCount: number
  errors: { questionNo: number; field: string; message: string }[]
  previewItems: { questionNo?: number; questionType: string; stem: string; answer: string; score?: number }[]
  createdAt?: string
}

const props = defineProps<{ modelValue: boolean }>()
const emit = defineEmits<{ (e: 'update:modelValue', value: boolean): void; (e: 'imported'): void }>()

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value)
})

const importFormat = ref('AUTO')
const importContent = ref('')
const importPreviewing = ref(false)
const importCommitting = ref(false)
const importPreview = ref<ImportPreviewVO | null>(null)
const importPublishImmediately = ref(false)

const questionTypeLabel = (type?: string) => {
  if (type === 'MULTIPLE') return '多选题'
  if (type === 'ESSAY') return '简答题'
  return '单选题'
}

watch(() => props.modelValue, (open) => {
  if (open) {
    importPreview.value = null
    importPublishImmediately.value = false
  }
})

const fillImportExample = () => {
  importFormat.value = 'MARKDOWN'
  importContent.value = [
    '# 2024 年 408 计算机统考真题（示例）',
    '',
    '<!-- paper-meta: {"title":"2024 年 408 计算机统考真题（示例）","examYear":2024,"paperType":"REAL_EXAM","durationMinutes":180} -->',
    '',
    '## 1. [SINGLE] (2分) [难度:2]',
    '在 TCP/IP 参考模型中，负责端到端可靠传输的是哪一层？',
    'A. 网络层',
    'B. 传输层',
    'C. 数据链路层',
    'D. 应用层',
    '答案：B',
    '解析：传输层提供端到端的可靠字节流服务。',
    '',
    '## 2. [ESSAY] (10分) [难度:4]',
    '简述进程与线程的主要区别。',
    '答案：进程是资源分配的基本单位，线程是 CPU 调度的基本单位；同一进程内线程共享地址空间。',
    '解析：从资源、调度、通信与并发性四个维度作答。'
  ].join('\n')
}

const runImportPreview = async () => {
  if (!importContent.value.trim()) {
    ElMessage.warning('请粘贴要导入的试卷内容')
    return
  }
  importPreviewing.value = true
  try {
    const res = await request.post<any, { data: ImportPreviewVO }>('/content/exam/import/preview', {
      content: importContent.value,
      format: importFormat.value
    })
    importPreview.value = res.data
    if (res.data.errorCount > 0) {
      ElMessage.warning(`预演发现 ${res.data.errorCount} 处错误，请查看逐题明细`)
    } else {
      ElMessage.success(`预演通过，共 ${res.data.previewItems.length} 道有效题目`)
    }
  } finally {
    importPreviewing.value = false
  }
}

const commitImportPreview = async () => {
  if (!importPreview.value) return
  importCommitting.value = true
  try {
    const res = await request.post<any, { data: { paperId: number; questionCount: number } }>(
      '/content/exam/import/commit',
      {
        previewToken: importPreview.value.previewToken,
        publishImmediately: importPublishImmediately.value
      }
    )
    ElMessage.success(`试卷已导入，共 ${res.data.questionCount} 道题`)
    visible.value = false
    importPreview.value = null
    emit('imported')
  } finally {
    importCommitting.value = false
  }
}
</script>

<style scoped>
.import-toolbar {
  margin-bottom: 8px;
}
.import-result-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 14px 0 8px;
  font-size: 13px;
  font-weight: 600;
  color: #303133;
}
</style>
