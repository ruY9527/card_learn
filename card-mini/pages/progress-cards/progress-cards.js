// pages/progress-cards/progress-cards.js
const { getLearnedCards, getMasteredCards, getReviewCardsList } = require('../../utils/request')

Page({
  data: {
    statusType: '',        // learned/mastered/review
    title: '',             // 页面标题
    userId: null,
    cardList: [],
    loading: false,
    hasMore: true,
    pageNum: 1,
    pageSize: 20,
    total: 0,

    // 状态映射
    statusMap: {
      learned: { title: '已学习卡片', color: '#409eff' },
      mastered: { title: '已掌握卡片', color: '#67c23a' },
      review: { title: '待复习卡片', color: '#e6a23c' }
    }
  },

  onLoad(options) {
    const statusType = options.type || 'learned'
    const userInfo = wx.getStorageSync('userInfo')
    const userId = userInfo ? userInfo.userId : null

    const statusInfo = this.data.statusMap[statusType] || this.data.statusMap.learned

    this.setData({
      statusType,
      title: statusInfo.title,
      userId
    })

    // 设置导航栏标题
    wx.setNavigationBarTitle({ title: statusInfo.title })

    // 加载卡片列表
    this.loadCards()
  },

  // 加载卡片列表
  async loadCards() {
    if (this.data.loading || !this.data.hasMore) return

    this.setData({ loading: true })

    try {
      const { userId, statusType, pageNum, pageSize } = this.data
      let result

      switch (statusType) {
        case 'learned':
          result = await getLearnedCards(userId, pageNum, pageSize)
          break
        case 'mastered':
          result = await getMasteredCards(userId, pageNum, pageSize)
          break
        case 'review':
          result = await getReviewCardsList(userId, pageNum, pageSize)
          break
        default:
          result = await getLearnedCards(userId, pageNum, pageSize)
      }

      const newCards = result.data.records || []
      const total = result.data.total || 0

      // 格式化时间显示 + 预处理正面内容预览（WXML 不支持 .substring() 调用）
      const formattedCards = newCards.map(card => ({
        ...card,
        frontContentPreview: this.formatContent(card.frontContent, 100),
        formattedTime: this.formatTime(card.updateTime),
        fullTime: this.formatFullTime(card.updateTime)
      }))

      this.setData({
        cardList: pageNum === 1 ? formattedCards : [...this.data.cardList, ...formattedCards],
        total,
        hasMore: this.data.cardList.length + formattedCards.length < total,
        pageNum: pageNum + 1,
        loading: false
      })
    } catch (error) {
      console.error('加载卡片失败:', error)
      this.setData({ loading: false })
      wx.showToast({
        title: '加载失败',
        icon: 'none'
      })
    }
  },

  // 下拉刷新
  onPullDownRefresh() {
    this.setData({
      pageNum: 1,
      cardList: [],
      hasMore: true
    })
    this.loadCards().then(() => {
      wx.stopPullDownRefresh()
    })
  },

  // 上拉加载更多
  onReachBottom() {
    this.loadCards()
  },

  // 点击卡片查看详情
  onCardTap(e) {
    const card = e.currentTarget.dataset.card
    if (!card || !card.cardId) return

    wx.navigateTo({
      url: `/pages/card/card?cardId=${card.cardId}`
    })
  },

  // 获取状态标签样式
  getStatusStyle(status) {
    switch (status) {
      case 2:
        return { text: '已掌握', class: 'mastered' }
      case 1:
        return { text: '待复习', class: 'review' }
      default:
        return { text: '未学习', class: 'unlearned' }
    }
  },

  // 预处理卡片正面内容预览（默认截取前 100 字，WXML 里不能调用 substring）
  formatContent(content, maxLength = 100) {
    if (!content) return ''
    return content.length > maxLength ? content.substring(0, maxLength) + '...' : content
  },

  // 格式化时间显示
  formatTime(timeStr) {
    if (!timeStr) return ''

    // iOS 微信不支持 "yyyy-MM-dd HH:mm:ss" 中的 '-'，替换为 '/' 才能正确解析
    const date = new Date(String(timeStr).replace(/-/g, '/'))
    if (isNaN(date.getTime())) return ''
    
    const now = new Date()
    const diff = now - date  // 毫秒差
    
    // 计算时间差
    const minutes = Math.floor(diff / 60000)
    const hours = Math.floor(diff / 3600000)
    const days = Math.floor(diff / 86400000)
    
    if (minutes < 1) {
      return '刚刚'
    } else if (minutes < 60) {
      return `${minutes}分钟前`
    } else if (hours < 24) {
      return `${hours}小时前`
    } else if (days < 7) {
      return `${days}天前`
    } else {
      // 显示具体日期
      const month = date.getMonth() + 1
      const day = date.getDate()
      return `${month}月${day}日`
    }
  },

  // 格式化完整时间
  formatFullTime(timeStr) {
    if (!timeStr) return ''

    // iOS 微信兼容：把 "-" 替换成 "/"
    const date = new Date(String(timeStr).replace(/-/g, '/'))
    if (isNaN(date.getTime())) return ''
    
    const year = date.getFullYear()
    const month = String(date.getMonth() + 1).padStart(2, '0')
    const day = String(date.getDate()).padStart(2, '0')
    const hour = String(date.getHours()).padStart(2, '0')
    const minute = String(date.getMinutes()).padStart(2, '0')
    
    return `${year}-${month}-${day} ${hour}:${minute}`
  }
})