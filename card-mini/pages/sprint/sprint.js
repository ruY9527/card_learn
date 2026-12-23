const { getSprintRiskReport, getSprintCheatSheet } = require('../../utils/request')

Page({
  data: {
    items: [],
    filteredItems: [],
    level: 'ALL',
    loading: false,
    totalReturned: 0,
    highRiskCount: 0,
    mediumRiskCount: 0
  },

  onLoad() {
    this.loadReport()
  },

  loadReport() {
    this.setData({ loading: true })
    getSprintRiskReport().then((res) => {
      const data = (res && res.data) || {}
      const items = Array.isArray(data.items) ? data.items : []
      this.setData({
        items,
        loading: false,
        totalReturned: data.totalReturned || items.length,
        highRiskCount: data.highRiskCount || 0,
        mediumRiskCount: data.mediumRiskCount || 0
      })
      this.applyFilter()
    }).catch(() => {
      this.setData({ items: [], filteredItems: [], loading: false })
    })
  },

  applyFilter() {
    const level = this.data.level
    const filteredItems = level === 'ALL'
      ? this.data.items
      : this.data.items.filter((item) => item.riskLevel === level)
    this.setData({ filteredItems })
  },

  onFilterLevel(e) {
    const level = e.currentTarget.dataset.level
    this.setData({ level })
    this.applyFilter()
  },

  onCopyCheatSheet() {
    getSprintCheatSheet().then((res) => {
      const markdown = (res && res.data) || ''
      if (!markdown) {
        wx.showToast({ title: '暂无讲义内容', icon: 'none' })
        return
      }
      wx.setClipboardData({
        data: markdown,
        success: () => wx.showToast({ title: '已复制速查讲义', icon: 'success' })
      })
    }).catch(() => {
      wx.showToast({ title: '导出讲义失败', icon: 'none' })
    })
  }
})
