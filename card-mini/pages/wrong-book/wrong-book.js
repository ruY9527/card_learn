// pages/wrong-book/wrong-book.js — v1.6 自动错题本
const {
  getWrongBookSummary,
  getWrongBookList,
  dismissWrongCard,
  batchDismissWrongCards,
  exportWrongBook,
  createDeckFromWrongBook,
  getWrongWeeklyDigest,
  getSubjectList,
  getLearnerTodayQuestionSummary
} = require('../../utils/request')

Page({
  data: {
    isLoggedIn: false,
    loading: true,
    summary: { totalCount: 0, todayDismissed: 0, subjectCounts: [] },
    weeklyDigest: null,
    wrongQuestionCount: 0,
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
      getLearnerTodayQuestionSummary().then((res) => {
        if (res && res.data) this.setData({ wrongQuestionCount: res.data.totalWrongCount || 0 })
      }).catch(() => {})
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
    getWrongWeeklyDigest().then(res => {
      this.setData({ weeklyDigest: (res && res.data) || null })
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

  handleBatchDismiss() {
    const cardIds = this.data.list.slice(0, 100).map(item => item.cardId)
    if (cardIds.length === 0) return
    wx.showModal({
      title: '批量移出错题本',
      content: `确认将当前列表中的 ${cardIds.length} 张错题标记为已掌握并移出错题本？`,
      confirmText: '确认',
      success: res => {
        if (!res.confirm) return
        batchDismissWrongCards(cardIds).then(r => {
          const count = (r && r.data) || cardIds.length
          wx.showToast({ title: `已移出 ${count} 张`, icon: 'none' })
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

  handleExportWrongBook() {
    exportWrongBook(this.data.subjectId).then(res => {
      const data = res.data || {}
      const content = data.content || ''
      wx.setClipboardData({
        data: content,
        success: () => {
          wx.showModal({
            title: '错题复盘清单已复制',
            content: `共 ${data.cardCount || 0} 张错题，Markdown 内容已复制到剪贴板，可粘贴到笔记或导出为文件。`,
            showCancel: false
          })
        }
      })
    }).catch(err => {
      wx.showToast({ title: (err && err.message) || '导出失败', icon: 'none' })
    })
  },

  handlePackToDeck() {
    wx.showModal({
      title: '打包为专项卡组',
      editable: true,
      placeholderText: '请输入卡组名称（默认：错题专项复习卡组）',
      confirmText: '创建',
      success: res => {
        if (!res.confirm) return
        const deckName = (res.content || '').trim() || '错题专项复习卡组'
        createDeckFromWrongBook({ subjectId: this.data.subjectId, deckName }).then(r => {
          const data = (r && r.data) || {}
          wx.showModal({
            title: '已创建专项卡组',
            content: `卡组「${data.deckName || deckName}」已生成，共 ${data.cardCount || 0} 张卡片。`,
            showCancel: false
          })
        }).catch(err => {
          wx.showToast({ title: (err && err.message) || '打包失败', icon: 'none' })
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
  },

  goWrongQuestions() {
    wx.navigateTo({ url: '/pages/question-bank/question-bank?userFilter=WRONG' })
  }
})
