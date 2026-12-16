// pages/wrong-book/wrong-book.js — v1.6 自动错题本
const {
  getWrongBookSummary,
  getWrongBookList,
  dismissWrongCard,
  getSubjectList
} = require('../../utils/request')

Page({
  data: {
    isLoggedIn: false,
    loading: true,
    summary: { totalCount: 0, todayDismissed: 0, subjectCounts: [] },
    subjects: [],
    subjectId: null,
    sortBy: 'failStreak',
    sortOptions: [
      { key: 'failStreak', label: '错误次数' },
      { key: 'recent', label: '最近学习' }
    ],
    list: [],
    pageNum: 1,
    pageSize: 20,
    hasMore: true
  },

  onLoad() {
    const userInfo = wx.getStorageSync('userInfo')
    const token = wx.getStorageSync('token')
    const isLoggedIn = !!(userInfo && userInfo.userId && token)
    if (!isLoggedIn) {
      this.setData({ isLoggedIn: false, loading: false })
      return
    }
    this.setData({ isLoggedIn: true }, () => {
      this.fetchSummary()
      this.fetchSubjects()
      this.fetchList()
    })
  },

  onShow() {
    if (this.data.isLoggedIn) {
      this.setData({ list: [], pageNum: 1, hasMore: true }, () => {
        this.fetchSummary()
        this.fetchList()
      })
    }
  },

  fetchSummary() {
    getWrongBookSummary().then(res => {
      this.setData({ summary: res.data || this.data.summary })
    }).catch(() => {})
  },

  fetchSubjects() {
    getSubjectList().then(res => {
      const list = (res.data && res.data.records) ? res.data.records : (Array.isArray(res.data) ? res.data : [])
      this.setData({ subjects: list })
    }).catch(() => {})
  },

  fetchList() {
    if (this.data.loading || !this.data.hasMore) return
    this.setData({ loading: true })
    getWrongBookList({
      subjectId: this.data.subjectId,
      sortBy: this.data.sortBy,
      pageNum: this.data.pageNum,
      pageSize: this.data.pageSize
    }).then(res => {
      const page = res.data || {}
      const records = page.records || []
      this.setData({
        list: this.data.pageNum === 1 ? records : this.data.list.concat(records),
        hasMore: this.data.list.length + records.length < (page.total || 0),
        loading: false
      })
    }).catch(() => this.setData({ loading: false }))
  },

  handleSortChange(e) {
    const sortBy = e.currentTarget.dataset.sort
    if (!sortBy) return
    this.setData({ sortBy, list: [], pageNum: 1, hasMore: true }, () => this.fetchList())
  },

  handleSubjectChange(e) {
    const subjectId = e.detail.value === '' ? null : Number(this.data.subjects[e.detail.value].subjectId)
    this.setData({ subjectId, list: [], pageNum: 1, hasMore: true }, () => this.fetchList())
  },

  handleCardClick(e) {
    const card = e.currentTarget.dataset.card
    if (!card || !card.cardId) return
    wx.navigateTo({
      url: `/pages/card/card?cardId=${card.cardId}&subjectId=${card.subjectId || 0}&subjectName=${encodeURIComponent(card.subjectName || '错题卡片')}`
    })
  },

  handleDismiss(e) {
    const cardId = e.currentTarget.dataset.cardid
    if (!cardId) return
    wx.showModal({
      title: '移出错题本',
      content: '确认将这张卡片标记为已掌握并移出错题本？',
      confirmText: '确认',
      success: res => {
        if (!res.confirm) return
        dismissWrongCard(cardId).then(() => {
          wx.showToast({ title: '已移出', icon: 'success' })
          this.setData({ list: [], pageNum: 1, hasMore: true }, () => {
            this.fetchSummary()
            this.fetchList()
          })
        }).catch(err => {
          wx.showToast({ title: (err && err.message) || '操作失败', icon: 'none' })
        })
      }
    })
  },

  loadMore() {
    if (!this.data.hasMore || this.data.loading) return
    this.setData({ pageNum: this.data.pageNum + 1 }, () => this.fetchList())
  },

  onPullDownRefresh() {
    this.setData({ list: [], pageNum: 1, hasMore: true }, () => {
      this.fetchSummary()
      this.fetchList()
      wx.stopPullDownRefresh()
    })
  },

  goLogin() {
    wx.switchTab({ url: '/pages/profile/profile' })
  }
})
