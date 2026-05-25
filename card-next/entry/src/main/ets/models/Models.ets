// 统一API响应
export class APIResponse<T> {
  code: number = 0
  message: string = ''
  data: T | null = null
}

// 分页响应
export class PageResponse<T> {
  list: T[] = []
  total: number = 0
  pageNum: number = 1
  pageSize: number = 10
  pages: number = 0
}

// 专业
export class Major {
  id: number = 0
  name: string = ''
  description: string = ''
  subjectCount: number = 0
}

// 科目
export class Subject {
  id: number = 0
  name: string = ''
  majorId: number = 0
  majorName: string = ''
  cardCount: number = 0
  learnedCount: number = 0
  masteryRate: number = 0
}

// 卡片
export class Card {
  id: number = 0
  question: string = ''
  answer: string = ''
  subjectId: number = 0
  subjectName: string = ''
  majorId: number = 0
  difficulty: number = 1
  tags: string = ''
  status: number = 0
  viewCount: number = 0
  createTime: string = ''
  updateTime: string = ''
}

// 用户信息
export class UserInfo {
  id: number = 0
  username: string = ''
  nickname: string = ''
  avatar: string = ''
  email: string = ''
  phone: string = ''
  gender: number = 0
  majorId: number = 0
  majorName: string = ''
  examDate: string = ''
  studyGoal: string = ''
  totalStudyDays: number = 0
  totalCards: number = 0
  totalLearned: number = 0
  currentStreak: number = 0
  longestStreak: number = 0
  level: number = 1
  exp: number = 0
  createTime: string = ''
}

// 学习统计
export class StudyStats {
  todayLearned: number = 0
  todayNew: number = 0
  todayReview: number = 0
  totalLearned: number = 0
  totalCards: number = 0
  currentStreak: number = 0
  longestStreak: number = 0
  masteryRate: number = 0
  weeklyLearned: number[] = []
}

// 冲刺配置
export class SprintConfig {
  enabled: boolean = false
  targetDate: string = ''
  targetScore: number = 0
  dailyGoal: number = 20
  daysRemaining: number = 0
}

// 登录响应
export class LoginResponse {
  token: string = ''
  userInfo: UserInfo = new UserInfo()
}

// 验证码响应
export class CaptchaResponse {
  captchaId: string = ''
  captchaImage: string = ''
}

// 邮箱验证码响应
export class EmailCodeResponse {
  success: boolean = false
  message: string = ''
}

// 评论
export class Comment {
  id: number = 0
  cardId: number = 0
  userId: number = 0
  username: string = ''
  nickname: string = ''
  avatar: string = ''
  content: string = ''
  likeCount: number = 0
  replyCount: number = 0
  isLiked: boolean = false
  createTime: string = ''
  replies: Reply[] = []
}

// 回复
export class Reply {
  id: number = 0
  commentId: number = 0
  userId: number = 0
  username: string = ''
  nickname: string = ''
  avatar: string = ''
  content: string = ''
  replyToNickname: string = ''
  likeCount: number = 0
  isLiked: boolean = false
  createTime: string = ''
}

// 笔记
export class Note {
  id: number = 0
  cardId: number = 0
  userId: number = 0
  content: string = ''
  isPublic: boolean = false
  likeCount: number = 0
  isLiked: boolean = false
  createTime: string = ''
  updateTime: string = ''
  cardQuestion: string = ''
  username: string = ''
  nickname: string = ''
  avatar: string = ''
}

// 我的卡片
export class MyCard {
  id: number = 0
  cardId: number = 0
  question: string = ''
  answer: string = ''
  subjectId: number = 0
  subjectName: string = ''
  status: number = 0
  statusText: string = ''
  lastReviewTime: string = ''
  nextReviewTime: string = ''
  reviewCount: number = 0
  easeFactor: number = 2.5
}

// SM-2 进度
export class SM2Progress {
  cardId: number = 0
  userId: number = 0
  repetitions: number = 0
  easeFactor: number = 2.5
  interval: number = 0
  nextReviewDate: string = ''
  lastReviewDate: string = ''
  status: number = 0
}

// 复习计划响应
export class ReviewPlanResponse {
  todayCount: number = 0
  overdueCount: number = 0
  upcomingCount: number = 0
  plans: ReviewPlanItem[] = []
}

export class ReviewPlanItem {
  date: string = ''
  count: number = 0
  cards: MyCard[] = []
}

// 简化复习请求
export class SimpleReviewRequest {
  cardId: number = 0
  quality: number = 3
}

// 复习结果
export class ReviewResultVO {
  cardId: number = 0
  nextReviewDate: string = ''
  interval: number = 0
  easeFactor: number = 2.5
  repetitions: number = 0
  status: number = 0
}

// 成就
export class Achievement {
  id: number = 0
  name: string = ''
  description: string = ''
  icon: string = ''
  type: string = ''
  requirement: number = 0
  currentProgress: number = 0
  isUnlocked: boolean = false
  unlockedTime: string = ''
  expReward: number = 0
}

// 用户等级
export class UserLevel {
  level: number = 1
  name: string = ''
  currentExp: number = 0
  requiredExp: number = 100
  progress: number = 0
}

// 经验日志
export class ExpLog {
  id: number = 0
  amount: number = 0
  source: string = ''
  description: string = ''
  createTime: string = ''
}

// 学习目标
export class LearningGoal {
  id: number = 0
  title: string = ''
  targetCards: number = 0
  completedCards: number = 0
  deadline: string = ''
  status: number = 0
  progress: number = 0
}

// 目标进度
export class GoalProgress {
  goalId: number = 0
  title: string = ''
  targetCards: number = 0
  completedCards: number = 0
  progress: number = 0
  daysRemaining: number = 0
  dailyNeeded: number = 0
}

// 排行榜
export class RankItem {
  rank: number = 0
  userId: number = 0
  nickname: string = ''
  avatar: string = ''
  score: number = 0
  studyDays: number = 0
  isCurrentUser: boolean = false
}

export class RankPosition {
  rank: number = 0
  totalUsers: number = 0
  percentile: number = 0
}

// 报告
export class ReportDetail {
  id: number = 0
  reportDate: string = ''
  totalStudyTime: number = 0
  cardsLearned: number = 0
  cardsReviewed: number = 0
  newCards: number = 0
  accuracy: number = 0
  subjectBreakdown: SubjectBreakdown[] = []
  hourlyDistribution: number[] = []
}

export class SubjectBreakdown {
  subjectId: number = 0
  subjectName: string = ''
  cardsLearned: number = 0
  accuracy: number = 0
  studyTime: number = 0
}

export class ReportOverview {
  weeklyAvg: number = 0
  monthlyTotal: number = 0
  bestDay: string = ''
  bestDayCount: number = 0
  consistency: number = 0
}

export class MasteryTrend {
  date: string = ''
  masteryRate: number = 0
  totalCards: number = 0
  masteredCards: number = 0
}

export class SubjectAnalysis {
  subjectId: number = 0
  subjectName: string = ''
  totalCards: number = 0
  masteredCards: number = 0
  masteryRate: number = 0
  averageEase: number = 0
  studyTime: number = 0
}

export class LearningHabits {
  preferredTime: string = ''
  averageSessionLength: number = 0
  studyFrequency: number = 0
  mostActiveDay: string = ''
  consistencyScore: number = 0
}

export class WeakPoint {
  subjectId: number = 0
  subjectName: string = ''
  weakCards: number = 0
  averageQuality: number = 0
  suggestion: string = ''
}

export class Suggestion {
  type: string = ''
  title: string = ''
  content: string = ''
  priority: number = 0
}

// 反馈
export class Feedback {
  id: number = 0
  userId: number = 0
  type: string = ''
  title: string = ''
  content: string = ''
  status: number = 0
  statusText: string = ''
  reply: string = ''
  createTime: string = ''
  updateTime: string = ''
}

// 搜索结果
export class SearchResult {
  cards: Card[] = []
  total: number = 0
}
