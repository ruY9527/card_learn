/**
 * v1.6 - v1.8 深度备考、激励、报告、邮箱认证与离线同步 API 模块（v2.4 从 request.js 拆分）
 */
const createDeepStudyApis = (request) => ({
  getDeckCards: (deckId) => request({ url: `/learning/deck/${deckId}/cards`, needAuth: true }),
  addDeckCards: (deckId, cardIds) => request({ url: `/learning/deck/${deckId}/cards`, method: 'POST', data: cardIds, needAuth: true }),
  removeDeckCards: (deckId, cardIds) => request({ url: `/learning/deck/${deckId}/cards`, method: 'DELETE', data: cardIds, needAuth: true }),
  previewDeckShare: (shareCode) => request({ url: `/learning/deck/share/${shareCode}`, needAuth: true }),
  cloneDeck: (shareCode) => request({ url: `/learning/deck/clone/${shareCode}`, method: 'POST', needAuth: true }),
  startQuiz: (data) => request({ url: '/learning/quiz/start', method: 'POST', data, needAuth: true }),
  answerQuiz: (sessionId, data) => request({ url: `/learning/quiz/${sessionId}/answer`, method: 'POST', data, needAuth: true }),
  finishQuiz: (sessionId, syncToSm2 = false) => request({ url: `/learning/quiz/${sessionId}/finish`, method: 'POST', data: { syncToSm2 }, needAuth: true }),
  getQuizHistory: (pageNum = 1, pageSize = 20) => request({ url: '/learning/quiz/history', data: { pageNum, pageSize }, needAuth: true }),
  getQuizReport: (sessionId) => request({ url: `/learning/quiz/${sessionId}/report`, needAuth: true }),
  getIncentiveLevel: () => request({ url: '/incentive/level', needAuth: true }),
  getIncentiveAchievements: () => request({ url: '/incentive/achievements', needAuth: true }),
  getIncentiveRanking: (type = 'weekly') => request({ url: '/incentive/ranking', data: { type }, needAuth: true }),
  getIncentiveGoals: () => request({ url: '/incentive/goals', needAuth: true }),
  saveIncentiveGoal: (data) => request({ url: '/incentive/goals', method: 'POST', data, needAuth: true }),
  getLearningReport: (period = 'week') => request({ url: '/report/summary', data: { period }, needAuth: true }),
  getWeakPoints: (params = {}) => request({ url: '/report/weak-points', data: params, needAuth: true }),
  sendEmailCode: (email) => request({ url: '/auth/email-code/send', method: 'POST', data: { email } }),
  emailRegister: (data) => request({ url: '/auth/email/register', method: 'POST', data }),
  emailLogin: (data) => request({ url: '/auth/login', method: 'POST', data }),
  sendResetCode: (email) => request({ url: '/auth/password/reset-code/send', method: 'POST', data: { email } }),
  resetPassword: (data) => request({ url: '/auth/password/reset', method: 'POST', data }),
  pullOfflinePack: (params = {}) => request({ url: '/learning/sync/pack', data: params, needAuth: true }),
  pushOfflineEvents: (data) => request({ url: '/learning/sync/push', method: 'POST', data, needAuth: true }),
  getOfflineSyncStatus: () => request({ url: '/learning/sync/status', needAuth: true }),
  getCardResources: (cardId) => request({ url: `/miniprogram/cards/${cardId}/resources`, showError: false }),
  addCardResource: (cardId, data) => request({ url: `/card/${cardId}/resources`, method: 'POST', data, needAuth: true }),
  deleteCardResource: (resourceId) => request({ url: `/card/resources/${resourceId}`, method: 'DELETE', needAuth: true }),
  optimizeCardWithAi: (data) => request({ url: '/ai/optimize-card', method: 'POST', data, needAuth: true })
})

module.exports = { createDeepStudyApis }
