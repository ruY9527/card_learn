<template>
  <el-dialog
    v-model="visible"
    :title="`题目管理 - ${paper?.title || ''}`"
    width="880px"
    :close-on-click-modal="false"
  >
    <el-tabs v-model="questionTab">
      <el-tab-pane :label="`已有题目管理 (${existingQuestions.length})`" name="existing">
        <el-table :data="existingQuestions" v-loading="existingLoading" border stripe size="small" max-height="360">
          <el-table-column prop="questionNo" label="题号" width="66" align="center" />
          <el-table-column label="题型" width="84" align="center">
            <template #default="{ row }">{{ questionTypeLabel(row.questionType) }}</template>
          </el-table-column>
          <el-table-column prop="stem" label="题干" min-width="240" show-overflow-tooltip />
          <el-table-column prop="answer" label="答案" width="110" show-overflow-tooltip />
          <el-table-column prop="score" label="分值" width="66" align="center" />
          <el-table-column label="操作" width="130" align="center" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="startEditExisting(row)">编辑</el-button>
              <el-button link type="danger" @click="deleteExisting(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <div v-if="editingExistingId" class="edit-existing-box">
          <div class="edit-existing-head">
            <span>正在编辑第 {{ editForm.questionNo }} 题（ID #{{ editingExistingId }}）</span>
            <el-button link @click="editingExistingId = null">取消编辑</el-button>
          </div>
          <el-form :model="editForm" label-width="84px" size="small">
            <el-row :gutter="10">
              <el-col :span="8">
                <el-form-item label="题型">
                  <el-select v-model="editForm.questionType" style="width: 100%">
                    <el-option label="单选题" value="SINGLE" />
                    <el-option label="多选题" value="MULTIPLE" />
                    <el-option label="简答题" value="ESSAY" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="题号">
                  <el-input-number v-model="editForm.questionNo" :min="1" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="分值">
                  <el-input-number v-model="editForm.score" :min="0.5" :max="100" :precision="1" style="width: 100%" />
                </el-form-item>
              </el-col>
            </el-row>
            <el-form-item label="题干">
              <el-input v-model="editForm.stem" type="textarea" :rows="2" />
            </el-form-item>
            <el-form-item v-if="editForm.questionType !== 'ESSAY'" label="选项 JSON">
              <el-input v-model="editForm.optionsJson" placeholder='[{"key":"A","text":"..."}]' />
            </el-form-item>
            <el-form-item label="标准答案">
              <el-input v-model="editForm.answer" />
            </el-form-item>
            <el-form-item label="解析">
              <el-input v-model="editForm.analysis" type="textarea" :rows="2" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="updatingExisting" @click="saveEditExisting">保存单题修改</el-button>
            </el-form-item>
          </el-form>
        </div>
      </el-tab-pane>
      <el-tab-pane label="单题新增" name="single">
        <el-form :model="questionForm" label-width="92px" class="question-form">
          <el-row :gutter="12">
            <el-col :span="8">
              <el-form-item label="题型">
                <el-select v-model="questionForm.questionType" style="width: 100%">
                  <el-option label="单选题" value="SINGLE" />
                  <el-option label="多选题" value="MULTIPLE" />
                  <el-option label="简答题" value="ESSAY" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="题号">
                <el-input-number v-model="questionForm.questionNo" :min="1" controls-position="right" style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="分值">
                <el-input-number v-model="questionForm.score" :min="0.5" :max="100" :precision="1" style="width: 100%" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="题干" required>
            <el-input v-model="questionForm.stem" type="textarea" :rows="3" placeholder="请输入题干" />
          </el-form-item>
          <template v-if="questionForm.questionType !== 'ESSAY'">
            <el-form-item label="选项 A">
              <el-input v-model="options.A" placeholder="选项 A 内容" />
            </el-form-item>
            <el-form-item label="选项 B">
              <el-input v-model="options.B" placeholder="选项 B 内容" />
            </el-form-item>
            <el-form-item label="选项 C">
              <el-input v-model="options.C" placeholder="选项 C 内容" />
            </el-form-item>
            <el-form-item label="选项 D">
              <el-input v-model="options.D" placeholder="选项 D 内容" />
            </el-form-item>
          </template>
          <el-form-item label="标准答案" required>
            <el-input
              v-model="questionForm.answer"
              :placeholder="questionForm.questionType === 'ESSAY' ? '请输入参考答案要点' : '如 A 或 AC'"
            />
          </el-form-item>
          <el-form-item label="解析">
            <el-input v-model="questionForm.analysis" type="textarea" :rows="2" placeholder="可选：答案解析" />
          </el-form-item>
          <el-form-item label="难度">
            <el-radio-group v-model="questionForm.difficultyLevel">
              <el-radio-button :label="1">1 易</el-radio-button>
              <el-radio-button :label="2">2</el-radio-button>
              <el-radio-button :label="3">3 中</el-radio-button>
              <el-radio-button :label="4">4</el-radio-button>
              <el-radio-button :label="5">5 难</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" plain @click="appendQuestion">加入待导入列表</el-button>
            <span class="form-hint">可连续添加多道题后一次性提交</span>
          </el-form-item>
        </el-form>
      </el-tab-pane>
      <el-tab-pane label="批量导入 JSON" name="batch">
        <div class="batch-tip">
          粘贴 <code>ExamQuestionSaveDTO</code> 数组 JSON（字段：questionType、stem、optionsJson、answer、analysis、score、difficultyLevel、questionNo），
          其中 <code>optionsJson</code> 为 <code>[{"key":"A","text":"选项内容"}]</code> 字符串。
        </div>
        <el-input
          v-model="batchJson"
          type="textarea"
          :rows="10"
          placeholder='[{"questionType":"SINGLE","stem":"题干","optionsJson":"[{\"key\":\"A\",\"text\":\"选项A\"}]","answer":"A","score":2,"difficultyLevel":3}]'
        />
        <div class="batch-actions">
          <el-button @click="fillBatchExample">填入示例</el-button>
          <el-button type="primary" plain @click="parseBatchJson">解析并加入列表</el-button>
        </div>
      </el-tab-pane>
      <el-tab-pane label="从统一题库选题组卷" name="fromBank">
        <div class="bank-pick-bar">
          <el-input
            v-model="bankKeyword"
            size="small"
            placeholder="搜索题干 / 题源名称"
            clearable
            style="width: 240px"
            @keyup.enter="loadBankQuestions"
            @clear="loadBankQuestions"
          />
          <el-input-number v-model="bankDefaultScore" size="small" :min="0.5" :max="50" :precision="1" style="width: 110px" />
          <span class="bank-score-tip">分/题</span>
          <el-button size="small" type="primary" plain @click="loadBankQuestions">检索题库</el-button>
          <div style="flex: 1" />
          <el-button
            size="small"
            type="success"
            :disabled="selectedBankIds.length === 0"
            :loading="importingFromBank"
            @click="handleImportFromBank"
          >
            导入所选 {{ selectedBankIds.length }} 题到本卷
          </el-button>
        </div>
        <el-table
          v-loading="bankLoading"
          :data="bankQuestions"
          border
          stripe
          size="small"
          max-height="310"
          @selection-change="handleBankSelection"
        >
          <el-table-column type="selection" width="42" align="center" />
          <el-table-column prop="questionId" label="ID" width="66" align="center" />
          <el-table-column label="题源" width="150" show-overflow-tooltip>
            <template #default="{ row }">{{ formatSourceBadge(row) }}</template>
          </el-table-column>
          <el-table-column label="题型" width="78" align="center">
            <template #default="{ row }">{{ getQuestionTypeLabel(row.questionType) }}</template>
          </el-table-column>
          <el-table-column prop="stem" label="题干" min-width="240" show-overflow-tooltip />
          <el-table-column prop="answer" label="答案" width="84" show-overflow-tooltip />
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <div class="pending-header">
      <span>待导入题目（{{ pendingQuestions.length }}）</span>
      <el-button v-if="pendingQuestions.length > 0" link type="danger" @click="pendingQuestions = []">清空</el-button>
    </div>
    <el-table :data="pendingQuestions" border size="small" max-height="220">
      <el-table-column prop="questionNo" label="题号" width="70" />
      <el-table-column label="题型" width="90">
        <template #default="{ row }">{{ questionTypeLabel(row.questionType) }}</template>
      </el-table-column>
      <el-table-column prop="stem" label="题干" min-width="220" show-overflow-tooltip />
      <el-table-column prop="answer" label="答案" width="120" show-overflow-tooltip />
      <el-table-column prop="score" label="分值" width="70" />
      <el-table-column label="操作" width="80">
        <template #default="{ row }">
          <el-button link type="danger" @click="removePending(row)">移除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button
        type="primary"
        :loading="questionSaving"
        :disabled="pendingQuestions.length === 0"
        @click="submitQuestions"
      >确认导入 {{ pendingQuestions.length }} 道题</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/api/request'
import {
  adminListExamQuestions,
  adminUpdateExamQuestion,
  adminDeleteExamQuestion,
  type AdminExamQuestionItem
} from '@/api/adminGovernance'
import {
  formatSourceBadge,
  getQuestionTypeLabel,
  importBankQuestionsToPaper,
  pageAdminQuestions,
  type QuestionVO
} from '@/api/questionBank'

export interface ExamPaperRef {
  paperId: number
  subjectId: number
  title: string
  questionCount: number
}

export interface ExamQuestionPayload {
  subjectId?: number
  questionNo?: number
  questionType: string
  stem: string
  optionsJson?: string
  answer: string
  analysis?: string
  score?: number
  difficultyLevel?: number
}

const props = defineProps<{ modelValue: boolean; paper: ExamPaperRef | null }>()
const emit = defineEmits<{ (e: 'update:modelValue', value: boolean): void; (e: 'imported'): void }>()

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value)
})

const questionSaving = ref(false)
const questionTab = ref('existing')
const existingLoading = ref(false)
const existingQuestions = ref<AdminExamQuestionItem[]>([])
const editingExistingId = ref<number | null>(null)
const updatingExisting = ref(false)
const editForm = reactive({
  questionNo: 1,
  questionType: 'SINGLE',
  stem: '',
  optionsJson: '',
  answer: '',
  analysis: '',
  score: 2,
  difficultyLevel: 3
})
const pendingQuestions = ref<ExamQuestionPayload[]>([])
const batchJson = ref('')
const bankKeyword = ref('')
const bankDefaultScore = ref(2)
const bankLoading = ref(false)
const importingFromBank = ref(false)
const bankQuestions = ref<QuestionVO[]>([])
const selectedBankIds = ref<number[]>([])

const loadBankQuestions = async () => {
  bankLoading.value = true
  try {
    const res = await pageAdminQuestions({
      subjectId: props.paper?.subjectId && props.paper.subjectId > 0 ? props.paper.subjectId : undefined,
      keyword: bankKeyword.value || undefined,
      pageNum: 1,
      pageSize: 30
    })
    bankQuestions.value = res.data?.records || []
  } catch {
    bankQuestions.value = []
  } finally {
    bankLoading.value = false
  }
}

const handleBankSelection = (rows: QuestionVO[]) => {
  selectedBankIds.value = rows.map((r) => r.questionId)
}

const handleImportFromBank = async () => {
  if (!props.paper || selectedBankIds.value.length === 0) return
  importingFromBank.value = true
  try {
    const res = await importBankQuestionsToPaper(props.paper.paperId, {
      questionIds: selectedBankIds.value,
      defaultScore: bankDefaultScore.value
    })
    ElMessage.success(`已从统一题库成功导入 ${res.data || selectedBankIds.value.length} 道题目到本试卷`)
    selectedBankIds.value = []
    await loadExistingQuestions()
    emit('imported')
    questionTab.value = 'existing'
  } finally {
    importingFromBank.value = false
  }
}

watch(questionTab, (tab) => {
  if (tab === 'fromBank' && bankQuestions.value.length === 0) {
    loadBankQuestions()
  }
})
const options = reactive({ A: '', B: '', C: '', D: '' })
const questionForm = reactive({
  questionNo: 1,
  questionType: 'SINGLE',
  stem: '',
  answer: '',
  analysis: '',
  score: 2,
  difficultyLevel: 3
})

const questionTypeLabel = (type?: string) => {
  if (type === 'MULTIPLE') return '多选题'
  if (type === 'ESSAY') return '简答题'
  return '单选题'
}

const loadExistingQuestions = async () => {
  if (!props.paper) return
  existingLoading.value = true
  try {
    const res = await adminListExamQuestions(props.paper.paperId)
    existingQuestions.value = res.data || []
    questionForm.questionNo = existingQuestions.value.length + 1
  } catch {
    existingQuestions.value = []
  } finally {
    existingLoading.value = false
  }
}

const startEditExisting = (row: AdminExamQuestionItem) => {
  editingExistingId.value = row.questionId
  editForm.questionNo = row.questionNo || 1
  editForm.questionType = row.questionType || 'SINGLE'
  editForm.stem = row.stem || ''
  editForm.optionsJson = row.optionsJson || ''
  editForm.answer = row.answer || ''
  editForm.analysis = row.analysis || ''
  editForm.score = Number(row.score || 2)
  editForm.difficultyLevel = row.difficultyLevel || 3
}

const saveEditExisting = async () => {
  if (!editingExistingId.value) return
  updatingExisting.value = true
  try {
    await adminUpdateExamQuestion(editingExistingId.value, {
      questionNo: editForm.questionNo,
      questionType: editForm.questionType,
      stem: editForm.stem,
      optionsJson: editForm.optionsJson || undefined,
      answer: editForm.answer,
      analysis: editForm.analysis || undefined,
      score: editForm.score,
      difficultyLevel: editForm.difficultyLevel
    })
    ElMessage.success('题目修改已保存并重算试卷总分')
    editingExistingId.value = null
    await loadExistingQuestions()
    emit('imported')
  } finally {
    updatingExisting.value = false
  }
}

const deleteExisting = async (row: AdminExamQuestionItem) => {
  await ElMessageBox.confirm(`确认删除第 ${row.questionNo} 题？试卷题数与总分将同步重算。`, '删除确认', { type: 'warning' })
  await adminDeleteExamQuestion(row.questionId)
  ElMessage.success('已删除该题目')
  if (editingExistingId.value === row.questionId) {
    editingExistingId.value = null
  }
  await loadExistingQuestions()
  emit('imported')
}

watch(() => props.modelValue, (open) => {
  if (open && props.paper) {
    pendingQuestions.value = []
    editingExistingId.value = null
    questionTab.value = 'existing'
    questionForm.questionNo = (props.paper.questionCount || 0) + 1
    loadExistingQuestions()
  }
})

const appendQuestion = () => {
  if (!questionForm.stem || !questionForm.stem.trim()) {
    ElMessage.warning('请填写题干')
    return
  }
  if (!questionForm.answer || !questionForm.answer.trim()) {
    ElMessage.warning('请填写标准答案（后端必填）')
    return
  }
  const item: ExamQuestionPayload = {
    subjectId: props.paper?.subjectId,
    questionNo: questionForm.questionNo,
    questionType: questionForm.questionType,
    stem: questionForm.stem.trim(),
    answer: questionForm.answer.trim(),
    analysis: questionForm.analysis || undefined,
    score: questionForm.score,
    difficultyLevel: questionForm.difficultyLevel
  }
  if (questionForm.questionType !== 'ESSAY') {
    item.optionsJson = JSON.stringify(
      (['A', 'B', 'C', 'D'] as const)
        .filter((key) => options[key].trim())
        .map((key) => ({ key, text: options[key].trim() }))
    )
  }
  pendingQuestions.value.push(item)
  questionForm.questionNo += 1
  questionForm.stem = ''
  questionForm.answer = ''
  questionForm.analysis = ''
  options.A = ''
  options.B = ''
  options.C = ''
  options.D = ''
}

const fillBatchExample = () => {
  batchJson.value = JSON.stringify([
    {
      questionType: 'SINGLE',
      stem: '在 TCP/IP 参考模型中，负责端到端可靠传输的是哪一层？',
      optionsJson: JSON.stringify([
        { key: 'A', text: '网络层' },
        { key: 'B', text: '传输层' },
        { key: 'C', text: '数据链路层' },
        { key: 'D', text: '应用层' }
      ]),
      answer: 'B',
      analysis: '传输层提供端到端的可靠字节流服务。',
      score: 2,
      difficultyLevel: 2
    }
  ], null, 2)
}

const parseBatchJson = () => {
  try {
    const parsed = JSON.parse(batchJson.value)
    if (!Array.isArray(parsed)) {
      ElMessage.error('批量导入内容必须是 JSON 数组')
      return
    }
    const valid = parsed.filter((q: any) => q && typeof q.stem === 'string' && q.stem.trim() && typeof q.answer === 'string' && q.answer.trim())
    if (valid.length === 0) {
      ElMessage.warning('未解析到包含 stem 与 answer 的有效题目')
      return
    }
    valid.forEach((q: any) => {
      pendingQuestions.value.push({
        subjectId: q.subjectId ?? props.paper?.subjectId,
        questionNo: q.questionNo,
        questionType: q.questionType || 'SINGLE',
        stem: String(q.stem).trim(),
        optionsJson: typeof q.optionsJson === 'string' ? q.optionsJson : (q.optionsJson ? JSON.stringify(q.optionsJson) : undefined),
        answer: String(q.answer).trim(),
        analysis: q.analysis,
        score: q.score,
        difficultyLevel: q.difficultyLevel
      })
    })
    ElMessage.success(`已解析 ${valid.length} 道题加入待导入列表`)
    batchJson.value = ''
  } catch {
    ElMessage.error('JSON 解析失败，请检查格式')
  }
}

const removePending = (row: ExamQuestionPayload) => {
  const idx = pendingQuestions.value.indexOf(row)
  if (idx >= 0) pendingQuestions.value.splice(idx, 1)
}

const submitQuestions = async () => {
  if (!props.paper || pendingQuestions.value.length === 0) return
  questionSaving.value = true
  try {
    const res = await request.post<any, { data: number }>(
      `/content/exam/papers/${props.paper.paperId}/questions`,
      pendingQuestions.value
    )
    ElMessage.success(`成功导入 ${res.data} 道题目`)
    pendingQuestions.value = []
    await loadExistingQuestions()
    emit('imported')
  } finally {
    questionSaving.value = false
  }
}
</script>

<style scoped>
.question-form .el-form-item {
  margin-bottom: 14px;
}
.form-hint {
  margin-left: 12px;
  font-size: 12px;
  color: #909399;
}
.batch-tip {
  font-size: 13px;
  color: #606266;
  line-height: 1.7;
  margin-bottom: 10px;
  padding: 10px 12px;
  background: #f5f7fb;
  border-radius: 6px;
}
.batch-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 10px;
}
.pending-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin: 16px 0 8px;
  font-size: 14px;
  font-weight: 600;
  color: #303133;
}
.edit-existing-box {
  margin-top: 12px;
  padding: 12px 14px;
  border-radius: 8px;
  background: var(--el-fill-color-lighter, #f5f7fb);
  border: 1px solid var(--el-border-color-lighter, #e4e7ed);
}
.edit-existing-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 10px;
}
.bank-pick-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 10px;
}
.bank-score-tip {
  font-size: 12px;
  color: #909399;
}
</style>
