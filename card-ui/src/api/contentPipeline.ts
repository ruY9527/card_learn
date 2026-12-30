import request from './request'

export interface PipelineJobVO {
  jobId: number
  bookSlug: string
  sourceFileName: string
  fileSizeBytes: number
  subjectId: number
  subjectName?: string
  parserMode: string
  enableJudge: number
  status: string
  currentStage?: string
  progressPercent: number
  totalChunks: number
  passedCount: number
  reviewCount: number
  rejectedCount: number
  committedCount: number
  errorMsg?: string
  startTime?: string
  finishTime?: string
  createTime?: string
}

export interface PipelineStageLogVO {
  id: number
  stage: string
  status: string
  metricsJson?: string
  logTail?: string
  durationMs: number
  startTime?: string
  finishTime?: string
}

export interface PipelineJobDetailVO extends PipelineJobVO {
  qaReportMd?: string
  stageLogs?: PipelineStageLogVO[]
}

export interface ImportCardItem {
  index: number
  frontContent: string
  backContent: string
  difficultyLevel: number
  cardType?: string
  tags?: string[]
  chapterPath?: string
  qaScore?: number
  qaReasons?: string[]
  duplicate?: boolean
  existingCardId?: number
}

export interface ImportSummaryVO {
  total: number
  inserted: number
  updated: number
  skipped: number
  drafted: number
  failed: number
  chaptersCreated: number
  tagsCreated: number
  errors: string[]
}

export interface ImportPreviewVO {
  previewToken: string
  detectedFormat: string
  fileName: string
  subjectId: number
  totalCount: number
  duplicateCount: number
  errorCount: number
  errors: string[]
  previewItems: ImportCardItem[]
}

export interface TransferLogVO {
  id: number
  userId: number
  direction: string
  format: string
  scopeType: string
  scopeId?: number
  fileName?: string
  totalCount: number
  insertedCount: number
  updatedCount: number
  skippedCount: number
  failedCount: number
  createTime?: string
}

export interface CardQualityReportVO {
  subjectId?: number
  totalCards: number
  healthyCards: number
  healthScore: number
  issueCounts: Record<string, number>
}

export interface CardQualityIssueVO {
  cardId: number
  subjectId: number
  subjectName?: string
  frontContent: string
  cardType: string
  issueType: string
  issueDetail: string
  duplicateCardIds?: number[]
}

// ===== Phase 1 & 2: 教材抽卡流水线 =====
export const createPipelineJob = (formData: FormData) =>
  request.post<any, { data: PipelineJobVO }>('/content/pipeline/jobs', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
    timeout: 60000
  })

export const getPipelineJobs = (params: { pageNum?: number; pageSize?: number; subjectId?: number; status?: string }) =>
  request.get<any, { data: { records: PipelineJobVO[]; total: number } }>('/content/pipeline/jobs', { params })

export const getPipelineJobDetail = (jobId: number) =>
  request.get<any, { data: PipelineJobDetailVO }>(`/content/pipeline/jobs/${jobId}`)

export const retryPipelineJob = (jobId: number, data?: { fromStage?: string; force?: boolean }) =>
  request.post(`/content/pipeline/jobs/${jobId}/retry`, data || {})

export const cancelPipelineJob = (jobId: number) =>
  request.post(`/content/pipeline/jobs/${jobId}/cancel`)

export const deletePipelineJob = (jobId: number, cleanFiles = false) =>
  request.delete(`/content/pipeline/jobs/${jobId}`, { params: { cleanFiles } })

export const getPipelineGradeCards = (jobId: number, params: { grade: string; pageNum?: number; pageSize?: number }) =>
  request.get<any, { data: { records: ImportCardItem[]; total: number } }>(`/content/pipeline/jobs/${jobId}/cards`, { params })

export const commitPipelineCards = (jobId: number, data: {
  grade: string
  selectedIndexes?: number[]
  target: string
  duplicateStrategy: string
  autoCreateChapter: boolean
}) => request.post<any, { data: ImportSummaryVO }>(`/content/pipeline/jobs/${jobId}/commit`, data)

// ===== Phase 3: 多格式导入导出 =====
export const previewTransferImport = (formData: FormData) =>
  request.post<any, { data: ImportPreviewVO }>('/content/transfer/import/preview', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
    timeout: 60000
  })

export const commitTransferImport = (data: {
  previewToken: string
  target: string
  duplicateStrategy: string
  autoCreateChapter: boolean
}) => request.post<any, { data: ImportSummaryVO }>('/content/transfer/import/commit', data)

export const getTransferLogs = (params: { pageNum?: number; pageSize?: number; direction?: string }) =>
  request.get<any, { data: { records: TransferLogVO[]; total: number } }>('/content/transfer/logs', { params })

const triggerBlobDownload = (response: any, fallbackFileName: string) => {
  const disposition = response.headers?.['content-disposition'] || ''
  let fileName = fallbackFileName
  const utf8Match = disposition.match(/filename\*=UTF-8''([^;]+)/i)
  const plainMatch = disposition.match(/filename="?([^";]+)"?/i)
  if (utf8Match && utf8Match[1]) {
    fileName = decodeURIComponent(utf8Match[1])
  } else if (plainMatch && plainMatch[1]) {
    fileName = plainMatch[1]
  }
  const blob = new Blob([response.data])
  const url = window.URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  window.URL.revokeObjectURL(url)
}

export const downloadAdminExport = async (params: {
  subjectId?: number
  chapterId?: number
  tagId?: number
  format: string
}) => {
  const res = await request.get('/content/transfer/export', {
    params,
    responseType: 'blob',
    timeout: 60000
  })
  const ext = params.format === 'ZIP' ? 'zip' : params.format === 'MARKDOWN' ? 'md' : params.format === 'ANKI_TSV' ? 'txt' : 'json'
  triggerBlobDownload(res, `cards_export.${ext}`)
}

export const downloadUserDeckExport = async (deckId: number, format: string) => {
  const res = await request.get(`/learning/deck/${deckId}/export`, {
    params: { format },
    responseType: 'blob',
    timeout: 60000
  })
  const ext = format === 'MARKDOWN' ? 'md' : format === 'ANKI_TSV' ? 'txt' : 'json'
  triggerBlobDownload(res, `deck_${deckId}.${ext}`)
}

// ===== v3.4: Obsidian Frontmatter 双向增量同步 =====
export interface ObsidianSyncItemVO {
  cardId?: number
  subjectId?: number
  chapter?: string
  cardType?: string
  tags?: string[]
  contentHash?: string
  action: string
  reason?: string
}

export interface ObsidianSyncVO {
  dryRun: boolean
  createCount: number
  updateCount: number
  unchangedCount: number
  invalidCount: number
  appliedCount: number
  items: ObsidianSyncItemVO[]
}

export const exportObsidianMarkdown = (subjectId?: number) =>
  request.get<any, { data: string }>('/content/transfer/obsidian/export', { params: { subjectId } })

export const syncObsidianMarkdown = (data: { markdownText: string; dryRun: boolean }) =>
  request.post<any, { data: ObsidianSyncVO }>('/content/transfer/obsidian/sync', data)

// ===== Phase 4: 存量题库健康度巡检 =====
export const getQualityReport = (subjectId?: number) =>
  request.get<any, { data: CardQualityReportVO }>('/content/quality/report', { params: { subjectId } })

export const getQualityIssues = (params: {
  subjectId?: number
  issueType?: string
  pageNum?: number
  pageSize?: number
}) => request.get<any, { data: { records: CardQualityIssueVO[]; total: number } }>('/content/quality/issues', { params })

export const mergeDuplicateCards = (data: { keepCardId: number; removeCardIds: number[] }) =>
  request.post<any, { data: number }>('/content/quality/merge-duplicates', data)

export interface CardPairSuggestion {
  sourceCardId: number
  targetCardId: number
  sourceTitle: string
  targetTitle: string
  similarity: number
  suggestedRelation: string
}

export const getSemanticDuplicates = (params: {
  subjectId: number
  minSimilarity?: number
  limit?: number
}) => request.get<any, { data: CardPairSuggestion[] }>('/content/quality/semantic-duplicates', { params })

export interface ResourceLinkCheckReportVO {
  checkedCount: number
  okCount: number
  brokenCount: number
  unknownCount: number
  brokenItems: Array<{
    resourceId: number
    cardId: number
    title: string
    url: string
    platform: string
    reason: string
  }>
}

export const checkQualityResourceLinks = (params?: { subjectId?: number; maxCheck?: number }) =>
  request.post<any, { data: ResourceLinkCheckReportVO }>('/content/quality/check-links', {}, {
    params,
    timeout: 120000
  })
