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
    request({ url: `/learning/deck/${deckId}`, method: 'DELETE', needAuth: true })
})

module.exports = { createLearningExtApis }
