const {
  listPlazaDecks,
  toggleDeckSubscribe,
  listStudyGroups,
  joinStudyGroup,
  checkinStudyGroup
} = require('../../utils/request')

Page({
  data: {
    tab: 'decks',
    decks: [],
    groups: []
  },

  onLoad() {
    this.loadDecks()
    this.loadGroups()
  },

  onSwitchTab(e) {
    this.setData({ tab: e.currentTarget.dataset.tab })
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
      this.setData({ groups: (res && res.data) || [] })
    }).catch(() => {
      this.setData({ groups: [] })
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
