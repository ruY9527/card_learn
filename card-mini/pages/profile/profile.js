// pages/profile/profile.js
const { getCaptcha, login, getSprintConfig, deleteAccount, getProgressStats } = require('../../utils/request')

Page({
  data: {
    isLoggedIn: false,
    userInfo: {
      nickname: '游客',
      avatar: ''
    },
    sprintConfig: {
      enabled: false,
      examName: '',
      examDate: '',
      daysRemaining: 0,
      isExpired: false
    },
    stats: {
      learned: 0,
      mastered: 0,
      review: 0
    },
    historyList: [],
    settings: {
      notification: true,
      sound: false
    },
    showLoginModal: false,
    loginLoading: false,
    username: '',
    password: '',
    captcha: '',
    captchaKey: '',
    captchaImage: '',
    needNavigateBack: false,  // 是否需要在登录成功后返回上一页
    loginRedirectUrl: '',     // 登录成功后的跳转地址
    showPassword: false,      // 是否显示密码
    canSubmit: false,         // 是否可以提交登录
    showDeleteInput: false,   // 是否显示注销密码输入
    deletePassword: ''        // 注销时输入的密码
  },

  getStoredLoginState() {
    const userInfo = wx.getStorageSync('userInfo')
    const token = wx.getStorageSync('token')
    const isLoggedIn = !!(userInfo && userInfo.userId && token)

    if (!isLoggedIn) {
      wx.removeStorageSync('userInfo')
      wx.removeStorageSync('token')
    }

    return {
      isLoggedIn,
      userInfo: isLoggedIn ? userInfo : { nickname: '游客', avatar: '' }
    }
  },

  onLoad(options) {
    // 先检查本地存储的登录状态（同步）
    const { isLoggedIn, userInfo } = this.getStoredLoginState()

    this.setData({
      isLoggedIn,
      userInfo: isLoggedIn ? userInfo : { nickname: '游客', avatar: '' }
    })

    this.loadLocalData()
    this.fetchStats()
    this.fetchSprintConfig()

    // 检查是否需要显示登录弹窗（从反馈页面跳转过来）
    const needShowLogin = wx.getStorageSync('need_show_login')
    if (needShowLogin && !isLoggedIn) {
      const loginRedirectUrl = wx.getStorageSync('login_redirect_url') || ''
      wx.removeStorageSync('need_show_login')
      wx.removeStorageSync('login_redirect_url')
      this.setData({
        needNavigateBack: !!loginRedirectUrl,
        loginRedirectUrl
      })
      this.showLoginModal(loginRedirectUrl)
    }
  },

  onShow() {
    // 同步自定义 tabBar 选中态（数字类型）
    if (typeof this.getTabBar === 'function' && this.getTabBar()) {
      this.getTabBar().setData({ selected: 1 })
    }
    this.checkLoginStatus()
    this.fetchSprintConfig()
    if (this.data.isLoggedIn) {
      this.fetchStats()
      this.loadHistory()
    }

    // 检查是否需要显示登录弹窗（从反馈页面跳转过来）
    const needShowLogin = wx.getStorageSync('need_show_login')
    if (needShowLogin && !this.data.isLoggedIn) {
      const loginRedirectUrl = wx.getStorageSync('login_redirect_url') || ''
      wx.removeStorageSync('need_show_login')
      wx.removeStorageSync('login_redirect_url')
      this.setData({
        needNavigateBack: !!loginRedirectUrl,
        loginRedirectUrl
      })
      this.showLoginModal(loginRedirectUrl)
    }
  },

  // 检查登录状态
  checkLoginStatus() {
    const { isLoggedIn, userInfo } = this.getStoredLoginState()

    this.setData({
      isLoggedIn,
      userInfo: isLoggedIn ? userInfo : { nickname: '游客', avatar: '' }
    })
  },

  // 加载本地数据
  loadLocalData() {
    const settings = wx.getStorageSync('settings')
    if (settings) {
      this.setData({ settings })
    }
  },

  // 加载学习历史
  loadHistory() {
    const history = wx.getStorageSync('history') || []
    this.setData({ historyList: history.slice(0, 5) })
  },

  // 获取学习统计：登录用户拉云端（后端 UserStatsVO: learned/mastered/review），游客读本地
  fetchStats() {
    if (this.data.isLoggedIn && this.data.userInfo && this.data.userInfo.userId) {
      getProgressStats(this.data.userInfo.userId).then(res => {
        const data = (res && res.data) || {}
        this.setData({
          stats: {
            learned: data.learned || 0,
            mastered: data.mastered || 0,
            review: data.review || 0
          }
        })
      }).catch(err => {
        console.error('获取云端统计失败，回退本地:', err)
        this.loadLocalStats()
      })
    } else {
      this.loadLocalStats()
    }
  },

  // 游客/失败兜底：读取本地统计
  loadLocalStats() {
    const stats = wx.getStorageSync('stats') || { learned: 0, mastered: 0, review: 0 }
    this.setData({
      stats: {
        learned: stats.learned || 0,
        mastered: stats.mastered || 0,
        review: stats.review || 0
      }
    })
  },

  // 获取冲刺配置
  fetchSprintConfig() {
    getSprintConfig().then(res => {
      if (res && res.data) {
        this.setData({
          sprintConfig: {
            enabled: res.data.enabled || false,
            examName: res.data.examName || '',
            examDate: res.data.examDate || '',
            daysRemaining: res.data.daysRemaining || 0,
            isExpired: res.data.isExpired || false
          }
        })
      }
    }).catch(err => {
      console.error('获取冲刺配置失败:', err)
    })
  },

  // 点击用户卡片 - 显示登录弹窗
  handleUserCardClick() {
    if (!this.data.isLoggedIn) {
      this.showLoginModal()
    }
  },

  openLoginFor(redirectUrl = '') {
    this.setData({
      needNavigateBack: !!redirectUrl,
      loginRedirectUrl: redirectUrl
    })
    this.showLoginModal(redirectUrl)
  },

  // 显示登录弹窗
  showLoginModal(redirectUrl = '') {
    this.setData({
      showLoginModal: true,
      username: '',
      password: '',
      captcha: '',
      showPassword: false,
      canSubmit: false,
      loginRedirectUrl: redirectUrl || this.data.loginRedirectUrl || ''
    })
    this.fetchCaptcha()
  },

  // 关闭登录弹窗
  hideLoginModal() {
    this.setData({
      showLoginModal: false,
      username: '',
      password: '',
      captcha: '',
      captchaImage: '',
      showPassword: false,
      canSubmit: false,
      needNavigateBack: false,
      loginRedirectUrl: ''
    })
  },

  // 获取验证码
  async fetchCaptcha() {
    try {
      const captchaData = await getCaptcha()
      this.setData({
        captchaImage: captchaData.image,
        captchaKey: captchaData.key
      })
    } catch (error) {
      console.error('获取验证码失败:', error)
    }
  },

  // 刷新验证码
  refreshCaptcha() {
    this.setData({ captcha: '' })
    this.fetchCaptcha()
  },

  // 输入账号
  onUsernameInput(e) {
    this.setData({ username: e.detail.value })
    this.checkCanSubmit()
  },

  // 输入密码
  onPasswordInput(e) {
    this.setData({ password: e.detail.value })
    this.checkCanSubmit()
  },

  // 输入验证码
  onCaptchaInput(e) {
    this.setData({ captcha: e.detail.value })
    this.checkCanSubmit()
  },

  // 清除账号
  clearUsername() {
    this.setData({ username: '' })
    this.checkCanSubmit()
  },

  // 切换密码显示
  togglePassword() {
    this.setData({ showPassword: !this.data.showPassword })
  },

  // 检查是否可以提交登录
  checkCanSubmit() {
    const { username, password, captcha } = this.data
    const canSubmit = username.trim() && password.trim() && captcha.trim()
    this.setData({ canSubmit })
  },

  // 输入框聚焦效果
  onInputFocus(e) {
    const field = e.currentTarget.dataset.field
    console.log('聚焦:', field)
  },

  // 输入框失焦效果
  onInputBlur(e) {
    console.log('失焦')
  },

  // 执行登录 - 使用统一的登录API
  async doLogin() {
    // 检查是否可以提交
    if (!this.data.canSubmit || this.data.loginLoading) {
      return
    }

    const { username, password, captcha, captchaKey } = this.data

    this.setData({ loginLoading: true })

    try {
      const loginResult = await login({
        username,
        password,
        captcha,
        captchaKey
      })

      // 登录成功
      const userInfo = wx.getStorageSync('userInfo')
      this.setData({
        isLoggedIn: true,
        userInfo: userInfo,
        showLoginModal: false,
        username: '',
        password: '',
        captcha: '',
        loginLoading: false,
        showPassword: false,
        canSubmit: false
      })

      wx.showToast({ title: '登录成功', icon: 'success' })
      this.fetchStats()
      this.loadHistory()

      // 如果是从反馈页面跳转过来登录的，重新跳转到反馈页面
      if (this.data.needNavigateBack && this.data.loginRedirectUrl) {
        const redirectUrl = this.data.loginRedirectUrl
        this.setData({
          needNavigateBack: false,
          loginRedirectUrl: ''
        })
        setTimeout(() => {
          wx.navigateTo({
            url: redirectUrl
          })
        }, 1000)
      }
    } catch (error) {
      console.error('登录失败:', error)
      this.setData({ loginLoading: false })
      this.refreshCaptcha()
    }
  },

  // 退出登录
  logout() {
    wx.showModal({
      title: '退出登录',
      content: '确定要退出登录吗？',
      confirmText: '退出',
      cancelText: '取消',
      success: (res) => {
        if (res.confirm) {
          wx.removeStorageSync('userInfo')
          wx.removeStorageSync('token')
          this.setData({
            isLoggedIn: false,
            userInfo: { nickname: '游客', avatar: '' },
            stats: { learned: 0, mastered: 0, review: 0 },
            historyList: []
          })
          wx.showToast({ title: '已退出', icon: 'success' })
        }
      }
    })
  },

  // 显示注销账号输入
  showDeleteAccount() {
    this.setData({ showDeleteInput: true, deletePassword: '' })
  },

  // 隐藏注销账号输入
  hideDeleteAccount() {
    this.setData({ showDeleteInput: false, deletePassword: '' })
  },

  // 输入注销密码
  onDeletePasswordInput(e) {
    this.setData({ deletePassword: e.detail.value })
  },

  // 确认注销账号
  async confirmDeleteAccount() {
    const password = this.data.deletePassword
    if (!password) {
      wx.showToast({ title: '请输入密码', icon: 'none' })
      return
    }
    wx.showModal({
      title: '确认注销',
      content: '此操作不可逆，账号注销后将无法恢复',
      confirmText: '确认注销',
      confirmColor: '#e64340',
      cancelText: '取消',
      success: async (res) => {
        if (res.confirm) {
          try {
            await deleteAccount(password)
            wx.showToast({ title: '账号已注销', icon: 'success' })
            wx.removeStorageSync('userInfo')
            wx.removeStorageSync('token')
            this.setData({
              isLoggedIn: false,
              userInfo: { nickname: '游客', avatar: '' },
              stats: { learned: 0, mastered: 0, review: 0 },
              historyList: [],
              showDeleteInput: false,
              deletePassword: ''
            })
          } catch (error) {
            wx.showToast({ title: error.message || '注销失败', icon: 'none' })
          }
        }
      }
    })
  },

  // 设置切换
  handleSetting(e) {
    const key = e.currentTarget.dataset.key
    const settings = this.data.settings
    settings[key] = !settings[key]
    this.setData({ settings })
    wx.setStorageSync('settings', settings)
  },

  // 清除缓存
  handleClearCache() {
    wx.showModal({
      title: '清除缓存',
      content: '确定清除所有本地数据？',
      confirmText: '清除',
      confirmColor: '#f56c6c',
      success: (res) => {
        if (res.confirm) {
          // 同步清空避免异步竞态清掉登录态；先备份再写回 token/userInfo
          const userInfo = wx.getStorageSync('userInfo')
          const token = wx.getStorageSync('token')
          wx.clearStorageSync()
          if (userInfo) wx.setStorageSync('userInfo', userInfo)
          if (token) wx.setStorageSync('token', token)

          this.setData({
            stats: { learned: 0, mastered: 0, review: 0 },
            historyList: []
          })
          // 清完缓存后重新拉取云端统计（登录态已保留）
          this.fetchStats()
          wx.showToast({ title: '已清除', icon: 'success' })
        }
      }
    })
  },

  // 去提交反馈
  goFeedback() {
    wx.navigateTo({
      url: '/pages/feedback/feedback'
    })
  },

  // 去反馈记录列表
  goFeedbackList() {
    wx.navigateTo({
      url: '/pages/feedback-list/feedback-list'
    })
  },

  // 去我的笔记
  goNoteList() {
    wx.navigateTo({
      url: '/pages/note-list/note-list'
    })
  },

  // 去我的添加记录
  goMyCards() {
    if (!this.data.isLoggedIn) {
      wx.showModal({
        title: '提示',
        content: '登录后才能查看我的添加记录',
        confirmText: '去登录',
        success: (res) => {
          if (res.confirm) {
            this.openLoginFor('/pages/my-cards/my-cards')
          }
        }
      })
      return
    }

    wx.navigateTo({
      url: '/pages/my-cards/my-cards'
    })
  },

  // 去进度卡片列表页面
  goToProgressCards(e) {
    const type = e.currentTarget.dataset.type
    if (!type) return

    // 未登录时提示
    if (!this.data.isLoggedIn) {
      wx.showModal({
        title: '提示',
        content: '登录后才能查看学习进度详情',
        confirmText: '去登录',
        success: (res) => {
          if (res.confirm) {
            this.openLoginFor(`/pages/progress-cards/progress-cards?type=${type}`)
          }
        }
      })
      return
    }

    wx.navigateTo({
      url: `/pages/progress-cards/progress-cards?type=${type}`
    })
  },

  // 去添加卡片页面
  goAddCard() {
    if (!this.data.isLoggedIn) {
      wx.showModal({
        title: '提示',
        content: '登录后才能添加卡片',
        confirmText: '去登录',
        success: (res) => {
          if (res.confirm) {
            this.openLoginFor('/pages/add-card/add-card')
          }
        }
      })
      return
    }

    wx.navigateTo({
      url: '/pages/add-card/add-card'
    })
  },

  // ==================== v1.6 深度备考入口 ====================
  goFavorite() {
    wx.navigateTo({ url: '/pages/favorite/favorite' })
  },

  goWrongBook() {
    wx.navigateTo({ url: '/pages/wrong-book/wrong-book' })
  },

  goDeck() {
    wx.navigateTo({ url: '/pages/deck/deck' })
  },

  goQuiz() {
    wx.navigateTo({ url: '/pages/quiz/quiz' })
  },

  // ==================== v2.6 核心页面入口 ====================
  goRoadmap() {
    wx.navigateTo({ url: '/pages/roadmap/roadmap' })
  },

  goExam() {
    wx.navigateTo({ url: '/pages/exam/exam' })
  },

  goPlaza() {
    wx.navigateTo({ url: '/pages/plaza/plaza' })
  },

  goAudio() {
    wx.navigateTo({ url: '/pages/audio/audio' })
  },

  goSprint() {
    wx.navigateTo({ url: '/pages/sprint/sprint' })
  },

  goFocus() {
    wx.navigateTo({ url: '/pages/focus/focus' })
  },

  goTutor() {
    wx.navigateTo({ url: '/pages/tutor/tutor' })
  },

  goGraph() {
    wx.navigateTo({ url: '/pages/graph/graph' })
  },

  goFsrsSettings() {
    wx.navigateTo({ url: '/pages/fsrs-settings/fsrs-settings' })
  },

  goBackupSync() {
    wx.navigateTo({ url: '/pages/backup-sync/backup-sync' })
  },

  // 下拉刷新
  onPullDownRefresh() {
    this.checkLoginStatus()
    if (this.data.isLoggedIn) {
      this.fetchStats()
      this.loadHistory()
    }
    wx.stopPullDownRefresh()
  }
})
