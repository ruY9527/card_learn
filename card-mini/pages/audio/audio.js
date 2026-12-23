const { getAudioPlaylist } = require('../../utils/request')

Page({
  data: {
    items: [],
    loading: false,
    currentIndex: 0,
    current: null,
    playing: false,
    showAnswer: false,
    countdown: 0,
    progressPercent: 0
  },

  timer: null,
  advanceTimer: null,

  onLoad() {
    this.loadPlaylist()
  },

  onUnload() {
    this.clearTimers()
  },

  onHide() {
    this.clearTimers()
    if (this.data.playing) {
      this.setData({ playing: false })
    }
  },

  clearTimers() {
    if (this.timer) {
      clearInterval(this.timer)
      this.timer = null
    }
    if (this.advanceTimer) {
      clearTimeout(this.advanceTimer)
      this.advanceTimer = null
    }
  },

  loadPlaylist() {
    this.setData({ loading: true })
    getAudioPlaylist().then((res) => {
      const items = (res && res.data) || []
      const current = items[0] || null
      this.setData({
        items,
        loading: false,
        currentIndex: 0,
        current,
        showAnswer: false,
        countdown: current ? current.pauseSeconds || 3 : 0,
        progressPercent: items.length > 0 ? Math.round(100 / items.length) : 0
      })
    }).catch(() => {
      this.setData({ items: [], current: null, loading: false, playing: false })
    })
  },

  syncCurrent(index) {
    const items = this.data.items
    if (items.length === 0) return
    const safeIndex = (index + items.length) % items.length
    const current = items[safeIndex]
    this.clearTimers()
    this.setData({
      currentIndex: safeIndex,
      current,
      showAnswer: false,
      countdown: current.pauseSeconds || 3,
      progressPercent: Math.round(((safeIndex + 1) / items.length) * 100)
    })
    if (this.data.playing) {
      this.startTicking()
    }
  },

  startTicking() {
    this.clearTimers()
    this.timer = setInterval(() => {
      const next = this.data.countdown - 1
      if (next > 0) {
        this.setData({ countdown: next })
      } else {
        this.setData({ countdown: 0, showAnswer: true })
        if (this.timer) {
          clearInterval(this.timer)
          this.timer = null
        }
        this.advanceTimer = setTimeout(() => {
          if (this.data.playing && this.data.items.length > 0) {
            this.syncCurrent(this.data.currentIndex + 1)
          }
        }, 2500)
      }
    }, 1000)
  },

  onTogglePlay() {
    if (!this.data.current) return
    const playing = !this.data.playing
    this.setData({ playing })
    if (playing) {
      this.startTicking()
    } else {
      this.clearTimers()
    }
  },

  onPrev() {
    if (this.data.items.length === 0) return
    this.syncCurrent(this.data.currentIndex - 1)
  },

  onNext() {
    if (this.data.items.length === 0) return
    this.syncCurrent(this.data.currentIndex + 1)
  },

  onSelectItem(e) {
    const index = Number(e.currentTarget.dataset.index)
    if (isNaN(index)) return
    this.syncCurrent(index)
  },

  onToggleAnswer() {
    if (!this.data.current) return
    this.setData({ showAnswer: !this.data.showAnswer })
  },

  onCopyText() {
    const current = this.data.current
    if (!current) return
    const text = `题目：${current.frontSpeech}\n参考答案：${current.backSpeech || ''}`
    wx.setClipboardData({
      data: text,
      success: () => wx.showToast({ title: '已复制文本', icon: 'success' })
    })
  }
})
