// pages/favorite/favorite.js — v1.6 我的收藏夹（v4.1 操作闭环 + v4.3 科目筛选联动）
const {
  getFavoriteList,
  getSubjectList,
  updateFavoriteRemark,
  createDeckFromFavorites,
  exportFavorites,
  getLearnerTodayQuestionSummary
} = require('../../utils/request')

Page({
  data: {
    loading: true,
    list: [],
    favQuestionCount: 0,
    subjects: [],
    subjectId: null,
    pageNum: 1,
    pageSize: 20,
    hasMore: true,
    isLoggedIn: false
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
      this.fetchSubjects()
      this.fetchList()
      getLearnerTodayQuestionSummary().then((res) => {
        if (res && res.data) this.setData({ favQuestionCount: res.data.totalFavoritedCount || 0 })
      }).catch(() => {})
    })
  },

  onShow() {
    if (this.data.isLoggedIn) {
      this.setData({ list: [], pageNum: 1, hasMore: true }, () => this.fetchList())
    }
  },

  fetchSubjects() {
    getSubjectList()
      .then(res => {
        const list = (res && res.data) || []
        this.setData({ subjects: Array.isArray(list) ? list : [] })
      })
      .catch(() => this.setData({ subjects: [] }))
  },

  handleSelectSubject(e) {
    const raw = e.currentTarget.dataset.subjectId
    const nextId = raw === '' || raw === null || raw === undefined ? null : Number(raw)
    if (nextId === this.data.subjectId) return
    this.setData({ subjectId: nextId, list: [], pageNum: 1, hasMore: true }, () => this.fetchList())
  },

  fetchList() {
    if (this.data.loading && this.data.pageNum > 1) return
    if (!this.data.hasMore && this.data.pageNum > 1) return
    this.setData({ loading: true })
    const params = { pageNum: this.data.pageNum, pageSize: this.data.pageSize }
    if (this.data.subjectId) params.subjectId = this.data.subjectId
    getFavoriteList(params)
      .then(res => {
        const page = res.data || {}
        const records = page.records || []
        const merged = this.data.pageNum === 1 ? records : this.data.list.concat(records)
        this.setData({
          list: merged,
          hasMore: merged.length < (page.total || 0),
          loading: false
        })
      })
      .catch(() => this.setData({ loading: false }))
  },

  handleCardClick(e) {
    const card = e.currentTarget.dataset.card
    if (!card || !card.cardId) return
    wx.navigateTo({
      url: `/pages/card/card?cardId=${card.cardId}&subjectId=${card.subjectId || 0}&subjectName=${encodeURIComponent(card.subjectName || '收藏卡片')}`
    })
  },

  handleEditRemark(e) {
    const card = e.currentTarget.dataset.card
    if (!card || !card.cardId) return
    wx.showModal({
      title: '编辑收藏备注',
      editable: true,
      placeholderText: '输入记忆锚点备注（最多 200 字）',
      content: card.remark || '',
      confirmText: '保存',
      success: res => {
        if (!res.confirm) return
        const remark = (res.content || '').trim()
        if (remark.length > 200) {
          wx.showToast({ title: '备注不能超过 200 字', icon: 'none' })
          return
        }
        updateFavoriteRemark(card.cardId, remark)
          .then(() => {
            const list = this.data.list.map(item =>
              item.cardId === card.cardId ? Object.assign({}, item, { remark }) : item
            )
            this.setData({ list })
            wx.showToast({ title: '备注已保存', icon: 'success' })
          })
          .catch(err => {
            wx.showToast({ title: (err && err.message) || '保存失败', icon: 'none' })
          })
      }
    })
  },

  handlePackFavoritesToDeck() {
    if (this.data.list.length === 0) {
      wx.showToast({ title: '当前收藏夹为空', icon: 'none' })
      return
    }
    wx.showModal({
      title: '打包为专项卡组',
      editable: true,
      placeholderText: '输入新卡组名称',
      content: '收藏专项卡组',
      confirmText: '创建',
      success: res => {
        if (!res.confirm) return
        const deckName = (res.content || '').trim() || '收藏专项卡组'
        const payload = { deckName }
        if (this.data.subjectId) payload.subjectId = this.data.subjectId
        createDeckFromFavorites(payload)
          .then(r => {
            const deck = (r && r.data) || {}
            wx.showToast({
              title: `已创建卡组（${deck.cardCount || 0} 张）`,
              icon: 'success'
            })
          })
          .catch(err => {
            wx.showToast({ title: (err && err.message) || '打包失败', icon: 'none' })
          })
      }
    })
  },

  handleExportFavorites() {
    exportFavorites(this.data.subjectId)
      .then(res => {
        const data = (res && res.data) || {}
        const content = data.content || ''
        if (!content) {
          wx.showToast({ title: '暂无可导出内容', icon: 'none' })
          return
        }
        wx.setClipboardData({
          data: content,
          success: () => {
            wx.showToast({
              title: `已复制 ${data.cardCount || 0} 张收藏`,
              icon: 'success'
            })
          }
        })
      })
      .catch(err => {
        wx.showToast({ title: (err && err.message) || '导出失败', icon: 'none' })
      })
  },

  loadMore() {
    if (!this.data.hasMore || this.data.loading) return
    this.setData({ pageNum: this.data.pageNum + 1 }, () => this.fetchList())
  },

  onPullDownRefresh() {
    this.setData({ list: [], pageNum: 1, hasMore: true }, () => {
      this.fetchList()
      wx.stopPullDownRefresh()
    })
  },

  goLogin() {
    wx.showModal({
      title: '提示',
      content: '登录后才能查看收藏夹',
      confirmText: '去登录',
      success: res => {
        if (res.confirm) wx.switchTab({ url: '/pages/profile/profile' })
      }
    })
  },

  goFavoriteQuestions() {
    wx.navigateTo({ url: '/pages/question-bank/question-bank?userFilter=FAVORITED' })
  }
})
