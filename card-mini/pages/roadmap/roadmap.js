const {
  getActiveRoadmap,
  getTodayRoadmapTasks,
  replanRoadmap
} = require('../../utils/request')

Page({
  data: {
    loading: true,
    roadmap: null,
    todayTasks: null
  },

  onShow() {
    this.loadData()
  },

  loadData() {
    this.setData({ loading: true })
    Promise.all([
      getActiveRoadmap().catch(() => ({ data: null })),
      getTodayRoadmapTasks().catch(() => ({ data: null }))
    ]).then(([rRes, tRes]) => {
      this.setData({
        roadmap: rRes.data,
        todayTasks: tRes.data,
        loading: false
      })
    })
  },

  handleReplan() {
    replanRoadmap({}).then(() => {
      wx.showToast({ title: '已完成动态重排', icon: 'success' })
      this.loadData()
    })
  },

  handleStudyCard(e) {
    const item = e.currentTarget.dataset.item
    if (!item || !item.cardId) return
    wx.navigateTo({
      url: `/pages/card/card?cardId=${item.cardId}&subjectId=${item.subjectId || 0}&subjectName=${encodeURIComponent(item.subjectName || '今日新学')}`
    })
  }
})
