// utils/request.js - 小程序API请求工具

const envConfig = require('../config/env.js')
const BASE_URL = envConfig.BASE_URL

/**
 * 过滤无效参数（null、undefined、空字符串）
 */
const filterParams = (params) => {
  if (!params) return {}
  const filtered = {}
  for (const key in params) {
    const value = params[key]
    // 只保留有效值（不为 null、undefined、空字符串）
    if (value !== null && value !== undefined && value !== '') {
      filtered[key] = value
    }
  }
  return filtered
}

/**
 * 把有效参数拼接成 URL Query String（后端要求 userId/likeType 走 query，不进 body）。
 * null / undefined / 空字符串一律跳过，避免发出 userId=undefined 之类的脏参数。
 */
const buildQuery = (params) => {
  const parts = []
  for (const key in params) {
    const value = params[key]
    if (value !== null && value !== undefined && value !== '') {
      parts.push(`${encodeURIComponent(key)}=${encodeURIComponent(value)}`)
    }
  }
  return parts.length > 0 ? '?' + parts.join('&') : ''
}

/**
 * 通用请求方法
 * @param {Object} options - 请求配置
 * @param {string} options.url - 请求路径（不含BASE_URL）
 * @param {string} options.method - 请求方法 GET/POST/PUT/DELETE
 * @param {Object} options.data - 请求数据
 * @param {boolean} options.needAuth - 是否需要认证（默认false）
 * @param {boolean} options.showError - 是否显示错误提示（默认true）
 * @returns {Promise} - 返回Promise
 */
const request = (options) => {
  return new Promise((resolve, reject) => {
    // 构建请求头
    const header = {
      'Content-Type': 'application/json'
    }
    // 允许单次请求覆盖 header（如 editNote 的 text/plain body）
    if (options.header) {
      Object.assign(header, options.header)
    }
    // 如果需要认证，添加 token（token 优先，不允许被覆盖）
    if (options.needAuth) {
      const token = wx.getStorageSync('token')
      if (!token) {
        const authError = { code: 401, message: '请先登录后再操作' }
        if (options.showError !== false) {
          wx.showToast({
            title: authError.message,
            icon: 'none'
          })
        }
        reject(authError)
        return
      }
      header['Authorization'] = 'Bearer ' + token
    }

    console.log('请求:', BASE_URL + options.url, options.method || 'GET', options.data)

    wx.request({
      url: BASE_URL + options.url,
      method: options.method || 'GET',
      // rawData=true 时原样发送 body（如 editNote 的 @RequestBody String content）
      data: options.rawData ? options.data : filterParams(options.data),  // 过滤无效参数
      header,
      success: (res) => {
        console.log('响应:', options.url, res.statusCode, res.data)
        if (res.statusCode === 401 || res.statusCode === 403) {
          const authError = {
            code: res.statusCode,
            message: '登录已失效，请重新登录'
          }
          wx.removeStorageSync('token')
          wx.removeStorageSync('userInfo')
          if (options.showError !== false) {
            wx.showToast({
              title: authError.message,
              icon: 'none'
            })
          }
          reject(authError)
          return
        }
        const data = res.data
        if (data.code === 200) {
          resolve(data)
        } else {
          if (options.showError !== false) {
            wx.showToast({
              title: data.message || '请求失败',
              icon: 'none'
            })
          }
          reject(data)
        }
      },
      fail: (err) => {
        console.error('请求失败:', options.url, err)
        if (options.showError !== false) {
          wx.showToast({
            title: '网络错误',
            icon: 'none'
          })
        }
        reject(err)
      }
    })
  })
}

// ==================== 认证相关API ====================

/**
 * 获取验证码
 * @returns {Promise} - 返回 { key, image }
 */
const getCaptcha = () => {
  return new Promise((resolve, reject) => {
    console.log('获取验证码:', BASE_URL + '/captcha/generate')
    wx.request({
      url: BASE_URL + '/captcha/generate',
      method: 'GET',
      header: { 'Content-Type': 'application/json' },
      success: (res) => {
        console.log('验证码响应:', res.data)
        if (res.data && res.data.code === 200) {
          resolve(res.data.data)
        } else {
          wx.showToast({ title: res.data.message || '获取验证码失败', icon: 'none' })
          reject(res.data)
        }
      },
      fail: (err) => {
        console.error('验证码请求失败:', err)
        wx.showToast({ title: '网络错误', icon: 'none' })
        reject(err)
      }
    })
  })
}

/**
 * 用户登录
 * @param {Object} data - 登录数据
 * @param {string} data.username - 用户名
 * @param {string} data.password - 密码
 * @param {string} data.captcha - 验证码
 * @param {string} data.captchaKey - 验证码key
 * @returns {Promise} - 返回 { token, user }
 */
const login = (data) => {
  return new Promise((resolve, reject) => {
    const loginData = {
      username: data.username.trim(),
      password: data.password.trim(),
      captcha: data.captcha.trim(),
      captchaKey: data.captchaKey
    }
    // 禁止打印明文密码：只记录非敏感字段
    console.log('登录请求:', BASE_URL + '/auth/login', { username: loginData.username, captchaKey: loginData.captchaKey })

    wx.request({
      url: BASE_URL + '/auth/login',
      method: 'POST',
      header: { 'Content-Type': 'application/json' },
      data: loginData,
      success: (res) => {
        console.log('登录响应:', res.statusCode, res.data)
        if (res.data && res.data.code === 200) {
          // 保存登录信息到本地
          const userData = res.data.data.user || {}
          const userInfo = {
            userId: userData.userId,
            nickname: userData.nickname || loginData.username,
            avatar: userData.avatar || '',
            username: userData.username || loginData.username
          }
          wx.setStorageSync('userInfo', userInfo)
          wx.setStorageSync('token', res.data.data.token || '')
          resolve(res.data.data)
        } else {
          wx.showToast({ title: res.data.message || '登录失败', icon: 'none' })
          reject(res.data)
        }
      },
      fail: (err) => {
        console.error('登录请求失败:', err)
        wx.showToast({ title: '网络错误', icon: 'none' })
        reject(err)
      }
    })
  })
}

// ==================== 小程序专用API ====================

/**
 * 获取专业列表
 */
const getMajorList = () => request({ url: '/miniprogram/majors' })

/**
 * 获取科目列表
 * @param {number} majorId - 专业ID（可选）
 */
const getSubjectList = (majorId) =>
  request({ url: '/miniprogram/subjects', data: { majorId } })

/**
 * 分页获取卡片列表
 * @param {Object} params - 参数
 * @param {number} params.subjectId - 科目ID（可选）
 * @param {string} params.frontContent - 正面内容关键词（可选）
 * @param {number} params.userId - 用户ID（可选）
 * @param {string} params.status - 状态筛选：all/learned/unlearned/mastered/review
 * @param {number} params.pageNum - 页码
 * @param {number} params.pageSize - 每页数量
 */
const getCardPage = (params) =>
  request({ url: '/miniprogram/cards', data: params })

/**
 * 获取已学习卡片列表
 * @param {number} userId - 用户ID
 * @param {number} pageNum - 页码
 * @param {number} pageSize - 每页数量
 */
const getLearnedCards = (userId, pageNum = 1, pageSize = 20) =>
  request({ url: '/miniprogram/cards', data: { userId: userId, status: 'learned', pageNum, pageSize } })

/**
 * 获取已掌握卡片列表
 * @param {number} userId - 用户ID
 * @param {number} pageNum - 页码
 * @param {number} pageSize - 每页数量
 */
const getMasteredCards = (userId, pageNum = 1, pageSize = 20) =>
  request({ url: '/miniprogram/cards', data: { userId: userId, status: 'mastered', pageNum, pageSize } })

/**
 * 获取待复习卡片列表
 * @param {number} userId - 用户ID
 * @param {number} pageNum - 页码
 * @param {number} pageSize - 每页数量
 */
const getReviewCardsList = (userId, pageNum = 1, pageSize = 20) =>
  request({ url: '/miniprogram/cards', data: { userId: userId, status: 'review', pageNum, pageSize } })

/**
 * 获取卡片详情
 * @param {number} cardId - 卡片ID
 * @param {number} userId - 用户ID（可选）
 */
const getCardById = (cardId, userId) =>
  request({ url: `/miniprogram/cards/${cardId}`, data: { userId: userId } })

/**
 * 更新学习进度
 * @param {Object} data - 进度数据
 * @param {number} data.cardId - 卡片ID
 * @param {number} data.userId - 用户ID（可选，游客模式可不传）
 * @param {number} data.status - 状态 0未学/1模糊/2掌握
 */
const updateProgress = (data) =>
  request({ url: '/miniprogram/progress', method: 'POST', data })

/**
 * 获取学习统计
 * @param {number} userId - 用户ID（可选）
 */
const getProgressStats = (userId) =>
  request({ url: '/miniprogram/stats', data: { userId: userId } })

/**
 * 获取科目学习统计
 * @param {number} subjectId - 科目ID
 * @param {number} userId - 用户ID（可选）
 */
const getSubjectStats = (subjectId, userId) =>
  request({ url: `/miniprogram/subjects/${subjectId}/stats`, data: { userId: userId } })

/**
 * 获取待复习卡片
 * @param {number} userId - 用户ID（可选）
 */
const getReviewCards = (userId) =>
  request({ url: '/miniprogram/review', data: { userId: userId } })

// ==================== 反馈相关API（需登录） ====================

/**
 * 提交反馈
 * @param {Object} data - 反馈数据
 * @param {number} data.userId - 用户ID（必填）
 * @param {number} data.cardId - 卡片ID（可选，卡片纠错时必填）
 * @param {string} data.type - 反馈类型：SUGGESTION/ERROR/FUNCTION/OTHER
 * @param {number} data.rating - 评分 1-5（可选）
 * @param {string} data.content - 反馈内容（必填）
 * @param {string} data.contact - 联系方式（可选）
 * @param {string} data.images - 图片URL列表JSON字符串（可选）
 */
const submitFeedback = (data) =>
  request({ url: '/miniprogram/feedback', method: 'POST', data, needAuth: true })

/**
 * 获取用户反馈列表
 * @param {number} userId - 用户ID
 * @param {number} pageNum - 页码
 * @param {number} pageSize - 每页数量
 */
const getUserFeedbackList = (userId, pageNum = 1, pageSize = 10) =>
  request({ url: '/miniprogram/feedback/list', data: { userId: userId, pageNum, pageSize }, needAuth: true })

/**
 * 获取反馈详情
 * @param {number} id - 反馈ID
 */
const getFeedbackById = (id) =>
  request({ url: `/miniprogram/feedback/${id}`, needAuth: true })

/**
 * 获取冲刺配置（倒计时）
 */
const getSprintConfig = () =>
  request({ url: '/miniprogram/sprint-config' })

/**
 * 获取今日推荐卡片（每个科目2条）
 * @param {number} majorId - 专业ID（可选，不传则获取所有专业的推荐）
 */
const getRecommendCards = (majorId) =>
  request({ url: '/miniprogram/recommend', data: { majorId } })

// ==================== 用户录入卡片API ====================

/**
 * 用户录入卡片
 * @param {Object} data - 卡片数据
 */
const createCardByUser = (data) =>
  request({ url: '/miniprogram/card/create', method: 'POST', data, needAuth: true })

/**
 * 获取我的卡片列表
 * @param {Object} params - 参数
 * @param {number} params.pageNum - 页码
 * @param {number} params.pageSize - 每页数量
 * @param {string} params.auditStatus - 审核状态 0待审批 1已通过 2已拒绝
 */
const getMyCards = (params) =>
  request({ url: '/miniprogram/card/my', data: params, needAuth: true })

/**
 * 获取我的卡片统计
 */
const getMyCardStats = () =>
  request({ url: '/miniprogram/card/my/stats', needAuth: true })

/**
 * 删除我的卡片
 * @param {number} id - 草稿ID
 */
const deleteMyCard = (id) =>
  request({ url: `/miniprogram/card/my/${id}`, method: 'DELETE', needAuth: true })

// ==================== 评论相关API ====================

/**
 * 提交评论
 * @param {Object} data - 评论数据
 * @param {number} data.cardId - 卡片ID
 * @param {number} data.userId - 用户ID
 * @param {string} data.content - 评论内容
 * @param {number} data.rating - 评分1-5
 * @param {string} data.commentType - 评论类型：QUALITY/POOR/NEUTRAL
 */
const submitComment = (data) =>
  request({ url: '/miniprogram/comment/submit', method: 'POST', data, needAuth: true })

/**
 * 获取卡片评论列表
 * @param {number} cardId - 卡片ID
 * @param {number} pageNum - 页码
 * @param {number} pageSize - 每页数量
 * @param {number} userId - 当前用户ID（可选，用于标记点赞状态，后端从 token 取身份）
 */
const getCardComments = (cardId, pageNum = 1, pageSize = 10, userId) =>
  request({ url: `/miniprogram/comment/list/${cardId}`, data: { userId, pageNum, pageSize } })

/**
 * 获取卡片评论统计
 * @param {number} cardId - 卡片ID
 */
const getCommentStats = (cardId) =>
  request({ url: `/miniprogram/comment/stats/${cardId}` })

// ==================== 回复相关API ====================

/**
 * 提交回复
 * @param {number} commentId - 评论ID
 * @param {Object} data - 回复数据
 */
const submitReply = (commentId, data) =>
  request({ url: `/miniprogram/reply/${commentId}`, method: 'POST', data, needAuth: true })

/**
 * 获取评论的回复列表
 * @param {number} commentId - 评论ID
 * @param {number} userId - 用户ID（可选，用于判断点赞状态）
 * @param {number} pageNum - 页码
 * @param {number} pageSize - 每页数量
 */
const getReplyList = (commentId, userId, pageNum = 1, pageSize = 10) =>
  request({ url: `/miniprogram/reply/list/${commentId}`, data: { userId, pageNum, pageSize } })

/**
 * 获取子回复列表
 * @param {number} parentReplyId - 父回复ID
 * @param {number} userId - 用户ID（可选）
 */
const getChildrenReplies = (parentReplyId, userId) =>
  request({ url: `/miniprogram/reply/children/${parentReplyId}`, data: { userId } })

/**
 * 删除回复（userId 后端从 token 取；拼到 query 仅保持兼容，冗余无害）
 * @param {number} replyId - 回复ID
 * @param {number} userId - 用户ID
 */
const deleteReply = (replyId, userId) =>
  request({ url: `/miniprogram/reply/${replyId}${buildQuery({ userId })}`, method: 'DELETE', needAuth: true })

// ==================== 点赞相关API ====================
// 后端签名：likeComment(@PathVariable Long commentId, @RequestParam(required=false) Long userId,
//                       @RequestParam Integer likeType)
// userId 从 token 取（此处传值冗余无害），likeType 必填且只能是 1(喜欢)/2(不喜欢)。
// 返回 0=取消 / 1=喜欢 / 2=不喜欢，前端据此维护三态 0/1/2。

/**
 * 切换评论点赞/踩三态
 * @param {number} commentId - 评论ID
 * @param {number} userId - 用户ID（冗余）
 * @param {number} likeType - 1=喜欢, 2=不喜欢
 */
const toggleCommentLike = (commentId, userId, likeType = 1) =>
  request({
    url: `/miniprogram/like/comment/${commentId}${buildQuery({ userId, likeType })}`,
    method: 'POST',
    needAuth: true
  })

/**
 * 切换回复点赞/踩三态
 * @param {number} replyId - 回复ID
 * @param {number} userId - 用户ID（冗余）
 * @param {number} likeType - 1=喜欢, 2=不喜欢
 */
const toggleReplyLike = (replyId, userId, likeType = 1) =>
  request({
    url: `/miniprogram/like/reply/${replyId}${buildQuery({ userId, likeType })}`,
    method: 'POST',
    needAuth: true
  })

// ==================== 笔记相关API ====================

/**
 * 获取我的笔记列表
 * @param {Object} params - 查询参数
 */
const getMyNotes = (params) =>
  request({ url: '/miniprogram/note/my', data: params, needAuth: true })

/**
 * 编辑笔记
 * 后端：editNote(@PathVariable Long noteId, @RequestParam(required=false) Long userId,
 *                @RequestBody String content) —— content 必须是裸字符串 body（text/plain），
 * 若用 JSON 对象会被 Jackson 当成 Map 解析而 400。userId 拼 query 冗余保留。
 * @param {number} noteId - 笔记ID
 * @param {number} userId - 用户ID
 * @param {string} content - 笔记内容
 */
const editNote = (noteId, userId, content) =>
  request({
    url: `/miniprogram/note/${noteId}${buildQuery({ userId })}`,
    method: 'PUT',
    data: content == null ? '' : String(content),
    rawData: true,
    header: { 'Content-Type': 'text/plain;charset=UTF-8' },
    needAuth: true
  })

/**
 * 删除笔记（userId 后端从 token 取；拼到 query 仅保持兼容）
 * @param {number} noteId - 笔记ID
 * @param {number} userId - 用户ID
 */
const deleteNote = (noteId, userId) =>
  request({ url: `/miniprogram/note/${noteId}${buildQuery({ userId })}`, method: 'DELETE', needAuth: true })

/**
 * 导出笔记
 * @param {Object} params - 查询参数
 */
const exportNotes = (params) =>
  request({ url: '/miniprogram/note/export', data: params, needAuth: true })

/**
 * 简化复习提交（服务端自动计算SM-2）
 * @param {Object} data
 * @param {number} data.cardId - 卡片ID
 * @param {number} data.userId - 用户ID
 * @param {number} data.status - 状态 0未学/1模糊/2掌握
 * @param {string} [data.source] - 学习来源: web/ios/mini
 */
const submitReview = (data) =>
  request({ url: '/learning/review/simple', method: 'POST', data })

// ==================== 账号注销API ====================

/**
 * 注销账号
 * @param {string} password - 登录密码
 */
const deleteAccount = (password) =>
  request({ url: '/auth/account/delete', method: 'POST', data: { password }, needAuth: true })

// ==================== AI 伴学 API ====================

/**
 * 查询当前用户今日 AI 配额与开关状态
 */
const getAiQuota = () =>
  request({ url: '/ai/companion/quota', needAuth: true, showError: false })

/**
 * AI 深入讲解
 * @param {Object} data - { cardId }
 */
const explainCard = (data) =>
  request({ url: '/ai/companion/explain', method: 'POST', data, needAuth: true, showError: false })

/**
 * AI 易混对比
 * @param {Object} data - { cardId }
 */
const compareCard = (data) =>
  request({ url: '/ai/companion/compare', method: 'POST', data, needAuth: true, showError: false })

/**
 * 费曼自测（AI 批改打分）
 * @param {Object} data - { cardId, userAnswer }
 */
const submitFeynman = (data) =>
  request({ url: '/ai/companion/feynman', method: 'POST', data, needAuth: true, showError: false })

/**
 * 历史费曼自测记录
 */
const getFeynmanHistory = (cardId, limit = 5) =>
  request({
    url: `/ai/companion/feynman/history${buildQuery({ cardId, limit })}`,
    needAuth: true,
    showError: false
  })

// ==================== 站内通知中心 API ====================

/**
 * 当前用户未读通知数
 */
const getUnreadNotificationCount = () =>
  request({ url: '/notification/unread-count', needAuth: true, showError: false })

/**
 * 当前用户通知列表（分页）
 */
const getNotificationList = (pageNum = 1, pageSize = 20) =>
  request({
    url: `/notification/list${buildQuery({ pageNum, pageSize })}`,
    needAuth: true,
    showError: false
  })

/**
 * 标记单条通知已读
 */
const markNotificationRead = (id) =>
  request({ url: `/notification/${id}/read`, method: 'PUT', needAuth: true, showError: false })

/**
 * 全部标记已读
 */
const markAllNotificationsRead = () =>
  request({ url: '/notification/read-all', method: 'PUT', needAuth: true, showError: false })

// ==================== 智能复习 API ====================

/**
 * 今日智能复习队列
 */
const getSmartReviewQueue = () =>
  request({ url: '/learning/smart-review/queue', needAuth: true, showError: false })

/**
 * 一键顺延分散超载卡片
 */
const rebalanceSmartReview = (spreadDays = 5) =>
  request({
    url: '/learning/smart-review/rebalance',
    method: 'POST',
    data: { spreadDays },
    needAuth: true,
    showError: false
  })

/**
 * 学习画像与提醒偏好
 */
const getSmartReviewProfile = () =>
  request({ url: '/learning/smart-review/profile', needAuth: true, showError: false })

/**
 * 更新学习画像与提醒偏好
 */
const updateSmartReviewProfile = (data) =>
  request({ url: '/learning/smart-review/profile', method: 'PUT', data, needAuth: true, showError: false })

// ==================== v1.6 章节目录树 API ====================

/**
 * 科目章节树（登录态自动聚合掌握率，未登录返回基础树）
 * @param {number} subjectId - 科目ID
 */
const getChapterTree = (subjectId) =>
  request({ url: '/chapter/tree', data: { subjectId }, showError: false })

// ==================== v1.6 收藏夹 API ====================

/**
 * 切换收藏状态（幂等）
 * @param {Object} data - { cardId, remark? }
 */
const toggleFavorite = (data) =>
  request({ url: '/learning/favorite/toggle', method: 'POST', data, needAuth: true })

/**
 * 批量检查收藏状态
 * @param {string} cardIds - 逗号分隔的卡片ID，如 '1,2,3'
 */
const checkFavorite = (cardIds) =>
  request({ url: '/learning/favorite/check', data: { cardIds }, needAuth: true, showError: false })

/**
 * 分页查询收藏夹
 * @param {Object} params - { subjectId?, pageNum, pageSize }
 */
const getFavoriteList = (params) =>
  request({ url: '/learning/favorite/list', data: params, needAuth: true })

// ==================== v1.6 错题本 API ====================

/**
 * 错题本概览（总数 / 科目分布 / 今日消灭）
 */
const getWrongBookSummary = () =>
  request({ url: '/learning/wrong-book/summary', needAuth: true })

/**
 * 错题列表（分页）
 * @param {Object} params - { subjectId?, chapterId?, sortBy?, pageNum, pageSize }
 */
const getWrongBookList = (params) =>
  request({ url: '/learning/wrong-book/list', data: params, needAuth: true })

/**
 * 手动移出错题本
 * @param {number} cardId - 卡片ID
 */
const dismissWrongCard = (cardId) =>
  request({ url: `/learning/wrong-book/dismiss/${cardId}`, method: 'POST', needAuth: true })

// ==================== v1.6 自定义卡组 API ====================

/**
 * 我的卡组列表
 */
const getDeckList = () =>
  request({ url: '/learning/deck/list', needAuth: true })

/**
 * 创建卡组
 * @param {Object} data - { deckName, description?, coverTheme?, isPublic? }
 */
const createDeck = (data) =>
  request({ url: '/learning/deck', method: 'POST', data, needAuth: true })

/**
 * 修改卡组
 * @param {number} deckId - 卡组ID
 * @param {Object} data - { deckName, description?, coverTheme?, isPublic? }
 */
const updateDeck = (deckId, data) =>
  request({ url: `/learning/deck/${deckId}`, method: 'PUT', data, needAuth: true })

/**
 * 删除卡组
 * @param {number} deckId - 卡组ID
 */
const deleteDeck = (deckId) =>
  request({ url: `/learning/deck/${deckId}`, method: 'DELETE', needAuth: true })

/**
 * 卡组内卡片列表
 * @param {number} deckId - 卡组ID
 */
const getDeckCards = (deckId) =>
  request({ url: `/learning/deck/${deckId}/cards`, needAuth: true })

/**
 * 批量加入卡片
 * @param {number} deckId - 卡组ID
 * @param {number[]} cardIds - 卡片ID数组
 */
const addDeckCards = (deckId, cardIds) =>
  request({ url: `/learning/deck/${deckId}/cards`, method: 'POST', data: cardIds, needAuth: true })

/**
 * 批量移出卡片
 * @param {number} deckId - 卡组ID
 * @param {number[]} cardIds - 卡片ID数组
 */
const removeDeckCards = (deckId, cardIds) =>
  request({ url: `/learning/deck/${deckId}/cards`, method: 'DELETE', data: cardIds, needAuth: true })

/**
 * 分享码预览（仅公开卡组）
 * @param {string} shareCode - 分享码
 */
const previewDeckShare = (shareCode) =>
  request({ url: `/learning/deck/share/${shareCode}`, needAuth: true })

/**
 * 一键克隆公开卡组
 * @param {string} shareCode - 分享码
 */
const cloneDeck = (shareCode) =>
  request({ url: `/learning/deck/clone/${shareCode}`, method: 'POST', needAuth: true })

// ==================== v1.6 冲刺快测 API ====================

/**
 * 开始测验
 * @param {Object} data - { mode, subjectId?, chapterId?, deckId?, count, timeLimitSec? }
 */
const startQuiz = (data) =>
  request({ url: '/learning/quiz/start', method: 'POST', data, needAuth: true })

/**
 * 提交单题自评
 * @param {number} sessionId - 会话ID
 * @param {Object} data - { seqNo, resultStatus, timeSpentSec }
 */
const answerQuiz = (sessionId, data) =>
  request({ url: `/learning/quiz/${sessionId}/answer`, method: 'POST', data, needAuth: true })

/**
 * 交卷并生成诊断报告
 * @param {number} sessionId - 会话ID
 * @param {boolean} syncToSm2 - 是否同步错题至SM-2复习计划
 */
const finishQuiz = (sessionId, syncToSm2 = false) =>
  request({
    url: `/learning/quiz/${sessionId}/finish`,
    method: 'POST',
    data: { syncToSm2 },
    needAuth: true
  })

/**
 * 历史快测记录（分页）
 * @param {number} pageNum - 页码
 * @param {number} pageSize - 每页数量
 */
const getQuizHistory = (pageNum = 1, pageSize = 20) =>
  request({ url: '/learning/quiz/history', data: { pageNum, pageSize }, needAuth: true })

/**
 * 复盘查看诊断报告
 * @param {number} sessionId - 会话ID
 */
const getQuizReport = (sessionId) =>
  request({ url: `/learning/quiz/${sessionId}/report`, needAuth: true })

// ==================== v1.8 激励 / 报告 / 邮箱认证 / 离线同步 ====================
const getIncentiveLevel = () => request({ url: '/incentive/level', needAuth: true })
const getIncentiveAchievements = () => request({ url: '/incentive/achievements', needAuth: true })
const getIncentiveRanking = (type = 'weekly') => request({ url: '/incentive/ranking', data: { type }, needAuth: true })
const getIncentiveGoals = () => request({ url: '/incentive/goals', needAuth: true })
const saveIncentiveGoal = (data) => request({ url: '/incentive/goals', method: 'POST', data, needAuth: true })
const getLearningReport = (period = 'week') => request({ url: '/report/summary', data: { period }, needAuth: true })
const getWeakPoints = (params = {}) => request({ url: '/report/weak-points', data: params, needAuth: true })
const sendEmailCode = (email) => request({ url: '/auth/email-code/send', method: 'POST', data: { email } })
const emailRegister = (data) => request({ url: '/auth/email/register', method: 'POST', data })
const emailLogin = (data) => request({ url: '/auth/login', method: 'POST', data })
const sendResetCode = (email) => request({ url: '/auth/password/reset-code/send', method: 'POST', data: { email } })
const resetPassword = (data) => request({ url: '/auth/password/reset', method: 'POST', data })
const pullOfflinePack = (params = {}) => request({ url: '/learning/sync/pack', data: params, needAuth: true })
const pushOfflineEvents = (data) => request({ url: '/learning/sync/push', method: 'POST', data, needAuth: true })
const getOfflineSyncStatus = () => request({ url: '/learning/sync/status', needAuth: true })

// ==================== v1.9 FSRS-4.5 与自适应备考路线图 ====================
const previewFsrsCard = (cardId) => request({ url: `/learning/fsrs/preview/${cardId}`, needAuth: true })
const getFsrsForecast = (params = {}) => request({ url: '/learning/fsrs/retention-forecast', data: params, needAuth: true })
const migrateToFsrs = (data = {}) => request({ url: '/learning/fsrs/migrate', method: 'POST', data, needAuth: true })
const getFsrsSettings = () => request({ url: '/learning/fsrs/settings', needAuth: true })
const updateFsrsSettings = (data) => request({ url: '/learning/fsrs/settings', method: 'PUT', data, needAuth: true })
const getActiveRoadmap = () => request({ url: '/learning/roadmap/active', needAuth: true })
const getTodayRoadmapTasks = () => request({ url: '/learning/roadmap/today', needAuth: true })
const createRoadmap = (data) => request({ url: '/learning/roadmap', method: 'POST', data, needAuth: true })
const replanRoadmap = (data = {}) => request({ url: '/learning/roadmap/replan', method: 'POST', data, needAuth: true })

// ==================== v2.0 真题模考、知识图谱与 FSRS 校准 ====================
const calibrateFsrs = () => request({ url: '/learning/fsrs/calibrate', method: 'POST', needAuth: true })
const listExamPapers = (subjectId) => request({ url: '/learning/exam/papers', data: subjectId ? { subjectId } : {}, needAuth: true })
const startExamAttempt = (paperId) => request({ url: '/learning/exam/attempts/start', method: 'POST', data: { paperId }, needAuth: true })
const saveExamAnswer = (attemptId, data) => request({ url: `/learning/exam/attempts/${attemptId}/save`, method: 'POST', data, needAuth: true })
const submitExamAttempt = (attemptId) => request({ url: `/learning/exam/attempts/${attemptId}/submit`, method: 'POST', needAuth: true })
const convertExamWrongToCards = (attemptId, data = {}) => request({ url: `/learning/exam/attempts/${attemptId}/to-cards`, method: 'POST', data, needAuth: true })
const listExamHistory = () => request({ url: '/learning/exam/history', needAuth: true })
const getCardKnowledgeGraph = (cardId, params = {}) => request({ url: `/content/graph/card/${cardId}`, data: params })
const findSimilarCards = (cardId, topK = 5) => request({ url: `/content/graph/similar/${cardId}`, data: { topK } })

// ==================== v2.1 卡组广场、研友自习室与共创激励 ====================
const listPlazaDecks = (params = {}) => request({ url: '/learning/plaza/decks', data: params })
const toggleDeckSubscribe = (deckId) => request({ url: `/learning/plaza/decks/${deckId}/subscribe`, method: 'POST', needAuth: true })
const ratePlazaDeck = (deckId, rating) => request({ url: `/learning/plaza/decks/${deckId}/rate`, method: 'POST', data: { rating }, needAuth: true })
const syncDeckSubscription = (deckId) => request({ url: `/learning/plaza/decks/${deckId}/sync`, method: 'POST', needAuth: true })
const listMySubscriptions = () => request({ url: '/learning/plaza/subscriptions', needAuth: true })
const listStudyGroups = (params = {}) => request({ url: '/community/groups', data: params, needAuth: true })
const createStudyGroup = (data) => request({ url: '/community/groups', method: 'POST', data, needAuth: true })
const joinStudyGroup = (data) => request({ url: '/community/groups/join', method: 'POST', data, needAuth: true })
const checkinStudyGroup = (groupId, data = {}) => request({ url: `/community/groups/${groupId}/checkin`, method: 'POST', data, needAuth: true })
const getStudyGroupRanking = (groupId) => request({ url: `/community/groups/${groupId}/ranking`, needAuth: true })
const listMyContributions = () => request({ url: '/community/contributions/my', needAuth: true })

// ==================== v2.2 AI 简答批改、语义图谱联动与语音听背 ====================
const gradeExamEssays = (attemptId) => request({ url: `/learning/exam/attempts/${attemptId}/grade-essay`, method: 'POST', needAuth: true })
const suggestGraphEdges = (subjectId, params = {}) => request({ url: `/content/graph/suggest-edges/${subjectId}`, data: params })
const getAudioPlaylist = (params = {}) => request({ url: '/learning/audio-playlist', data: params })

// ==================== v2.3 考前高危遗忘预测与速查讲义 ====================
const getSprintRiskReport = (params = {}) => request({ url: '/learning/sprint/risk-report', data: params, needAuth: true })
const getSprintCheatSheet = (params = {}) => request({ url: '/learning/sprint/cheat-sheet', data: params, needAuth: true })

// 导出API方法
module.exports = {
  request,
  getCaptcha,
  login,
  getMajorList,
  getSubjectList,
  getCardPage,
  getLearnedCards,
  getMasteredCards,
  getReviewCardsList,
  getCardById,
  updateProgress,
  getProgressStats,
  getSubjectStats,
  getReviewCards,
  submitFeedback,
  getUserFeedbackList,
  getFeedbackById,
  getSprintConfig,
  getRecommendCards,
  createCardByUser,
  getMyCards,
  getMyCardStats,
  deleteMyCard,
  submitComment,
  getCardComments,
  getCommentStats,
  submitReply,
  getReplyList,
  getChildrenReplies,
  deleteReply,
  toggleCommentLike,
  toggleReplyLike,
  getMyNotes,
  editNote,
  deleteNote,
  exportNotes,
  submitReview,
  deleteAccount,
  getAiQuota,
  explainCard,
  compareCard,
  submitFeynman,
  getFeynmanHistory,
  getUnreadNotificationCount,
  getNotificationList,
  markNotificationRead,
  markAllNotificationsRead,
  getSmartReviewQueue,
  rebalanceSmartReview,
  getSmartReviewProfile,
  updateSmartReviewProfile,
  getChapterTree,
  toggleFavorite,
  checkFavorite,
  getFavoriteList,
  getWrongBookSummary,
  getWrongBookList,
  dismissWrongCard,
  getDeckList,
  createDeck,
  updateDeck,
  deleteDeck,
  getDeckCards,
  addDeckCards,
  removeDeckCards,
  previewDeckShare,
  cloneDeck,
  startQuiz,
  answerQuiz,
  finishQuiz,
  getQuizHistory,
  getQuizReport,
  getIncentiveLevel,
  getIncentiveAchievements,
  getIncentiveRanking,
  getIncentiveGoals,
  saveIncentiveGoal,
  getLearningReport,
  getWeakPoints,
  sendEmailCode,
  emailRegister,
  emailLogin,
  sendResetCode,
  resetPassword,
  pullOfflinePack,
  pushOfflineEvents,
  getOfflineSyncStatus,
  previewFsrsCard,
  getFsrsForecast,
  migrateToFsrs,
  getFsrsSettings,
  updateFsrsSettings,
  getActiveRoadmap,
  getTodayRoadmapTasks,
  createRoadmap,
  replanRoadmap,
  calibrateFsrs,
  listExamPapers,
  startExamAttempt,
  saveExamAnswer,
  submitExamAttempt,
  convertExamWrongToCards,
  listExamHistory,
  getCardKnowledgeGraph,
  findSimilarCards,
  listPlazaDecks,
  toggleDeckSubscribe,
  ratePlazaDeck,
  syncDeckSubscription,
  listMySubscriptions,
  listStudyGroups,
  createStudyGroup,
  joinStudyGroup,
  checkinStudyGroup,
  getStudyGroupRanking,
  listMyContributions,
  gradeExamEssays,
  suggestGraphEdges,
  getAudioPlaylist,
  getSprintRiskReport,
  getSprintCheatSheet
}
