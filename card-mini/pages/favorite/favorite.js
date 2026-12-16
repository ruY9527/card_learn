// pages/favorite/favorite.js — v1.6 我的收藏夹
const { getFavoriteList } = require('../../utils/request')

Page({
  data: {
    loading: true,
    list: [],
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
    this.setData({ isLoggedIn: true }, () => this.fetchList())
  },

  onShow() {
    if (this.data.isLoggedIn) {
      this.setData({ list: [], pageNum: 1, hasMore: true }, () => this.fetchList())
    }
  },

  fetchList() {
    if (this.data.loading || !this.data.hasMore) return
    this.setData({ loading: true })
    getFavoriteList({ pageNum: this.data.pageNum, pageSize: this.data.pageSize })
      .then(res => {
        const page = res.data || {}
        const records = page.records || []
        this.setData({
          list: this.data.pageNum === 1 ? records : this.data.list.concat(records),
          hasMore: this.data.list.length + records.length < (page.total || 0),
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
  }
})
