// pages/quiz/quiz.js — v1.6 考前冲刺模拟快测
const {
  startQuiz,
  answerQuiz,
  finishQuiz,
  getQuizHistory,
  getSubjectList
} = require('../../utils/request')

const MODE_LABELS = {
  WEAK_FIRST: '薄弱优先',
  CHAPTER: '章节专测',
  DECK: '卡组快测',
  RANDOM: '随机抽查'
}

Page({
  data: {
    isLoggedIn: false,
    // 视图：setup | answering | history
    view: 'setup',
    loading: false,

    // 组卷参数
    modes: [
      { key: 'WEAK_FIRST', label: '薄弱优先', desc: '70% 来自错题与薄弱点' },
      { key: 'CHAPTER', label: '章节专测', desc: '按章节未学/不熟优先' },
      { key: 'DECK', label: '卡组快测', desc: '从卡组或收藏夹抽取' },
      { key: 'RANDOM', label: '随机抽查', desc: '全科目随机抽题' }
    ],
    mode: 'WEAK_FIRST',
    countOptions: [10, 20, 30],
    countIndex: 0,
    count: 10,
    timeLimitOptions: [0, 60, 120, 300],
    timeLimitIndex: 0,
    subjects: [],
    subjectIndex: -1,
    subjectId: null,
    chapters: [],
    chapterIndex: -1,
    chapterId: null,
    decks: [],
    deckIndex: -1,
    deckId: null,

    // 测验进行中
    sessionId: null,
    items: [],
    currentIndex: 0,
    currentItem: null,
    showAnswer: false,
    resultStatus: null,
    secondsLeft: 0,
    timerText: '',
    answeredCount: 0,
    startTimeMs: 0,

    // 历史
    history: [],
    historyPage: 1,
    historyHasMore: true
  },

  onLoad(options) {
    const userInfo = wx.getStorageSync('userInfo')
    const token = wx.getStorageSync('token')
    const isLoggedIn = !!(userInfo && userInfo.userId && token)
    if (!isLoggedIn) {
      this.setData({ isLoggedIn: false })
      return
    }
    this.setData({ isLoggedIn: true }, () => {
      this.loadSetupData()
      // 从卡组页 / 章节页带参进入，直接开考
      if (options.mode) {
        const mode = options.mode
        const patch = { mode }
        if (options.subjectId) {
          patch.subjectId = parseInt(options.subjectId)
          patch.mode = 'CHAPTER'
        }
        if (options.chapterId) {
          patch.chapterId = parseInt(options.chapterId)
          patch.mode = 'CHAPTER'
        }
        if (options.deckId) {
          patch.deckId = parseInt(options.deckId)
          patch.mode = 'DECK'
        }
        if (options.count) {
          const c = parseInt(options.count)
          const idx = this.data.countOptions.indexOf(c)
          if (idx >= 0) { patch.countIndex = idx; patch.count = c }
        }
        this.setData(patch, () => this.handleStart())
      }
    })
  },

  onUnload() {
    this.clearTimer()
  },

  loadSetupData() {
    // 科目
    getSubjectList().then(res => {
      const list = (res.data && res.data.records) ? res.data.records : (Array.isArray(res.data) ? res.data : [])
      this.setData({ subjects: list })
    }).catch(() => {})
    // 卡组
    const { getDeckList } = require('../../utils/request')
    getDeckList().then(res => {
      this.setData({ decks: res.data || [] })
    }).catch(() => {})
  },

  // ==================== 组卷设置 ====================
  switchView(e) {
    const view = e.currentTarget.dataset.view
    this.setData({ view })
    if (view === 'history') this.fetchHistory()
  },

  selectMode(e) {
    const mode = e.currentTarget.dataset.mode
    this.setData({ mode })
  },

  onCountChange(e) {
    const idx = Number(e.detail.value)
    this.setData({ countIndex: idx, count: this.data.countOptions[idx] })
  },

  onTimeLimitChange(e) {
    const idx = Number(e.detail.value)
    this.setData({ timeLimitIndex: idx })
  },

  onSubjectChange(e) {
    const idx = Number(e.detail.value)
    if (idx < 0) {
      this.setData({ subjectIndex: -1, subjectId: null, chapters: [], chapterIndex: -1, chapterId: null })
      return
    }
    const subjectId = this.data.subjects[idx].subjectId
    this.setData({ subjectIndex: idx, subjectId, chapterIndex: -1, chapterId: null }, () => {
      this.loadChapters(subjectId)
    })
  },

  loadChapters(subjectId) {
    const { getChapterTree } = require('../../utils/request')
    getChapterTree(subjectId).then(res => {
      this.setData({ chapters: res.data || [] })
    }).catch(() => this.setData({ chapters: [] }))
  },

  onChapterChange(e) {
    const idx = Number(e.detail.value)
    if (idx < 0) {
      this.setData({ chapterIndex: -1, chapterId: null })
      return
    }
    this.setData({ chapterIndex: idx, chapterId: this.data.chapters[idx].chapterId })
  },

  onDeckChange(e) {
    const idx = Number(e.detail.value)
    if (idx < 0) {
      this.setData({ deckIndex: -1, deckId: null })
      return
    }
    this.setData({ deckIndex: idx, deckId: this.data.decks[idx].deckId })
  },

  handleStart() {
    if (this.data.loading) return
    const mode = this.data.mode
    const payload = {
      mode,
      count: this.data.count,
      timeLimitSec: this.data.timeLimitOptions[this.data.timeLimitIndex] || undefined
    }
    if (mode === 'CHAPTER') {
      if (!this.data.subjectId) {
        wx.showToast({ title: '请先选择科目', icon: 'none' })
        return
      }
      payload.subjectId = this.data.subjectId
      if (this.data.chapterId) payload.chapterId = this.data.chapterId
    } else if (mode === 'DECK') {
      if (this.data.deckId) payload.deckId = this.data.deckId
    } else {
      if (this.data.subjectId) payload.subjectId = this.data.subjectId
    }

    this.setData({ loading: true })
    startQuiz(payload).then(res => {
      const data = res.data || {}
      const items = data.items || []
      if (items.length === 0) {
        this.setData({ loading: false })
        wx.showToast({ title: '暂无可用卡片，请先学习或添加卡片', icon: 'none' })
        return
      }
      const timeLimit = data.timeLimitSec || 0
      this.setData({
        loading: false,
        view: 'answering',
        sessionId: data.sessionId,
        items,
        currentIndex: 0,
        currentItem: items[0],
        showAnswer: false,
        resultStatus: null,
        answeredCount: 0,
        startTimeMs: Date.now(),
        secondsLeft: timeLimit
      }, () => {
        wx.setNavigationBarTitle({ title: MODE_LABELS[mode] || '冲刺快测' })
        this.itemStartMs = Date.now()
        if (timeLimit > 0) this.startTimer()
      })
    }).catch(err => {
      this.setData({ loading: false })
      wx.showToast({ title: (err && err.message) || '开考失败', icon: 'none' })
    })
  },

  // ==================== 答题 ====================
  revealAnswer() {
    this.setData({ showAnswer: true })
  },

  selectResult(e) {
    const status = Number(e.currentTarget.dataset.status)
    this.setData({ resultStatus: status })
  },

  submitAnswer() {
    const status = this.data.resultStatus
    if (status === null || status === undefined) {
      wx.showToast({ title: '请先自评掌握程度', icon: 'none' })
      return
    }
    const item = this.data.currentItem
    if (!item) return
    const spent = Math.max(1, Math.round((Date.now() - (this.itemStartMs || Date.now())) / 1000))
    answerQuiz(this.data.sessionId, {
      seqNo: item.seqNo,
      resultStatus: status,
      timeSpentSec: spent
    }).then(() => {
      this.gotoNext()
    }).catch(err => {
      wx.showToast({ title: (err && err.message) || '提交失败', icon: 'none' })
    })
  },

  gotoNext() {
    const next = this.data.currentIndex + 1
    if (next >= this.data.items.length) {
      this.handleFinish()
      return
    }
    this.setData({
      currentIndex: next,
      currentItem: this.data.items[next],
      showAnswer: false,
      resultStatus: null,
      answeredCount: this.data.answeredCount + 1,
      itemStartMs: Date.now()
    })
  },

  handleFinish() {
    if (this.data.loading) return
    this.clearTimer()
    this.setData({ loading: true })
    finishQuiz(this.data.sessionId, false).then(res => {
      this.setData({ loading: false })
      const report = res.data || {}
      wx.redirectTo({
        url: `/pages/quiz-result/quiz-result?sessionId=${this.data.sessionId}&score=${report.score || 0}`
      })
    }).catch(err => {
      this.setData({ loading: false })
      wx.showToast({ title: (err && err.message) || '交卷失败', icon: 'none' })
    })
  },

  abandonQuiz() {
    wx.showModal({
      title: '结束快测',
      content: '中途退出将不会保存成绩，确认结束？',
      confirmText: '结束',
      success: res => {
        if (res.confirm) {
          this.clearTimer()
          this.setData({ view: 'setup', sessionId: null })
          wx.setNavigationBarTitle({ title: '冲刺快测' })
        }
      }
    })
  },

  // ==================== 计时器 ====================
  startTimer() {
    this.clearTimer()
    this.itemStartMs = Date.now()
    this._timer = setInterval(() => {
      const left = this.data.secondsLeft - 1
      if (left <= 0) {
        this.clearTimer()
        wx.showToast({ title: '时间到，自动交卷', icon: 'none' })
        this.handleFinish()
        return
      }
      const m = Math.floor(left / 60)
      const s = left % 60
      this.setData({
        secondsLeft: left,
        timerText: (m < 10 ? '0' : '') + m + ':' + (s < 10 ? '0' : '') + s
      })
    }, 1000)
  },

  clearTimer() {
    if (this._timer) {
      clearInterval(this._timer)
      this._timer = null
    }
  },

  // ==================== 历史 ====================
  fetchHistory() {
    getQuizHistory(this.data.historyPage, 20).then(res => {
      const page = res.data || {}
      const records = page.records || []
      this.setData({
        history: this.data.historyPage === 1 ? records : this.data.history.concat(records),
        historyHasMore: this.data.history.length + records.length < (page.total || 0)
      })
    }).catch(() => {})
  },

  loadMoreHistory() {
    if (!this.data.historyHasMore) return
    this.setData({ historyPage: this.data.historyPage + 1 }, () => this.fetchHistory())
  },

  viewReport(e) {
    const sessionId = e.currentTarget.dataset.sessionid
    wx.navigateTo({ url: `/pages/quiz-result/quiz-result?sessionId=${sessionId}&review=1` })
  },

  goLogin() {
    wx.switchTab({ url: '/pages/profile/profile' })
  }
})
