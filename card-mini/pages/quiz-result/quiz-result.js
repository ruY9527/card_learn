// pages/quiz-result/quiz-result.js — v1.6 快测诊断报告
const { getQuizReport, finishQuiz } = require('../../utils/request')

Page({
  data: {
    sessionId: null,
    review: false,
    loading: true,
    report: null,
    syncing: false,
    synced: false
  },

  onLoad(options) {
    const sessionId = parseInt(options.sessionId) || 0
    const review = options.review === '1'
    if (!sessionId) {
      this.setData({ loading: false })
      wx.showToast({ title: '报告参数错误', icon: 'none' })
      return
    }
    this.setData({ sessionId, review }, () => {
      wx.setNavigationBarTitle({ title: review ? '报告复盘' : '诊断报告' })
      this.fetchReport()
    })
  },

  fetchReport() {
    getQuizReport(this.data.sessionId).then(res => {
      this.setData({ report: res.data || null, loading: false })
    }).catch(err => {
      this.setData({ loading: false })
      wx.showToast({ title: (err && err.message) || '加载报告失败', icon: 'none' })
    })
  },

  syncToSm2() {
    if (this.data.syncing || this.data.synced) return
    wx.showModal({
      title: '同步错题',
      content: '将本次答错与模糊的卡片同步至 SM-2 智能复习计划？',
      confirmText: '同步',
      success: res => {
        if (!res.confirm) return
        this.setData({ syncing: true })
        finishQuiz(this.data.sessionId, true).then(res => {
          this.setData({ syncing: false, synced: true, report: res.data || this.data.report })
          wx.showToast({ title: '已同步至复习计划', icon: 'success' })
        }).catch(err => {
          this.setData({ syncing: false })
          wx.showToast({ title: (err && err.message) || '同步失败', icon: 'none' })
        })
      }
    })
  },

  backToQuiz() {
    wx.navigateBack()
  },

  goHome() {
    wx.switchTab({ url: '/pages/index/index' })
  }
})
