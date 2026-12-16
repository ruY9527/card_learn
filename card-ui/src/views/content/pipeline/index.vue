<template>
  <div class="pipeline-page">
    <el-card>
      <template #header>
        <div class="header-row">
          <span>教材抽卡流水线（Book Pipeline）</span>
          <div class="header-actions">
            <el-select v-model="query.subjectId" clearable placeholder="按科目筛选" style="width: 160px" @change="loadJobs">
              <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
            </el-select>
            <el-select v-model="query.status" clearable placeholder="按状态筛选" style="width: 140px" @change="loadJobs">
              <el-option label="排队中" value="PENDING" />
              <el-option label="执行中" value="RUNNING" />
              <el-option label="已完成" value="COMPLETED" />
              <el-option label="失败" value="FAILED" />
              <el-option label="已取消" value="CANCELLED" />
            </el-select>
            <el-button @click="loadJobs">刷新</el-button>
            <el-button type="primary" @click="uploadVisible = true">上传教材抽卡</el-button>
          </div>
        </div>
      </template>

      <el-table :data="jobs" v-loading="loading" border>
        <el-table-column prop="jobId" label="ID" width="70" />
        <el-table-column prop="bookSlug" label="书籍标识" width="150" show-overflow-tooltip />
        <el-table-column prop="sourceFileName" label="源文件" min-width="180" show-overflow-tooltip />
        <el-table-column prop="subjectName" label="科目" width="120" />
        <el-table-column label="状态 / 进度" width="180">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" size="small">{{ row.status }}</el-tag>
            <span class="stage-text">{{ row.currentStage || '-' }}</span>
            <el-progress :percentage="row.progressPercent || 0" :stroke-width="6" style="margin-top: 4px" />
          </template>
        </el-table-column>
        <el-table-column label="质检分档（通过/存疑/驳回）" width="200">
          <template #default="{ row }">
            <el-tag type="success" size="small">{{ row.passedCount || 0 }}</el-tag>
            <el-tag type="warning" size="small" style="margin: 0 4px">{{ row.reviewCount || 0 }}</el-tag>
            <el-tag type="danger" size="small">{{ row.rejectedCount || 0 }}</el-tag>
            <div class="sub-info">已入库: {{ row.committedCount || 0 }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="165" />
        <el-table-column label="操作" width="280" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row.jobId)">详情/日志</el-button>
            <el-button v-if="row.status === 'COMPLETED'" link type="success" @click="openReview(row)">分档审阅</el-button>
            <el-button v-if="row.status === 'FAILED' || row.status === 'CANCELLED'" link type="warning" @click="handleRetry(row.jobId)">续跑</el-button>
            <el-button v-if="row.status === 'PENDING' || row.status === 'RUNNING'" link type="danger" @click="handleCancel(row.jobId)">取消</el-button>
            <el-button v-if="row.status !== 'PENDING' && row.status !== 'RUNNING'" link type="danger" @click="handleDelete(row.jobId)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          layout="total, prev, pager, next"
          @current-change="loadJobs"
        />
      </div>
    </el-card>

    <!-- 上传教材弹窗 -->
    <el-dialog v-model="uploadVisible" title="上传教材启动异步抽卡" width="520px">
      <el-form :model="uploadForm" label-width="110px">
        <el-form-item label="目标科目" required>
          <el-select v-model="uploadForm.subjectId" placeholder="请选择科目" style="width: 100%">
            <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
          </el-select>
        </el-form-item>
        <el-form-item label="书籍标识">
          <el-input v-model="uploadForm.bookSlug" placeholder="选填，仅字母/数字/下划线/短横线" />
        </el-form-item>
        <el-form-item label="解析模式">
          <el-select v-model="uploadForm.parserMode" style="width: 100%">
            <el-option label="自动识别 (auto)" value="auto" />
            <el-option label="文字 PDF / Markdown (text)" value="text" />
            <el-option label="EPUB 电子书 (epub)" value="epub" />
            <el-option label="扫描页 VLM (vlm)" value="vlm" />
            <el-option label="MinerU 版面还原 (mineru)" value="mineru" />
          </el-select>
        </el-form-item>
        <el-form-item label="LLM 质检打分">
          <el-switch v-model="uploadForm.enableJudge" />
        </el-form-item>
        <el-form-item label="教材文件" required>
          <el-upload
            :auto-upload="false"
            :limit="1"
            accept=".pdf,.epub,.md,.txt"
            :on-change="handleFileChange"
            :on-remove="() => { uploadFile = null }"
          >
            <el-button>选择文件 (.pdf / .epub / .md / .txt)</el-button>
          </el-upload>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="uploadVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleUploadSubmit">启动任务</el-button>
      </template>
    </el-dialog>

    <!-- 任务详情与质检报告弹窗 -->
    <el-dialog v-model="detailVisible" title="流水线任务详情" width="780px">
      <div v-if="currentDetail">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="书籍标识">{{ currentDetail.bookSlug }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ currentDetail.status }} ({{ currentDetail.progressPercent }}%)</el-descriptions-item>
          <el-descriptions-item label="源文件">{{ currentDetail.sourceFileName }}</el-descriptions-item>
          <el-descriptions-item label="切块数">{{ currentDetail.totalChunks }}</el-descriptions-item>
          <el-descriptions-item v-if="currentDetail.errorMsg" label="失败原因" :span="2">
            <span style="color: #f56c6c">{{ currentDetail.errorMsg }}</span>
          </el-descriptions-item>
        </el-descriptions>

        <h4 style="margin: 14px 0 8px">阶段执行日志</h4>
        <el-table :data="currentDetail.stageLogs || []" border size="small" max-height="240">
          <el-table-column prop="stage" label="阶段" width="100" />
          <el-table-column prop="status" label="状态" width="90" />
          <el-table-column prop="durationMs" label="耗时(ms)" width="100" />
          <el-table-column prop="metricsJson" label="统计" show-overflow-tooltip />
          <el-table-column prop="logTail" label="尾部日志" show-overflow-tooltip />
        </el-table>

        <div v-if="currentDetail.qaReportMd" style="margin-top: 14px">
          <h4>质检报告 (qa_report.md)</h4>
          <pre class="qa-pre">{{ currentDetail.qaReportMd }}</pre>
        </div>
      </div>
    </el-dialog>

    <!-- 分档候选卡审阅弹窗 -->
    <el-dialog v-model="reviewVisible" :title="`分档审阅 - ${reviewJob?.bookSlug || ''}`" width="900px">
      <div class="review-toolbar">
        <el-radio-group v-model="reviewGrade" @change="loadGradeCards">
          <el-radio-button label="passed">高分通过 ({{ reviewJob?.passedCount || 0 }})</el-radio-button>
          <el-radio-button label="review">存疑待审 ({{ reviewJob?.reviewCount || 0 }})</el-radio-button>
          <el-radio-button label="rejected">拦截驳回 ({{ reviewJob?.rejectedCount || 0 }})</el-radio-button>
        </el-radio-group>
        <div class="commit-controls">
          <el-select v-model="commitForm.target" style="width: 130px">
            <el-option label="直接发布" value="PUBLISHED" />
            <el-option label="推送审批流" value="AUDIT" />
          </el-select>
          <el-select v-model="commitForm.duplicateStrategy" style="width: 120px">
            <el-option label="跳过重复" value="SKIP" />
            <el-option label="更新覆盖" value="UPDATE" />
          </el-select>
          <el-checkbox v-model="commitForm.autoCreateChapter">自动建章</el-checkbox>
          <el-button type="primary" :loading="committing" @click="handleCommit">
            {{ selectedIndexes.length > 0 ? `提交选中(${selectedIndexes.length})` : '整档提交' }}
          </el-button>
        </div>
      </div>

      <el-table :data="gradeCards" v-loading="reviewLoading" border max-height="420" @selection-change="onSelectionChange">
        <el-table-column type="selection" width="46" />
        <el-table-column prop="frontContent" label="正面问题" min-width="200" show-overflow-tooltip />
        <el-table-column prop="backContent" label="反面解析" min-width="220" show-overflow-tooltip />
        <el-table-column prop="chapterPath" label="章节路径" width="150" show-overflow-tooltip />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag v-if="row.duplicate" type="warning" size="small">疑似重复</el-tag>
            <el-tag v-else type="success" size="small">新卡</el-tag>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="reviewPage.pageNum"
          v-model:page-size="reviewPage.pageSize"
          :total="reviewTotal"
          layout="total, prev, pager, next"
          @current-change="loadGradeCards"
        />
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getSubjectList } from '@/api/content'
import {
  cancelPipelineJob,
  commitPipelineCards,
  createPipelineJob,
  deletePipelineJob,
  getPipelineGradeCards,
  getPipelineJobDetail,
  getPipelineJobs,
  retryPipelineJob
} from '@/api/contentPipeline'
import type { ImportCardItem, PipelineJobDetailVO, PipelineJobVO } from '@/api/contentPipeline'

const subjects = ref<any[]>([])
const jobs = ref<PipelineJobVO[]>([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ pageNum: 1, pageSize: 10, subjectId: undefined as number | undefined, status: '' })

const uploadVisible = ref(false)
const submitting = ref(false)
const uploadFile = ref<File | null>(null)
const uploadForm = reactive({
  subjectId: undefined as number | undefined,
  bookSlug: '',
  parserMode: 'auto',
  enableJudge: false
})

const detailVisible = ref(false)
const currentDetail = ref<PipelineJobDetailVO | null>(null)

const reviewVisible = ref(false)
const reviewJob = ref<PipelineJobVO | null>(null)
const reviewGrade = ref('passed')
const reviewLoading = ref(false)
const gradeCards = ref<ImportCardItem[]>([])
const reviewTotal = ref(0)
const reviewPage = reactive({ pageNum: 1, pageSize: 20 })
const selectedIndexes = ref<number[]>([])
const committing = ref(false)
const commitForm = reactive({
  target: 'PUBLISHED',
  duplicateStrategy: 'SKIP',
  autoCreateChapter: true
})

const statusTagType = (status: string) => {
  if (status === 'COMPLETED') return 'success'
  if (status === 'RUNNING' || status === 'PENDING') return 'warning'
  if (status === 'FAILED') return 'danger'
  return 'info'
}

const loadJobs = async () => {
  loading.value = true
  try {
    const res = await getPipelineJobs(query)
    jobs.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

const handleFileChange = (file: any) => {
  uploadFile.value = file.raw || null
}

const handleUploadSubmit = async () => {
  if (!uploadForm.subjectId || !uploadFile.value) {
    ElMessage.warning('请选择科目并上传教材文件')
    return
  }
  const fd = new FormData()
  fd.append('file', uploadFile.value)
  fd.append('subjectId', String(uploadForm.subjectId))
  fd.append('parserMode', uploadForm.parserMode)
  fd.append('enableJudge', String(uploadForm.enableJudge))
  if (uploadForm.bookSlug.trim()) {
    fd.append('bookSlug', uploadForm.bookSlug.trim())
  }
  submitting.value = true
  try {
    await createPipelineJob(fd)
    ElMessage.success('抽卡任务已提交并开始异步执行')
    uploadVisible.value = false
    uploadFile.value = null
    loadJobs()
  } finally {
    submitting.value = false
  }
}

const openDetail = async (jobId: number) => {
  const res = await getPipelineJobDetail(jobId)
  currentDetail.value = res.data
  detailVisible.value = true
}

const openReview = (job: PipelineJobVO) => {
  reviewJob.value = job
  reviewGrade.value = 'passed'
  reviewPage.pageNum = 1
  selectedIndexes.value = []
  reviewVisible.value = true
  loadGradeCards()
}

const loadGradeCards = async () => {
  if (!reviewJob.value) return
  reviewLoading.value = true
  try {
    const res = await getPipelineGradeCards(reviewJob.value.jobId, {
      grade: reviewGrade.value,
      pageNum: reviewPage.pageNum,
      pageSize: reviewPage.pageSize
    })
    gradeCards.value = res.data?.records || []
    reviewTotal.value = res.data?.total || 0
  } finally {
    reviewLoading.value = false
  }
}

const onSelectionChange = (rows: ImportCardItem[]) => {
  selectedIndexes.value = rows.map((r) => r.index)
}

const handleCommit = async () => {
  if (!reviewJob.value) return
  committing.value = true
  try {
    const res = await commitPipelineCards(reviewJob.value.jobId, {
      grade: reviewGrade.value,
      selectedIndexes: selectedIndexes.value.length > 0 ? selectedIndexes.value : undefined,
      target: commitForm.target,
      duplicateStrategy: commitForm.duplicateStrategy,
      autoCreateChapter: commitForm.autoCreateChapter
    })
    const s = res.data
    ElMessage.success(`提交完成：新增 ${s.inserted}，更新 ${s.updated}，入审批 ${s.drafted}，跳过 ${s.skipped}`)
    loadJobs()
    loadGradeCards()
  } finally {
    committing.value = false
  }
}

const handleRetry = async (jobId: number) => {
  await retryPipelineJob(jobId)
  ElMessage.success('已重新提交续跑')
  loadJobs()
}

const handleCancel = async (jobId: number) => {
  await ElMessageBox.confirm('确定取消该抽卡任务吗？', '提示', { type: 'warning' })
  await cancelPipelineJob(jobId)
  ElMessage.success('任务已取消')
  loadJobs()
}

const handleDelete = async (jobId: number) => {
  await ElMessageBox.confirm('确定删除该任务记录吗？', '提示', { type: 'warning' })
  await deletePipelineJob(jobId, false)
  ElMessage.success('任务已删除')
  loadJobs()
}

onMounted(async () => {
  const res = await getSubjectList()
  subjects.value = res.data || []
  loadJobs()
})
</script>

<style scoped>
.header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}
.header-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}
.stage-text {
  margin-left: 6px;
  font-size: 12px;
  color: #606266;
}
.sub-info {
  font-size: 12px;
  color: #909399;
  margin-top: 2px;
}
.pager {
  margin-top: 14px;
  display: flex;
  justify-content: flex-end;
}
.qa-pre {
  background: #f5f7fa;
  padding: 12px;
  border-radius: 6px;
  max-height: 260px;
  overflow: auto;
  white-space: pre-wrap;
  font-size: 13px;
}
.review-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
  flex-wrap: wrap;
  gap: 10px;
}
.commit-controls {
  display: flex;
  align-items: center;
  gap: 8px;
}
</style>
