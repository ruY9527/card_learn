const {
  listExamPapers,
  listExamHistory,
  gradeExamEssays,
  startExamAttempt,
  resumeExamAttempt,
  listInProgressAttempts,
  discardExamAttempt,
  saveExamAnswer,
  submitExamAttempt,
  convertExamWrongToCards,
  createDeckFromExamAttempt
} = require('../../utils/request')

Page({
  data: {
    mode: 'list',
    papers: [],
    history: [],
    inProgressAttempts: [],
    session: null,
    report: null,
    answers: {},
    remainingSeconds: 0,
    countdownText: ''
  },

  onLoad() {
    this.loadPapers()
    this.loadInProgress()
    this.loadHistory()
  },

  loadHistory() {
    listExamHistory().then((res) => {
      this.setData({ history: (res && res.data) || [] })
    }).catch(() => {
      this.setData({ history: [] })
    })
  },

  onGradeEssays() {
    const attemptId = this.data.report && this.data.report.attemptId
    if (!attemptId) return
    gradeExamEssays(attemptId).then(() => {
      wx.showToast({ title: 'AI 简答批改已完成', icon: 'success' })
      this.loadHistory()
    })
  },

  onUnload() {
    this.stopCountdown()
  },

  onHide() {
    this.stopCountdown()
  },

  onShow() {
    if (this.data.mode === 'taking' && this.data.session) {
      this.startCountdown(this.data.remainingSeconds)
    }
  },

  stopCountdown() {
    if (this.countdownTimer) {
      clearInterval(this.countdownTimer)
      this.countdownTimer = null
    }
  },

  formatCountdown(seconds) {
    const safe = Math.max(0, seconds)
    const h = Math.floor(safe / 3600)
    const m = Math.floor((safe % 3600) / 60)
    const s = safe % 60
    const pad = (n) => (n < 10 ? '0' + n : '' + n)
    return h > 0 ? pad(h) + ':' + pad(m) + ':' + pad(s) : pad(m) + ':' + pad(s)
  },

  startCountdown(seconds) {
    this.stopCountdown()
    const safe = Math.max(0, seconds)
    this.setData({ remainingSeconds: safe, countdownText: this.formatCountdown(safe) })
    this.countdownTimer = setInterval(() => {
      const next = Math.max(0, this.data.remainingSeconds - 1)
      this.setData({ remainingSeconds: next, countdownText: this.formatCountdown(next) })
      if (next === 0) {
        this.stopCountdown()
        wx.showToast({ title: '考试时间到，自动交卷', icon: 'none' })
        this.onSubmitExam()
      }
    }, 1000)
  },

  loadPapers() {
    listExamPapers().then((res) => {
      this.setData({ papers: (res && res.data) || [] })
    }).catch(() => {
      this.setData({ papers: [] })
    })
  },

  loadInProgress() {
    listInProgressAttempts().then((res) => {
      this.setData({ inProgressAttempts: (res && res.data) || [] })
    }).catch(() => {
      this.setData({ inProgressAttempts: [] })
    })
  },

  applySession(vo, seconds) {
    const answers = {}
    for (const q of (vo && vo.questions) || []) {
      if (q.userAnswer) answers[q.questionId] = q.userAnswer
    }
    this.setData({ mode: 'taking', session: vo, answers })
    this.startCountdown(seconds)
  },

  onStartExam(e) {
    const paperId = e.currentTarget.dataset.id
    startExamAttempt(paperId).then((res) => {
      const vo = res.data
      this.applySession(vo, Math.max(0, (vo.durationMinutes || 0) * 60))
    })
  },

  onResumeExam(e) {
    const attemptId = e.currentTarget.dataset.id
    resumeExamAttempt(attemptId).then((res) => {
      const vo = res.data
      this.applySession(vo, vo && vo.remainingSeconds != null ? vo.remainingSeconds : 0)
    })
  },

  onDiscardExam(e) {
    const attemptId = e.currentTarget.dataset.id || (this.data.session && this.data.session.attemptId)
    if (!attemptId) return
    wx.showModal({
      title: '放弃本次模考',
      content: '放弃后将永久删除本次未交卷模考及已暂存答案，且无法恢复，确定继续？',
      confirmText: '确定放弃',
      confirmColor: '#E5484D',
      success: (res) => {
        if (!res.confirm) return
        discardExamAttempt(attemptId).then(() => {
          if (this.data.session && this.data.session.attemptId === attemptId) {
            this.stopCountdown()
            this.setData({ mode: 'list', session: null, report: null })
          }
          wx.showToast({ title: '已放弃本次模考', icon: 'success' })
          this.loadPapers()
          this.loadInProgress()
        }).catch((err) => {
          wx.showToast({ title: (err && err.message) || '放弃失败', icon: 'none' })
        })
      }
    })
  },

  onAnswerInput(e) {
    const qid = e.currentTarget.dataset.qid
    const val = e.detail.value || ''
    const answers = Object.assign({}, this.data.answers)
    answers[qid] = val
    this.setData({ answers })
    if (this.data.session) {
      saveExamAnswer(this.data.session.attemptId, { questionId: qid, userAnswer: val }).catch(() => {})
    }
  },

  onSubmitExam() {
    if (!this.data.session) return
    this.stopCountdown()
    submitExamAttempt(this.data.session.attemptId).then((res) => {
      this.setData({ mode: 'report', report: res.data })
      this.loadInProgress()
    })
  },

  onConvertWrong() {
    if (!this.data.report) return
    convertExamWrongToCards(this.data.report.attemptId, { syncToScheduler: true }).then((res) => {
      const d = (res && res.data) || {}
      wx.showToast({
        title: `生成${d.draftsCreated || 0}草稿`,
        icon: 'success'
      })
    })
  },

  onPackExamDeck() {
    if (!this.data.report) return
    createDeckFromExamAttempt(this.data.report.attemptId).then((res) => {
      const d = (res && res.data) || {}
      wx.showModal({
        title: '已生成专项卡组',
        content: `卡组「${d.deckName || '模考错题卡组'}」已创建，共 ${d.cardCount || 0} 张关联错题卡片。`,
        confirmText: '去卡组开刷',
        cancelText: '留在本页',
        success: (modalRes) => {
          if (modalRes.confirm) {
            wx.navigateTo({ url: '/pages/deck/deck' })
          }
        }
      })
    }).catch((err) => {
      wx.showToast({ title: (err && err.message) || '打包失败', icon: 'none' })
    })
  },

  onBackList() {
    this.stopCountdown()
    this.setData({ mode: 'list', session: null, report: null })
    this.loadPapers()
    this.loadInProgress()
  }
})
