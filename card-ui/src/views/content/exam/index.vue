<template>
  <div class="exam-admin-page">
    <el-card>
      <template #header>
        <div class="header-row">
          <span>真题与模拟试卷管理</span>
          <div class="header-actions">
            <el-button type="primary" plain @click="importDialogVisible = true">批量导入试卷</el-button>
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

    <ExamQuestionDialog v-model="questionDialogVisible" :paper="activePaper" @imported="loadPapers" />
    <ExamImportDialog v-model="importDialogVisible" @imported="loadPapers" />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/api/request'
import { getSubjectList } from '@/api/content'
import { downloadTextFile } from '@/utils/commonHelpers'
import ExamImportDialog from './components/ExamImportDialog.vue'
import ExamQuestionDialog from './components/ExamQuestionDialog.vue'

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
const activePaper = ref<ExamPaperRow | null>(null)
const importDialogVisible = ref(false)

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
  questionDialogVisible.value = true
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
.filter-form {
  margin-bottom: 4px;
}
.paper-form .el-form-item {
  margin-bottom: 14px;
}
</style>
