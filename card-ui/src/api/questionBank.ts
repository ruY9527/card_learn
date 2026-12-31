import request from './request'

export type QuestionSourceType =
  | 'UNIFIED_EXAM'
  | 'SCHOOL_EXAM'
  | 'TEXTBOOK'
  | 'WORKBOOK'
  | 'MOCK_PAPER'
  | 'AI_VARIANT'
  | 'USER_CUSTOM'

export type QuestionType =
  | 'SINGLE'
  | 'MULTIPLE'
  | 'JUDGE'
  | 'FILL_BLANK'
  | 'ESSAY'
  | 'CODE'
  | 'CASE_SUB'

export type RelationRole = 'PRIMARY' | 'SECONDARY' | 'PREREQUISITE' | 'DISTRACTOR'

export interface QuestionOptionItem {
  key: string
  text: string
}

export interface QuestionSourceVO {
  sourceId: number
  sourceType: QuestionSourceType
  stageCode?: string
  subjectId?: number | null
  subjectName?: string
  sourceName: string
  examYear?: number | null
  organization?: string
  editionOrRegion?: string
  authorityLevel: number
  referenceUrl?: string
  description?: string
  visibility?: string
  status: string
  questionCount?: number
  createTime?: string
  updateTime?: string
}

export interface QuestionSourceSavePayload {
  sourceType: QuestionSourceType
  stageCode?: string
  subjectId?: number | null
  sourceName: string
  examYear?: number | null
  organization?: string
  editionOrRegion?: string
  authorityLevel?: number
  referenceUrl?: string
  description?: string
  visibility?: string
  status?: string
}

export interface QuestionMaterialVO {
  materialId: number
  subjectId?: number | null
  subjectName?: string
  sourceId?: number | null
  sourceName?: string
  title: string
  materialType: string
  materialContent: string
  questionCount?: number
  createTime?: string
}

export interface QuestionMaterialSavePayload {
  subjectId?: number | null
  sourceId?: number | null
  title: string
  materialType: 'CLINICAL_CASE' | 'CODE_SNIPPET' | 'READING' | 'SYSTEM_SCENARIO'
  materialContent: string
}

export interface CardExamMetaVO {
  cardId: number
  totalCount: number
  realExamCount: number
  latestExamYear?: number | null
  examYears: number[]
}

export interface MistakeBucketVO {
  key: string
  label: string
  count: number
}

export interface QuestionMistakeStatsVO {
  totalWrong: number
  byReason: MistakeBucketVO[]
  bySubject: MistakeBucketVO[]
}

export interface QuestionImportItemResult {
  index: number
  status: 'READY' | 'DUPLICATE' | 'INVALID' | 'IMPORTED'
  message: string
  question?: QuestionSavePayload
}

export interface QuestionImportPreviewVO {
  totalParsed: number
  readyCount: number
  duplicateCount: number
  invalidCount: number
  importedCount: number
  suggestedLinksCount: number
  items: QuestionImportItemResult[]
}

export interface GeneratedCardDraftVO {
  cardId?: number | null
  subjectId?: number | null
  cardType: 'QA' | 'CLOZE'
  frontContent: string
  backContent: string
  difficultyLevel: number
  relationNote?: string
  modelName?: string
}

export interface QuestionCardLinkVO {
  relId?: number
  questionId: number
  questionStem?: string
  cardId: number
  cardFront?: string
  cardBack?: string
  cardType?: string
  subjectId?: number
  subjectName?: string
  cardDifficulty?: number
  relationRole: RelationRole
  optionKey?: string
  weight?: number
  relationNote?: string
  linkSource?: string
  auditStatus?: string
  sortOrder?: number
  userMasteryStatus?: number | null
  createTime?: string
}

export interface QuestionCardRelPayload {
  cardId: number
  relationRole: RelationRole
  optionKey?: string
  weight?: number
  relationNote?: string
  linkSource?: string
  auditStatus?: string
  sortOrder?: number
}

export interface QuestionUserStatVO {
  attemptCount: number
  correctCount: number
  wrongCount: number
  lastIsCorrect?: number | null
  lastUserAnswer?: string
  lastMistakeReason?: string
  favorited: number
  personalNote?: string
  lastAttemptAt?: string
}

export interface QuestionVO {
  questionId: number
  subjectId: number
  subjectName?: string
  chapterId?: number | null
  stageCode?: string
  questionType: QuestionType
  sourceId?: number | null
  sourceName?: string
  sourceType?: QuestionSourceType
  sourceYear?: number | null
  sourceDetail?: string
  originalQuestionNo?: string
  sourceUrl?: string
  organization?: string
  editionOrRegion?: string
  authorityLevel?: number
  materialId?: number | null
  materialTitle?: string
  materialType?: string
  materialContent?: string
  parentQuestionId?: number | null
  variationType?: string
  stem: string
  options?: QuestionOptionItem[]
  optionsJson?: string
  answer: string
  analysis?: string
  scoringRubricJson?: string
  difficultyLevel: number
  examFrequency?: number
  attemptCount?: number
  correctCount?: number
  accuracyRate?: number
  scope?: string
  auditStatus?: string
  status?: string
  cardLinks?: QuestionCardLinkVO[]
  userStat?: QuestionUserStatVO | null
  createTime?: string
  updateTime?: string
}

export interface QuestionSavePayload {
  subjectId: number | null
  chapterId?: number | null
  stageCode?: string
  questionType: QuestionType
  sourceId?: number | null
  sourceYear?: number | null
  sourceDetail?: string
  originalQuestionNo?: string
  sourceUrl?: string
  materialId?: number | null
  parentQuestionId?: number | null
  variationType?: string
  stem: string
  options?: QuestionOptionItem[]
  answer: string
  analysis?: string
  difficultyLevel?: number
  examFrequency?: number
  scope?: string
  status?: string
  cardLinks?: QuestionCardRelPayload[]
}

export interface QuestionQueryParams {
  subjectId?: number | null
  chapterId?: number | null
  sourceId?: number | null
  sourceType?: string
  sourceYear?: number | null
  questionType?: string
  difficultyLevel?: number | null
  cardId?: number | null
  keyword?: string
  onlyUnlinked?: boolean
  userFilter?: 'ALL' | 'UNATTEMPTED' | 'WRONG' | 'FAVORITED'
  mistakeReason?: string
  parentQuestionId?: number | null
  materialId?: number | null
  status?: string
  pageNum?: number
  pageSize?: number
}

export interface QuestionAttemptPayload {
  sourceCardId?: number | null
  practiceScene?: 'CARD_PRACTICE' | 'BANK_DRILL' | 'WRONG_RETRY' | 'EXAM_PAPER'
  userAnswer: string
  selfEvalCorrect?: number
  spentSeconds?: number
  mistakeReasonTag?: string
  autoDemoteOnWrong?: boolean
}

export interface QuestionAttemptResultVO {
  attemptId: number
  questionId: number
  isCorrect: number
  autoGraded: boolean
  userAnswer: string
  correctAnswer: string
  analysis?: string
  mistakeReasonTag?: string
  fakeMasteryWarning: boolean
  fakeMasteryCardIds: number[]
  fakeMasteryCardTitles: string[]
  linkedCards: QuestionCardLinkVO[]
  matchedDistractorCards?: QuestionCardLinkVO[]
  prerequisiteCards?: QuestionCardLinkVO[]
  autoDemotedCardIds?: number[]
  reinforcedCardTitles?: string[]
  expAwarded?: number
  userStat?: QuestionUserStatVO
}

export interface QuestionTodaySummaryVO {
  todayAttemptCount: number
  todayCorrectCount: number
  totalWrongCount: number
  totalFavoritedCount: number
  totalAttemptedQuestions: number
  todayAccuracyRate: number
}

export interface ChapterQuestionSummaryVO {
  chapterId: number
  totalCount: number
  realExamCount: number
  attemptedCount: number
  correctCount: number
  wrongCount: number
  accuracyRate: number
}

export interface CardQuestionNoteVO {
  questionId: number
  stemSummary: string
  sourceBadge: string
  lastIsCorrect?: number | null
  lastMistakeReason?: string | null
  personalNote: string
}

export interface QuestionBankHealthVO {
  totalQuestions: number
  unlinkedQuestions: number
  missingAnalysisQuestions: number
  orphanRelCount: number
}

export interface CardQuestionSummaryVO {
  cardId: number
  totalCount: number
  realExamCount: number
  examYears: number[]
  attemptedCount: number
  wrongCount: number
  questions: QuestionVO[]
}

export interface QuestionBankStatsVO {
  totalQuestions: number
  totalSources: number
  linkedQuestions: number
  unlinkedQuestions: number
  pendingRelCount: number
  realExamQuestions: number
  userAttemptedCount: number
  userWrongCount: number
  userFavoritedCount: number
}

export interface PageResp<T> {
  records: T[]
  total: number
  current: number
  size: number
}

// ==================== 展示字典 ====================

export const SOURCE_TYPE_OPTIONS: Array<{ value: QuestionSourceType; label: string; tagType: 'danger' | 'warning' | 'success' | 'primary' | 'info' }> = [
  { value: 'UNIFIED_EXAM', label: '统考真题', tagType: 'danger' },
  { value: 'SCHOOL_EXAM', label: '院校自命题', tagType: 'warning' },
  { value: 'TEXTBOOK', label: '经典教材', tagType: 'success' },
  { value: 'WORKBOOK', label: '辅导习题', tagType: 'primary' },
  { value: 'MOCK_PAPER', label: '模拟押题', tagType: 'info' },
  { value: 'AI_VARIANT', label: '变式母题', tagType: 'info' },
  { value: 'USER_CUSTOM', label: '用户自录', tagType: 'info' }
]

export const QUESTION_TYPE_OPTIONS: Array<{ value: QuestionType; label: string }> = [
  { value: 'SINGLE', label: '单选题' },
  { value: 'MULTIPLE', label: '多选题' },
  { value: 'JUDGE', label: '判断题' },
  { value: 'FILL_BLANK', label: '填空题' },
  { value: 'ESSAY', label: '简答/综合题' },
  { value: 'CODE', label: '算法代码题' },
  { value: 'CASE_SUB', label: '案例分析题' }
]

export const RELATION_ROLE_OPTIONS: Array<{ value: RelationRole; label: string; tagType: 'danger' | 'primary' | 'warning' | 'info'; desc: string }> = [
  { value: 'PRIMARY', label: '核心主考', tagType: 'danger', desc: '本题直接考查该卡片的核心知识点' },
  { value: 'SECONDARY', label: '辅助考点', tagType: 'primary', desc: '综合题中一并涉及的次要考点' },
  { value: 'PREREQUISITE', label: '前置知识', tagType: 'warning', desc: '解题前必须掌握的前置概念或公式' },
  { value: 'DISTRACTOR', label: '干扰项易混', tagType: 'info', desc: '题目中用来做干扰辨析的易混概念' }
]

export const MISTAKE_REASON_OPTIONS = [
  { value: 'CONCEPT_BLUR', label: '概念模糊' },
  { value: 'TRAP_OPTION', label: '误入干扰项' },
  { value: 'CALC_ERROR', label: '计算/推导失误' },
  { value: 'FORGOT', label: '公式/细节遗忘' },
  { value: 'CARELESS', label: '审题粗心' }
]

export const VARIATION_TYPE_OPTIONS = [
  { value: 'ORIGINAL', label: '原题/母题' },
  { value: 'NUMERICAL_CHANGE', label: '数值变换变式' },
  { value: 'CONDITION_TWIST', label: '条件反转变式' },
  { value: 'REVERSE_ASK', label: '反向设问变式' }
]

export const MATERIAL_TYPE_OPTIONS = [
  { value: 'CLINICAL_CASE', label: '临床病例' },
  { value: 'SYSTEM_SCENARIO', label: '系统场景' },
  { value: 'CODE_SNIPPET', label: '代码片段' },
  { value: 'READING', label: '阅读材料' }
]

export function getSourceTypeMeta(type?: string) {
  return SOURCE_TYPE_OPTIONS.find((item) => item.value === type) || { value: type, label: '其他题源', tagType: 'info' as const }
}

export function getQuestionTypeLabel(type?: string) {
  return QUESTION_TYPE_OPTIONS.find((item) => item.value === type)?.label || type || '题目'
}

export function getRelationRoleMeta(role?: string) {
  return RELATION_ROLE_OPTIONS.find((item) => item.value === role) || RELATION_ROLE_OPTIONS[0]
}

export function formatSourceBadge(q: Pick<QuestionVO, 'sourceName' | 'sourceYear' | 'sourceDetail' | 'originalQuestionNo'>): string {
  const parts: string[] = []
  if (q.sourceName) {
    parts.push(q.sourceName)
  } else if (q.sourceYear) {
    parts.push(`${q.sourceYear}年`)
  }
  if (q.originalQuestionNo) {
    parts.push(q.originalQuestionNo)
  } else if (q.sourceDetail) {
    parts.push(q.sourceDetail)
  }
  return parts.join(' · ') || '综合题库'
}

// ==================== 管理端接口 ====================

export function getAdminQuestionBankStats() {
  return request.get<QuestionBankStatsVO>('/content/question-bank/stats')
}

export function getAdminQuestionBankHealth() {
  return request.get<QuestionBankHealthVO>('/content/question-bank/health')
}

export function cleanAdminOrphanRelations() {
  return request.post<number>('/content/question-bank/health/clean-orphans')
}

export function listAdminSources(params?: { subjectId?: number | null; sourceType?: string; keyword?: string }) {
  return request.get<QuestionSourceVO[]>('/content/question-bank/sources', { params })
}

export function createAdminSource(data: QuestionSourceSavePayload) {
  return request.post<QuestionSourceVO>('/content/question-bank/sources', data)
}

export function updateAdminSource(sourceId: number, data: QuestionSourceSavePayload) {
  return request.put<QuestionSourceVO>(`/content/question-bank/sources/${sourceId}`, data)
}

export function deleteAdminSource(sourceId: number) {
  return request.delete<void>(`/content/question-bank/sources/${sourceId}`)
}

export function listAdminMaterials(params?: { subjectId?: number | null; sourceId?: number | null }) {
  return request.get<QuestionMaterialVO[]>('/content/question-bank/materials', { params })
}

export function createAdminMaterial(data: QuestionMaterialSavePayload) {
  return request.post<QuestionMaterialVO>('/content/question-bank/materials', data)
}

export function updateAdminMaterial(materialId: number, data: QuestionMaterialSavePayload) {
  return request.put<QuestionMaterialVO>(`/content/question-bank/materials/${materialId}`, data)
}

export function deleteAdminMaterial(materialId: number) {
  return request.delete<void>(`/content/question-bank/materials/${materialId}`)
}

export function previewAdminQuestionImport(data: {
  format: 'JSON' | 'MARKDOWN'
  defaultSubjectId?: number | null
  defaultSourceId?: number | null
  rawContent: string
}) {
  return request.post<QuestionImportPreviewVO>('/content/question-bank/questions/import/preview', data)
}

export function commitAdminQuestionImport(data: {
  format: 'JSON' | 'MARKDOWN'
  defaultSubjectId?: number | null
  defaultSourceId?: number | null
  rawContent?: string
  items?: QuestionSavePayload[]
  autoSuggestCards?: boolean
}) {
  return request.post<QuestionImportPreviewVO>('/content/question-bank/questions/import/commit', data)
}

export function batchSuggestAdminUnlinked(params?: { subjectId?: number | null; maxQuestions?: number }) {
  return request.post<{ processedQuestions: number; createdSuggestions: number }>(
    '/content/question-bank/relations/batch-suggest',
    null,
    { params }
  )
}

export function importBankQuestionsToPaper(
  paperId: number,
  data: { questionIds: number[]; defaultScore?: number; sectionTitle?: string }
) {
  return request.post<number>(`/content/question-bank/papers/${paperId}/import-questions`, data)
}

export function generateAdminQuestionsFromCard(data: {
  cardId: number
  questionType?: QuestionType
  count?: number
  persist?: boolean
}) {
  return request.post<QuestionSavePayload[]>('/content/question-bank/ai/generate-from-card', data)
}

export function generateAdminCardFromQuestion(data: {
  questionId: number
  cardType?: 'QA' | 'CLOZE'
  persist?: boolean
}) {
  return request.post<GeneratedCardDraftVO>('/content/question-bank/ai/generate-card-from-question', data)
}

export function pageAdminQuestions(params: QuestionQueryParams) {
  return request.get<PageResp<QuestionVO>>('/content/question-bank/questions', { params })
}

export function getAdminQuestionDetail(questionId: number) {
  return request.get<QuestionVO>(`/content/question-bank/questions/${questionId}`)
}

export function createAdminQuestion(data: QuestionSavePayload) {
  return request.post<QuestionVO>('/content/question-bank/questions', data)
}

export function updateAdminQuestion(questionId: number, data: QuestionSavePayload) {
  return request.put<QuestionVO>(`/content/question-bank/questions/${questionId}`, data)
}

export function deleteAdminQuestion(questionId: number) {
  return request.delete<void>(`/content/question-bank/questions/${questionId}`)
}

export function upsertAdminQuestionCardRel(questionId: number, data: QuestionCardRelPayload) {
  return request.post<QuestionCardLinkVO>(`/content/question-bank/questions/${questionId}/cards`, data)
}

export function deleteAdminQuestionCardRel(relId: number) {
  return request.delete<void>(`/content/question-bank/relations/${relId}`)
}

export function suggestAdminQuestionCards(questionId: number, limit = 5, persistPending = false) {
  return request.post<QuestionCardLinkVO[]>(
    `/content/question-bank/questions/${questionId}/suggest-cards`,
    null,
    { params: { limit, persistPending } }
  )
}

export function pageAdminPendingRelations(pageNum = 1, pageSize = 15) {
  return request.get<PageResp<QuestionCardLinkVO>>('/content/question-bank/relations/pending', {
    params: { pageNum, pageSize }
  })
}

export function batchAuditAdminRelations(relIds: number[], auditStatus: 'APPROVED' | 'REJECTED') {
  return request.post<number>('/content/question-bank/relations/audit-batch', { relIds, auditStatus })
}

export function getAdminCardQuestionCounts(cardIds: number[]) {
  return request.get<Record<string, number>>('/content/question-bank/cards/question-counts', {
    params: { cardIds: cardIds.join(',') }
  })
}

// ==================== 学习端接口 ====================

export function getLearnerQuestionStats() {
  return request.get<QuestionBankStatsVO>('/learning/questions/stats')
}

export function listLearnerSources(params?: { subjectId?: number | null; sourceType?: string }) {
  return request.get<QuestionSourceVO[]>('/learning/questions/sources', { params })
}

export function drillLearnerQuestions(params: QuestionQueryParams) {
  return request.get<PageResp<QuestionVO>>('/learning/questions/drill', { params })
}

export function getQuestionsByCard(cardId: number) {
  return request.get<CardQuestionSummaryVO>(`/learning/questions/by-card/${cardId}`)
}

export function getLearnerCardQuestionCounts(cardIds: number[]) {
  return request.get<Record<string, number>>('/learning/questions/card-counts', {
    params: { cardIds: cardIds.join(',') }
  })
}

export function getQuestionLinkedCards(questionId: number) {
  return request.get<QuestionCardLinkVO[]>(`/learning/questions/${questionId}/cards`)
}

export function submitQuestionAttempt(questionId: number, data: QuestionAttemptPayload) {
  return request.post<QuestionAttemptResultVO>(`/learning/questions/${questionId}/attempt`, data)
}

export function updateQuestionUserStat(
  questionId: number,
  data: { favorited?: number; personalNote?: string; lastMistakeReason?: string }
) {
  return request.put<QuestionUserStatVO>(`/learning/questions/${questionId}/stat`, data)
}

export function getLearnerCardExamMeta(cardIds: number[]) {
  return request.get<Record<string, CardExamMetaVO>>('/learning/questions/card-exam-meta', {
    params: { cardIds: cardIds.join(',') }
  })
}

export function demoteCardForReview(cardId: number) {
  return request.post<void>(`/learning/questions/cards/${cardId}/demote`)
}

export function getRelatedQuestions(questionId: number, limit = 5) {
  return request.get<QuestionVO[]>(`/learning/questions/${questionId}/related`, { params: { limit } })
}

export function getLearnerMistakeStats() {
  return request.get<QuestionMistakeStatsVO>('/learning/questions/mistake-stats')
}

export function generateLearnerQuestionsFromCard(data: {
  cardId: number
  questionType?: QuestionType
  count?: number
  persist?: boolean
}) {
  return request.post<QuestionSavePayload[]>('/learning/questions/ai/generate-from-card', data)
}

export function generateLearnerCardFromQuestion(data: {
  questionId: number
  cardType?: 'QA' | 'CLOZE'
  persist?: boolean
}) {
  return request.post<GeneratedCardDraftVO>('/learning/questions/ai/generate-card-from-question', data)
}

// ==================== v7.4 深度闭环接口 ====================

export function getLearnerTodayQuestionSummary() {
  return request.get<QuestionTodaySummaryVO>('/learning/questions/today-summary')
}

export function getChapterQuestionSummaries(subjectId: number) {
  return request.get<ChapterQuestionSummaryVO[]>('/learning/questions/chapter-summary', {
    params: { subjectId }
  })
}

export function getCardQuestionNotesBridge(cardId: number) {
  return request.get<CardQuestionNoteVO[]>('/learning/questions/card-notes-bridge', {
    params: { cardId }
  })
}
