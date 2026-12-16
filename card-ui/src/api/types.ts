// 通用响应类型
export interface Result<T = any> {
  code: number
  message: string
  data: T
}

// 分页结果
export interface PageResult<T> {
  code: number
  message: string
  data: {
    records: T[]
    total: number
    size: number
    current: number
    pages: number
  }
}

// 验证码结果
export interface CaptchaResult {
  code: number
  message: string
  data: {
    key: string
    image: string
  }
}

// 登录表单
export interface LoginForm {
  username: string
  email?: string
  password: string
  captcha: string
  captchaKey: string
}

// 发送邮箱验证码
export interface SendEmailCodeForm {
  email: string
  type: 'register' | 'reset'
}

// 邮箱注册
export interface EmailRegisterForm {
  email: string
  code: string
  codeKey: string
  password: string
}

// 重置密码
export interface ResetPasswordForm {
  email: string
  code: string
  codeKey: string
  newPassword: string
}

// 邮箱验证码结果
export interface EmailCodeResult {
  codeKey: string
}

// 登录结果
export interface LoginResult {
  code: number
  message: string
  data: {
    token: string
    user: UserInfo
  }
}

// 用户信息
export interface UserInfo {
  userId: number
  username: string
  nickname: string
  email?: string
  avatar: string
  status: string
  roles?: string[]
  menus?: SysMenu[]
}

// 专业
export interface Major {
  majorId?: number
  majorName: string
  description?: string
  status?: string
  createTime?: string
  updateTime?: string
}

// 科目
export interface Subject {
  subjectId?: number
  majorId?: number
  majorName?: string
  subjectName: string
  icon?: string
  orderNum?: number
  createTime?: string
  updateTime?: string
}

// 知识点卡片
export interface Card {
  cardId?: number
  subjectId: number
  subjectName?: string
  chapterId?: number
  cardType?: string
  clozeCount?: number
  frontContent: string
  backContent: string
  difficultyLevel?: number
  status?: number        // 0=未学, 1=模糊, 2=掌握
  lastStudyTime?: string
  createTime?: string
  updateTime?: string
}

// 标签
export interface Tag {
  tagId?: number
  tagName: string
  subjectId?: number  // 所属科目ID，null表示通用标签
  subjectName?: string // 科目名称（用于显示）
}

// 系统用户
export interface SysUser {
  userId?: number
  username: string
  password?: string
  nickname: string
  avatar?: string
  status: string
  createTime?: string
}

// 系统角色
export interface SysRole {
  roleId?: number
  roleName: string
  roleKey: string
  status: string
  createTime?: string
}

// 系统菜单
export interface SysMenu {
  menuId?: number
  menuName: string
  parentId: number
  orderNum: number
  path: string
  component: string
  perms: string
  menuType: string
  icon?: string
  hidden?: string
  createTime?: string
  children?: SysMenu[]
}

// AI卡片DTO
export interface AiCardDTO {
  frontContent: string
  backContent: string
  difficultyLevel: number
  tags?: string[]
}

// 用户反馈
export interface Feedback {
  id?: number
  userId?: number
  userNickname?: string
  cardId?: number
  cardFrontContent?: string
  type: string
  rating?: number
  content: string
  contact?: string
  images?: string
  status?: string
  adminReply?: string
  createTime?: string
  updateTime?: string
}

// 反馈视图对象（包含用户和卡片信息）
export interface FeedbackVO {
  id?: number
  userId?: number
  userNickname?: string
  cardId?: number
  cardFrontContent?: string
  type: string
  rating?: number
  content: string
  contact?: string
  images?: string
  status?: string
  adminReply?: string
  createTime?: string
  updateTime?: string
}

// 系统请求日志
export interface RequestLog {
  id: number
  requestMethod: string
  requestUrl: string
  className: string
  methodName: string
  requestParams?: string
  responseResult?: string
  executionTime: number
  status: string
  errorMsg?: string
  ipAddress?: string
  userId?: number
  userName?: string
  createTime: string
}

// 日志统计信息
export interface LogStats {
  total: number
  success: number
  fail: number
  today: number
}

// 系统配置
export interface SysConfig {
  id: number
  configKey: string
  configValue: string
  configName: string
  configType: string
  description?: string
  createTime?: string
  updateTime?: string
}

// 冲刺配置
export interface SprintConfig {
  examName: string
  examDate: string
  daysRemaining: number
  isExpired: boolean
  enabled: boolean
}

// 卡片审批视图对象
export interface CardAuditVO {
  cardId?: number  // 实际是draftId
  subjectId?: number
  subjectName?: string
  frontContent: string
  backContent: string
  difficultyLevel?: number
  auditStatus?: string
  auditStatusText?: string
  createBy?: number
  createUserNickname?: string
  auditUserId?: number
  auditUserNickname?: string
  auditTime?: string
  auditRemark?: string
  createTime?: string
  updateTime?: string
  tags?: string[]
}

// 卡片创建DTO（用户录入）
export interface CardCreateDTO {
  subjectId: number
  frontContent: string
  backContent: string
  difficultyLevel?: number
  createBy?: number
  tagIds?: number[]
}

// 卡片审批DTO
export interface CardAuditDTO {
  cardId: number
  auditStatus: string  // 1通过 2拒绝
  auditUserId?: number
  auditRemark?: string
}

// 总体学习统计
export interface LearningStats {
  totalCards: number
  learnDays: number
  totalLearnRecords: number
  unlearnedCount: number
  fuzzyCount: number
  masteredCount: number
  learnedRate: number
}

// 每日学习趋势
export interface DailyLearnTrend {
  date: string
  count: number
}

// 用户学习排行
export interface UserLearnRank {
  userId: number
  nickname: string
  avatar: string
  totalCards: number
  masteredCount: number
  fuzzyCount: number
}

// 科目学习统计
export interface SubjectLearnStats {
  subjectId: number
  subjectName: string
  majorName: string
  totalCards: number
  unlearnedCount: number
  fuzzyCount: number
  masteredCount: number
}

// 学习历史 - 卡片列表项
export interface StudiedCard {
  userId: number
  nickname: string
  cardId: number
  subjectId: number
  subjectName: string
  frontContent: string
  difficultyLevel: number
  studyCount: number
  lastStudyTime: string
  lastStatus: number
}

// 学习历史 - 历史记录项
export interface StudyHistoryRecord {
  id: number
  userId: number
  nickname: string
  cardId: number
  status: number
  createTime: string
}

// 管理端复习计划
export interface AdminReviewPlan {
  id: number
  userId: number
  nickname: string
  avatar: string
  cardId: number
  scheduledDate: string
  frontContent: string
  backContent: string
  subjectName: string
  difficultyLevel: number
  status: string
  studyCount: number
}

// ========== 激励系统类型 ==========

// 成就
export interface Achievement {
  achievementId: number
  code: string
  name: string
  description: string
  icon: string
  tier: number
  category: string
  conditionValue: number
  expReward: number
  unlocked: boolean
  achievedAt: string
}

// 用户等级
export interface UserLevel {
  level: number
  levelName: string
  currentExp: number
  totalExp: number
  nextLevelExp: number
  progressPercent: number
  expToNextLevel: number
}

// 经验值日志
export interface ExpLog {
  id: number
  expChange: number
  sourceType: string
  sourceId: string
  description: string
  createTime: string
}

// 排行榜项
export interface RankItem {
  rank: number
  userId: number
  nickname: string
  avatar: string
  level: number
  levelName: string
  totalExp: number
  weekLearnCount: number
  currentStreak: number
}

// 学习目标
export interface LearningGoal {
  dailyLearnTarget: number
  dailyMasterTarget: number
  enabled: boolean
  reminderHour: number | null
  reminderMinute: number | null
}
