/**
 * v1.5 - v1.6 智能复习、章节树、收藏夹、错题本与卡组 CRUD API 模块（v2.4 继续瘦身拆分）
 */
const createLearningExtApis = (request) => ({
  rebalanceSmartReview: (spreadDays = 5) =>
    request({ url: '/learning/smart-review/rebalance', method: 'POST', data: { spreadDays }, needAuth: true, showError: false }),
  getSmartReviewProfile: () =>
    request({ url: '/learning/smart-review/profile', needAuth: true, showError: false }),
  updateSmartReviewProfile: (data) =>
    request({ url: '/learning/smart-review/profile', method: 'PUT', data, needAuth: true, showError: false }),
  getChapterTree: (subjectId) =>
    request({ url: '/chapter/tree', data: { subjectId }, showError: false }),
  toggleFavorite: (data) =>
    request({ url: '/learning/favorite/toggle', method: 'POST', data, needAuth: true }),
  checkFavorite: (cardIds) =>
    request({ url: '/learning/favorite/check', data: { cardIds }, needAuth: true, showError: false }),
  getFavoriteList: (params) =>
    request({ url: '/learning/favorite/list', data: params, needAuth: true }),
  getWrongBookSummary: () =>
    request({ url: '/learning/wrong-book/summary', needAuth: true }),
  getWrongBookList: (params) =>
    request({ url: '/learning/wrong-book/list', data: params, needAuth: true }),
  dismissWrongCard: (cardId) =>
    request({ url: `/learning/wrong-book/dismiss/${cardId}`, method: 'POST', needAuth: true }),
  getDeckList: () =>
    request({ url: '/learning/deck/list', needAuth: true }),
  createDeck: (data) =>
    request({ url: '/learning/deck', method: 'POST', data, needAuth: true }),
  updateDeck: (deckId, data) =>
    request({ url: `/learning/deck/${deckId}`, method: 'PUT', data, needAuth: true }),
  deleteDeck: (deckId) =>
    request({ url: `/learning/deck/${deckId}`, method: 'DELETE', needAuth: true }),
  // v5.3 全端契约对齐（除 admin/review-plan 外 89/90）
  getSmartReviewQueue: () =>
    request({ url: '/learning/smart-review/queue', needAuth: true, showError: false }),
  exportDeck: (deckId, format = 'MARKDOWN') =>
    request({ url: `/learning/deck/${deckId}/export`, data: { format }, needAuth: true }),
  exportMemoryBackup: () =>
    request({ url: '/learning/backup/export', needAuth: true }),
  restoreMemoryBackup: (data) =>
    request({ url: '/learning/backup/restore', method: 'POST', data, needAuth: true }),
  registerLearningDevice: (data) =>
    request({ url: '/learning/device/register', method: 'POST', data, needAuth: true, showError: false }),
  getReviewPlan: (userId) =>
    request({ url: '/learning/plan', data: { userId }, needAuth: true }),
  getCurrentReport: () =>
    request({ url: '/learning/report/current', needAuth: true }),
  getReportHistory: () =>
    request({ url: '/learning/report/history', needAuth: true }),
  getReportDetail: (reportId) =>
    request({ url: `/learning/report/${reportId}`, needAuth: true }),
  submitSM2Review: (data) =>
    request({ url: '/learning/review', method: 'POST', data, needAuth: true }),
  submitSimpleReview: (data) =>
    request({ url: '/learning/review/simple', method: 'POST', data, needAuth: true }),
  getSM2Progress: (userId, cardId) =>
    request({ url: '/learning/sm2/progress', data: { userId, cardId }, needAuth: true }),
  getLearningStats: (userId) =>
    request({ url: '/learning/stats', data: { userId }, needAuth: true }),
  getSubjectProgress: (userId) =>
    request({ url: '/learning/subject-progress', data: { userId }, needAuth: true }),
  getWeakPoints: () =>
    request({ url: '/learning/weak-points', needAuth: true }),
  reviewWeakPoint: (weakPointId) =>
    request({ url: `/learning/weak-points/${weakPointId}/review`, method: 'POST', needAuth: true })
})

module.exports = { createLearningExtApis }
