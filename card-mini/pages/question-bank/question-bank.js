const {
  getSubjectList,
  getLearnerQuestionStats,
  listLearnerQuestionSources,
  getQuestionDetail,
  getLearnerMistakeStats,
  drillLearnerQuestions,
  submitQuestionAttempt,
  updateQuestionUserStat,
  demoteCardForReview,
  getRelatedQuestions,
  generateLearnerCardFromQuestion,
  getQuestionLinkedCards
} = require('../../utils/request')

const TYPE_MAP = {
  SINGLE: '单选题',
  MULTIPLE: '多选题',
  JUDGE: '判断题',
  FILL_BLANK: '填空题',
  ESSAY: '简答/综合题',
  CODE: '算法代码题',
  CASE_SUB: '案例分析题'
}

const ROLE_MAP = {
  PRIMARY: '核心主考',
  SECONDARY: '辅助考点',
  PREREQUISITE: '前置知识',
  DISTRACTOR: '干扰项易混'
}

const MISTAKE_REASONS = [
  { value: 'CONCEPT_BLUR', label: '概念模糊' },
  { value: 'TRAP_OPTION', label: '误入干扰项' },
  { value: 'CALC_ERROR', label: '计算失误' },
  { value: 'FORGOT', label: '细节遗忘' },
  { value: 'CARELESS', label: '审题粗心' }
]

const OBJECTIVE_TYPES = ['SINGLE', 'MULTIPLE', 'JUDGE', 'FILL_BLANK']

Page({
  data: {
    stats: {},
    sources: [],
    mistakeStats: null,
    userFilterOptions: [
      { value: 'ALL', label: '全部' },
      { value: 'UNATTEMPTED', label: '未做' },
      { value: 'WRONG', label: '错题' },
      { value: 'FAVORITED', label: '收藏' }
    ],
    userFilter: 'ALL',
    subjectOptions: [{ subjectId: '', subjectName: '全部科目' }],
    subjectPickerIdx: 0,
    subjectId: '',
    chapterId: '',
    cardId: '',
    autoDemoteOnWrong: true,
    loading: false,
    questions: [],
    activeIndex: 0,
    activeQuestion: null,
    isObjective: true,
    currentAnswer: '',
    eliminatedMap: {},
    submitting: false,
    attemptResult: null,
    subjectiveRevealed: false,
    selectedMistakeTag: '',
    personalNoteDraft: '',
    linkedCards: [],
    relatedQuestions: [],
    mistakeReasons: MISTAKE_REASONS
  },

  onLoad(options) {
    const patch = {}
    if (options && options.userFilter) patch.userFilter = options.userFilter.toUpperCase()
    if (options && options.subjectId) patch.subjectId = Number(options.subjectId) || ''
    if (options && options.chapterId) patch.chapterId = Number(options.chapterId) || ''
    if (options && options.cardId) patch.cardId = Number(options.cardId) || ''
    if (Object.keys(patch).length > 0) this.setData(patch)
    this.loadInit()
  },

  loadInit() {
    this.loadStats()
    getSubjectList().then((res) => {
      const list = (res && res.data) || []
      const subjectOptions = [{ subjectId: '', subjectName: '全部科目' }].concat(list)
      let idx = 0
      if (this.data.subjectId) {
        const found = subjectOptions.findIndex((s) => Number(s.subjectId) === Number(this.data.subjectId))
        if (found >= 0) idx = found
      }
      this.setData({ subjectOptions, subjectPickerIdx: idx })
    }).catch(() => {})
    this.fetchQuestions()
  },

  loadStats() {
    getLearnerQuestionStats().then((res) => {
      if (res && res.data) this.setData({ stats: res.data })
    }).catch(() => {})
    listLearnerQuestionSources().then((res) => {
      this.setData({ sources: (res && res.data) || [] })
    }).catch(() => {})
    getLearnerMistakeStats().then((res) => {
      if (res && res.data) this.setData({ mistakeStats: res.data })
    }).catch(() => {})
  },

  loadActiveQuestionDetail(questionId) {
    if (!questionId) return
    getQuestionDetail(questionId).then((res) => {
      if (res && res.data) this.setData({ activeQuestion: this.decorateQuestion(res.data) })
    }).catch(() => {})
  },

  fetchQuestions() {
    this.setData({ loading: true })
    drillLearnerQuestions({
      subjectId: this.data.subjectId || undefined,
      chapterId: this.data.chapterId || undefined,
      cardId: this.data.cardId || undefined,
      userFilter: this.data.userFilter,
      pageNum: 1,
      pageSize: 30
    }).then((res) => {
      const raw = (res && res.data && res.data.records) || []
      const questions = raw.map((q) => this.decorateQuestion(q))
      this.setData({ questions, loading: false })
      if (questions.length > 0) {
        this.selectQuestionAt(0)
      } else {
        this.setData({ activeQuestion: null, linkedCards: [], relatedQuestions: [] })
      }
    }).catch(() => {
      this.setData({ questions: [], activeQuestion: null, loading: false })
    })
  },

  decorateQuestion(q) {
    const parts = []
    if (q.sourceName) parts.push(q.sourceName)
    else if (q.sourceYear) parts.push(`${q.sourceYear}年`)
    if (q.originalQuestionNo) parts.push(q.originalQuestionNo)
    const decorated = Object.assign({}, q, {
      _sourceLabel: parts.join(' · ') || '统一题库',
      _typeLabel: TYPE_MAP[q.questionType] || q.questionType || '题目'
    })
    return decorated
  },

  decorateLinks(links) {
    return (links || []).map((lk) => Object.assign({}, lk, {
      _roleLabel: ROLE_MAP[lk.relationRole] || '关联考点',
      _masteryLabel: lk.userMasteryStatus === 2 ? '已掌握' : lk.userMasteryStatus === 1 ? '模糊' : '待巩固'
    }))
  },

  refreshOptionClasses(q, currentAnswer, attemptResult) {
    if (!q || !q.options) return q
    const selectedSet = (currentAnswer || '').split(',').map((s) => s.trim().toUpperCase()).filter(Boolean)
    const stdSet = attemptResult && attemptResult.correctAnswer
      ? attemptResult.correctAnswer.split(/[,\s]+/).map((s) => s.trim().toUpperCase()).filter(Boolean)
      : []
    const options = q.options.map((opt) => {
      const key = (opt.key || '').toUpperCase()
      const selected = selectedSet.indexOf(key) >= 0
      let cls = ''
      if (!attemptResult) {
        cls = selected ? 'selected' : ''
      } else if (stdSet.indexOf(key) >= 0) {
        cls = 'correct'
      } else if (selected) {
        cls = 'wrong'
      }
      return Object.assign({}, opt, { _cls: cls })
    })
    return Object.assign({}, q, { options })
  },

  selectQuestionAt(idx) {
    const list = this.data.questions || []
    if (idx < 0 || idx >= list.length) return
    const q = this.refreshOptionClasses(list[idx], '', null)
    this._enteredAt = Date.now()
    this.setData({
      activeIndex: idx,
      activeQuestion: q,
      isObjective: OBJECTIVE_TYPES.indexOf(q.questionType) >= 0,
      currentAnswer: '',
      eliminatedMap: {},
      attemptResult: null,
      subjectiveRevealed: false,
      selectedMistakeTag: (q.userStat && q.userStat.lastMistakeReason) || '',
      personalNoteDraft: (q.userStat && q.userStat.personalNote) || '',
      linkedCards: this.decorateLinks(q.cardLinks),
      relatedQuestions: []
    })
    getRelatedQuestions(q.questionId, 4).then((res) => {
      this.setData({ relatedQuestions: (res && res.data) || [] })
    }).catch(() => {})
  },

  onSelectUserFilter(e) {
    this.setData({ userFilter: e.currentTarget.dataset.val })
    this.fetchQuestions()
  },

  onSubjectChange(e) {
    const idx = Number(e.detail.value) || 0
    const opt = this.data.subjectOptions[idx] || { subjectId: '' }
    this.setData({ subjectPickerIdx: idx, subjectId: opt.subjectId || '', chapterId: '' })
    this.fetchQuestions()
  },

  toggleAutoDemote() {
    this.setData({ autoDemoteOnWrong: !this.data.autoDemoteOnWrong })
  },

  clearCardFilter() {
    this.setData({ cardId: '' })
    this.fetchQuestions()
  },

  onSelectOption(e) {
    const key = e.currentTarget.dataset.key
    const q = this.data.activeQuestion
    if (!q) return
    let nextAns = key
    if (q.questionType === 'MULTIPLE') {
      const arr = (this.data.currentAnswer || '').split(',').map((s) => s.trim()).filter(Boolean)
      const pos = arr.indexOf(key)
      if (pos >= 0) arr.splice(pos, 1)
      else arr.push(key)
      arr.sort()
      nextAns = arr.join(',')
    }
    const updatedQ = this.refreshOptionClasses(q, nextAns, this.data.attemptResult)
    const eliminatedMap = Object.assign({}, this.data.eliminatedMap)
    delete eliminatedMap[key]
    this.setData({ currentAnswer: nextAns, activeQuestion: updatedQ, eliminatedMap })
  },

  onEliminateOption(e) {
    if (this.data.attemptResult) return
    const key = e.currentTarget.dataset.key
    const eliminatedMap = Object.assign({}, this.data.eliminatedMap)
    eliminatedMap[key] = !eliminatedMap[key]
    this.setData({ eliminatedMap })
  },

  onSelectJudge(e) {
    this.setData({ currentAnswer: e.currentTarget.dataset.val })
  },

  onAnswerInput(e) {
    this.setData({ currentAnswer: e.detail.value })
  },

  onToggleSubjective() {
    this.setData({ subjectiveRevealed: !this.data.subjectiveRevealed })
  },

  onSelfEval(e) {
    const evalVal = Number(e.currentTarget.dataset.eval)
    this.submitAttemptInternal(evalVal)
  },

  onSubmitAttempt() {
    this.submitAttemptInternal(undefined)
  },

  submitAttemptInternal(selfEval) {
    const q = this.data.activeQuestion
    if (!q || this.data.submitting) return
    if (this.data.isObjective && !this.data.currentAnswer.trim()) {
      wx.showToast({ title: '请先选择或输入答案', icon: 'none' })
      return
    }
    const spent = Math.max(1, Math.round((Date.now() - (this._enteredAt || Date.now())) / 1000))
    this.setData({ submitting: true })
    submitQuestionAttempt(q.questionId, {
      sourceCardId: this.data.cardId || null,
      practiceScene: this.data.userFilter === 'WRONG' ? 'WRONG_RETRY' : 'BANK_DRILL',
      userAnswer: this.data.currentAnswer.trim() || (selfEval === 1 ? '已掌握' : '未掌握'),
      selfEvalCorrect: selfEval,
      spentSeconds: spent,
      mistakeReasonTag: this.data.selectedMistakeTag || undefined,
      autoDemoteOnWrong: this.data.autoDemoteOnWrong
    }).then((res) => {
      const data = res && res.data
      if (!data) return
      const updatedQ = this.refreshOptionClasses(
        Object.assign({}, q, { userStat: data.userStat || q.userStat }),
        this.data.currentAnswer,
        data
      )
      this.setData({
        attemptResult: data,
        activeQuestion: updatedQ,
        linkedCards: this.decorateLinks(data.linkedCards || q.cardLinks)
      })
      this.loadStats()
    }).finally(() => {
      this.setData({ submitting: false })
    })
  },

  onToggleFavorite() {
    const q = this.data.activeQuestion
    if (!q) return
    const nextVal = q.userStat && q.userStat.favorited === 1 ? 0 : 1
    updateQuestionUserStat(q.questionId, { favorited: nextVal }).then((res) => {
      const updated = Object.assign({}, q, { userStat: (res && res.data) || q.userStat })
      this.setData({ activeQuestion: updated })
      wx.showToast({ title: nextVal === 1 ? '已收藏本题' : '已取消收藏', icon: 'none' })
    })
  },

  onSaveMistakeTag(e) {
    const tag = e.currentTarget.dataset.tag
    const q = this.data.activeQuestion
    if (!q) return
    this.setData({ selectedMistakeTag: tag })
    updateQuestionUserStat(q.questionId, { lastMistakeReason: tag }).then(() => {
      wx.showToast({ title: '已记录错因', icon: 'success' })
    })
  },

  onNoteInput(e) {
    this.setData({ personalNoteDraft: e.detail.value })
  },

  onSavePersonalNote() {
    const q = this.data.activeQuestion
    if (!q) return
    updateQuestionUserStat(q.questionId, { personalNote: this.data.personalNoteDraft }).then(() => {
      wx.showToast({ title: '解题心得已保存', icon: 'success' })
    })
  },

  onManualDemoteFakeCards() {
    const ids = (this.data.attemptResult && this.data.attemptResult.fakeMasteryCardIds) || []
    if (!ids.length) return
    Promise.all(ids.map((cid) => demoteCardForReview(cid))).then(() => {
      wx.showToast({ title: '已降级加入今日复习', icon: 'success' })
    })
  },

  onAskAiDeep() {
    const q = this.data.activeQuestion
    if (!q) return
    const prompt = `请帮我深度解析这道题：\n${q.stem}\n${this.data.currentAnswer ? '我的作答：' + this.data.currentAnswer : ''}`
    wx.navigateTo({
      url: `/pages/tutor/tutor?topic=${encodeURIComponent(prompt.slice(0, 400))}`
    })
  },

  onAiExtractCard() {
    const q = this.data.activeQuestion
    if (!q) return
    wx.showLoading({ title: 'AI 提炼中...' })
    generateLearnerCardFromQuestion({ questionId: q.questionId, cardType: 'QA', persist: true })
      .then(() => getQuestionLinkedCards(q.questionId))
      .then((res) => {
        this.setData({ linkedCards: this.decorateLinks((res && res.data) || []) })
        wx.showToast({ title: '已提炼并关联知识卡', icon: 'success' })
      })
      .finally(() => wx.hideLoading())
  },

  onJumpCard(e) {
    const cardId = e.currentTarget.dataset.cardId
    if (!cardId) return
    wx.navigateTo({ url: `/pages/card/card?cardId=${cardId}` })
  },

  onSwitchRelated(e) {
    const qid = Number(e.currentTarget.dataset.qid)
    const found = (this.data.relatedQuestions || []).find((item) => Number(item.questionId) === qid)
    if (!found) return
    const list = [this.decorateQuestion(found)].concat(this.data.questions || [])
    this.setData({ questions: list })
    this.selectQuestionAt(0)
  },

  onPrevQuestion() {
    if (this.data.activeIndex > 0) this.selectQuestionAt(this.data.activeIndex - 1)
  },

  onNextQuestion() {
    if (this.data.activeIndex < this.data.questions.length - 1) this.selectQuestionAt(this.data.activeIndex + 1)
  }
})
