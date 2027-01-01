// pages/card/card.js
const {
  getCardById,
  getCardPage,
  updateProgress,
  getCommentStats,
  submitComment,
  submitReview,
  getAiQuota,
  explainCard,
  compareCard,
  submitFeynman,
  getFeynmanHistory,
  toggleFavorite,
  checkFavorite,
  getDeckList,
  addDeckCards,
  getCardResources,
  getQuestionsByCard,
  getLearnerCardExamMeta,
  generateLearnerQuestionsFromCard,
  getCardQuestionNotesBridge
} = require('../../utils/request')

Page({
  data: {
    subjectId: null,
    subjectName: '',
    cardList: [],
    currentIndex: 0,
    currentCard: null,
    isFlipped: false,
    totalCount: 0,
    progress: 0,
    pageNum: 1,
    pageSize: 20,
    hasMore: true,
    loading: false,
    isSingleMode: false,
    userId: null,

    // 滑动相关
    startX: 0,
    startY: 0,
    moveX: 0,
    isSwiping: false,
    swipeDirection: '',

    // 评论相关
    commentStats: {},
    showCommentDialog: false,
    commentType: 'NEUTRAL',
    rating: 5,
    commentContent: '',
    canSubmit: true,
    saveAsNote: false,

    // v1.6 收藏 / 卡组 / Cloze
    clozeRevealed: false,
    isFavorited: false,
    favoriteChecking: false,
    showDeckPicker: false,
    deckList: [],
    deckLoading: false,
    addingDeckId: null,

    // AI 伴学相关
    aiEnabled: false,
    aiQuota: null,
    aiQuotaText: '',
    showAiSheet: false,
    aiAction: 'explain',
    aiPanelTitle: 'AI 深入讲解',
    aiLoading: false,
    aiResultMarkdown: '',
    aiCacheHit: false,
    aiModelName: '',
    aiError: '',
    feynmanAnswer: '',
    canSubmitFeynman: false,
    feynmanResult: null,
    feynmanStatusText: '',
    feynmanHistory: [],
    cardResources: [],
    cardQuestionSummary: null,
    cardExamMeta: null,
    questionNotes: [],
    cardTheme: 'default',
    verifyBannerCardId: null,
    verifyBannerCount: 0
  },

  onLoad(options) {
    console.log('卡片页面参数:', options)

    // 获取用户信息
    const userInfo = wx.getStorageSync('userInfo')
    const userId = userInfo ? userInfo.userId : null

    const subjectId = parseInt(options.subjectId) || 0
    const cardId = parseInt(options.cardId) || 0
    let subjectName = ''

    if (options.subjectName) {
      try {
        subjectName = decodeURIComponent(options.subjectName)
      } catch (e) {
        subjectName = options.subjectName
      }
    }

    this.setData({ userId })
    this.loadAiQuota()

    if (!subjectId && cardId) {
      this.setData({ isSingleMode: true })
      this.loadSingleCard(cardId, userId)
    } else {
      this.setData({ subjectId, subjectName, isSingleMode: false })
      this.loadCards(cardId, userId)
    }
  },

  // 单卡模式：只加载单个卡片
  loadSingleCard(cardId, userId) {
    this.setData({ loading: true })

    getCardById(cardId, userId).then(res => {
      console.log('单卡详情:', res)

      if (res.data) {
        this.setData({
          currentCard: res.data,
          cardList: [res.data],
          currentIndex: 0,
          totalCount: 1,
          progress: 100,
          loading: false,
          subjectName: res.data.subjectName || '知识点卡片',
          clozeRevealed: false
        })
        this.loadCommentStats()
        this.checkCurrentFavorite()
      } else {
        this.setData({ loading: false })
        wx.showToast({
          title: '卡片不存在',
          icon: 'none'
        })
      }
    }).catch(error => {
      console.error('获取卡片失败:', error)
      this.setData({ loading: false })
      wx.showToast({
        title: '获取卡片失败',
        icon: 'none'
      })
    })
  },

  // 加载卡片列表（从学习页进入）
  loadCards(startCardId = 0, userId) {
    if (this.data.loading) return

    this.setData({
      loading: true,
      pageNum: 1,
      cardList: [],
      currentCard: null,
      currentIndex: 0,
      totalCount: 0,
      hasMore: true
    })

    getCardPage({
      subjectId: this.data.subjectId,
      pageNum: 1,
      pageSize: this.data.pageSize,
      userId: userId
    }).then(res => {
      console.log('卡片列表响应:', res)

      const cards = res.data && res.data.records ? res.data.records : []
      const total = res.data && res.data.total ? res.data.total : 0

      let startIndex = 0
      if (startCardId > 0) {
        const idx = cards.findIndex(c => c.cardId === startCardId)
        if (idx >= 0) startIndex = idx
      }

      this.setData({
        cardList: cards,
        totalCount: total,
        currentIndex: startIndex,
        currentCard: cards[startIndex] || null,
        hasMore: cards.length < total,
        loading: false,
        clozeRevealed: false,
        progress: total > 0 ? Math.round(((startIndex + 1) / total) * 100) : 0
      })
      this.loadCommentStats()
      this.checkCurrentFavorite()
    }).catch(error => {
      console.error('获取卡片失败:', error)
      this.setData({ loading: false })
      wx.showToast({
        title: '获取卡片失败',
        icon: 'none'
      })
    })
  },

  // 加载更多卡片
  loadMoreCards() {
    if (!this.data.hasMore || this.data.loading) return

    const prevLength = this.data.cardList.length

    this.setData({
      pageNum: this.data.pageNum + 1,
      loading: true
    })

    getCardPage({
      subjectId: this.data.subjectId,
      pageNum: this.data.pageNum,
      pageSize: this.data.pageSize,
      userId: this.data.userId
    }).then(res => {
      const newCards = res.data && res.data.records ? res.data.records : []
      const total = res.data && res.data.total ? res.data.total : 0

      this.setData({
        cardList: [...this.data.cardList, ...newCards],
        totalCount: total,
        hasMore: this.data.cardList.length < total,
        loading: false,
        // 设置当前卡片为加载后的第一张新卡片
        currentIndex: prevLength,
        currentCard: newCards[0] || this.data.cardList[prevLength],
        isFlipped: false
      })
    }).catch(error => {
      console.error('加载更多失败:', error)
      this.setData({ loading: false })
      wx.showToast({
        title: '加载失败',
        icon: 'none'
      })
    })
  },

  // 翻转卡片
  toggleFlip() {
    this.setData({ isFlipped: !this.data.isFlipped })
    console.log('翻转卡片:', this.data.isFlipped)
  },

  // ==================== v1.6 挖空卡逐空揭晓 ====================

  // 揭晓/收起全部挖空
  toggleClozeReveal() {
    this.setData({ clozeRevealed: !this.data.clozeRevealed })
  },

  // ==================== v1.6 收藏 ====================

  // 检查当前卡片收藏状态（登录后）
  checkCurrentFavorite() {
    this.loadCurrentCardResources()
    const card = this.data.currentCard
    if (!card || !card.cardId || !this.data.userId) return
    checkFavorite(String(card.cardId)).then(res => {
      const list = res.data || []
      const hit = list.find(x => x.cardId === card.cardId)
      this.setData({ isFavorited: !!(hit && hit.favorited) })
    }).catch(() => {})
  },

  // 加载当前卡片扩展资料（文章/视频外链）
  loadCurrentCardResources() {
    const card = this.data.currentCard
    if (!card || !card.cardId) {
      this.setData({ cardResources: [] })
      return
    }
    const targetCardId = card.cardId
    this.loadCardQuestionBridge(targetCardId)
    getLearnerCardExamMeta([targetCardId]).then((res) => {
      const map = (res && res.data) || {}
      this.setData({ cardExamMeta: map[String(targetCardId)] || null })
    }).catch(() => {})
    getCardResources(targetCardId).then(res => {
      if (!this.data.currentCard || this.data.currentCard.cardId !== targetCardId) return
      const rows = (res.data || []).map(item => {
        const type = String(item.resourceType || 'ARTICLE').toUpperCase()
        const typeLabel = type === 'VIDEO' ? '视频' : (type === 'DOC' ? '文档' : '文章')
        let timeLabel = ''
        if (item.startSeconds && item.startSeconds > 0) {
          const total = Math.floor(item.startSeconds)
          const m = Math.floor(total / 60)
          const s = total % 60
          timeLabel = (m < 10 ? '0' + m : '' + m) + ':' + (s < 10 ? '0' + s : '' + s)
        }
        return Object.assign({}, item, { typeLabel, timeLabel })
      })
      this.setData({ cardResources: rows })
    }).catch(() => {
      this.setData({ cardResources: [] })
    })
  },

  // 阻止冒泡空函数
  noop() {},

  handleGenerateQuestionsFromCard() {
    const card = this.data.currentCard
    if (!card || !card.cardId) return
    wx.showLoading({ title: 'AI 出题中...' })
    generateLearnerQuestionsFromCard({ cardId: card.cardId, count: 2 }).then(() => {
      wx.hideLoading()
      wx.showToast({ title: '已生成巩固练习题', icon: 'success' })
      this.loadCardQuestionBridge(card.cardId)
    }).catch(() => {
      wx.hideLoading()
      wx.showToast({ title: '生成失败', icon: 'none' })
    })
  },

  // 复制扩展资料链接（微信小程序受域名限制，复制后在浏览器打开）
  copyResourceUrl(e) {
    const url = e.currentTarget && e.currentTarget.dataset ? e.currentTarget.dataset.url : ''
    if (!url) return
    wx.setClipboardData({
      data: url,
      success: () => {
        wx.showToast({
          title: '链接已复制，可在浏览器打开',
          icon: 'none'
        })
      }
    })
  },

  // 切换收藏
  toggleFav() {
    const card = this.data.currentCard
    if (!card || !card.cardId) return
    if (!this.data.userId) {
      wx.showToast({ title: '请先登录后再收藏', icon: 'none' })
      return
    }
    if (this.data.favoriteChecking) return
    this.setData({ favoriteChecking: true })
    toggleFavorite({ cardId: card.cardId }).then(res => {
      const data = res.data || {}
      this.setData({ isFavorited: !!data.favorited, favoriteChecking: false })
      wx.showToast({
        title: data.favorited ? '已收藏' : '已取消收藏',
        icon: 'success',
        duration: 800
      })
    }).catch(err => {
      this.setData({ favoriteChecking: false })
      wx.showToast({ title: (err && err.message) || '操作失败', icon: 'none' })
    })
  },

  // ==================== v1.6 加入卡组 ====================

  openDeckPicker() {
    const card = this.data.currentCard
    if (!card || !card.cardId) return
    if (!this.data.userId) {
      wx.showToast({ title: '请先登录后再操作', icon: 'none' })
      return
    }
    this.setData({ showDeckPicker: true, deckLoading: true })
    getDeckList().then(res => {
      this.setData({ deckList: res.data || [], deckLoading: false })
    }).catch(() => {
      this.setData({ deckList: [], deckLoading: false })
    })
  },

  closeDeckPicker() {
    this.setData({ showDeckPicker: false })
  },

  addToDeck(e) {
    const deckId = e.currentTarget.dataset.deckid
    const card = this.data.currentCard
    if (!deckId || !card) return
    this.setData({ addingDeckId: deckId })
    addDeckCards(deckId, [card.cardId]).then(() => {
      this.setData({ addingDeckId: null, showDeckPicker: false })
      wx.showToast({ title: '已加入卡组', icon: 'success' })
    }).catch(err => {
      this.setData({ addingDeckId: null })
      wx.showToast({ title: (err && err.message) || '加入失败', icon: 'none' })
    })
  },

  createNewDeck() {
    this.setData({ showDeckPicker: false })
    wx.navigateTo({ url: '/pages/deck/deck' })
  },

  // 处理学习状态
  handleStatus(e) {
    const status = parseInt(e.currentTarget.dataset.status)
    console.log('更新学习状态:', status)

    const card = this.data.currentCard
    if (!card) return

    // 有用户ID时使用SM-2复习接口，否则使用旧接口（游客模式）
    const apiCall = this.data.userId
      ? submitReview({ cardId: card.cardId, userId: this.data.userId, status: status, source: 'mini' })
      : updateProgress({ cardId: card.cardId, userId: this.data.userId, status: status, source: 'mini' })

    // 先记录旧状态，再更新 currentCard.status —— 否则 saveProgressLocal 读到的永远是新状态，prevStatus 判断失效
    const prevStatus = card.status || 0

    apiCall.then((res) => {
      // 显示下次复习时间
      let toastTitle = this.getStatusToast(status)
      if (res && res.data && res.data.intervalDays) {
        toastTitle = `${toastTitle}，${res.data.intervalDays}天后复习`
      }
      wx.showToast({
        title: toastTitle,
        icon: 'success',
        duration: 1000
      })

      // 更新卡片状态
      const cardList = this.data.cardList
      if (cardList[this.data.currentIndex]) {
        cardList[this.data.currentIndex].status = status
        this.setData({ cardList })
      }

      // 更新当前卡片状态
      const currentCard = this.data.currentCard
      currentCard.status = status
      this.setData({ currentCard })

      // 保存到本地存储（传入旧状态，避免被新状态覆盖导致重复计数）
      this.saveProgressLocal(status, prevStatus)

      // v7.4 闭环：标为「掌握」且本卡关联真题时提示 1 题验真
      const qSummary = this.data.cardQuestionSummary
      if (status === 2 && qSummary && qSummary.totalCount > 0) {
        this.setData({
          verifyBannerCardId: card.cardId,
          verifyBannerCount: qSummary.totalCount
        })
      } else {
        this.setData({ verifyBannerCardId: null, verifyBannerCount: 0 })
      }

      // 单卡模式不自动跳转
      if (!this.data.isSingleMode) {
        setTimeout(() => {
          this.goToNext()
        }, 1000)
      }
    }).catch(error => {
      console.error('更新进度失败:', error)
      this.saveProgressLocal(status, prevStatus)
      if (!this.data.isSingleMode) {
        setTimeout(() => {
          this.goToNext()
        }, 1000)
      }
    })
  },

  // 获取状态提示
  getStatusToast(status) {
    if (status === 2) return '已掌握 ✓'
    if (status === 1) return '继续加油 ~'
    return '需要复习'
  },

  // 保存进度到本地
  // @param {number} status - 新状态
  // @param {number} prevStatus - 更新前状态（由 handleStatus 在 setData 之前捕获）
  saveProgressLocal(status, prevStatus) {
    let stats = wx.getStorageSync('stats') || { learned: 0, mastered: 0, review: 0 }

    // prevStatus 优先取显式传入的旧状态；兜底取当前卡片状态
    if (prevStatus === undefined || prevStatus === null) {
      prevStatus = (this.data.currentCard && this.data.currentCard.status) || 0
    }

    // 调整计数：prevStatus=0 且 status=2 直接掌握，learned 与 mastered 各 +1
    if (prevStatus === 0 && status >= 1) stats.learned++
    if (prevStatus === 0 && status === 2) stats.mastered++
    if (prevStatus === 0 && status === 1) stats.review++
    if (prevStatus === 1 && status === 2) {
      stats.mastered++
      stats.review--
    }
    if (prevStatus === 2 && status === 1) {
      stats.mastered--
      stats.review++
    }

    // 确保数值不为负
    stats.learned = Math.max(0, stats.learned)
    stats.mastered = Math.max(0, stats.mastered)
    stats.review = Math.max(0, stats.review)

    wx.setStorageSync('stats', stats)
    console.log('保存本地统计:', stats)
  },

  // 触摸开始
  onTouchStart(e) {
    this.setData({
      startX: e.touches[0].clientX,
      startY: e.touches[0].clientY,
      moveX: 0,
      isSwiping: true,
      swipeDirection: ''
    })
  },

  // 触摸移动
  onTouchMove(e) {
    if (!this.data.isSwiping) return

    const moveX = e.touches[0].clientX - this.data.startX
    const moveY = e.touches[0].clientY - this.data.startY

    if (!this.data.swipeDirection) {
      if (Math.abs(moveX) > Math.abs(moveY) && Math.abs(moveX) > 10) {
        this.setData({ swipeDirection: 'horizontal' })
      } else if (Math.abs(moveY) > Math.abs(moveX) && Math.abs(moveY) > 10) {
        this.setData({ swipeDirection: 'vertical' })
      }
    }

    if (this.data.swipeDirection === 'horizontal') {
      this.setData({ moveX })
    }
  },

  // 触摸结束
  onTouchEnd(e) {
    if (!this.data.isSwiping) return

    const { moveX, swipeDirection, isSingleMode } = this.data

    this.setData({
      isSwiping: false,
      moveX: 0,
      swipeDirection: ''
    })

    if (isSingleMode || swipeDirection !== 'horizontal') return

    const threshold = 80

    if (moveX > threshold) {
      this.goToPrev()
    } else if (moveX < -threshold) {
      this.goToNext()
    }
  },

  // 上一张
  goToPrev() {
    if (this.data.currentIndex <= 0) {
      wx.showToast({
        title: '已经是第一张',
        icon: 'none',
        duration: 1000
      })
      return
    }

    const newIndex = this.data.currentIndex - 1
    const newCard = this.data.cardList[newIndex]
    this.setData({
      currentIndex: newIndex,
      currentCard: newCard,
      isFlipped: false,
      clozeRevealed: false,
      showAiSheet: false,
      progress: Math.round(((newIndex + 1) / this.data.totalCount) * 100)
    })
    console.log('切换到上一张:', newIndex, newCard)
    // 切卡后刷新当前卡片评论数与收藏态
    this.loadCommentStats()
    this.checkCurrentFavorite()
  },

  // 下一张
  goToNext() {
    const { currentIndex, cardList, totalCount, hasMore, isSingleMode } = this.data

    if (isSingleMode) {
      wx.showToast({
        title: '点击返回继续学习',
        icon: 'none',
        duration: 1500
      })
      return
    }

    if (currentIndex >= cardList.length - 1) {
      if (hasMore) {
        wx.showToast({
          title: '加载更多...',
          icon: 'loading',
          duration: 1000
        })
        this.loadMoreCards()
        return
      }

      wx.showToast({
        title: '恭喜！已完成学习',
        icon: 'success',
        duration: 2000
      })
      return
    }

    const newIndex = currentIndex + 1
    const newCard = cardList[newIndex]
    this.setData({
      currentIndex: newIndex,
      currentCard: newCard,
      isFlipped: false,
      clozeRevealed: false,
      showAiSheet: false,
      progress: Math.round(((newIndex + 1) / totalCount) * 100)
    })
    console.log('切换到下一张:', newIndex, newCard)
    // 切卡后刷新当前卡片评论数与收藏态
    this.loadCommentStats()
    this.checkCurrentFavorite()
  },

  // 按钮点击上一张
  handlePrev() {
    this.goToPrev()
  },

  // 按钮点击下一张
  handleNext() {
    this.goToNext()
  },

  // 返回上一页
  handleBack() {
    wx.navigateBack()
  },

  // 去反馈页面
  goFeedback() {
    const card = this.data.currentCard
    if (!card) return

    // 跳转到反馈页面，携带卡片ID和正面内容
    wx.navigateTo({
      url: `/pages/feedback/feedback?cardId=${card.cardId}&content=${encodeURIComponent(card.frontContent.substring(0, 50))}`
    })
  },

  // 加载评论统计
  loadCommentStats() {
    const card = this.data.currentCard
    if (!card) return

    getCommentStats(card.cardId).then(res => {
      this.setData({ commentStats: res.data || {} })
    }).catch(err => {
      console.error('获取评论统计失败:', err)
    })
  },

  // 显示评论弹窗
  showCommentModal() {
    const userInfo = wx.getStorageSync('userInfo')
    if (!userInfo || !userInfo.userId) {
      wx.showToast({
        title: '请先登录后再评价',
        icon: 'none'
      })
      return
    }

    this.setData({
      showCommentDialog: true,
      commentType: 'NEUTRAL',
      rating: 5,
      commentContent: '',
      saveAsNote: false
    })
  },

  // 隐藏评论弹窗
  hideCommentModal() {
    this.setData({ showCommentDialog: false })
  },

  // 选择评论类型
  selectCommentType(e) {
    const type = e.currentTarget.dataset.type
    this.setData({ commentType: type })
  },

  // 设置评分
  setRating(e) {
    const rating = e.currentTarget.dataset.rating
    this.setData({ rating })
  },

  // 输入评论内容
  onCommentInput(e) {
    this.setData({ commentContent: e.detail.value })
  },

  // 切换保存为笔记（checkbox-group change 事件：e.detail.value 为选中项数组）
  toggleSaveAsNote(e) {
    const checked = (e && e.detail && Array.isArray(e.detail.value))
      ? e.detail.value.length > 0
      : !this.data.saveAsNote
    this.setData({ saveAsNote: checked })
  },

  // 提交评论
  submitComment() {
    const userInfo = wx.getStorageSync('userInfo')
    if (!userInfo || !userInfo.userId) {
      wx.showToast({
        title: '请先登录',
        icon: 'none'
      })
      return
    }

    const card = this.data.currentCard
    if (!card) return

    this.setData({ canSubmit: false })

    submitComment({
      cardId: card.cardId,
      userId: userInfo.userId,
      content: this.data.commentContent,
      rating: this.data.rating,
      commentType: this.data.commentType,
      isNote: this.data.saveAsNote ? 1 : 0
    }).then(res => {
      wx.showToast({
        title: '评价成功',
        icon: 'success'
      })
      this.hideCommentModal()
      this.loadCommentStats()
    }).catch(err => {
      wx.showToast({
        title: err.message || '评价失败',
        icon: 'none'
      })
    }).finally(() => {
      this.setData({ canSubmit: true })
    })
  },

  // 显示评论列表
  showComments() {
    const card = this.data.currentCard
    if (!card) return

    wx.navigateTo({
      url: `/pages/comment-list/comment-list?cardId=${card.cardId}`
    })
  },

  // ==================== AI 伴学 ====================

  // 查询 AI 开关与今日配额（未开启或未登录时静默隐藏入口）
  loadAiQuota() {
    getAiQuota().then(res => {
      const quota = res.data || null
      const enabled = !!(quota && quota.enabled)
      let text = ''
      if (quota) {
        text = quota.dailyQuota <= 0
          ? '今日不限次'
          : `今日剩余 ${quota.remainingToday} 次`
      }
      this.setData({ aiQuota: quota, aiEnabled: enabled, aiQuotaText: text })
    }).catch(() => {
      this.setData({ aiEnabled: false, aiQuota: null, aiQuotaText: '' })
    })
  },

  // 打开 AI 伴学弹窗
  openAiPanel(e) {
    const action = e.currentTarget.dataset.action
    if (!action) return
    const titleMap = { explain: 'AI 深入讲解', compare: 'AI 易混对比', feynman: '费曼自测' }
    const isFeynman = action === 'feynman'
    this.setData({
      showAiSheet: true,
      aiAction: action,
      aiPanelTitle: titleMap[action] || 'AI 伴学',
      aiLoading: !isFeynman,
      aiResultMarkdown: '',
      aiCacheHit: false,
      aiModelName: '',
      aiError: '',
      feynmanAnswer: '',
      canSubmitFeynman: false,
      feynmanResult: null,
      feynmanStatusText: '',
      feynmanHistory: isFeynman ? this.data.feynmanHistory : []
    })
    if (isFeynman) {
      this.loadFeynmanHistory()
    } else {
      this.requestAiContent(action)
    }
  },

  // 请求深入讲解 / 易混对比
  requestAiContent(action) {
    const card = this.data.currentCard
    if (!card) return
    const api = action === 'explain' ? explainCard : compareCard
    api({ cardId: card.cardId }).then(res => {
      const data = res.data || {}
      this.setData({
        aiLoading: false,
        aiResultMarkdown: data.resultMarkdown || '',
        aiCacheHit: !!data.cacheHit,
        aiModelName: data.modelName || '',
        aiError: ''
      })
    }).catch(err => {
      this.setData({
        aiLoading: false,
        aiError: (err && err.message) || 'AI 生成失败，请稍后重试'
      })
    })
  },

  // 关闭 AI 弹窗并刷新配额
  closeAiSheet() {
    this.setData({ showAiSheet: false })
    this.loadAiQuota()
  },

  // 加载当前卡片历史费曼记录
  loadFeynmanHistory() {
    const card = this.data.currentCard
    if (!card) return
    getFeynmanHistory(card.cardId, 5).then(res => {
      this.setData({ feynmanHistory: res.data || [] })
    }).catch(() => {
      this.setData({ feynmanHistory: [] })
    })
  },

  // 费曼复述输入
  onFeynmanInput(e) {
    const value = (e && e.detail && e.detail.value) || ''
    this.setData({
      feynmanAnswer: value,
      canSubmitFeynman: value.trim().length >= 10
    })
  },

  // 提交费曼自测
  submitFeynmanAnswer() {
    if (this.data.aiLoading || !this.data.canSubmitFeynman) return
    const card = this.data.currentCard
    if (!card) return
    const statusMap = { 0: '不熟', 1: '模糊', 2: '掌握' }
    this.setData({ aiLoading: true })
    submitFeynman({
      cardId: card.cardId,
      userAnswer: this.data.feynmanAnswer.trim()
    }).then(res => {
      const result = res.data || null
      const status = result ? result.suggestedStatus : 0
      this.setData({
        aiLoading: false,
        feynmanResult: result,
        feynmanStatusText: statusMap[status] || '不熟',
        feynmanHistory: result ? [result].concat(this.data.feynmanHistory) : this.data.feynmanHistory,
        feynmanAnswer: '',
        canSubmitFeynman: false
      })
    }).catch(err => {
      this.setData({ aiLoading: false })
      wx.showToast({
        title: (err && err.message) || 'AI 批改失败',
        icon: 'none'
      })
    })
  },

  // 采纳 AI 建议的掌握度评分
  adoptFeynmanStatus() {
    const result = this.data.feynmanResult
    if (!result) return
    const status = result.suggestedStatus
    this.setData({ showAiSheet: false })
    this.handleStatus({ currentTarget: { dataset: { status: String(status) } } })
  },

  loadCardQuestionBridge(cardId) {
    if (!cardId) {
      this.setData({ cardQuestionSummary: null, questionNotes: [] })
      return
    }
    const storedTheme = wx.getStorageSync('mini_card_theme') || 'default'
    this.setData({ cardTheme: storedTheme })
    getQuestionsByCard(cardId).then((res) => {
      if (!this.data.currentCard || this.data.currentCard.cardId !== cardId) return
      this.setData({ cardQuestionSummary: (res && res.data) || null })
    }).catch(() => {
      this.setData({ cardQuestionSummary: null })
    })
    getCardQuestionNotesBridge(cardId).then((res) => {
      if (!this.data.currentCard || this.data.currentCard.cardId !== cardId) return
      this.setData({ questionNotes: (res && res.data) || [] })
    }).catch(() => {
      this.setData({ questionNotes: [] })
    })
  },

  cycleCardTheme() {
    const order = ['default', 'paper', 'mint', 'sky', 'night']
    const idx = order.indexOf(this.data.cardTheme || 'default')
    const next = order[(idx + 1) % order.length]
    wx.setStorageSync('mini_card_theme', next)
    this.setData({ cardTheme: next })
  },

  goCardQuestions(e) {
    const targetId = (e && e.currentTarget && e.currentTarget.dataset && e.currentTarget.dataset.cardId)
      || (this.data.currentCard && this.data.currentCard.cardId)
    if (!targetId) return
    this.setData({ verifyBannerCardId: null, verifyBannerCount: 0 })
    wx.navigateTo({ url: `/pages/question-bank/question-bank?cardId=${targetId}` })
  },

  dismissVerifyBanner() {
    this.setData({ verifyBannerCardId: null, verifyBannerCount: 0 })
  },

  // 分享功能
  onShareAppMessage() {
    return {
      title: `${this.data.subjectName} - 知识点卡片`,
      path: `/pages/card/card?cardId=${this.data.currentCard.cardId}&subjectId=${this.data.subjectId}&subjectName=${encodeURIComponent(this.data.subjectName)}`,
      imageUrl: '' // 可自定义分享图片
    }
  }
})