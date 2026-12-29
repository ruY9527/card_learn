import request from './request'

// 学习统计
export const getLearnStats = (userId?: number) => {
  return request.get<any, { data: any }>('/dashboard/learning-stats', { params: { userId } })
}

// 获取学习连续记录
export const getUserStreak = (userId: number) => {
  return request.get<any, { data: any }>('/learning/stats', { params: { userId } })
}

// 冲刺配置
export const getSprintConfigData = () => {
  return request.get<any, { data: any }>('/miniprogram/sprint-config')
}

// 今日推荐
export const getRecommendCards = () => {
  return request.get<any, { data: any[] }>('/miniprogram/recommend')
}

// 学段列表（v6.0）
export const getLearningStages = () => {
  return request.get<any, { data: any[] }>('/miniprogram/stages')
}

// 专业/学习方向列表（支持可选 stageCode 筛选）
export const getMajorList = (stageCode?: string) => {
  const params = stageCode ? { stageCode } : {}
  return request.get<any, { data: any[] }>('/miniprogram/majors', { params })
}

// 科目列表
export const getSubjectList = (majorId?: number) => {
  const params = majorId ? { majorId } : {}
  return request.get<any, { data: any[] }>('/miniprogram/subjects', { params })
}

// 卡片列表（支持筛选）
export const getCardList = (params: {
  subjectId?: number
  status?: string
  pageNum?: number
  pageSize?: number
  random?: boolean
  userId?: number
}) => {
  return request.get<any, { data: any }>('/miniprogram/cards', { params })
}

// 卡片详情
export const getCardDetail = (cardId: number) => {
  return request.get<any, { data: any }>(`/miniprogram/cards/${cardId}`)
}

// 更新学习进度
export const updateProgress = (data: {
  cardId: number
  status: number
}) => {
  return request.post<any, any>('/miniprogram/progress', data)
}

// SM-2 算法复习提交（与iOS端一致）
export const submitSimpleReview = (data: {
  cardId: number
  userId: number
  status: number
  source?: string
}) => {
  return request.post<any, any>('/learning/review/simple', data)
}

// 某日学习详情（热力图点击）
export const getDayLearnDetail = (date: string, userId: number) => {
  return request.get<any, { data: any }>('/dashboard/day-detail', { params: { date, userId } })
}

// 注销账号
export const deleteAccount = (password: string) => {
  return request.post<any, any>('/auth/account/delete', { password })
}

// ==================== 站内通知中心 ====================

export interface NotificationVO {
  id: number
  type: string
  title: string
  content: string
  extraJson?: string | null
  isRead: number
  readTime?: string | null
  createTime: string
}

export const getUnreadNotificationCount = () => {
  return request.get<any, { data: number }>('/notification/unread-count')
}

export const getNotificationList = (pageNum = 1, pageSize = 20) => {
  return request.get<any, { data: { records: NotificationVO[]; total: number } }>('/notification/list', {
    params: { pageNum, pageSize }
  })
}

export const markNotificationRead = (id: number) => {
  return request.put<any, any>(`/notification/${id}/read`)
}

export const markAllNotificationsRead = () => {
  return request.put<any, { data: number }>('/notification/read-all')
}

// ==================== 智能复习 ====================

export interface SmartReviewCardVO {
  cardId: number
  subjectId?: number
  frontContent?: string
  backContent?: string
  difficultyLevel?: number
  status?: number
  intervalDays?: number
  lastReviewInterval?: number
  failStreak?: number
  lastQuality?: number | null
  easeFactor?: number
  nextReviewTime?: string
  predictedForgetDate?: string | null
  activeWeakPoint?: number
  priorityScore?: number
  overdueScore?: number
  weakScore?: number
  difficultyScore?: number
  sprintScore?: number
  overdueDays?: number
  riskLevel?: string
}

export interface SmartReviewQueueVO {
  totalDueCount: number
  dailyCap: number
  overloadCount: number
  recommendedCards: SmartReviewCardVO[]
}

export interface DailyLoadVO {
  date: string
  dayOffset: number
  loadCount: number
}

export interface LearningProfileVO {
  userId?: number
  activeHourStart?: number
  activeHourEnd?: number
  dailyReviewCap: number
  reminderEnabled: number
  reminderHour: number
  quietHourStart: number
  quietHourEnd: number
  emailReminderEnabled: number
  pushReminderEnabled: number
  lastProfiledTime?: string | null
}

export const getSmartReviewQueue = () => {
  return request.get<any, { data: SmartReviewQueueVO }>('/learning/smart-review/queue')
}

export const rebalanceSmartReview = (spreadDays = 5) => {
  return request.post<any, { data: DailyLoadVO[] }>('/learning/smart-review/rebalance', { spreadDays })
}

export const getSmartReviewProfile = () => {
  return request.get<any, { data: LearningProfileVO }>('/learning/smart-review/profile')
}

export const updateSmartReviewProfile = (data: Partial<LearningProfileVO>) => {
  return request.put<any, { data: LearningProfileVO }>('/learning/smart-review/profile', data)
}

// ==================== v5.1 Web API 100% 收口（SM-2 / 复习计划 / 设备注册 / 离线同步） ====================

export const getSM2Progress = (userId: number, cardId: number) => {
  return request.get<any, { data: any }>('/learning/sm2/progress', { params: { userId, cardId } })
}

export const submitSM2Review = (data: {
  userId: number
  cardId: number
  quality: number
  interval?: number
  easeFactor?: number
  repetitions?: number
}) => {
  return request.post<any, any>('/learning/review', data)
}

export const getReviewPlan = (userId: number) => {
  return request.get<any, { data: any[] }>('/learning/plan', { params: { userId } })
}

export const getSubjectProgress = (userId: number) => {
  return request.get<any, { data: any[] }>('/learning/subject-progress', { params: { userId } })
}

export const registerLearningDevice = (data: {
  userId: number
  deviceToken: string
  platform: string
}) => {
  return request.post<any, any>('/learning/device/register', data)
}

export const pullOfflineSyncPack = (params?: {
  subjectId?: number
  deckId?: number
  updatedAfter?: string
}) => {
  return request.get<any, { data: any }>('/learning/sync/pack', { params })
}

export const pushOfflineSyncEvents = (data: { events: any[] }) => {
  return request.post<any, { data: any }>('/learning/sync/push', data)
}

export const getOfflineSyncStatus = () => {
  return request.get<any, { data: any }>('/learning/sync/status')
}
