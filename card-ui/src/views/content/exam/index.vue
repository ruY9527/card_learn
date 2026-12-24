<template>
  <div class="exam-admin-page">
    <el-card>
      <template #header>
        <div class="header-row">
          <span>真题与模拟试卷管理</span>
          <div class="header-actions">
            <el-button type="primary" plain @click="openImportDialog">批量导入试卷</el-button>
            <el-button type="primary" @click="openPaperDialog()">新建试卷</el-button>
          </div>
        </div>
      </template>

      <el-form :inline="true" class="filter-form">
        <el-form-item label="科目">
          <el-select v-model="filterSubjectId" clearable placeholder="全部科目" style="width: 180px" @change="loadPapers">
            <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filterStatus" clearable placeholder="全部状态" style="width: 140px" @change="loadPapers">
            <el-option label="草稿" value="DRAFT" />
            <el-option label="已发布" value="PUBLISHED" />
            <el-option label="已归档" value="ARCHIVED" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button @click="loadPapers">查询</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="papers" v-loading="loading" border stripe>
        <el-table-column prop="paperId" label="ID" width="80" />
        <el-table-column prop="title" label="试卷名称" min-width="220" show-overflow-tooltip />
        <el-table-column label="科目" width="120">
          <template #default="{ row }">{{ subjectNameOf(row.subjectId) }}</template>
        </el-table-column>
        <el-table-column prop="examYear" label="年份" width="90" />
        <el-table-column label="类型" width="110">
          <template #default="{ row }">{{ paperTypeLabel(row.paperType) }}</template>
        </el-table-column>
        <el-table-column prop="durationMinutes" label="时长(分)" width="100" />
        <el-table-column prop="totalScore" label="总分" width="90" />
        <el-table-column prop="questionCount" label="题数" width="80" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="160" />
        <el-table-column label="操作" width="380" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openQuestionDialog(row)">管理题目</el-button>
            <el-button link type="primary" @click="openPaperDialog(row)">编辑</el-button>
            <el-button
              v-if="row.status !== 'PUBLISHED'"
              link
              type="success"
              @click="publishPaper(row)"
            >发布</el-button>
            <el-button link type="info" @click="exportPaper(row, 'json')">导出 JSON</el-button>
            <el-button link type="info" @click="exportPaper(row, 'markdown')">导出 MD</el-button>
            <el-button
              v-if="row.status !== 'ARCHIVED'"
              link
              type="warning"
              @click="archivePaper(row)"
            >归档</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 新建 / 编辑试卷弹窗 -->
    <el-dialog
      v-model="paperDialogVisible"
      :title="editingPaper ? '编辑试卷' : '新建试卷'"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-form :model="paperForm" label-width="110px" class="paper-form">
        <el-form-item label="试卷名称" required>
          <el-input v-model="paperForm.title" placeholder="如：2024 年 408 计算机统考真题" />
        </el-form-item>
        <el-form-item label="所属科目">
          <el-select v-model="paperForm.subjectId" clearable placeholder="请选择科目" style="width: 100%">
            <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
          </el-select>
        </el-form-item>
        <el-form-item label="考试年份">
          <el-input-number v-model="paperForm.examYear" :min="2000" :max="2100" controls-position="right" />
        </el-form-item>
        <el-form-item label="试卷类型">
          <el-select v-model="paperForm.paperType" style="width: 100%">
            <el-option label="历年真题" value="REAL_EXAM" />
            <el-option label="模拟试卷" value="MOCK_EXAM" />
            <el-option label="专项练习" value="PRACTICE" />
          </el-select>
        </el-form-item>
        <el-form-item label="考试时长(分)">
          <el-input-number v-model="paperForm.durationMinutes" :min="10" :max="360" />
        </el-form-item>
        <el-form-item label="试卷总分">
          <el-input-number v-model="paperForm.totalScore" :min="1" :max="1000" :precision="2" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="paperForm.status" style="width: 100%">
            <el-option label="草稿" value="DRAFT" />
            <el-option label="已发布" value="PUBLISHED" />
            <el-option label="已归档" value="ARCHIVED" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="paperDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="paperSaving" @click="savePaper">保存</el-button>
      </template>
    </el-dialog>

    <!-- 题目批量导入 / 单题新增弹窗 -->
    <el-dialog
      v-model="questionDialogVisible"
      :title="`题目管理 - ${activePaper?.title || ''}`"
      width="880px"
      :close-on-click-modal="false"
    >
      <el-tabs v-model="questionTab">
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
        <el-button @click="questionDialogVisible = false">取消</el-button>
        <el-button
          type="primary"
          :loading="questionSaving"
          :disabled="pendingQuestions.length === 0"
          @click="submitQuestions"
        >确认导入 {{ pendingQuestions.length }} 道题</el-button>
      </template>
    </el-dialog>

    <!-- 批量导入试卷（预演 → 确认）弹窗 -->
    <el-dialog
      v-model="importDialogVisible"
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
        <el-button @click="importDialogVisible = false">取消</el-button>
        <el-button
          type="primary"
          :loading="importCommitting"
          :disabled="!importPreview || importPreview.errorCount > 0 || importPreview.previewItems.length === 0"
          @click="commitImportPreview"
        >确认落库</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/api/request'
import { getSubjectList } from '@/api/content'
import { downloadTextFile } from '@/utils/commonHelpers'

interface ExamPaperRow {
  paperId: number
  subjectId: number
  title: string
  examYear?: number
  paperType: string
  durationMinutes: number
  totalScore: number
  questionCount: number
  status: string
  createTime?: string
}

interface ExamPaperPayload {
  subjectId?: number
  title: string
  examYear?: number
  paperType: string
  durationMinutes?: number
  totalScore?: number
  status?: string
}

interface ExamQuestionPayload {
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
  previewItems: ExamQuestionPayload[]
  createdAt?: string
}

const subjects = ref<any[]>([])
const papers = ref<ExamPaperRow[]>([])
const loading = ref(false)
const filterSubjectId = ref<number | undefined>(undefined)
const filterStatus = ref<string | undefined>(undefined)

const paperDialogVisible = ref(false)
const paperSaving = ref(false)
const editingPaper = ref<ExamPaperRow | null>(null)
const paperForm = reactive<ExamPaperPayload>({
  title: '',
  subjectId: undefined,
  examYear: undefined,
  paperType: 'REAL_EXAM',
  durationMinutes: 120,
  totalScore: 100,
  status: 'DRAFT'
})

const questionDialogVisible = ref(false)
const questionSaving = ref(false)
const questionTab = ref('single')
const activePaper = ref<ExamPaperRow | null>(null)
const pendingQuestions = ref<ExamQuestionPayload[]>([])
const batchJson = ref('')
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

const importDialogVisible = ref(false)
const importFormat = ref('AUTO')
const importContent = ref('')
const importPreviewing = ref(false)
const importCommitting = ref(false)
const importPreview = ref<ImportPreviewVO | null>(null)
const importPublishImmediately = ref(false)

const subjectNameOf = (subjectId?: number) =>
  subjects.value.find((s) => s.subjectId === subjectId)?.subjectName || '通用'

const paperTypeLabel = (type?: string) => {
  if (type === 'REAL_EXAM') return '历年真题'
  if (type === 'MOCK_EXAM') return '模拟试卷'
  if (type === 'PRACTICE') return '专项练习'
  return type || '-'
}

const statusLabel = (status?: string) => {
  if (status === 'PUBLISHED') return '已发布'
  if (status === 'ARCHIVED') return '已归档'
  return '草稿'
}

const statusTagType = (status?: string): 'success' | 'warning' | 'info' => {
  if (status === 'PUBLISHED') return 'success'
  if (status === 'ARCHIVED') return 'info'
  return 'warning'
}

const questionTypeLabel = (type?: string) => {
  if (type === 'MULTIPLE') return '多选题'
  if (type === 'ESSAY') return '简答题'
  return '单选题'
}

const loadSubjects = async () => {
  try {
    const res = await getSubjectList()
    subjects.value = res.data || []
  } catch {
    subjects.value = []
  }
}

const loadPapers = async () => {
  loading.value = true
  try {
    const res = await request.get<any, { data: ExamPaperRow[] }>('/content/exam/papers', {
      params: { subjectId: filterSubjectId.value, status: filterStatus.value || undefined }
    })
    papers.value = res.data || []
  } finally {
    loading.value = false
  }
}

const openPaperDialog = (row?: ExamPaperRow) => {
  editingPaper.value = row || null
  if (row) {
    Object.assign(paperForm, {
      title: row.title,
      subjectId: row.subjectId,
      examYear: row.examYear,
      paperType: row.paperType,
      durationMinutes: row.durationMinutes,
      totalScore: Number(row.totalScore),
      status: row.status
    })
  } else {
    Object.assign(paperForm, {
      title: '',
      subjectId: filterSubjectId.value,
      examYear: new Date().getFullYear(),
      paperType: 'REAL_EXAM',
      durationMinutes: 120,
      totalScore: 100,
      status: 'DRAFT'
    })
  }
  paperDialogVisible.value = true
}

const savePaper = async () => {
  if (!paperForm.title || !paperForm.title.trim()) {
    ElMessage.warning('请填写试卷名称')
    return
  }
  paperSaving.value = true
  try {
    if (editingPaper.value) {
      await request.put(`/content/exam/papers/${editingPaper.value.paperId}`, { ...paperForm })
      ElMessage.success('试卷已更新')
    } else {
      await request.post('/content/exam/papers', { ...paperForm })
      ElMessage.success('试卷已创建')
    }
    paperDialogVisible.value = false
    await loadPapers()
  } finally {
    paperSaving.value = false
  }
}

const publishPaper = async (row: ExamPaperRow) => {
  await ElMessageBox.confirm(`确定发布试卷「${row.title}」？发布后学习端即可参加模考。`, '发布试卷')
  await request.put(`/content/exam/papers/${row.paperId}`, { status: 'PUBLISHED' })
  ElMessage.success('试卷已发布')
  loadPapers()
}

const archivePaper = async (row: ExamPaperRow) => {
  await ElMessageBox.confirm(`确定归档试卷「${row.title}」？`, '归档试卷', { type: 'warning' })
  await request.delete(`/content/exam/papers/${row.paperId}`)
  ElMessage.success('试卷已归档')
  loadPapers()
}

const openQuestionDialog = (row: ExamPaperRow) => {
  activePaper.value = row
  pendingQuestions.value = []
  questionForm.questionNo = (row.questionCount || 0) + 1
  questionDialogVisible.value = true
}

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
    subjectId: activePaper.value?.subjectId,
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
        subjectId: q.subjectId ?? activePaper.value?.subjectId,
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
  if (!activePaper.value || pendingQuestions.value.length === 0) return
  questionSaving.value = true
  try {
    const res = await request.post<any, { data: number }>(
      `/content/exam/papers/${activePaper.value.paperId}/questions`,
      pendingQuestions.value
    )
    ElMessage.success(`成功导入 ${res.data} 道题目`)
    pendingQuestions.value = []
    await loadPapers()
  } finally {
    questionSaving.value = false
  }
}

const openImportDialog = () => {
  importPreview.value = null
  importPublishImmediately.value = false
  importDialogVisible.value = true
}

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
    importDialogVisible.value = false
    importPreview.value = null
    await loadPapers()
  } finally {
    importCommitting.value = false
  }
}

const exportPaper = async (row: ExamPaperRow, format: 'json' | 'markdown') => {
  const res = await request.get<any, { data: { format: string; fileName: string; content: string } }>(
    `/content/exam/papers/${row.paperId}/export`,
    { params: { format } }
  )
  const mime = format === 'json' ? 'application/json;charset=utf-8' : 'text/markdown;charset=utf-8'
  downloadTextFile(res.data.content, res.data.fileName, mime)
  ElMessage.success(`已导出 ${res.data.fileName}`)
}

onMounted(async () => {
  await loadSubjects()
  await loadPapers()
})
</script>

<style scoped>
.exam-admin-page {
  padding: 4px;
}
.header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.header-actions {
  display: flex;
  gap: 8px;
}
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
.filter-form {
  margin-bottom: 4px;
}
.paper-form .el-form-item,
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
</style>
