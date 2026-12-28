// pages/deck/deck.js — v1.6 自定义卡组
const {
  getDeckList,
  createDeck,
  updateDeck,
  deleteDeck,
  previewDeckShare,
  cloneDeck,
  mergeDecks,
  pruneMasteredFromDeck,
  previewDeckImport,
  importDeckText
} = require('../../utils/request')

const THEMES = ['indigo', 'violet', 'emerald', 'amber', 'rose']

Page({
  data: {
    isLoggedIn: false,
    loading: true,
    decks: [],
    showEditor: false,
    editing: false,
    editDeckId: null,
    form: { deckName: '', description: '', coverTheme: 'indigo', isPublic: 0 },
    themes: THEMES,
    showImport: false,
    shareCode: '',
    sharePreview: null,
    importing: false,
    showTextImport: false,
    textDeckIndex: 0,
    textImportContent: '',
    textPreview: null
  },

  onLoad() {
    const userInfo = wx.getStorageSync('userInfo')
    const token = wx.getStorageSync('token')
    const isLoggedIn = !!(userInfo && userInfo.userId && token)
    if (!isLoggedIn) {
      this.setData({ isLoggedIn: false, loading: false })
      return
    }
    this.setData({ isLoggedIn: true }, () => this.fetchDecks())
  },

  onShow() {
    if (this.data.isLoggedIn) this.fetchDecks()
  },

  fetchDecks() {
    this.setData({ loading: true })
    getDeckList().then(res => {
      this.setData({ decks: res.data || [], loading: false })
    }).catch(() => this.setData({ loading: false }))
  },

  openCreate() {
    this.setData({
      showEditor: true,
      editing: false,
      editDeckId: null,
      form: { deckName: '', description: '', coverTheme: 'indigo', isPublic: 0 }
    })
  },

  openEdit(e) {
    const deck = e.currentTarget.dataset.deck
    if (!deck) return
    this.setData({
      showEditor: true,
      editing: true,
      editDeckId: deck.deckId,
      form: {
        deckName: deck.deckName || '',
        description: deck.description || '',
        coverTheme: deck.coverTheme || 'indigo',
        isPublic: deck.isPublic || 0
      }
    })
  },

  closeEditor() {
    this.setData({ showEditor: false })
  },

  onFormInput(e) {
    const field = e.currentTarget.dataset.field
    const value = e.detail.value
    this.setData({ form: Object.assign({}, this.data.form, { [field]: value }) })
  },

  selectTheme(e) {
    const theme = e.currentTarget.dataset.theme
    this.setData({ form: Object.assign({}, this.data.form, { coverTheme: theme }) })
  },

  togglePublic(e) {
    const checked = !!(e && e.detail && Array.isArray(e.detail.value) && e.detail.value.length > 0)
    this.setData({ form: Object.assign({}, this.data.form, { isPublic: checked ? 1 : 0 }) })
  },

  submitEditor() {
    const form = this.data.form
    if (!form.deckName || !form.deckName.trim()) {
      wx.showToast({ title: '请输入卡组名称', icon: 'none' })
      return
    }
    const payload = {
      deckName: form.deckName.trim(),
      description: form.description || '',
      coverTheme: form.coverTheme,
      isPublic: form.isPublic
    }
    const task = this.data.editing
      ? updateDeck(this.data.editDeckId, payload)
      : createDeck(payload)
    task.then(() => {
      wx.showToast({ title: this.data.editing ? '已保存' : '已创建', icon: 'success' })
      this.setData({ showEditor: false }, () => this.fetchDecks())
    }).catch(err => {
      wx.showToast({ title: (err && err.message) || '操作失败', icon: 'none' })
    })
  },

  handleMerge(e) {
    const deck = e.currentTarget.dataset.deck
    if (!deck) return
    const targets = this.data.decks.filter(d => d.deckId !== deck.deckId)
    if (targets.length === 0) {
      wx.showToast({ title: '暂无可合并的目标卡组', icon: 'none' })
      return
    }
    wx.showActionSheet({
      itemList: targets.slice(0, 6).map(d => d.deckName),
      success: res => {
        const target = targets[res.tapIndex]
        if (!target) return
        mergeDecks(target.deckId, deck.deckId).then(r => {
          const data = (r && r.data) || {}
          wx.showToast({ title: `已合并（共 ${data.cardCount || 0} 张）`, icon: 'success' })
          this.fetchDecks()
        }).catch(err => {
          wx.showToast({ title: (err && err.message) || '合并失败', icon: 'none' })
        })
      }
    })
  },

  handlePruneMastered(e) {
    const deck = e.currentTarget.dataset.deck
    if (!deck) return
    wx.showModal({
      title: '硬骨头瘦身',
      content: `移出「${deck.deckName}」中已掌握的卡片？不会删除卡片本身或学习进度。`,
      confirmText: '瘦身',
      success: res => {
        if (!res.confirm) return
        pruneMasteredFromDeck(deck.deckId).then(r => {
          const data = (r && r.data) || {}
          wx.showToast({ title: `保留 ${data.cardCount || 0} 张未掌握`, icon: 'success' })
          this.fetchDecks()
        }).catch(err => {
          wx.showToast({ title: (err && err.message) || '操作失败', icon: 'none' })
        })
      }
    })
  },

  handleDelete(e) {
    const deck = e.currentTarget.dataset.deck
    if (!deck) return
    wx.showModal({
      title: '删除卡组',
      content: `确认删除「${deck.deckName}」？组内卡片不会被删除。`,
      confirmText: '删除',
      confirmColor: '#EF4444',
      success: res => {
        if (!res.confirm) return
        deleteDeck(deck.deckId).then(() => {
          wx.showToast({ title: '已删除', icon: 'success' })
          this.fetchDecks()
        }).catch(err => {
          wx.showToast({ title: (err && err.message) || '删除失败', icon: 'none' })
        })
      }
    })
  },

  openDeck(e) {
    const deck = e.currentTarget.dataset.deck
    if (!deck) return
    wx.navigateTo({ url: `/pages/deck-cards/deck-cards?deckId=${deck.deckId}&deckName=${encodeURIComponent(deck.deckName)}` })
  },

  copyShareCode(e) {
    const code = e.currentTarget.dataset.code
    if (!code) return
    wx.setClipboardData({ data: code, success: () => wx.showToast({ title: '分享码已复制', icon: 'success' }) })
  },

  openImport() {
    this.setData({ showImport: true, shareCode: '', sharePreview: null })
  },

  closeImport() {
    this.setData({ showImport: false })
  },

  onShareCodeInput(e) {
    this.setData({ shareCode: (e.detail.value || '').trim().toUpperCase() })
  },

  previewShare() {
    if (!this.data.shareCode) {
      wx.showToast({ title: '请输入分享码', icon: 'none' })
      return
    }
    this.setData({ importing: true })
    previewDeckShare(this.data.shareCode).then(res => {
      this.setData({ sharePreview: res.data || null, importing: false })
    }).catch(err => {
      this.setData({ importing: false })
      wx.showToast({ title: (err && err.message) || '未找到公开卡组', icon: 'none' })
    })
  },

  confirmClone() {
    if (!this.data.shareCode) return
    cloneDeck(this.data.shareCode).then(() => {
      wx.showToast({ title: '克隆成功', icon: 'success' })
      this.setData({ showImport: false, sharePreview: null }, () => this.fetchDecks())
    }).catch(err => {
      wx.showToast({ title: (err && err.message) || '克隆失败', icon: 'none' })
    })
  },

  openTextImport() {
    if (this.data.decks.length === 0) {
      wx.showToast({ title: '请先新建一个目标卡组', icon: 'none' })
      return
    }
    this.setData({ showTextImport: true, textDeckIndex: 0, textImportContent: '', textPreview: null })
  },

  closeTextImport() {
    this.setData({ showTextImport: false })
  },

  onTextDeckChange(e) {
    this.setData({ textDeckIndex: Number(e.detail.value || 0) })
  },

  onTextImportInput(e) {
    this.setData({ textImportContent: e.detail.value || '', textPreview: null })
  },

  previewText() {
    const content = (this.data.textImportContent || '').trim()
    if (!content) {
      wx.showToast({ title: '请先粘贴卡片文本', icon: 'none' })
      return
    }
    previewDeckImport({ content, format: 'AUTO' }).then(res => {
      this.setData({ textPreview: res.data || null })
    }).catch(err => {
      wx.showToast({ title: (err && err.message) || '预演失败', icon: 'none' })
    })
  },

  confirmTextImport() {
    const content = (this.data.textImportContent || '').trim()
    const target = this.data.decks[this.data.textDeckIndex]
    if (!content || !target) return
    importDeckText(target.deckId, { content, format: 'AUTO', skipDuplicates: true }).then(res => {
      const d = (res && res.data) || {}
      wx.showToast({ title: `新增 ${d.createdCount || 0} 张`, icon: 'success' })
      this.setData({ showTextImport: false, textImportContent: '', textPreview: null }, () => this.fetchDecks())
    }).catch(err => {
      wx.showToast({ title: (err && err.message) || '导入失败', icon: 'none' })
    })
  },

  onPullDownRefresh() {
    this.fetchDecks()
    wx.stopPullDownRefresh()
  },

  goLogin() {
    wx.switchTab({ url: '/pages/profile/profile' })
  }
})
