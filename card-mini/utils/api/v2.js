/**
 * v1.9 - v2.3 扩展领域 API 模块（FSRS/路线图、真题模考、知识图谱、卡组广场、自习室、语音听背、考前风险）
 * 通过工厂函数注入统一 request 拦截器，避免循环依赖。
 */
const createV2Apis = (request) => ({
  // v1.9 FSRS-4.5 与自适应备考路线图
  previewFsrsCard: (cardId) => request({ url: `/learning/fsrs/preview/${cardId}`, needAuth: true }),
  getFsrsForecast: (params = {}) => request({ url: '/learning/fsrs/retention-forecast', data: params, needAuth: true }),
  migrateToFsrs: (data = {}) => request({ url: '/learning/fsrs/migrate', method: 'POST', data, needAuth: true }),
  getFsrsSettings: () => request({ url: '/learning/fsrs/settings', needAuth: true }),
  updateFsrsSettings: (data) => request({ url: '/learning/fsrs/settings', method: 'PUT', data, needAuth: true }),
  getActiveRoadmap: () => request({ url: '/learning/roadmap/active', needAuth: true }),
  getTodayRoadmapTasks: () => request({ url: '/learning/roadmap/today', needAuth: true }),
  createRoadmap: (data) => request({ url: '/learning/roadmap', method: 'POST', data, needAuth: true }),
  replanRoadmap: (data = {}) => request({ url: '/learning/roadmap/replan', method: 'POST', data, needAuth: true }),
  deleteRoadmap: (roadmapId) => request({ url: `/learning/roadmap/${roadmapId}`, method: 'DELETE', needAuth: true }),

  // v2.0 真题模考、知识图谱与 FSRS 校准
  calibrateFsrs: () => request({ url: '/learning/fsrs/calibrate', method: 'POST', needAuth: true }),
  listExamPapers: (subjectId) => request({ url: '/learning/exam/papers', data: subjectId ? { subjectId } : {}, needAuth: true }),
  startExamAttempt: (paperId) => request({ url: '/learning/exam/attempts/start', method: 'POST', data: { paperId }, needAuth: true }),
  saveExamAnswer: (attemptId, data) => request({ url: `/learning/exam/attempts/${attemptId}/save`, method: 'POST', data, needAuth: true }),
  submitExamAttempt: (attemptId) => request({ url: `/learning/exam/attempts/${attemptId}/submit`, method: 'POST', needAuth: true }),
  convertExamWrongToCards: (attemptId, data = {}) => request({ url: `/learning/exam/attempts/${attemptId}/to-cards`, method: 'POST', data, needAuth: true }),
  listExamHistory: () => request({ url: '/learning/exam/history', needAuth: true }),
  getCardKnowledgeGraph: (cardId, params = {}) => request({ url: `/content/graph/card/${cardId}`, data: params }),
  getSubjectKnowledgeGraph: (subjectId, params = {}) => request({ url: `/content/graph/subject/${subjectId}`, data: params }),
  findSimilarCards: (cardId, topK = 5) => request({ url: `/content/graph/similar/${cardId}`, data: { topK } }),

  // v2.1 卡组广场、研友自习室与共创激励
  listPlazaDecks: (params = {}) => request({ url: '/learning/plaza/decks', data: params }),
  toggleDeckSubscribe: (deckId) => request({ url: `/learning/plaza/decks/${deckId}/subscribe`, method: 'POST', needAuth: true }),
  ratePlazaDeck: (deckId, rating) => request({ url: `/learning/plaza/decks/${deckId}/rate`, method: 'POST', data: { rating }, needAuth: true }),
  syncDeckSubscription: (deckId) => request({ url: `/learning/plaza/decks/${deckId}/sync`, method: 'POST', needAuth: true }),
  listMySubscriptions: () => request({ url: '/learning/plaza/subscriptions', needAuth: true }),
  listStudyGroups: (params = {}) => request({ url: '/community/groups', data: params, needAuth: true }),
  createStudyGroup: (data) => request({ url: '/community/groups', method: 'POST', data, needAuth: true }),
  joinStudyGroup: (data) => request({ url: '/community/groups/join', method: 'POST', data, needAuth: true }),
  leaveStudyGroup: (groupId) => request({ url: `/community/groups/${groupId}/leave`, method: 'POST', needAuth: true }),
  checkinStudyGroup: (groupId, data = {}) => request({ url: `/community/groups/${groupId}/checkin`, method: 'POST', data, needAuth: true }),
  getStudyGroupRanking: (groupId) => request({ url: `/community/groups/${groupId}/ranking`, needAuth: true }),
  listMyContributions: () => request({ url: '/community/contributions/my', needAuth: true }),

  // v2.2 AI 简答批改、语义图谱联动与语音听背
  gradeExamEssays: (attemptId) => request({ url: `/learning/exam/attempts/${attemptId}/grade-essay`, method: 'POST', needAuth: true }),
  suggestGraphEdges: (subjectId, params = {}) => request({ url: `/content/graph/suggest-edges/${subjectId}`, data: params }),
  getAudioPlaylist: (params = {}) => request({ url: '/learning/audio-playlist', data: params }),

  // v2.3 考前高危遗忘预测与速查讲义
  getSprintRiskReport: (params = {}) => request({ url: '/learning/sprint/risk-report', data: params, needAuth: true }),
  getSprintCheatSheet: (params = {}) => request({ url: '/learning/sprint/cheat-sheet', data: params, needAuth: true }),

  // v2.9 专注番茄钟、备考就绪度与阶段战报
  startFocusSession: (data = {}) => request({ url: '/learning/focus/start', method: 'POST', data, needAuth: true }),
  finishFocusSession: (sessionId, data = {}) => request({ url: `/learning/focus/${sessionId}/finish`, method: 'POST', data, needAuth: true }),
  getFocusSummary: () => request({ url: '/learning/focus/summary', needAuth: true }),
  getReadiness: () => request({ url: '/learning/readiness', needAuth: true }),
  getMilestoneCard: (range = '30d') => request({ url: '/learning/report/milestone-card', data: { range }, needAuth: true }),

  // v3.0 多轮 AI 苏格拉底私教与实时自习室伴学
  listTutorSessions: () => request({ url: '/ai/tutor/sessions', needAuth: true }),
  createTutorSession: (data = {}) => request({ url: '/ai/tutor/sessions', method: 'POST', data, needAuth: true }),
  listTutorMessages: (sessionId) => request({ url: `/ai/tutor/sessions/${sessionId}/messages`, needAuth: true }),
  sendTutorMessage: (sessionId, content, stageCode) => request({
    url: `/ai/tutor/sessions/${sessionId}/messages`,
    method: 'POST',
    data: stageCode ? { content, stageCode } : { content },
    needAuth: true
  }),
  deleteTutorSession: (sessionId) => request({ url: `/ai/tutor/sessions/${sessionId}`, method: 'DELETE', needAuth: true }),
  summarizeTutorSession: (sessionId) => request({ url: `/ai/tutor/sessions/${sessionId}/summarize`, method: 'POST', needAuth: true }),
  clearTutorSummary: (sessionId) => request({ url: `/ai/tutor/sessions/${sessionId}/summary`, method: 'DELETE', needAuth: true }),
  updateTutorSettings: (sessionId, data) => request({ url: `/ai/tutor/sessions/${sessionId}/settings`, method: 'PUT', data, needAuth: true }),
  getStudyHistoryCards: (params = {}) => request({ url: '/miniprogram/study-history/cards', data: params, needAuth: true }),
  getStudyHistoryByCard: (cardId) => request({ url: `/miniprogram/study-history/card/${cardId}`, needAuth: true }),
  getGroupPresence: (groupId) => request({ url: `/community/groups/${groupId}/presence`, needAuth: true }),
  cheerGroupMember: (groupId, targetUserId) => request({ url: `/community/groups/${groupId}/cheer`, method: 'POST', data: { targetUserId }, needAuth: true }),

  // v3.2 多考期路线图、ICS 日历导出与错题周报
  listRoadmaps: () => request({ url: '/learning/roadmap/list', needAuth: true }),
  activateRoadmap: (roadmapId) => request({ url: `/learning/roadmap/${roadmapId}/activate`, method: 'POST', needAuth: true }),
  exportRoadmapIcs: () => request({ url: '/learning/roadmap/export-ics', needAuth: true }),
  getWrongWeeklyDigest: () => request({ url: '/learning/wrong-book/weekly-digest', needAuth: true }),

  // v3.3 每日备考晨报与多维动态筛卡
  getTodayBriefing: () => request({ url: '/learning/briefing/today', needAuth: true }),
  smartFilterCards: (params = {}) => request({ url: '/learning/cards/smart-filter', data: params, needAuth: true }),

  // v3.4 跨章节薄弱标签诊断
  getWeakTags: (params = {}) => request({ url: '/learning/stats/weak-tags', data: params, needAuth: true }),

  // v3.5 全局统一搜索
  unifiedSearch: (params = {}) => request({ url: '/learning/search', data: params, needAuth: true }),

  // v3.6 + v3.7 模考断点续考与放弃
  resumeExamAttempt: (attemptId) => request({ url: `/learning/exam/attempts/${attemptId}`, needAuth: true }),
  listInProgressAttempts: () => request({ url: '/learning/exam/attempts/in-progress', needAuth: true }),
  discardExamAttempt: (attemptId) => request({ url: `/learning/exam/attempts/${attemptId}`, method: 'DELETE', needAuth: true }),

  // v3.8 错题批量清零与 Markdown 复盘导出
  batchDismissWrongCards: (cardIds) => request({ url: '/learning/wrong-book/batch-dismiss', method: 'POST', data: { cardIds }, needAuth: true }),
  exportWrongBook: (subjectId) => request({ url: '/learning/wrong-book/export', data: subjectId ? { subjectId } : {}, needAuth: true }),

  // v3.9 错题一键打包为专项卡组
  createDeckFromWrongBook: (data = {}) => request({ url: '/learning/deck/from-wrong-book', method: 'POST', data, needAuth: true }),

  // v4.0 收藏夹一键打包为专项卡组
  createDeckFromFavorites: (data = {}) => request({ url: '/learning/deck/from-favorites', method: 'POST', data, needAuth: true }),

  // v4.1 收藏夹备注更新与 Markdown 导出
  updateFavoriteRemark: (cardId, remark) => request({ url: `/learning/favorite/${cardId}/remark`, method: 'PUT', data: { remark }, needAuth: true }),
  exportFavorites: (subjectId) => request({ url: '/learning/favorite/export', data: subjectId ? { subjectId } : {}, needAuth: true }),

  // v4.5 自定义卡组一键合并
  mergeDecks: (targetDeckId, sourceDeckId) => request({ url: `/learning/deck/${targetDeckId}/merge-from/${sourceDeckId}`, method: 'POST', needAuth: true }),

  // v4.6 一键移出卡组内已掌握卡片
  pruneMasteredFromDeck: (deckId) => request({ url: `/learning/deck/${deckId}/prune-mastered`, method: 'POST', needAuth: true }),
  // v4.7 模考错题一键打包专项卡组
  createDeckFromExamAttempt: (attemptId) => request({ url: `/learning/deck/from-exam/${attemptId}`, method: 'POST', needAuth: true }),
  // v5.0 卡组文本导入预演
  previewDeckImport: (data) => request({ url: '/learning/deck/parse-preview', method: 'POST', data, needAuth: true }),
  // v5.1 卡组文本一键入库
  importDeckText: (deckId, data) => request({ url: `/learning/deck/${deckId}/import-text`, method: 'POST', data, needAuth: true })
})

module.exports = { createV2Apis }
