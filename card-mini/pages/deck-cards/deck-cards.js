// pages/deck-cards/deck-cards.js — v1.6 卡组内卡片
const {
  getDeckCards,
  addDeckCards,
  removeDeckCards,
  startQuiz
} = require('../../utils/request')

Page({
  data: {
    deckId: null,
    deckName: '',
    loading: true,
    cards: [],
    showAdd: false,
    addCardIds: '',
    quizCount: 10
  },

  onLoad(options) {
    const deckId = parseInt(options.deckId) || 0
    let deckName = '卡组卡片'
    if (options.deckName) {
      try { deckName = decodeURIComponent(options.deckName) } catch (e) { deckName = options.deckName }
    }
    if (!deckId) {
      wx.showToast({ title: '卡组参数错误', icon: 'none' })
      return
    }
    wx.setNavigationBarTitle({ title: deckName })
    this.setData({ deckId, deckName }, () => this.fetchCards())
  },

  onShow() {
    if (this.data.deckId) this.fetchCards()
  },

  fetchCards() {
    this.setData({ loading: true })
    getDeckCards(this.data.deckId).then(res => {
      this.setData({ cards: res.data || [], loading: false })
    }).catch(() => this.setData({ loading: false }))
  },

  handleCardClick(e) {
    const card = e.currentTarget.dataset.card
    if (!card || !card.cardId) return
    wx.navigateTo({
      url: `/pages/card/card?cardId=${card.cardId}&subjectId=${card.subjectId || 0}&subjectName=${encodeURIComponent(this.data.deckName)}`
    })
  },

  handleRemove(e) {
    const card = e.currentTarget.dataset.card
    if (!card) return
    removeDeckCards(this.data.deckId, [card.cardId]).then(() => {
      wx.showToast({ title: '已移出', icon: 'success' })
      this.fetchCards()
    }).catch(err => {
      wx.showToast({ title: (err && err.message) || '操作失败', icon: 'none' })
    })
  },

  openAdd() {
    this.setData({ showAdd: true, addCardIds: '' })
  },

  closeAdd() {
    this.setData({ showAdd: false })
  },

  onAddInput(e) {
    this.setData({ addCardIds: e.detail.value || '' })
  },

  submitAdd() {
    const raw = this.data.addCardIds.trim()
    if (!raw) {
      wx.showToast({ title: '请输入卡片ID', icon: 'none' })
      return
    }
    const ids = raw.split(/[\s,，]+/).map(v => parseInt(v)).filter(v => !isNaN(v) && v > 0)
    if (ids.length === 0) {
      wx.showToast({ title: '卡片ID格式不正确', icon: 'none' })
      return
    }
    addDeckCards(this.data.deckId, ids).then(() => {
      wx.showToast({ title: '已加入', icon: 'success' })
      this.setData({ showAdd: false }, () => this.fetchCards())
    }).catch(err => {
      wx.showToast({ title: (err && err.message) || '加入失败', icon: 'none' })
    })
  },

  onQuizCountChange(e) {
    this.setData({ quizCount: Number(e.detail.value) || 10 })
  },

  startDeckQuiz() {
    if (!this.data.cards || this.data.cards.length === 0) {
      wx.showToast({ title: '卡组暂无卡片', icon: 'none' })
      return
    }
    wx.navigateTo({
      url: `/pages/quiz/quiz?mode=DECK&deckId=${this.data.deckId}&count=${this.data.quizCount}`
    })
  },

  onPullDownRefresh() {
    this.fetchCards()
    wx.stopPullDownRefresh()
  }
})
