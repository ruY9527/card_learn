const {
  listTutorSessions,
  createTutorSession,
  listTutorMessages,
  sendTutorMessage,
  deleteTutorSession
} = require('../../utils/request')

Page({
  data: {
    modes: [
      { value: 'SOCRATIC', label: '苏格拉底' },
      { value: 'QA', label: '直接答疑' },
      { value: 'EXAMPLE', label: '举例讲解' }
    ],
    mode: 'SOCRATIC',
    sessions: [],
    sessionId: null,
    messages: [],
    inputText: '',
    weakTag: '',
    stageCode: '',
    sending: false,
    degradeTip: '',
    scrollToId: ''
  },

  onLoad(options) {
    const rawTag = options && options.weakTag ? decodeURIComponent(options.weakTag).trim() : ''
    const rawStage = options && options.stageCode ? decodeURIComponent(options.stageCode).trim().toUpperCase() : ''
    const rawTopic = options && options.topic ? decodeURIComponent(options.topic).trim() : ''
    const patch = {}
    if (rawStage) patch.stageCode = rawStage
    if (rawTag) {
      patch.weakTag = rawTag
      patch.inputText = `我正在进行薄弱标签「${rawTag}」的专项特训。请先用 1~2 个关键问题诊断我是否真正理解它的核心概念和易错点，再逐步引导我掌握。`
    } else if (rawTopic) {
      patch.inputText = rawTopic
    }
    if (Object.keys(patch).length > 0) this.setData(patch)
    this.loadSessions()
  },

  goAiDiscussion() {
    wx.navigateTo({ url: '/pages/ai-discussion/ai-discussion' })
  },

  onDismissWeakTag() {
    this.setData({ weakTag: '' })
  },

  onSelectMode(e) {
    this.setData({ mode: e.currentTarget.dataset.mode })
  },

  loadSessions() {
    listTutorSessions().then((res) => {
      const sessions = (res && res.data) || []
      this.setData({ sessions })
      if (sessions.length > 0) {
        this.setData({ sessionId: sessions[0].sessionId })
        this.loadMessages()
      } else if (this.data.weakTag || this.data.inputText) {
        // 新用户从薄弱标签或题库深挖直达时自动创建会话，避免预填输入框被隐藏
        this.onCreateSession()
      }
    }).catch(() => {
      this.setData({ sessions: [] })
    })
  },

  onSelectSession(e) {
    const sessionId = e.currentTarget.dataset.id
    this.setData({ sessionId, degradeTip: '' })
    this.loadMessages()
  },

  loadMessages() {
    const sessionId = this.data.sessionId
    if (!sessionId) return
    listTutorMessages(sessionId).then((res) => {
      const messages = (res && res.data) || []
      this.setData({ messages, scrollToId: messages.length ? 'msg-' + messages[messages.length - 1].messageId : '' })
    }).catch(() => {
      this.setData({ messages: [] })
    })
  },

  onCreateSession() {
    createTutorSession({ mode: this.data.mode }).then((res) => {
      const session = res && res.data
      if (!session) return
      const sessions = [session].concat(this.data.sessions || [])
      this.setData({
        sessions,
        sessionId: session.sessionId,
        messages: [],
        degradeTip: ''
      })
      wx.showToast({ title: '会话已创建', icon: 'success' })
    }).catch(() => {
      wx.showToast({ title: '创建失败', icon: 'none' })
    })
  },

  onDeleteSession() {
    const sessionId = this.data.sessionId
    if (!sessionId) return
    wx.showModal({
      title: '清空会话',
      content: '确定删除当前私教会话及全部消息？',
      success: (confirmRes) => {
        if (!confirmRes.confirm) return
        deleteTutorSession(sessionId).then(() => {
          const sessions = (this.data.sessions || []).filter((s) => s.sessionId !== sessionId)
          const next = sessions.length > 0 ? sessions[0].sessionId : null
          this.setData({ sessions, sessionId: next, messages: [], degradeTip: '' })
          if (next) this.loadMessages()
          wx.showToast({ title: '已清空', icon: 'success' })
        }).catch(() => {
          wx.showToast({ title: '清空失败', icon: 'none' })
        })
      }
    })
  },

  onInput(e) {
    this.setData({ inputText: e.detail.value })
  },

  onSend() {
    const content = (this.data.inputText || '').trim()
    const sessionId = this.data.sessionId
    if (!content || !sessionId || this.data.sending) return
    this.setData({ sending: true, degradeTip: '' })
    sendTutorMessage(sessionId, content, this.data.stageCode || undefined).then((res) => {
      const data = (res && res.data) || {}
      const messages = this.data.messages.concat([data.userMessage, data.assistantMessage]).filter(Boolean)
      const last = messages[messages.length - 1]
      this.setData({
        messages,
        inputText: '',
        degradeTip: data.degraded ? (data.degradeReason || 'AI 暂不可用') : '',
        scrollToId: last ? 'msg-' + last.messageId : ''
      })
    }).catch(() => {
      this.setData({ degradeTip: '追问发送失败，请稍后重试' })
    }).finally(() => {
      this.setData({ sending: false })
    })
  }
})
