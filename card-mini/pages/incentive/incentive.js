const {
  getIncentiveLevel,
  getIncentiveAchievements,
  getIncentiveRanking
} = require('../../utils/request')

Page({
  data: {
    activeTab: 'achievements',
    level: 1,
    totalExp: 0,
    progressPercent: 0,
    achievements: [],
    rankings: []
  },

  onShow() {
    this.loadAll()
  },

  loadAll() {
    Promise.all([
      getIncentiveLevel().catch(() => ({ data: {} })),
      getIncentiveAchievements().catch(() => ({ data: [] })),
      getIncentiveRanking('weekly').catch(() => ({ data: [] }))
    ]).then(([lvRes, achRes, rankRes]) => {
      const lv = lvRes.data || {}
      this.setData({
        level: lv.level || 1,
        totalExp: lv.totalExp || 0,
        progressPercent: lv.progressPercent || 0,
        achievements: achRes.data || [],
        rankings: rankRes.data?.records || rankRes.data || []
      })
    })
  },

  switchTab(e) {
    this.setData({ activeTab: e.currentTarget.dataset.tab })
  }
})
