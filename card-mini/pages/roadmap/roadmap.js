const {
  getActiveRoadmap,
  getTodayRoadmapTasks,
  replanRoadmap,
  listRoadmaps,
  activateRoadmap,
  deleteRoadmap,
  exportRoadmapIcs
} = require('../../utils/request')

Page({
  data: {
    loading: true,
    roadmap: null,
    todayTasks: null,
    roadmaps: []
  },

  onShow() {
    this.loadData()
  },

  loadData() {
    this.setData({ loading: true })
    Promise.all([
      getActiveRoadmap().catch(() => ({ data: null })),
      getTodayRoadmapTasks().catch(() => ({ data: null })),
      listRoadmaps().catch(() => ({ data: [] }))
    ]).then(([rRes, tRes, lRes]) => {
      this.setData({
        roadmap: rRes.data,
        todayTasks: tRes.data,
        roadmaps: (lRes && lRes.data) || [],
        loading: false
      })
    })
  },

  handleActivateRoadmap(e) {
    const id = e.currentTarget.dataset.id
    if (!id) return
    activateRoadmap(id).then(() => {
      wx.showToast({ title: '已切换路线图', icon: 'success' })
      this.loadData()
    })
  },

  handleDeleteRoadmap(e) {
    const id = e.currentTarget.dataset.id
    if (!id) return
    deleteRoadmap(id).then(() => {
      wx.showToast({ title: '已删除', icon: 'success' })
      this.loadData()
    })
  },

  handleExportIcs() {
    exportRoadmapIcs().then((res) => {
      const content = (res && res.data && res.data.content) || JSON.stringify((res && res.data) || {})
      wx.setClipboardData({
        data: content,
        success: () => wx.showToast({ title: '日历 ICS 已复制', icon: 'success' })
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
