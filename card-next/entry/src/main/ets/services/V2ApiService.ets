// v2.x - v5.x API Service (VO models extracted to V2Models.ets in v5.5)
import { HttpService } from './HttpService'
import {
  V2MapResult, V2FsrsCardPreviewVO, V2FsrsForecastVO, V2FsrsProfileVO, V2FsrsRescheduleVO,
  V2FsrsCalibrateResultVO, V2FsrsMigrateResultVO, V2FsrsSettingsVO,
  V2RoadmapSummaryVO, V2RoadmapDetailVO, V2RoadmapTodayVO,
  V2ExamPaperVO, V2ExamStartVO, V2ExamReportVO, V2ExamAttemptVO, V2ExamAttemptSummaryVO,
  V2CardGraphVO, V2SubjectGraphVO, V2GraphEdgeVO, V2KnowledgeGraphVO,
  V2RagAskVO, V2PlazaDeckVO, V2PlazaImportVO,
  V2ReferralVO, V2StudyGroupVO, V2GroupRankingVO, V2EssayGradeVO,
  V2RelatedCardVO, V2SimilarCardVO, V2AudioPlaylistVO, V2AudioPlaylistItemVO,
  V2SprintRiskReportVO, V2SprintCheatSheetVO, V2FocusSessionVO, V2FocusGroupVO,
  V3TutorSessionVO, V3TutorMessageVO, V3TutorReplyVO, V3GroupPresenceVO, V3GroupCheerVO,
  V3RoadmapListItemVO, V3RoadmapDetailVO, V3IcsExportVO, V3WrongWeeklyDigestVO,
  V3DailyBriefingVO, V3SmartFilterCardVO, V3WeakTagVO, V3UnifiedSearchVO
} from './V2Models'
export * from './V2Models'

export class V2ApiService {
  // ---------- v1.9 FSRS ----------
  static async fsrsPreview(cardId: number): Promise<V2FsrsCardPreviewVO | null> {
    const res = await HttpService.get<V2FsrsCardPreviewVO>(`/learning/fsrs/preview/${cardId}`)
    return res.data
  }

  static async fsrsForecast(days: number = 14, simulateRetention?: number): Promise<V2FsrsForecastVO | null> {
    const params: Record<string, string | number> = { days }
    if (simulateRetention !== undefined) { params['simulateRetention'] = simulateRetention }
    const res = await HttpService.get<V2FsrsForecastVO>('/learning/fsrs/retention-forecast', params)
    return res.data
  }

  static async fsrsMigrate(body?: Record<string, string | number>): Promise<V2FsrsMigrateResultVO | null> {
    const res = await HttpService.post<V2FsrsMigrateResultVO>('/learning/fsrs/migrate', body)
    return res.data
  }

  static async fsrsSettings(): Promise<V2FsrsSettingsVO | null> {
    const res = await HttpService.get<V2FsrsSettingsVO>('/learning/fsrs/settings')
    return res.data
  }

  static async fsrsUpdateSettings(body: Record<string, string | number>): Promise<V2FsrsSettingsVO | null> {
    const res = await HttpService.put<V2FsrsSettingsVO>('/learning/fsrs/settings', body)
    return res.data
  }

  static async fsrsCalibrate(): Promise<V2FsrsCalibrateResultVO | null> {
    const res = await HttpService.post<V2FsrsCalibrateResultVO>('/learning/fsrs/calibrate')
    return res.data
  }

  // ---------- v1.9 路线图 ----------
  static async roadmapToday(): Promise<V2RoadmapTodayVO | null> {
    const res = await HttpService.get<V2RoadmapTodayVO>('/learning/roadmap/today')
    return res.data
  }

  static async roadmapActive(): Promise<V2RoadmapDetailVO | null> {
    const res = await HttpService.get<V2RoadmapDetailVO>('/learning/roadmap/active')
    return res.data
  }

  static async roadmapCreate(body: Record<string, Object>): Promise<V2RoadmapDetailVO | null> {
    const res = await HttpService.post<V2RoadmapDetailVO>('/learning/roadmap', body)
    return res.data
  }

  static async roadmapReplan(body?: Record<string, Object>): Promise<V2RoadmapDetailVO | null> {
    const res = await HttpService.post<V2RoadmapDetailVO>('/learning/roadmap/replan', body)
    return res.data
  }

  static async roadmapDelete(roadmapId: number): Promise<void> {
    await HttpService.delete<void>(`/learning/roadmap/${roadmapId}`)
  }

  // ---------- v2.0 真题模考 ----------
  static async examPapers(subjectId?: number): Promise<V2ExamPaperVO[]> {
    const params: Record<string, string | number> = {}
    if (subjectId !== undefined) { params['subjectId'] = subjectId }
    const res = await HttpService.get<V2ExamPaperVO[]>('/learning/exam/papers', params)
    return res.data || []
  }

  static async examStart(paperId: number): Promise<V2ExamStartVO | null> {
    const res = await HttpService.post<V2ExamStartVO>('/learning/exam/attempts/start', { 'paperId': paperId })
    return res.data
  }

  static async examSaveAnswer(attemptId: number, body: Record<string, string | number>): Promise<void> {
    await HttpService.post<void>(`/learning/exam/attempts/${attemptId}/save`, body)
  }

  static async examSubmit(attemptId: number): Promise<V2ExamReportVO | null> {
    const res = await HttpService.post<V2ExamReportVO>(`/learning/exam/attempts/${attemptId}/submit`)
    return res.data
  }

  static async examConvertWrongToCards(attemptId: number, body?: Record<string, Object>): Promise<V2MapResult | null> {
    const res = await HttpService.post<Record<string, Object>>(`/learning/exam/attempts/${attemptId}/to-cards`, body)
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  static async examGradeEssays(attemptId: number): Promise<V2MapResult | null> {
    const res = await HttpService.post<Record<string, Object>>(`/learning/exam/attempts/${attemptId}/grade-essay`)
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  static async examHistory(): Promise<V2ExamAttemptSummaryVO[]> {
    const res = await HttpService.get<V2ExamAttemptSummaryVO[]>('/learning/exam/history')
    return res.data || []
  }

  // ---------- v3.6 + v3.7 模考断点续考与放弃 ----------
  static async listInProgressAttempts(): Promise<V2ExamAttemptSummaryVO[]> {
    const res = await HttpService.get<V2ExamAttemptSummaryVO[]>('/learning/exam/attempts/in-progress')
    return res.data || []
  }

  static async resumeExamAttempt(attemptId: number): Promise<V2ExamStartVO | null> {
    const res = await HttpService.get<V2ExamStartVO>(`/learning/exam/attempts/${attemptId}`)
    return res.data
  }

  static async discardExamAttempt(attemptId: number): Promise<void> {
    await HttpService.delete<void>(`/learning/exam/attempts/${attemptId}`)
  }

  // ---------- v3.8 + v3.9 错题本批量操作、导出、收藏备注与错题打包卡组 ----------
  static async batchDismissWrongCards(cardIds: number[]): Promise<number> {
    const res = await HttpService.post<number>('/learning/wrong-book/batch-dismiss', { cardIds })
    return res.data ?? 0
  }

  static async exportWrongBook(subjectId?: number): Promise<V2MapResult | null> {
    const params: Record<string, string | number> = {}
    if (subjectId !== undefined) { params['subjectId'] = subjectId }
    const res = await HttpService.get<Record<string, Object>>('/learning/wrong-book/export', params)
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  static async updateFavoriteRemark(cardId: number, remark: string): Promise<void> {
    await HttpService.put<void>(`/learning/favorite/${cardId}/remark`, { remark })
  }

  static async createDeckFromWrongBook(body?: Record<string, Object>): Promise<V2MapResult | null> {
    const res = await HttpService.post<Record<string, Object>>('/learning/deck/from-wrong-book', body)
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  // ---------- v4.0 收藏夹一键打包为专项卡组 ----------
  static async createDeckFromFavorites(body?: Record<string, Object>): Promise<V2MapResult | null> {
    const res = await HttpService.post<Record<string, Object>>('/learning/deck/from-favorites', body)
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  // ---------- v4.1 收藏夹 Markdown 导出 ----------
  static async exportFavorites(subjectId?: number): Promise<V2MapResult | null> {
    const params: Record<string, string | number> = {}
    if (subjectId !== undefined) { params['subjectId'] = subjectId }
    const res = await HttpService.get<Record<string, Object>>('/learning/favorite/export', params)
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  // ---------- v4.5 自定义卡组一键合并 ----------
  static async mergeDecks(targetDeckId: number, sourceDeckId: number): Promise<V2MapResult | null> {
    const res = await HttpService.post<Record<string, Object>>(`/learning/deck/${targetDeckId}/merge-from/${sourceDeckId}`)
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  // ---------- v4.6 一键移出卡组内已掌握卡片 ----------
  static async pruneMasteredFromDeck(deckId: number): Promise<V2MapResult | null> {
    const res = await HttpService.post<Record<string, Object>>(`/learning/deck/${deckId}/prune-mastered`)
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  static async createDeckFromExamAttempt(attemptId: number): Promise<V2MapResult | null> {
    const res = await HttpService.post<Record<string, Object>>(`/learning/deck/from-exam/${attemptId}`)
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  static async previewDeckImport(body: Record<string, string>): Promise<V2MapResult | null> {
    const res = await HttpService.post<Record<string, Object>>('/learning/deck/parse-preview', body)
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  static async importDeckText(deckId: number, body: Record<string, Object>): Promise<V2MapResult | null> {
    const res = await HttpService.post<Record<string, Object>>(`/learning/deck/${deckId}/import-text`, body)
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  // ---------- v5.3 全端契约对齐 ----------
  static async exportDeck(deckId: number, format: string = 'MARKDOWN'): Promise<V2MapResult | null> {
    const res = await HttpService.get<Record<string, Object>>(`/learning/deck/${deckId}/export`, { format })
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  static async exportMemoryBackup(): Promise<V2MapResult | null> {
    const res = await HttpService.get<Record<string, Object>>('/learning/backup/export')
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  static async restoreMemoryBackup(body: Record<string, Object>): Promise<V2MapResult | null> {
    const res = await HttpService.post<Record<string, Object>>('/learning/backup/restore', body)
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  static async smartReviewQueue(): Promise<V2MapResult | null> {
    const res = await HttpService.get<Record<string, Object>>('/learning/smart-review/queue')
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  static async smartReviewProfile(): Promise<V2MapResult | null> {
    const res = await HttpService.get<Record<string, Object>>('/learning/smart-review/profile')
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  static async smartReviewRebalance(spreadDays: number = 5): Promise<V2MapResult | null> {
    const res = await HttpService.post<Record<string, Object>>('/learning/smart-review/rebalance', { spreadDays })
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  static async pullOfflineSyncPack(subjectId?: number, deckId?: number, updatedAfter?: string): Promise<V2MapResult | null> {
    const params: Record<string, string | number> = {}
    if (subjectId !== undefined) { params['subjectId'] = subjectId }
    if (deckId !== undefined) { params['deckId'] = deckId }
    if (updatedAfter !== undefined) { params['updatedAfter'] = updatedAfter }
    const res = await HttpService.get<Record<string, Object>>('/learning/sync/pack', params)
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  // ---------- v2.0 知识图谱 ----------
  static async graphCard(cardId: number, depth: number = 2, maxNodes: number = 30): Promise<V2KnowledgeGraphVO | null> {
    const res = await HttpService.get<V2KnowledgeGraphVO>(`/content/graph/card/${cardId}`, { depth, maxNodes })
    return res.data
  }

  static async graphSubject(subjectId: number, chapterId?: number, edgeType?: string, maxNodes: number = 50): Promise<V2KnowledgeGraphVO | null> {
    const params: Record<string, string | number> = { maxNodes }
    if (chapterId !== undefined) { params['chapterId'] = chapterId }
    if (edgeType !== undefined) { params['edgeType'] = edgeType }
    const res = await HttpService.get<V2KnowledgeGraphVO>(`/content/graph/subject/${subjectId}`, params)
    return res.data
  }

  static async graphSimilar(cardId: number, topK: number = 5): Promise<V2SimilarCardVO[]> {
    const res = await HttpService.get<V2SimilarCardVO[]>(`/content/graph/similar/${cardId}`, { topK })
    return res.data || []
  }

  static async graphSuggestEdges(subjectId: number, minSimilarity: number = 0.35, limit: number = 20): Promise<Record<string, Object>[]> {
    const res = await HttpService.get<Record<string, Object>[]>(`/content/graph/suggest-edges/${subjectId}`, { minSimilarity, limit })
    return res.data || []
  }

  static async graphAddEdge(body: Record<string, Object>): Promise<V2GraphEdgeVO | null> {
    const res = await HttpService.post<V2GraphEdgeVO>('/content/graph/edges', body)
    return res.data
  }

  static async graphDeleteEdge(edgeId: number): Promise<void> {
    await HttpService.delete<void>(`/content/graph/edges/${edgeId}`)
  }

  static async graphRebuildEmbeddings(subjectId?: number): Promise<V2MapResult | null> {
    const params: Record<string, string | number> = {}
    if (subjectId !== undefined) { params['subjectId'] = subjectId }
    const res = await HttpService.post<Record<string, Object>>('/content/graph/embeddings/rebuild', undefined, params)
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  // ---------- v2.1 卡组广场与自习室 ----------
  static async plazaDecks(subjectId?: number, keyword?: string, sortBy: string = 'hot'): Promise<V2PlazaDeckVO[]> {
    const params: Record<string, string | number> = { sortBy }
    if (subjectId !== undefined) { params['subjectId'] = subjectId }
    if (keyword !== undefined) { params['keyword'] = keyword }
    const res = await HttpService.get<V2PlazaDeckVO[]>('/learning/plaza/decks', params)
    return res.data || []
  }

  static async plazaToggleSubscribe(deckId: number): Promise<V2MapResult | null> {
    const res = await HttpService.post<Record<string, Object>>(`/learning/plaza/decks/${deckId}/subscribe`)
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  static async plazaRateDeck(deckId: number, rating: number): Promise<V2PlazaDeckVO | null> {
    const res = await HttpService.post<V2PlazaDeckVO>(`/learning/plaza/decks/${deckId}/rate`, { 'rating': rating })
    return res.data
  }

  static async plazaSyncDeck(deckId: number): Promise<V2MapResult | null> {
    const res = await HttpService.post<Record<string, Object>>(`/learning/plaza/decks/${deckId}/sync`)
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  static async plazaSubscriptions(): Promise<V2PlazaDeckVO[]> {
    const res = await HttpService.get<V2PlazaDeckVO[]>('/learning/plaza/subscriptions')
    return res.data || []
  }

  static async groupList(subjectId?: number, mineOnly: boolean = false): Promise<V2StudyGroupVO[]> {
    const params: Record<string, string | number> = { mineOnly: mineOnly ? 'true' : 'false' }
    if (subjectId !== undefined) { params['subjectId'] = subjectId }
    const res = await HttpService.get<V2StudyGroupVO[]>('/community/groups', params)
    return res.data || []
  }

  static async groupCreate(body: Record<string, Object>): Promise<V2StudyGroupVO | null> {
    const res = await HttpService.post<V2StudyGroupVO>('/community/groups', body)
    return res.data
  }

  static async groupJoin(body: Record<string, Object>): Promise<V2StudyGroupVO | null> {
    const res = await HttpService.post<V2StudyGroupVO>('/community/groups/join', body)
    return res.data
  }

  static async groupLeave(groupId: number): Promise<void> {
    await HttpService.post<void>(`/community/groups/${groupId}/leave`)
  }

  static async groupCheckin(groupId: number, body?: Record<string, Object>): Promise<V2MapResult | null> {
    const res = await HttpService.post<Record<string, Object>>(`/community/groups/${groupId}/checkin`, body)
    return res.data ? { code: res.code, message: res.message, data: res.data } : null
  }

  static async groupRanking(groupId: number): Promise<V2GroupRankingVO | null> {
    const res = await HttpService.get<V2GroupRankingVO>(`/community/groups/${groupId}/ranking`)
    return res.data
  }

  // ---------- v2.2 语音听背 ----------
  static async audioPlaylist(subjectId?: number, chapterId?: number, limit: number = 20): Promise<V2AudioPlaylistItemVO[]> {
    const params: Record<string, string | number> = { limit }
    if (subjectId !== undefined) { params['subjectId'] = subjectId }
    if (chapterId !== undefined) { params['chapterId'] = chapterId }
    const res = await HttpService.get<V2AudioPlaylistItemVO[]>('/learning/audio-playlist', params)
    return res.data || []
  }

  // ---------- v2.3 考前高危预测 ----------
  static async sprintRiskReport(subjectId?: number, topK: number = 20): Promise<V2SprintRiskReportVO | null> {
    const params: Record<string, string | number> = { topK }
    if (subjectId !== undefined) { params['subjectId'] = subjectId }
    const res = await HttpService.get<V2SprintRiskReportVO>('/learning/sprint/risk-report', params)
    return res.data
  }

  static async sprintCheatSheet(subjectId?: number, topK: number = 30): Promise<string> {
    const params: Record<string, string | number> = { topK }
    if (subjectId !== undefined) { params['subjectId'] = subjectId }
    const res = await HttpService.get<string>('/learning/sprint/cheat-sheet', params)
    return res.data || ''
  }

  // ---------- v2.9 专注番茄钟、备考就绪度与阶段战报 ----------
  static async focusStart(body?: Record<string, Object>): Promise<V2FocusSessionVO | null> {
    const res = await HttpService.post<V2FocusSessionVO>('/learning/focus/start', body)
    return res.data
  }

  static async focusFinish(sessionId: number, body: Record<string, Object>): Promise<V2FocusFinishResultVO | null> {
    const res = await HttpService.post<V2FocusFinishResultVO>(`/learning/focus/${sessionId}/finish`, body)
    return res.data
  }

  static async focusSummary(): Promise<V2FocusSummaryVO | null> {
    const res = await HttpService.get<V2FocusSummaryVO>('/learning/focus/summary')
    return res.data
  }

  static async readiness(): Promise<V2ReadinessResultVO | null> {
    const res = await HttpService.get<V2ReadinessResultVO>('/learning/readiness')
    return res.data
  }

  static async milestoneCard(range: string = '30d'): Promise<V2MilestoneCardVO | null> {
    const res = await HttpService.get<V2MilestoneCardVO>('/learning/report/milestone-card', { range })
    return res.data
  }

  // ---------- v3.0 多轮 AI 私教与实时自习室伴学 ----------
  static async tutorSessions(): Promise<V3TutorSessionVO[]> {
    const res = await HttpService.get<V3TutorSessionVO[]>('/ai/tutor/sessions')
    return res.data || []
  }

  static async tutorCreateSession(body?: Record<string, Object>): Promise<V3TutorSessionVO | null> {
    const res = await HttpService.post<V3TutorSessionVO>('/ai/tutor/sessions', body)
    return res.data
  }

  static async tutorMessages(sessionId: number): Promise<V3TutorMessageVO[]> {
    const res = await HttpService.get<V3TutorMessageVO[]>(`/ai/tutor/sessions/${sessionId}/messages`)
    return res.data || []
  }

  static async tutorSendMessage(sessionId: number, content: string): Promise<V3TutorReplyVO | null> {
    const res = await HttpService.post<V3TutorReplyVO>(`/ai/tutor/sessions/${sessionId}/messages`, { content })
    return res.data
  }

  static async tutorDeleteSession(sessionId: number): Promise<void> {
    await HttpService.delete<void>(`/ai/tutor/sessions/${sessionId}`)
  }

  static async groupPresence(groupId: number): Promise<V3GroupPresenceVO | null> {
    const res = await HttpService.get<V3GroupPresenceVO>(`/community/groups/${groupId}/presence`)
    return res.data
  }

  static async groupCheer(groupId: number, targetUserId: number): Promise<V3GroupCheerVO | null> {
    const res = await HttpService.post<V3GroupCheerVO>(`/community/groups/${groupId}/cheer`, { targetUserId })
    return res.data
  }

  // ---------- v3.2 + v3.3 多考期路线图、错题周报、晨报与多维筛卡 ----------
  static async roadmapList(): Promise<V3RoadmapListItemVO[]> {
    const res = await HttpService.get<V3RoadmapListItemVO[]>('/learning/roadmap/list')
    return res.data || []
  }

  static async roadmapActivate(roadmapId: number): Promise<V3RoadmapDetailVO | null> {
    const res = await HttpService.post<V3RoadmapDetailVO>(`/learning/roadmap/${roadmapId}/activate`)
    return res.data
  }

  static async roadmapExportIcs(): Promise<V3IcsExportVO | null> {
    const res = await HttpService.get<V3IcsExportVO>('/learning/roadmap/export-ics')
    return res.data
  }

  static async wrongWeeklyDigest(): Promise<V3WrongWeeklyDigestVO | null> {
    const res = await HttpService.get<V3WrongWeeklyDigestVO>('/learning/wrong-book/weekly-digest')
    return res.data
  }

  static async todayBriefing(): Promise<V3DailyBriefingVO | null> {
    const res = await HttpService.get<V3DailyBriefingVO>('/learning/briefing/today')
    return res.data
  }

  static async smartFilterCards(params?: Record<string, string | number>): Promise<V3SmartFilterCardVO[]> {
    const res = await HttpService.get<V3SmartFilterCardVO[]>('/learning/cards/smart-filter', params)
    return res.data || []
  }

  // v3.4 跨章节薄弱标签诊断
  static async weakTags(params?: Record<string, string | number>): Promise<V3WeakTagVO[]> {
    const res = await HttpService.get<V3WeakTagVO[]>('/learning/stats/weak-tags', params)
    return res.data || []
  }

  // v3.5 全局统一搜索
  static async unifiedSearch(params?: Record<string, string | number>): Promise<V3UnifiedSearchVO | null> {
    const res = await HttpService.get<V3UnifiedSearchVO>('/learning/search', params)
    return res.data
  }

  // v6.1 全学段目录接口（公开、向后兼容）
  static async learningStages(): Promise<Record<string, Object>[]> {
    const res = await HttpService.get<Record<string, Object>[]>('/miniprogram/stages')
    return res.data || []
  }

  static async majorsByStage(stageCode?: string): Promise<Record<string, Object>[]> {
    const params: Record<string, string> = stageCode ? { stageCode } : {}
    const res = await HttpService.get<Record<string, Object>[]>('/miniprogram/majors', params)
    return res.data || []
  }
}

// ---------- v2.9 专注番茄钟 / 就绪度 / 战报 VO ----------
export class V2FocusSessionVO {
  sessionId: number = 0
  userId: number = 0
  subjectId: number | null = null
  chapterId: number | null = null
  groupId: number | null = null
  mode: string = ''
  plannedMinutes: number = 25
  actualMinutes: number = 0
  completedCards: number = 0
  status: string = ''
  startedAt: string | null = null
  finishedAt: string | null = null
}

export class V2FocusFinishResultVO {
  sessionId: number = 0
  status: string = ''
  actualMinutes: number = 0
  completedCards: number = 0
  expAwarded: number = 0
  todayAwardedCount: number = 0
}

export class V2FocusSummaryVO {
  totalSessions: number = 0
  completedSessions: number = 0
  totalMinutes: number = 0
  todayMinutes: number = 0
  todayAwardedCount: number = 0
  awardedExpToday: number = 0
  dailyAwardLimit: number = 4
  avgMinutes: number = 0
}

export class V2ReadinessResultVO {
  totalScore: number = 0
  fsrsScore: number = 0
  roadmapScore: number = 0
  examScore: number = 0
  focusScore: number = 0
  level: string = ''
  priorityDimension: string = ''
  prioritySuggestion: string = ''
  suggestions: string[] = []
}

export class V2MilestoneCardVO {
  range: string = ''
  studyDays: number = 0
  maxStreak: number = 0
  masteredCount: number = 0
  totalFocusHours: number = 0
  peakHour: string = ''
  subjectTitle: string = ''
  beatPercentile: number = 0
  generatedAt: string = ''
}

// ---------- v3.0 多轮 AI 私教 / 实时自习室 VO ----------
