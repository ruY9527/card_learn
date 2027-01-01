const {
  listAvailableAiModels,
  listDiscussionScripts,
  listDiscussionSessions,
  createDiscussionSession,
  listDiscussionMessages,
  advanceDiscussionTurn,
  interjectDiscussion,
  summarizeDiscussion,
  convertDiscussionToCards,
  deleteDiscussionSession,
  compareArenaModels
} = require('../../utils/request')

Page({
  data: {
    activeMode: 'roundtable',
    scripts: [],
    selectedScriptCode: '',
    topic: '',
    creating: false,
    sessions: [],
    activeDiscussionId: null,
    messages: [],
    advancing: false,
    interjectText: '',
    models: [],
    leftModelIdx: 0,
    rightModelIdx: 0,
    arenaPrompt: '',
    arenaLoading: false,
    arenaResult: null
  },

  onLoad(options) {
    if (options && options.mode === 'arena') {
      this.setData({ activeMode: 'arena' })
    }
    if (options && options.topic) {
      const t = decodeURIComponent(options.topic)
      this.setData({ topic: t, arenaPrompt: t })
    }
    this.loadMeta()
  },

  loadMeta() {
    listAvailableAiModels().then((res) => {
      const models = (res && res.data) || []
      this.setData({
        models,
        leftModelIdx: 0,
        rightModelIdx: models.length > 1 ? 1 : 0
      })
    }).catch(() => {})

    listDiscussionScripts().then((res) => {
      const scripts = (res && res.data) || []
      this.setData({
        scripts,
        selectedScriptCode: scripts.length > 0 ? scripts[0].scriptCode : ''
      })
    }).catch(() => {})

    this.loadSessions()
  },

  loadSessions() {
    listDiscussionSessions().then((res) => {
      const sessions = (res && res.data) || []
      this.setData({ sessions })
      if (sessions.length > 0 && !this.data.activeDiscussionId) {
        this.setData({ activeDiscussionId: sessions[0].discussionId })
        this.loadMessages(sessions[0].discussionId)
      }
    }).catch(() => {})
  },

  loadMessages(discussionId) {
    if (!discussionId) return
    listDiscussionMessages(discussionId).then((res) => {
      const data = res && res.data
      const msgs = Array.isArray(data) ? data : ((data && data.messages) || [])
      this.setData({ messages: msgs })
    }).catch(() => {})
  },

  onConvertDiscussionToCards() {
    const id = this.data.activeDiscussionId
    if (!id) return
    convertDiscussionToCards(id).then(() => {
      wx.showToast({ title: '已转为知识卡草稿', icon: 'success' })
    })
  },

  onDeleteDiscussion() {
    const id = this.data.activeDiscussionId
    if (!id) return
    deleteDiscussionSession(id).then(() => {
      wx.showToast({ title: '讨论室已删除', icon: 'success' })
      this.setData({ activeDiscussionId: null, messages: [] })
      this.loadSessions()
    })
  },

  onSwitchMode(e) {
    this.setData({ activeMode: e.currentTarget.dataset.mode })
  },

  onSelectScript(e) {
    this.setData({ selectedScriptCode: e.currentTarget.dataset.code })
  },

  onTopicInput(e) {
    this.setData({ topic: e.detail.value })
  },

  onCreateDiscussion() {
    if (!this.data.topic.trim() || this.data.creating) {
      wx.showToast({ title: '请输入讨论议题', icon: 'none' })
      return
    }
    this.setData({ creating: true })
    createDiscussionSession({
      sessionType: 'ROUNDTABLE',
      scriptCode: this.data.selectedScriptCode || undefined,
      topic: this.data.topic.trim(),
      maxRounds: 4
    }).then((res) => {
      const session = res && res.data
      if (session && session.discussionId) {
        this.setData({
          activeDiscussionId: session.discussionId,
          sessions: [session].concat(this.data.sessions || []),
          messages: [],
          topic: ''
        })
        wx.showToast({ title: '讨论室已创建', icon: 'success' })
      }
    }).finally(() => {
      this.setData({ creating: false })
    })
  },

  onSelectSession(e) {
    const id = e.currentTarget.dataset.id
    this.setData({ activeDiscussionId: id })
    this.loadMessages(id)
  },

  onNextTurn() {
    const id = this.data.activeDiscussionId
    if (!id || this.data.advancing) return
    this.setData({ advancing: true })
    advanceDiscussionTurn(id).then(() => {
      this.loadMessages(id)
    }).finally(() => {
      this.setData({ advancing: false })
    })
  },

  onInterjectInput(e) {
    this.setData({ interjectText: e.detail.value })
  },

  onSendInterject() {
    const id = this.data.activeDiscussionId
    const text = this.data.interjectText.trim()
    if (!id || !text) return
    interjectDiscussion(id, text).then(() => {
      this.setData({ interjectText: '' })
      this.loadMessages(id)
    })
  },

  onSummarize() {
    const id = this.data.activeDiscussionId
    if (!id) return
    wx.showLoading({ title: '生成纪要中...' })
    summarizeDiscussion(id).then((res) => {
      const summary = (res && res.data && res.data.summaryText) || '纪要已生成'
      wx.showModal({ title: '圆桌讨论纪要', content: summary.slice(0, 600), showCancel: false })
    }).finally(() => wx.hideLoading())
  },

  onLeftModelChange(e) {
    this.setData({ leftModelIdx: Number(e.detail.value) || 0 })
  },

  onRightModelChange(e) {
    this.setData({ rightModelIdx: Number(e.detail.value) || 0 })
  },

  onArenaInput(e) {
    this.setData({ arenaPrompt: e.detail.value })
  },

  onRunArena() {
    if (!this.data.arenaPrompt.trim() || this.data.arenaLoading) {
      wx.showToast({ title: '请输入对比问题', icon: 'none' })
      return
    }
    const left = this.data.models[this.data.leftModelIdx]
    const right = this.data.models[this.data.rightModelIdx]
    this.setData({ arenaLoading: true, arenaResult: null })
    compareArenaModels({
      prompt: this.data.arenaPrompt.trim(),
      leftProfileId: left ? left.profileId : null,
      rightProfileId: right ? right.profileId : null
    }).then((res) => {
      this.setData({ arenaResult: (res && res.data) || null })
    }).finally(() => {
      this.setData({ arenaLoading: false })
    })
  }
})
