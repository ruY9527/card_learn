const {
  getSmartReviewQueue,
  rebalanceSmartReview,
  getSmartReviewProfile,
  updateSmartReviewProfile
} = require('../../utils/request')

Page({
  data: {
    loading: true,
    totalDueCount: 0,
    dailyCap: 30,
    overloadCount: 0,
    cards: [],
    spreadDays: 5,
    capOptions: [15, 30, 50, 80, 120]
  },

  onShow() {
    this.loadData()
  },

  loadData() {
    this.setData({ loading: true })
    Promise.all([getSmartReviewQueue(), getSmartReviewProfile()])
      .then(([qRes, pRes]) => {
        const q = qRes.data || {}
        const p = pRes.data || {}
        this.setData({
          totalDueCount: q.totalDueCount || 0,
          dailyCap: p.dailyReviewCap || q.dailyCap || 30,
          overloadCount: q.overloadCount || 0,
          cards: q.recommendedCards || [],
          loading: false
        })
      })
      .catch(() => this.setData({ loading: false }))
  },

  handleRebalance(e) {
    const days = Number(e.currentTarget.dataset.days) || 5
    rebalanceSmartReview({ spreadDays: days })
      .then(() => {
        wx.showToast({ title: `已分散到未来${days}天`, icon: 'success' })
        this.loadData()
      })
  },

  handleCapChange(e) {
    const cap = Number(e.currentTarget.dataset.cap) || 30
    updateSmartReviewProfile({ dailyReviewCap: cap })
      .then(() => {
        wx.showToast({ title: `每日上限已设为${cap}`, icon: 'success' })
        this.loadData()
      })
  },

  handleOpenCard(e) {
    const card = e.currentTarget.dataset.card
    if (!card || !card.cardId) return
    wx.navigateTo({
      url: `/pages/card/card?cardId=${card.cardId}&subjectId=${card.subjectId || 0}&subjectName=${encodeURIComponent(card.subjectName || '智能复习')}`
    })
  }
})
