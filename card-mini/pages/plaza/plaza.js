const {
  listPlazaDecks,
  toggleDeckSubscribe,
  listStudyGroups,
  joinStudyGroup,
  checkinStudyGroup,
  getGroupPresence,
  cheerGroupMember
} = require('../../utils/request')

Page({
  data: {
    tab: 'decks',
    decks: [],
    groups: [],
    presenceGroupId: null,
    presence: { focusingCount: 0, members: [] }
  },

  presenceTimer: null,

  onLoad() {
    this.loadDecks()
    this.loadGroups()
  },

  onHide() {
    this.stopPresencePolling()
  },

  onUnload() {
    this.stopPresencePolling()
  },

  onSwitchTab(e) {
    this.setData({ tab: e.currentTarget.dataset.tab })
    if (this.data.tab === 'groups') {
      this.startPresencePolling()
    } else {
      this.stopPresencePolling()
    }
  },

  loadDecks() {
    listPlazaDecks().then((res) => {
      this.setData({ decks: (res && res.data) || [] })
    }).catch(() => {
      this.setData({ decks: [] })
    })
  },

  loadGroups() {
    listStudyGroups().then((res) => {
      const groups = (res && res.data) || []
      const joined = groups.find((g) => g.joined)
      this.setData({ groups, presenceGroupId: joined ? joined.groupId : null })
      if (joined && this.data.tab === 'groups') {
        this.startPresencePolling()
      }
    }).catch(() => {
      this.setData({ groups: [] })
    })
  },

  startPresencePolling() {
    this.stopPresencePolling()
    if (!this.data.presenceGroupId) return
    this.loadPresence()
    this.presenceTimer = setInterval(() => this.loadPresence(), 30000)
  },

  stopPresencePolling() {
    if (this.presenceTimer) {
      clearInterval(this.presenceTimer)
      this.presenceTimer = null
    }
  },

  loadPresence() {
    const groupId = this.data.presenceGroupId
    if (!groupId) return
    getGroupPresence(groupId).then((res) => {
      this.setData({ presence: (res && res.data) || { focusingCount: 0, members: [] } })
    }).catch(() => {
      this.setData({ presence: { focusingCount: 0, members: [] } })
    })
  },

  onSelectPresence(e) {
    const groupId = e.currentTarget.dataset.id
    this.setData({ presenceGroupId: groupId })
    this.startPresencePolling()
  },

  onCheer(e) {
    const groupId = e.currentTarget.dataset.gid
    const targetUserId = e.currentTarget.dataset.uid
    cheerGroupMember(groupId, targetUserId).then((res) => {
      wx.showToast({ title: (res && res.data && res.data.message) || '加油已送达', icon: 'none' })
      this.loadPresence()
    }).catch(() => {
      wx.showToast({ title: '加油失败', icon: 'none' })
    })
  },

  onToggleSub(e) {
    const deckId = e.currentTarget.dataset.id
    toggleDeckSubscribe(deckId).then((res) => {
      wx.showToast({ title: res.data && res.data.subscribed ? '已订阅' : '已取消', icon: 'success' })
      this.loadDecks()
    })
  },

  onJoinGroup(e) {
    const groupId = e.currentTarget.dataset.id
    joinStudyGroup({ groupId }).then(() => {
      wx.showToast({ title: '已加入小组', icon: 'success' })
      this.loadGroups()
    })
  },

  onCheckin(e) {
    const groupId = e.currentTarget.dataset.id
    checkinStudyGroup(groupId, { studiedCards: 20, note: '已完成今日打卡' }).then(() => {
      wx.showToast({ title: '打卡成功', icon: 'success' })
    })
  }
})
