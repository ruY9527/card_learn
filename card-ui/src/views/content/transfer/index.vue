<template>
  <div class="transfer-page">
    <el-row :gutter="16">
      <!-- 批量导入 -->
      <el-col :span="14">
        <el-card>
          <template #header><span>多格式批量导入（Dry-Run 预演 → 确认入库）</span></template>
          <el-form :model="importForm" label-width="96px">
            <el-form-item label="目标科目" required>
              <el-select v-model="importForm.subjectId" placeholder="请选择科目" style="width: 240px">
                <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
              </el-select>
            </el-form-item>
            <el-form-item label="文件格式">
              <el-select v-model="importForm.format" style="width: 240px">
                <el-option label="自动识别 (AUTO)" value="AUTO" />
                <el-option label="标准 JSON" value="JSON" />
                <el-option label="Markdown 讲义" value="MARKDOWN" />
                <el-option label="Anki TSV / TXT" value="ANKI_TSV" />
              </el-select>
            </el-form-item>
            <el-form-item label="上传文件" required>
              <el-upload
                :auto-upload="false"
                :limit="1"
                accept=".json,.md,.markdown,.txt,.tsv,.csv"
                :on-change="(f: any) => { importFile = f.raw || null }"
                :on-remove="() => { importFile = null }"
              >
                <el-button>选择导入文件</el-button>
              </el-upload>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="previewing" @click="handlePreview">预演解析</el-button>
            </el-form-item>
          </el-form>

          <div v-if="preview" class="preview-box">
            <el-alert
              :title="`识别格式：${preview.detectedFormat} ｜ 总条数：${preview.totalCount} ｜ 疑似重复：${preview.duplicateCount} ｜ 错误：${preview.errorCount}`"
              :type="preview.errorCount > 0 ? 'warning' : 'success'"
              :closable="false"
              style="margin-bottom: 10px"
            />
            <div class="commit-bar">
              <el-select v-model="commitOpts.target" style="width: 130px">
                <el-option label="直接发布" value="PUBLISHED" />
                <el-option label="进入审批流" value="AUDIT" />
              </el-select>
              <el-select v-model="commitOpts.duplicateStrategy" style="width: 120px">
                <el-option label="跳过重复" value="SKIP" />
                <el-option label="更新覆盖" value="UPDATE" />
              </el-select>
              <el-checkbox v-model="commitOpts.autoCreateChapter">自动按章节建树</el-checkbox>
              <el-button type="success" :loading="committing" @click="handleCommitImport">确认入库</el-button>
            </div>

            <el-table :data="preview.previewItems" border size="small" max-height="300" style="margin-top: 10px">
              <el-table-column prop="frontContent" label="正面" min-width="180" show-overflow-tooltip />
              <el-table-column prop="backContent" label="反面" min-width="200" show-overflow-tooltip />
              <el-table-column prop="cardType" label="题型" width="80" />
              <el-table-column prop="chapterPath" label="章节" width="130" show-overflow-tooltip />
              <el-table-column label="检测" width="85">
                <template #default="{ row }">
                  <el-tag :type="row.duplicate ? 'warning' : 'success'" size="small">
                    {{ row.duplicate ? '重复' : '新增' }}
                  </el-tag>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </el-card>
      </el-col>

      <!-- 批量导出 -->
      <el-col :span="10">
        <el-card>
          <template #header><span>多格式批量导出</span></template>
          <el-form :model="exportForm" label-width="90px">
            <el-form-item label="筛选科目">
              <el-select v-model="exportForm.subjectId" clearable placeholder="全部科目" style="width: 100%">
                <el-option v-for="s in subjects" :key="s.subjectId" :label="s.subjectName" :value="s.subjectId" />
              </el-select>
            </el-form-item>
            <el-form-item label="导出格式">
              <el-radio-group v-model="exportForm.format">
                <el-radio label="JSON">标准 JSON</el-radio>
                <el-radio label="MARKDOWN">Markdown 讲义</el-radio>
                <el-radio label="ANKI_TSV">Anki TSV</el-radio>
                <el-radio label="ZIP">全格式 ZIP</el-radio>
              </el-radio-group>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="exporting" @click="handleExport">立即导出下载</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>
    </el-row>

    <!-- Obsidian Frontmatter 双向增量同步 -->
    <el-card style="margin-top: 16px">
      <template #header>
        <div class="header-row">
          <span>Obsidian 增量同步（YAML Frontmatter · contentHash 精确差异）</span>
          <el-button size="small" :loading="obsidianExporting" @click="handleObsidianExport">导出 Obsidian Markdown</el-button>
        </div>
      </template>
      <div class="obsidian-desc">
        导出带 <code>cardId / subjectId / chapter / cardType / tags / contentHash</code> 的 Markdown 讲义；
        在本地 Obsidian 编辑后粘贴回传，系统基于 contentHash 精确识别 CREATE / UPDATE / UNCHANGED / INVALID。
        先预演差异再确认落库；普通用户仅写入自身待审草稿，管理员可直接更新主库卡片。
      </div>
      <el-form label-width="90px">
        <el-form-item label="Markdown 内容">
          <el-input
            v-model="obsidianText"
            type="textarea"
            :rows="8"
            placeholder="粘贴带 YAML Frontmatter 的 Obsidian Markdown 文档（多篇用 <!-- OBSIDIAN_CARD_SEPARATOR --> 分隔）"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" plain :loading="obsidianSyncing" @click="handleObsidianSync(true)">预演差异 (Dry-Run)</el-button>
          <el-button type="success" :loading="obsidianSyncing" :disabled="!obsidianResult" @click="handleObsidianSync(false)">确认应用变更</el-button>
        </el-form-item>
      </el-form>
      <el-alert
        v-if="obsidianResult"
        :title="`${obsidianResult.dryRun ? '预演统计' : '应用完成'}：新增 ${obsidianResult.createCount} ｜ 更新 ${obsidianResult.updateCount} ｜ 未变更 ${obsidianResult.unchangedCount} ｜ 非法 ${obsidianResult.invalidCount} ｜ 已落库 ${obsidianResult.appliedCount}`"
        :type="obsidianResult.invalidCount > 0 ? 'warning' : 'success'"
        :closable="false"
        style="margin-bottom: 10px"
      />
      <el-table v-if="obsidianResult" :data="obsidianResult.items" border size="small" max-height="280">
        <el-table-column prop="cardId" label="cardId" width="90" />
        <el-table-column prop="action" label="分类" width="110">
          <template #default="{ row }">
            <el-tag :type="row.action === 'INVALID' ? 'danger' : row.action === 'UNCHANGED' ? 'info' : row.action === 'UPDATE' ? 'warning' : 'success'" size="small">
              {{ row.action }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="chapter" label="章节" width="140" show-overflow-tooltip />
        <el-table-column prop="reason" label="说明" min-width="200" show-overflow-tooltip />
      </el-table>
    </el-card>

    <!-- 审计日志 -->
    <el-card style="margin-top: 16px">
      <template #header>
        <div class="header-row">
          <span>导入导出审计日志</span>
          <el-button size="small" @click="loadLogs">刷新</el-button>
        </div>
      </template>
      <el-table :data="logs" border size="small">
        <el-table-column prop="direction" label="方向" width="90" />
        <el-table-column prop="format" label="格式" width="110" />
        <el-table-column prop="fileName" label="文件名" min-width="180" show-overflow-tooltip />
        <el-table-column prop="totalCount" label="总数" width="75" />
        <el-table-column prop="insertedCount" label="新增" width="75" />
        <el-table-column prop="updatedCount" label="更新" width="75" />
        <el-table-column prop="skippedCount" label="跳过" width="75" />
        <el-table-column prop="failedCount" label="失败" width="75" />
        <el-table-column prop="createTime" label="时间" width="165" />
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getSubjectList } from '@/api/content'
import {
  commitTransferImport,
  downloadAdminExport,
  exportObsidianMarkdown,
  getTransferLogs,
  previewTransferImport,
  syncObsidianMarkdown
} from '@/api/contentPipeline'
import type { ImportPreviewVO, ObsidianSyncVO, TransferLogVO } from '@/api/contentPipeline'
import { downloadTextFile } from '@/utils/commonHelpers'

const subjects = ref<any[]>([])
const importFile = ref<File | null>(null)
const importForm = reactive({ subjectId: undefined as number | undefined, format: 'AUTO' })
const previewing = ref(false)
const preview = ref<ImportPreviewVO | null>(null)
const committing = ref(false)
const commitOpts = reactive({ target: 'PUBLISHED', duplicateStrategy: 'SKIP', autoCreateChapter: true })

const exportForm = reactive({ subjectId: undefined as number | undefined, format: 'MARKDOWN' })
const exporting = ref(false)
const logs = ref<TransferLogVO[]>([])

const obsidianText = ref('')
const obsidianExporting = ref(false)
const obsidianSyncing = ref(false)
const obsidianResult = ref<ObsidianSyncVO | null>(null)

const handleObsidianExport = async () => {
  obsidianExporting.value = true
  try {
    const res = await exportObsidianMarkdown()
    obsidianText.value = res.data || ''
    const stamp = new Date().toISOString().slice(0, 10).replace(/-/g, '')
    downloadTextFile(obsidianText.value, `obsidian-cards-${stamp}.md`, 'text/markdown;charset=utf-8')
    ElMessage.success('Obsidian Markdown 已导出并填入编辑区')
  } finally {
    obsidianExporting.value = false
  }
}

const handleObsidianSync = async (dryRun: boolean) => {
  if (!obsidianText.value.trim()) {
    ElMessage.warning('请先导出或粘贴 Obsidian Markdown 内容')
    return
  }
  obsidianSyncing.value = true
  try {
    const res = await syncObsidianMarkdown({ markdownText: obsidianText.value, dryRun })
    obsidianResult.value = res.data
    ElMessage.success(dryRun ? '差异预演完成，请确认是否应用变更' : '增量同步已应用')
  } finally {
    obsidianSyncing.value = false
  }
}

const handlePreview = async () => {
  if (!importForm.subjectId || !importFile.value) {
    ElMessage.warning('请选择科目并上传文件')
    return
  }
  const fd = new FormData()
  fd.append('file', importFile.value)
  fd.append('subjectId', String(importForm.subjectId))
  fd.append('format', importForm.format)
  previewing.value = true
  try {
    const res = await previewTransferImport(fd)
    preview.value = res.data
  } finally {
    previewing.value = false
  }
}

const handleCommitImport = async () => {
  if (!preview.value) return
  committing.value = true
  try {
    const res = await commitTransferImport({
      previewToken: preview.value.previewToken,
      target: commitOpts.target,
      duplicateStrategy: commitOpts.duplicateStrategy,
      autoCreateChapter: commitOpts.autoCreateChapter
    })
    const s = res.data
    ElMessage.success(`导入完成：新增 ${s.inserted}，更新 ${s.updated}，入审批 ${s.drafted}，跳过 ${s.skipped}`)
    preview.value = null
    loadLogs()
  } finally {
    committing.value = false
  }
}

const handleExport = async () => {
  exporting.value = true
  try {
    await downloadAdminExport({ subjectId: exportForm.subjectId, format: exportForm.format })
    ElMessage.success('导出已开始下载')
    loadLogs()
  } finally {
    exporting.value = false
  }
}

const loadLogs = async () => {
  const res = await getTransferLogs({ pageNum: 1, pageSize: 20 })
  logs.value = res.data?.records || []
}

onMounted(async () => {
  const res = await getSubjectList()
  subjects.value = res.data || []
  loadLogs()
})
</script>

<style scoped>
.header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.commit-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.obsidian-desc {
  font-size: 13px;
  color: #606266;
  line-height: 1.7;
  margin-bottom: 14px;
}
.obsidian-desc code {
  background: var(--el-fill-color-light);
  padding: 1px 4px;
  border-radius: 3px;
}
</style>
