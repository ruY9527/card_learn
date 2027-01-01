const {
  getFsrsSettings,
  updateFsrsSettings,
  migrateToFsrs,
  calibrateFsrs,
  getFsrsForecast
} = require('../../utils/request')

Page({
  data: {
    algorithm: 'FSRS',
    desiredRetention: 90,
    settings: null,
    forecast: null,
    calibrateResult: null,
    loading: false
  },

  onShow() {
    this.loadAll()
  },

  loadAll() {
    this.setData({ loading: true })
    Promise.all([
      getFsrsSettings().catch(() => ({ data: null })),
      getFsrsForecast({ days: 14 }).catch(() => ({ data: null }))
    ]).then(([sRes, fRes]) => {
      const s = (sRes && sRes.data) || null
      const r = s && s.desiredRetention != null
        ? (s.desiredRetention <= 1 ? Math.round(s.desiredRetention * 100) : Math.round(s.desiredRetention))
        : 90
      this.setData({
        settings: s,
        algorithm: (s && s.schedulerAlgorithm) || 'FSRS',
        desiredRetention: r,
        forecast: (fRes && fRes.data) || null,
        loading: false
      })
    })
  },

  onSelectAlgo(e) {
    this.setData({ algorithm: e.currentTarget.dataset.algo })
  },

  onRetentionChange(e) {
    this.setData({ desiredRetention: Number(e.detail.value) || 90 })
  },

  handleSave() {
    updateFsrsSettings({
      schedulerAlgorithm: this.data.algorithm,
      desiredRetention: this.data.desiredRetention / 100
    }).then(() => {
      wx.showToast({ title: '设置已保存', icon: 'success' })
      this.loadAll()
    }).catch(() => {
      wx.showToast({ title: '保存失败', icon: 'none' })
    })
  },

  handleMigrate() {
    migrateToFsrs({
      schedulerAlgorithm: 'FSRS',
      desiredRetention: this.data.desiredRetention / 100
    }).then((res) => {
      const count = (res && res.data && res.data.migratedCount) || 0
      wx.showToast({ title: `已迁移 ${count} 张卡`, icon: 'success' })
      this.loadAll()
    }).catch(() => {
      wx.showToast({ title: '迁移失败', icon: 'none' })
    })
  },

  handleCalibrate() {
    calibrateFsrs().then((res) => {
      this.setData({ calibrateResult: (res && res.data) || null })
      wx.showToast({ title: '校准完成', icon: 'success' })
    }).catch(() => {
      wx.showToast({ title: '校准失败', icon: 'none' })
    })
  }
})
