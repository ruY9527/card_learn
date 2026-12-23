const { startFocusSession, finishFocusSession, getFocusSummary, getReadiness, getMilestoneCard } = require('../../utils/request')

Page({
  data: {
    minuteOptions: [25, 45, 60],
    plannedMinutes: 25,
    displayTime: '25:00',
    running: false,
    sessionId: null,
    elapsedSeconds: 0,
    notice: '',
    summary: {
      totalSessions: 0,
      totalMinutes: 0,
      todayMinutes: 0,
      todayAwardedCount: 0,
      dailyAwardLimit: 4
    },
    ranges: [
      { value: '30d', label: '近 30 天' },
      { value: '100d', label: '百日冲刺' },
      { value: 'year', label: '年度复盘' }
    ],
    range: '30d',
    milestone: null,
    readiness: null
  },

  timer: null,
  startedAt: 0,
  promiseApi: null,

  onLoad() {
    this.loadSummary()
    this.loadMilestone()
    this.loadReadiness()
  },

  onUnload() {
    this.stopTick()
  },

  onHide() {
    this.stopTick()
  },

  stopTick() {
    if (this.timer) {
      clearInterval(this.timer)
      this.timer = null
    }
  },

  formatTime(totalSeconds) {
    const safe = Math.max(0, Math.floor(totalSeconds))
    const mm = String(Math.floor(safe / 60)).padStart(2, '0')
    const ss = String(safe % 60).padStart(2, '0')
    return `${mm}:${ss}`
  },

  onSelectMinutes(e) {
    if (this.data.running) return
    const minutes = Number(e.currentTarget.dataset.minutes)
    if (isNaN(minutes)) return
    this.setData({ plannedMinutes: minutes, displayTime: this.formatTime(minutes * 60) })
  },

  async onStart() {
    try {
      const res = await startFocusSession({ mode: 'POMODORO', plannedMinutes: this.data.plannedMinutes })
      const data = (res && res.data) || {}
      this.startedAt = Date.now()
      this.setData({ sessionId: data.sessionId, running: true, elapsedSeconds: 0, notice: '' })
      this.stopTick()
      this.timer = setInterval(() => {
        this.setData({
          elapsedSeconds: Math.floor((Date.now() - this.startedAt) / 1000)
        })
      }, 1000)
      wx.showToast({ title: '专注已开始', icon: 'success' })
    } catch (e) {
      wx.showToast({ title: '开始失败', icon: 'none' })
    }
  },

  async settle(aborted) {
    const sessionId = this.data.sessionId
    if (!sessionId) return
    this.stopTick()
    const actualMinutes = Math.max(1, Math.round((Date.now() - this.startedAt) / 60000))
    try {
      const res = await finishFocusSession(sessionId, { actualMinutes, aborted })
      const data = (res && res.data) || {}
      const notice = data.expAwarded > 0
        ? `本次专注 ${actualMinutes} 分钟，获得 +${data.expAwarded} EXP`
        : `本次专注 ${actualMinutes} 分钟已记录（需 10 分钟以上且每日不超过 4 次）`
      this.setData({ running: false, sessionId: null, notice })
      this.loadSummary()
      wx.showToast({ title: aborted ? '已放弃本轮' : '专注完成', icon: 'none' })
    } catch (e) {
      wx.showToast({ title: '结算失败', icon: 'none' })
    }
  },

  onFinish() {
    this.settle(false)
  },

  onAbort() {
    this.settle(true)
  },

  async loadSummary() {
    try {
      const res = await getFocusSummary()
      const data = (res && res.data) || {}
      this.setData({
        summary: {
          totalSessions: data.totalSessions || 0,
          totalMinutes: data.totalMinutes || 0,
          todayMinutes: data.todayMinutes || 0,
          todayAwardedCount: data.todayAwardedCount || 0,
          dailyAwardLimit: data.dailyAwardLimit || 4
        }
      })
    } catch (e) {
      // 静默
    }
  },

  async loadReadiness() {
    try {
      const res = await getReadiness()
      this.setData({ readiness: (res && res.data) || null })
    } catch (e) {
      // 静默
    }
  },

  async loadMilestone() {
    try {
      const res = await getMilestoneCard(this.data.range)
      this.setData({ milestone: (res && res.data) || null })
    } catch (e) {
      this.setData({ milestone: null })
    }
  },

  onSelectRange(e) {
    const range = e.currentTarget.dataset.range
    if (!range) return
    this.setData({ range })
    this.loadMilestone()
  }
})
