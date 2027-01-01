const {
  getSubjectList,
  getCardKnowledgeGraph,
  findSimilarCards,
  suggestGraphEdges
} = require('../../utils/request')

Page({
  data: {
    subjects: [],
    subjectIdx: 0,
    subjectId: null,
    cardIdInput: '',
    graph: null,
    similarCards: [],
    suggestedEdges: [],
    loading: false
  },

  onLoad(options) {
    if (options && options.cardId) {
      this.setData({ cardIdInput: String(options.cardId) })
      this.loadCardGraph(Number(options.cardId))
    }
    getSubjectList().then((res) => {
      const list = (res && res.data && res.data.records) ? res.data.records : (Array.isArray(res.data) ? res.data : [])
      this.setData({
        subjects: list,
        subjectId: list.length ? list[0].subjectId : null
      })
      if (list.length) this.loadSuggestedEdges(list[0].subjectId)
    }).catch(() => {})
  },

  onSubjectChange(e) {
    const idx = Number(e.detail.value) || 0
    const subject = this.data.subjects[idx]
    if (!subject) return
    this.setData({ subjectIdx: idx, subjectId: subject.subjectId })
    this.loadSuggestedEdges(subject.subjectId)
  },

  onCardIdInput(e) {
    this.setData({ cardIdInput: e.detail.value })
  },

  handleSearchCard() {
    const cardId = Number(this.data.cardIdInput)
    if (!cardId) {
      wx.showToast({ title: '请输入有效的卡片ID', icon: 'none' })
      return
    }
    this.loadCardGraph(cardId)
  },

  loadCardGraph(cardId) {
    this.setData({ loading: true })
    Promise.all([
      getCardKnowledgeGraph(cardId).catch(() => ({ data: null })),
      findSimilarCards(cardId).catch(() => ({ data: [] }))
    ]).then(([gRes, sRes]) => {
      this.setData({
        graph: (gRes && gRes.data) || null,
        similarCards: (sRes && sRes.data) || [],
        loading: false
      })
    })
  },

  loadSuggestedEdges(subjectId) {
    if (!subjectId) return
    suggestGraphEdges(subjectId).then((res) => {
      this.setData({ suggestedEdges: (res && res.data) || [] })
    }).catch(() => {
      this.setData({ suggestedEdges: [] })
    })
  },

  openCard(e) {
    const cardId = e.currentTarget.dataset.id
    if (!cardId) return
    wx.navigateTo({ url: `/pages/card/card?cardId=${cardId}&subjectId=${this.data.subjectId || 0}` })
  }
})
