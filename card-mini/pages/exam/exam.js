const {
  listExamPapers,
  startExamAttempt,
  saveExamAnswer,
  submitExamAttempt,
  convertExamWrongToCards
} = require('../../utils/request')

Page({
  data: {
    mode: 'list',
    papers: [],
    session: null,
    report: null,
    answers: {}
  },

  onLoad() {
    this.loadPapers()
  },

  loadPapers() {
    listExamPapers().then((res) => {
      this.setData({ papers: (res && res.data) || [] })
    }).catch(() => {
      this.setData({ papers: [] })
    })
  },

  onStartExam(e) {
    const paperId = e.currentTarget.dataset.id
    startExamAttempt(paperId).then((res) => {
      this.setData({ mode: 'taking', session: res.data, answers: {} })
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
    submitExamAttempt(this.data.session.attemptId).then((res) => {
      this.setData({ mode: 'report', report: res.data })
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

  onBackList() {
    this.setData({ mode: 'list', session: null, report: null })
    this.loadPapers()
  }
})
