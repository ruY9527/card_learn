/**
 * v6.8 - v7.4 统一题库、学习平台配置、卡片扩展资料与多模型 AI 讨论室 API（小程序端对齐）
 */
const buildQuery = (params = {}) => {
  const parts = []
  Object.keys(params).forEach((k) => {
    const v = params[k]
    if (v !== undefined && v !== null && v !== '') {
      parts.push(`${encodeURIComponent(k)}=${encodeURIComponent(v)}`)
    }
  })
  return parts.length ? `?${parts.join('&')}` : ''
}

const createQuestionAndV7Apis = (request) => ({
  // ==================== 学习平台配置（v6.8） ====================
  getLearnPlatformConfig: () =>
    request({ url: '/learning/platform-config', showError: false }),

  // ==================== 卡片扩展资料（v7.0） ====================
  getCardResources: (cardId) =>
    request({ url: `/learning/cards/${cardId}/resources`, showError: false }),

  // ==================== 统一题库与双向闭环（v7.2 - v7.4） ====================
  getLearnerQuestionStats: () =>
    request({ url: '/learning/questions/stats', needAuth: true, showError: false }),

  getLearnerTodayQuestionSummary: () =>
    request({ url: '/learning/questions/today-summary', needAuth: true, showError: false }),

  listLearnerQuestionSources: (params = {}) =>
    request({ url: `/learning/questions/sources${buildQuery(params)}`, showError: false }),

  drillLearnerQuestions: (params = {}) =>
    request({ url: `/learning/questions/drill${buildQuery(params)}`, needAuth: true, showError: false }),

  getQuestionsByCard: (cardId) =>
    request({ url: `/learning/questions/by-card/${cardId}`, needAuth: true, showError: false }),

  getQuestionDetail: (questionId) =>
    request({ url: `/learning/questions/${questionId}`, needAuth: true, showError: false }),

  getQuestionLinkedCards: (questionId) =>
    request({ url: `/learning/questions/${questionId}/cards`, needAuth: true, showError: false }),

  submitQuestionAttempt: (questionId, data) =>
    request({ url: `/learning/questions/${questionId}/attempt`, method: 'POST', data, needAuth: true }),

  updateQuestionUserStat: (questionId, data) =>
    request({ url: `/learning/questions/${questionId}/stat`, method: 'PUT', data, needAuth: true }),

  getLearnerCardExamMeta: (cardIds = []) =>
    request({
      url: `/learning/questions/card-exam-meta${buildQuery({ cardIds: cardIds.join(',') })}`,
      showError: false
    }),

  getQuestionCardCounts: (cardIds = []) =>
    request({
      url: `/learning/questions/card-counts${buildQuery({ cardIds: cardIds.join(',') })}`,
      showError: false
    }),

  demoteCardForReview: (cardId) =>
    request({ url: `/learning/questions/cards/${cardId}/demote`, method: 'POST', needAuth: true }),

  getRelatedQuestions: (questionId, limit = 4) =>
    request({ url: `/learning/questions/${questionId}/related${buildQuery({ limit })}`, needAuth: true, showError: false }),

  getLearnerMistakeStats: () =>
    request({ url: '/learning/questions/mistake-stats', needAuth: true, showError: false }),

  getChapterQuestionSummaries: (subjectId) =>
    request({ url: `/learning/questions/chapter-summary${buildQuery({ subjectId })}`, needAuth: true, showError: false }),

  getCardQuestionNotesBridge: (cardId) =>
    request({ url: `/learning/questions/card-notes-bridge${buildQuery({ cardId })}`, needAuth: true, showError: false }),

  generateLearnerQuestionsFromCard: (data) =>
    request({ url: '/learning/questions/ai/generate-from-card', method: 'POST', data, needAuth: true }),

  generateLearnerCardFromQuestion: (data) =>
    request({ url: '/learning/questions/ai/generate-card-from-question', method: 'POST', data, needAuth: true }),

  // ==================== 多模型 AI 中心与圆桌讨论室（v6.9） ====================
  listAvailableAiModels: () =>
    request({ url: '/ai/models/available', needAuth: true, showError: false }),

  listDiscussionScripts: () =>
    request({ url: '/ai/discussion/scripts', needAuth: true, showError: false }),

  listDiscussionSessions: () =>
    request({ url: '/ai/discussion/sessions', needAuth: true, showError: false }),

  createDiscussionSession: (data) =>
    request({ url: '/ai/discussion/sessions', method: 'POST', data, needAuth: true }),

  getDiscussionSession: (discussionId) =>
    request({ url: `/ai/discussion/sessions/${discussionId}`, needAuth: true, showError: false }),

  listDiscussionMessages: (discussionId) =>
    request({ url: `/ai/discussion/sessions/${discussionId}`, needAuth: true, showError: false }),

  advanceDiscussionTurn: (discussionId) =>
    request({ url: `/ai/discussion/sessions/${discussionId}/next-turn`, method: 'POST', needAuth: true }),

  interjectDiscussion: (discussionId, content) =>
    request({ url: `/ai/discussion/sessions/${discussionId}/interject`, method: 'POST', data: { content }, needAuth: true }),

  summarizeDiscussion: (discussionId) =>
    request({ url: `/ai/discussion/sessions/${discussionId}/summarize`, method: 'POST', needAuth: true }),

  convertDiscussionToCards: (discussionId) =>
    request({ url: `/ai/discussion/sessions/${discussionId}/to-cards`, method: 'POST', needAuth: true }),

  deleteDiscussionSession: (discussionId) =>
    request({ url: `/ai/discussion/sessions/${discussionId}`, method: 'DELETE', needAuth: true }),

  compareArenaModels: (data) =>
    request({ url: '/ai/discussion/arena', method: 'POST', data, needAuth: true })
})

module.exports = { createQuestionAndV7Apis }
