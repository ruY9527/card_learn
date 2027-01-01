const {
  getOfflineSyncStatus,
  pullOfflinePack,
  exportMemoryBackup,
  restoreMemoryBackup
} = require('../../utils/request')

Page({
  data: {
    status: null,
    packSummary: '',
    restoreJson: '',
    loading: false
  },

  onShow() {
    this.loadStatus()
  },

  loadStatus() {
    this.setData({ loading: true })
    getOfflineSyncStatus().then((res) => {
      this.setData({ status: (res && res.data) || null, loading: false })
    }).catch(() => {
      this.setData({ loading: false })
    })
  },

  handlePullPack() {
    pullOfflinePack({}).then((res) => {
      const p = (res && res.data) || {}
      const cards = (p.cards || []).length
      const chapters = (p.chapters || []).length
      this.setData({ packSummary: `已拉取：${cards} 张卡片 · ${chapters} 个章节` })
      wx.showToast({ title: '同步包已拉取', icon: 'success' })
      this.loadStatus()
    }).catch(() => {
      wx.showToast({ title: '拉取失败', icon: 'none' })
    })
  },

  handleExportBackup() {
    exportMemoryBackup().then((res) => {
      const text = JSON.stringify((res && res.data) || {}, null, 2)
      wx.setClipboardData({
        data: text,
        success: () => {
          wx.showToast({ title: '备份 JSON 已复制', icon: 'success' })
        }
      })
    }).catch(() => {
      wx.showToast({ title: '导出失败', icon: 'none' })
    })
  },

  onRestoreInput(e) {
    this.setData({ restoreJson: e.detail.value })
  },

  handleRestoreBackup() {
    let payload
    try {
      payload = JSON.parse(this.data.restoreJson)
    } catch (e) {
      wx.showToast({ title: 'JSON 格式无效', icon: 'none' })
      return
    }
    restoreMemoryBackup(payload).then(() => {
      wx.showToast({ title: '备份已恢复', icon: 'success' })
      this.setData({ restoreJson: '' })
    }).catch(() => {
      wx.showToast({ title: '恢复失败', icon: 'none' })
    })
  }
})
