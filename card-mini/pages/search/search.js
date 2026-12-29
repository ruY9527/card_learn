// pages/search/search.js —— v3.6 小程序统一搜索与跨章节薄弱标签诊断
const { unifiedSearch, getWeakTags } = require('../../utils/request')

Page({
  data: {
    keyword: '',
    weakTags: [],
    cards: [],
    chapters: [],
    questions: [],
    searching: false,
    hasSearched: false
  },

  onLoad() {
    this.loadWeakTags()
  },

  onUnload() {
    if (this.searchTimer) {
      clearTimeout(this.searchTimer)
      this.searchTimer = null
    }
  },

  loadWeakTags() {
    getWeakTags({ limit: 12 }).then((res) => {
      this.setData({ weakTags: (res && res.data) || [] })
    }).catch(() => {
      this.setData({ weakTags: [] })
    })
  },

  onKeywordInput(e) {
    const keyword = (e.detail.value || '').trim()
    this.setData({ keyword })
    if (this.searchTimer) {
      clearTimeout(this.searchTimer)
      this.searchTimer = null
    }
    if (keyword.length < 2) {
      this.setData({ cards: [], chapters: [], questions: [], searching: false, hasSearched: false })
      return
    }
    this.searchTimer = setTimeout(() => this.doSearch(keyword), 250)
  },

  doSearch(keyword) {
    const q = (keyword || '').trim()
    if (q.length < 2) return
    this.setData({ searching: true })
    unifiedSearch({ q, limit: 10 }).then((res) => {
      const d = (res && res.data) || {}
      this.setData({
        cards: d.cards || [],
        chapters: d.chapters || [],
        questions: d.questions || [],
        searching: false,
        hasSearched: true
      })
    }).catch(() => {
      this.setData({ cards: [], chapters: [], questions: [], searching: false, hasSearched: true })
    })
  },

  onTapWeakTag(e) {
    const tagName = e.currentTarget.dataset.tag || ''
    if (!tagName) return
    wx.showActionSheet({
      itemList: ['搜索相关内容', 'AI 私教特训'],
      success: (res) => {
        if (res.tapIndex === 1) {
          wx.navigateTo({ url: `/pages/tutor/tutor?weakTag=${encodeURIComponent(tagName)}` })
          return
        }
        this.setData({ keyword: tagName })
        this.doSearch(tagName)
      }
    })
  },

  onClearKeyword() {
    if (this.searchTimer) {
      clearTimeout(this.searchTimer)
      this.searchTimer = null
    }
    this.setData({
      keyword: '',
      cards: [],
      chapters: [],
      questions: [],
      searching: false,
      hasSearched: false
    })
  },

  onTapCard(e) {
    const cardId = e.currentTarget.dataset.cardid
    const subjectId = e.currentTarget.dataset.subjectid || 0
    wx.navigateTo({ url: `/pages/card/card?cardId=${cardId}&subjectId=${subjectId}` })
  },

  onTapChapter(e) {
    const subjectId = e.currentTarget.dataset.subjectid || 0
    wx.navigateTo({ url: `/pages/chapter/chapter?subjectId=${subjectId}` })
  },

  onTapQuestion(e) {
    wx.navigateTo({ url: '/pages/exam/exam' })
  }
})
