<template>
  <el-dialog
    :model-value="modelValue"
    title="批量导题向导（支持 JSON / Markdown 与 SHA-256 自动去重）"
    width="820px"
    top="5vh"
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div class="import-wizard">
      <el-form label-width="92px" size="default">
        <el-row :gutter="14">
          <el-col :span="8">
            <el-form-item label="导入格式">
              <el-radio-group v-model="format">
                <el-radio-button value="MARKDOWN">Markdown</el-radio-button>
                <el-radio-button value="JSON">JSON</el-radio-button>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="默认科目" required>
              <el-select v-model="defaultSubjectId" placeholder="选择科目" style="width: 100%">
                <el-option v-for="s in subjectList" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="默认题源">
              <el-select v-model="defaultSourceId" placeholder="可选默认题源" clearable filterable style="width: 100%">
                <el-option v-for="src in sourceList" :key="src.sourceId" :label="src.sourceName" :value="src.sourceId" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="导入内容">
          <div style="width: 100%">
            <div class="sample-bar">
              <span class="hint">
                {{ format === 'MARKDOWN' ? '多题用 --- 分隔，每题支持 A./B./C./D.、答案：、解析：、题型：、出处：' : '粘贴符合 QuestionSavePayload 结构的 JSON 数组' }}
              </span>
              <el-button link type="primary" size="small" @click="fillSample">填充示范模板</el-button>
            </div>
            <el-input
              v-model="rawContent"
              type="textarea"
              :rows="8"
              placeholder="在此粘贴题目文本..."
            />
          </div>
        </el-form-item>

        <el-form-item label="智能联动">
          <el-checkbox v-model="autoSuggestCards">
            导入成功后自动为新题生成「待审核」题卡智能关联建议
          </el-checkbox>
        </el-form-item>
      </el-form>

      <div class="wizard-actions">
        <el-button type="primary" plain :loading="previewing" @click="handlePreview">
          1. 解析并去重预演
        </el-button>
        <el-button
          type="primary"
          :disabled="!previewData || previewData.readyCount === 0"
          :loading="committing"
          @click="handleCommit"
        >
          2. 确认导入 ({{ previewData?.readyCount || 0 }} 道有效题)
        </el-button>
      </div>

      <div v-if="previewData" class="preview-panel">
        <div class="preview-summary">
          <el-tag type="info">共解析 {{ previewData.totalParsed }} 题</el-tag>
          <el-tag type="success">可导入 {{ previewData.readyCount }} 题</el-tag>
          <el-tag type="warning">重复跳过 {{ previewData.duplicateCount }} 题</el-tag>
          <el-tag v-if="previewData.invalidCount > 0" type="danger">校验失败 {{ previewData.invalidCount }} 题</el-tag>
        </div>

        <el-table :data="previewData.items" border size="small" max-height="260">
          <el-table-column prop="index" label="#" width="50" align="center" />
          <el-table-column label="状态" width="94" align="center">
            <template #default="{ row }">
              <el-tag
                size="small"
                :type="row.status === 'READY' || row.status === 'IMPORTED' ? 'success' : row.status === 'DUPLICATE' ? 'warning' : 'danger'"
              >
                {{ row.status === 'READY' ? '可导入' : row.status === 'IMPORTED' ? '已导入' : row.status === 'DUPLICATE' ? '重复' : '无效' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="题型" width="84" align="center">
            <template #default="{ row }">{{ getQuestionTypeLabel(row.question?.questionType) }}</template>
          </el-table-column>
          <el-table-column label="题干摘要" min-width="240" show-overflow-tooltip>
            <template #default="{ row }">{{ row.question?.stem || '—' }}</template>
          </el-table-column>
          <el-table-column label="答案" width="90" show-overflow-tooltip>
            <template #default="{ row }">{{ row.question?.answer || '—' }}</template>
          </el-table-column>
          <el-table-column prop="message" label="校验说明" min-width="160" show-overflow-tooltip />
        </el-table>
      </div>
    </div>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import type { Subject } from '@/api/types'
import {
  commitAdminQuestionImport,
  getQuestionTypeLabel,
  previewAdminQuestionImport
} from '@/api/questionBank'
import type { QuestionImportPreviewVO, QuestionSourceVO } from '@/api/questionBank'

const props = defineProps<{
  modelValue: boolean
  subjectList: Subject[]
  sourceList: QuestionSourceVO[]
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'imported'): void
}>()

const format = ref<'MARKDOWN' | 'JSON'>('MARKDOWN')
const defaultSubjectId = ref<number | null>(null)
const defaultSourceId = ref<number | null>(null)
const rawContent = ref('')
const autoSuggestCards = ref(true)
const previewing = ref(false)
const committing = ref(false)
const previewData = ref<QuestionImportPreviewVO | null>(null)

const fillSample = () => {
  if (!defaultSubjectId.value && props.subjectList.length > 0) {
    defaultSubjectId.value = props.subjectList[0].subjectId || null
  }
  if (format.value === 'MARKDOWN') {
    rawContent.value = `### 下列哪种排序算法在最坏情况下的时间复杂度仍为 $O(n \\log n)$？
A. 快速排序
B. 堆排序
C. 直接插入排序
D. 冒泡排序
答案：B
出处：408高频变式练习·排序专题
难度：2
解析：堆排序的最好、最坏与平均时间复杂度均为 $O(n \\log n)$，而快速排序在初始有序时最坏退化为 $O(n^2)$。
---
题型：多选
关于操作系统虚拟内存页面置换算法，下列说法正确的有？
A. FIFO 可能出现 Belady 异常
B. LRU 与 OPT 均不会出现 Belady 异常
C. CLOCK 算法是 LRU 的近似实现
D. 增大内存页框数一定能减少 FIFO 的缺页次数
答案：A,B,C
解析：FIFO 在特定访问序列下增加页框数反而可能使缺页次数上升（Belady 异常）。`
  } else {
    rawContent.value = JSON.stringify(
      [
        {
          questionType: 'SINGLE',
          stem: 'TCP 协议中用于防止历史失效连接请求造成服务端资源浪费的机制是（ ）。',
          options: [
            { key: 'A', text: '两次握手' },
            { key: 'B', text: '三次握手' },
            { key: 'C', text: '滑动窗口' },
            { key: 'D', text: '慢开始' }
          ],
          answer: 'B',
          analysis: '第三次握手的 ACK 确保客户端真正同意建立本次连接。',
          difficultyLevel: 2
        }
      ],
      null,
      2
    )
  }
}

const handlePreview = async () => {
  if (!defaultSubjectId.value) {
    ElMessage.warning('请先选择默认科目')
    return
  }
  if (!rawContent.value.trim()) {
    ElMessage.warning('请粘贴待导入题目内容')
    return
  }
  previewing.value = true
  try {
    const res = await previewAdminQuestionImport({
      format: format.value,
      defaultSubjectId: defaultSubjectId.value,
      defaultSourceId: defaultSourceId.value,
      rawContent: rawContent.value
    })
    previewData.value = res.data || null
  } finally {
    previewing.value = false
  }
}

const handleCommit = async () => {
  if (!previewData.value || previewData.value.readyCount === 0) return
  committing.value = true
  try {
    const res = await commitAdminQuestionImport({
      format: format.value,
      defaultSubjectId: defaultSubjectId.value,
      defaultSourceId: defaultSourceId.value,
      rawContent: rawContent.value,
      autoSuggestCards: autoSuggestCards.value
    })
    const d = res.data
    ElMessage.success(
      `成功导入 ${d?.importedCount || 0} 道题目${d?.suggestedLinksCount ? `，并生成 ${d.suggestedLinksCount} 条待审推卡建议` : ''}`
    )
    emit('imported')
    emit('update:modelValue', false)
    previewData.value = null
    rawContent.value = ''
  } finally {
    committing.value = false
  }
}
</script>

<style scoped lang="scss">
.import-wizard {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.sample-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 6px;
  .hint {
    font-size: 12px;
    color: #909399;
  }
}

.wizard-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

.preview-panel {
  border-top: 1px solid #ebeef5;
  padding-top: 12px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.preview-summary {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
</style>
