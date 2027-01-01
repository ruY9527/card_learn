const { getLearningReport, getWeakPoints, getLearnerTodayQuestionSummary } = require('../../utils/request')

Page({
  data: {
    period: 'week',
    summary: {},
    questionSummary: {},
    weakPoints: []
  },

  onShow() {
    this.loadReport()
  },

  loadReport() {
    Promise.all([
      getLearningReport(this.data.period).catch(() => ({ data: {} })),
      getWeakPoints({ pageNum: 1, pageSize: 30 }).catch(() => ({ data: [] })),
      getLearnerTodayQuestionSummary().catch(() => ({ data: {} }))
    ]).then(([repRes, weakRes, qRes]) => {
      this.setData({
        summary: repRes.data || {},
        weakPoints: (weakRes.data && weakRes.data.records) || weakRes.data || [],
        questionSummary: (qRes && qRes.data) || {}
      })
    })
  },

  goWrongQuestions() {
    wx.navigateTo({ url: '/pages/question-bank/question-bank?userFilter=WRONG' })
  },

  switchPeriod(e) {
    this.setData({ period: e.currentTarget.dataset.period }, () => this.loadReport())
  },

  handleStudyWeak(e) {
    const item = e.currentTarget.dataset.item
    if (!item || !item.cardId) return
    wx.navigateTo({
      url: `/pages/card/card?cardId=${item.cardId}&subjectId=${item.subjectId || 0}&subjectName=${encodeURIComponent(item.subjectName || '薄弱知识点')}`
    })
  }
})
