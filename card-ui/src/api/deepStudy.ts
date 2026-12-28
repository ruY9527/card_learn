import request from './request'

// ==================== v1.6 类型契约（字段名与后端 VO 逐字一致） ====================

export interface ChapterTreeVO {
  chapterId: number
  subjectId: number
  parentId: number
  chapterName: string
  orderNum: number
  description?: string
  totalCards: number
  masteredCards: number
  dueCards: number
  masteryRate: number
  children: ChapterTreeVO[]
}

export interface ChapterDTO {
  chapterId?: number
  subjectId: number
  parentId?: number
  chapterName: string
  orderNum?: number
  description?: string
}

export interface ChapterAutoMatchVO {
  cardId: number
  frontContent: string
  suggestedChapterId: number
  suggestedChapterName: string
  matchedTagName?: string
  applied: boolean
}

export interface FavoriteToggleVO {
  favorited: boolean
  totalCount: number
}

export interface FavoriteCheckVO {
  cardId: number
  favorited: boolean
}

export interface FavoriteCardVO {
  cardId: number
  subjectId: number
  subjectName?: string
  chapterId?: number
  cardType?: string
  clozeCount?: number
  frontContent: string
  backContent: string
  status?: number
  remark?: string
  favoriteTime?: string
}

export interface WrongBookExportVO {
  fileName: string
  content: string
  mimeType: string
  cardCount: number
}

export interface FavoriteExportVO {
  fileName: string
  content: string
  mimeType: string
  cardCount: number
}

export interface WrongBookSummaryVO {
  totalCount: number
  todayDismissed: number
  subjectCounts: Array<{ subjectId: number; subjectName: string; count: number }>
}

export interface WrongCardVO {
  cardId: number
  subjectId: number
  subjectName?: string
  chapterId?: number
  frontContent: string
  backContent: string
  cardType?: string
  clozeCount?: number
  status?: number
  failStreak?: number
  lastQuality?: number
  lastStudyTime?: string
}

export interface UserDeckVO {
  deckId: number
  userId: number
  deckName: string
  description?: string
  coverTheme?: string
  isPublic: number
  shareCode?: string
  cloneCount: number
  cardCount: number
  masteredCount: number
  createTime?: string
}

export interface DeckCardVO {
  cardId: number
  subjectId: number
  subjectName?: string
  frontContent: string
  backContent: string
  cardType?: string
  clozeCount?: number
  sortOrder: number
  status?: number
}

export interface DeckShareVO {
  deckId: number
  deckName: string
  description?: string
  coverTheme?: string
  cloneCount: number
  cardCount: number
  sampleCards: DeckCardVO[]
}

export interface QuizStartDTO {
  mode: 'WEAK_FIRST' | 'CHAPTER' | 'DECK' | 'RANDOM'
  subjectId?: number
  chapterId?: number
  deckId?: number
  count: number
  timeLimitSec?: number
}

export interface QuizItemVO {
  seqNo: number
  cardId: number
  subjectId?: number
  chapterId?: number
  cardType?: string
  frontContent: string
  backContent: string
}

export interface QuizStartVO {
  sessionId: number
  mode: string
  totalCount: number
  timeLimitSec?: number
  items: QuizItemVO[]
}

export interface QuizReportVO {
  sessionId: number
  mode: string
  totalCount: number
  answeredCount: number
  correctCount: number
  fuzzyCount: number
  wrongCount: number
  score: number
  timeLimitSec?: number
  timeSpentSec: number
  startTime?: string
  finishTime?: string
  chapterAccuracy: Array<{ chapterId: number; chapterName: string; total: number; correct: number; accuracy: number }>
  subjectAccuracy: Array<{ subjectId: number; subjectName: string; total: number; correct: number; accuracy: number }>
  slowestCards: Array<{ cardId: number; frontContent: string; timeSpentSec: number; resultStatus: number }>
  wrongCardIds: number[]
}

export interface QuizHistoryVO {
  sessionId: number
  mode: string
  subjectId?: number
  chapterId?: number
  deckId?: number
  totalCount: number
  answeredCount: number
  correctCount: number
  score: number
  status: string
  startTime: string
  finishTime?: string
}

// ==================== 章节目录树 ====================

export const getChapterTree = (subjectId: number) =>
  request.get<any, { data: ChapterTreeVO[] }>('/chapter/tree', { params: { subjectId } })

export const createChapter = (data: ChapterDTO) =>
  request.post<any, { data: number }>('/chapter', data)

// ==================== v4.9 API 收口（音频/冲刺/薄弱标签/统一搜索/简答批改） ====================

export const getAudioPlaylist = (params?: { subjectId?: number; chapterId?: number; limit?: number }) =>
  request.get<any, { data: any[] }>('/learning/audio-playlist', { params })

export const getSprintRiskReport = (params?: { subjectId?: number; topK?: number }) =>
  request.get<any, { data: { highRiskCount: number; mediumRiskCount: number; totalReturned: number; items: any[] } }>(
    '/learning/sprint/risk-report',
    { params }
  )

export const getSprintCheatSheet = (params?: { subjectId?: number; topK?: number }) =>
  request.get<any, { data: string }>('/learning/sprint/cheat-sheet', { params })

export const getWeakTags = (params?: { subjectId?: number; limit?: number }) =>
  request.get<any, { data: any[] }>('/learning/stats/weak-tags', { params })

export const unifiedSearch = (q: string, params?: { subjectId?: number; limit?: number }) =>
  request.get<any, { data: any }>('/learning/search', { params: { q, ...(params || {}) } })

export const gradeExamEssay = (attemptId: number, data: { questionId: number; userAnswer?: string }) =>
  request.post<any, { data: any }>(`/learning/exam/attempts/${attemptId}/grade-essay`, data)

export interface DeckImportTextResultVO {
  detectedFormat: string
  createdCount: number
  skippedCount: number
  totalInDeck: number
  truncated: boolean
  errors: string[]
}

export const previewDeckImport = (data: { content: string; fileName?: string; format?: string }) =>
  request.post<any, { data: { detectedFormat: string; totalParsed: number; truncated: boolean; items: any[]; errors: string[] } }>(
    '/learning/deck/parse-preview',
    data
  )

export const importDeckText = (
  deckId: number,
  data: { content: string; fileName?: string; format?: string; subjectId?: number; skipDuplicates?: boolean }
) =>
  request.post<any, { data: DeckImportTextResultVO }>(
    `/learning/deck/${deckId}/import-text`,
    data
  )

export const updateChapter = (data: ChapterDTO) =>
  request.put('/chapter', data)

export const deleteChapter = (chapterId: number) =>
  request.delete(`/chapter/${chapterId}`)

export const assignCardsToChapter = (data: { chapterId: number; cardIds: number[] }) =>
  request.post<any, { data: number }>('/chapter/assign-cards', data)

export const autoMatchChapters = (subjectId: number, dryRun = true) =>
  request.post<any, { data: ChapterAutoMatchVO[] }>('/chapter/auto-match', { subjectId, dryRun })

// ==================== 收藏夹 ====================

export const toggleFavorite = (data: { cardId: number; remark?: string }) =>
  request.post<any, { data: FavoriteToggleVO }>('/learning/favorite/toggle', data)

export const checkFavorites = (cardIds: number[]) =>
  request.get<any, { data: FavoriteCheckVO[] }>('/learning/favorite/check', {
    params: { cardIds: cardIds.join(',') }
  })

export const getFavoriteList = (params: { subjectId?: number; pageNum?: number; pageSize?: number }) =>
  request.get<any, { data: { records: FavoriteCardVO[]; total: number } }>('/learning/favorite/list', { params })

export const exportFavorites = (subjectId?: number) =>
  request.get<any, { data: FavoriteExportVO }>('/learning/favorite/export', {
    params: subjectId ? { subjectId } : {}
  })

// ==================== 错题本 ====================

export const getWrongBookSummary = () =>
  request.get<any, { data: WrongBookSummaryVO }>('/learning/wrong-book/summary')

export const getWrongBookList = (params: {
  subjectId?: number
  chapterId?: number
  sortBy?: 'failStreak' | 'recent'
  pageNum?: number
  pageSize?: number
}) => request.get<any, { data: { records: WrongCardVO[]; total: number } }>('/learning/wrong-book/list', { params })

export const dismissWrongCard = (cardId: number) =>
  request.post(`/learning/wrong-book/dismiss/${cardId}`)

export const batchDismissWrongCards = (cardIds: number[]) =>
  request.post<any, { data: number }>('/learning/wrong-book/batch-dismiss', { cardIds })

export const exportWrongBook = (subjectId?: number) =>
  request.get<any, { data: WrongBookExportVO }>('/learning/wrong-book/export', {
    params: subjectId ? { subjectId } : {}
  })

export const updateFavoriteRemark = (cardId: number, remark: string) =>
  request.put(`/learning/favorite/${cardId}/remark`, { remark })

export interface WrongWeeklyDigestVO {
  rangeStart: string
  rangeEnd: string
  totalWrongCount: number
  recentWrongCount: number
  repeatFailCount: number
  suggestedDailyCards: number
  advice: string
  subjectShares: Array<{ subjectId: number; subjectName: string; count: number; percent: number }>
  topRepeatCards: Array<{
    cardId: number
    subjectId: number
    subjectName?: string
    frontContent: string
    failStreak: number
    lastStudyTime: string
  }>
}

export const getWrongWeeklyDigest = () =>
  request.get<any, { data: WrongWeeklyDigestVO }>('/learning/wrong-book/weekly-digest')

// ==================== 自定义卡组 ====================

export const getDeckList = () =>
  request.get<any, { data: UserDeckVO[] }>('/learning/deck/list')

export const createDeck = (data: { deckName: string; description?: string; coverTheme?: string; isPublic?: number }) =>
  request.post<any, { data: UserDeckVO }>('/learning/deck', data)

export const updateDeck = (deckId: number, data: { deckName: string; description?: string; coverTheme?: string; isPublic?: number }) =>
  request.put(`/learning/deck/${deckId}`, data)

export const deleteDeck = (deckId: number) =>
  request.delete(`/learning/deck/${deckId}`)

export const getDeckCards = (deckId: number) =>
  request.get<any, { data: DeckCardVO[] }>(`/learning/deck/${deckId}/cards`)

export const addDeckCards = (deckId: number, cardIds: number[]) =>
  request.post<any, { data: number }>(`/learning/deck/${deckId}/cards`, cardIds)

export const removeDeckCards = (deckId: number, cardIds: number[]) =>
  request.delete<any, { data: number }>(`/learning/deck/${deckId}/cards`, { data: cardIds })

export const previewDeckShare = (shareCode: string) =>
  request.get<any, { data: DeckShareVO }>(`/learning/deck/share/${shareCode}`)

export const cloneDeck = (shareCode: string) =>
  request.post<any, { data: UserDeckVO }>(`/learning/deck/clone/${shareCode}`)

export const createDeckFromWrongBook = (data?: { subjectId?: number; deckName?: string; limit?: number }) =>
  request.post<any, { data: UserDeckVO }>('/learning/deck/from-wrong-book', data || {})

export const createDeckFromFavorites = (data?: { subjectId?: number; deckName?: string; limit?: number }) =>
  request.post<any, { data: UserDeckVO }>('/learning/deck/from-favorites', data || {})

export const mergeDecks = (targetDeckId: number, sourceDeckId: number) =>
  request.post<any, { data: UserDeckVO }>(`/learning/deck/${targetDeckId}/merge-from/${sourceDeckId}`)

export const pruneMasteredFromDeck = (deckId: number) =>
  request.post<any, { data: UserDeckVO }>(`/learning/deck/${deckId}/prune-mastered`)

// ==================== 冲刺快测 ====================

export const startQuiz = (data: QuizStartDTO) =>
  request.post<any, { data: QuizStartVO }>('/learning/quiz/start', data)

export const answerQuiz = (sessionId: number, data: { seqNo: number; resultStatus: number; timeSpentSec?: number }) =>
  request.post(`/learning/quiz/${sessionId}/answer`, data)

export const finishQuiz = (sessionId: number, syncToSm2 = false) =>
  request.post<any, { data: QuizReportVO }>(`/learning/quiz/${sessionId}/finish`, null, {
    params: { syncToSm2 }
  })

export const getQuizHistory = (pageNum = 1, pageSize = 20) =>
  request.get<any, { data: { records: QuizHistoryVO[]; total: number } }>('/learning/quiz/history', {
    params: { pageNum, pageSize }
  })

export const getQuizReport = (sessionId: number) =>
  request.get<any, { data: QuizReportVO }>(`/learning/quiz/${sessionId}/report`)
