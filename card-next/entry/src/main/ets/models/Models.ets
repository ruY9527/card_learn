// 统一API响应（后端 Result<T>{code,message,data}）
export class APIResponse<T> {
  code: number = 0
  message: string = ''
  data: T | null = null
}

// 分页响应（后端 PageResultVO<T>{records,total,current,size}）
export class PageResponse<T> {
  records: T[] = []
  total: number = 0
  current: number = 1
  size: number = 10
}

// 专业（后端 MiniMajorDTO{majorId,majorName,description}）
export class Major {
  majorId: number = 0
  majorName: string = ''
  description: string = ''
}

// 科目（后端 SubjectVO{min...} / MiniSubjectDTO{subjectId,majorId,subjectName,icon,orderNum}）
export class Subject {
  subjectId: number = 0
  majorId: number = 0
  majorName: string = ''
  subjectName: string = ''
  icon: string = ''
  orderNum: number = 0
  // 本地展示兼容字段（后端该 VO 不返回，默认 0）
  cardCount: number = 0
  learnedCount: number = 0
  masteryRate: number = 0
}

// 卡片（后端 MiniCardDTO / CardVO）
export class Card {
  cardId: number = 0
  subjectId: number = 0
  subjectName: string = ''
  frontContent: string = ''
  backContent: string = ''
  difficultyLevel: number = 1
  tags: string[] = []
  status: number = 0
  updateTime: string = ''
  lastStudyTime: string = ''
  // 本地展示兼容字段
  majorId: number = 0
  viewCount: number = 0
  createTime: string = ''
}

// 用户信息（后端 LoginUserInfoVO{userId,username,nickname,email,avatar,roles,menus}）
export class UserInfo {
  userId: number = 0
  username: string = ''
  nickname: string = ''
  email: string = ''
  avatar: string = ''
  roles: string[] = []
  // 本地展示兼容字段（登录 VO 不返回）
  examDate: string = ''
}

// 学习统计（后端 UserStatsVO{learned,mastered,review}）
export class StudyStats {
  learned: number = 0
  mastered: number = 0
  review: number = 0
  // 本地展示兼容字段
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

// 冲刺配置（后端 SprintConfigDTO{examName,examDate,daysRemaining,isExpired,enabled}）
export class SprintConfig {
  examName: string = ''
  examDate: string = ''
  daysRemaining: number = 0
  isExpired: boolean = false
  enabled: boolean = false
  // 本地展示兼容字段
  targetDate: string = ''
  targetScore: number = 0
  dailyGoal: number = 20
}

// 登录响应（后端 LoginVO{token,user}）
export class LoginResponse {
  token: string = ''
  user: UserInfo = new UserInfo()
}

// 验证码响应（后端 CaptchaVO{key,image}，image 已含 data:image/png;base64, 前缀）
export class CaptchaResponse {
  key: string = ''
  image: string = ''
}

// 邮箱验证码响应（后端 EmailCodeKeyVO{codeKey}）
export class EmailCodeResponse {
  codeKey: string = ''
  success: boolean = false
  message: string = ''
}

// 评论（后端 CommentVO）
export class Comment {
  commentId: number = 0
  cardId: number = 0
  cardFrontContent: string = ''
  subjectName: string = ''
  userId: number = 0
  userNickname: string = ''
  avatar: string = ''
  content: string = ''
  rating: number = 0
  commentType: string = ''
  commentTypeText: string = ''
  status: string = ''
  statusText: string = ''
  adminReply: string = ''
  feedbackId: number = 0
  isNote: boolean = false
  likeCount: number = 0
  dislikeCount: number = 0
  replyCount: number = 0
  likeStatus: number = 0
  createTime: string = ''
  updateTime: string = ''
  replies: Reply[] = []
  // 本地展示兼容字段
  nickname: string = ''
  isLiked: boolean = false
}

// 回复（后端 ReplyVO）
export class Reply {
  replyId: number = 0
  commentId: number = 0
  userId: number = 0
  userNickname: string = ''
  avatar: string = ''
  content: string = ''
  likeCount: number = 0
  dislikeCount: number = 0
  likeStatus: number = 0
  parentReplyId: number = 0
  children: Reply[] = []
  hasMoreChildren: boolean = false
  createTime: string = ''
  // 本地展示兼容字段
  nickname: string = ''
  replyToNickname: string = ''
  isLiked: boolean = false
}

// 笔记（后端 NoteVO{commentId,cardId,cardFrontContent,subjectName,userId,userNickname,...}）
export class Note {
  commentId: number = 0
  cardId: number = 0
  cardFrontContent: string = ''
  subjectName: string = ''
  userId: number = 0
  userNickname: string = ''
  content: string = ''
  rating: number = 0
  likeCount: number = 0
  replyCount: number = 0
  createTime: string = ''
  updateTime: string = ''
  // 本地展示兼容字段
  cardQuestion: string = ''
  username: string = ''
  nickname: string = ''
  avatar: string = ''
  isPublic: boolean = false
  isLiked: boolean = false
}

// 我的卡片（后端 MiniCardDTO）
export class MyCard {
  cardId: number = 0
  frontContent: string = ''
  backContent: string = ''
  subjectId: number = 0
  subjectName: string = ''
  difficultyLevel: number = 1
  status: number = 0
  statusText: string = ''
  lastStudyTime: string = ''
  nextReviewTime: string = ''
  updateTime: string = ''
  // 本地展示兼容字段
  question: string = ''
  answer: string = ''
  reviewCount: number = 0
  easeFactor: number = 2.5
}

// SM-2 进度（后端 SM2ProgressVO{cardId,easeFactor,repetitions,interval,nextReviewTime}）
export class SM2Progress {
  cardId: number = 0
  easeFactor: number = 2.5
  repetitions: number = 0
  interval: number = 0
  nextReviewTime: string = ''
  // 本地展示兼容字段
  userId: number = 0
  nextReviewDate: string = ''
  lastReviewDate: string = ''
  status: number = 0
}

// 完整 SM-2 复习请求（后端 SM2ReviewDTO，所有字段 @NotNull）
export class SM2ReviewRequest {
  cardId: number = 0
  userId: number = 0
  quality: number = 3
  easeFactor: number = 2.5
  repetitions: number = 0
  interval: number = 0
  nextReviewTime: string = ''
}

// 复习计划条目（后端 ReviewPlanVO）
export class ReviewPlanItem {
  cardId: number = 0
  scheduledDate: string = ''
  frontContent: string = ''
  backContent: string = ''
  subjectName: string = ''
  difficultyLevel: number = 1
  studyCount: number = 0
}

// 复习计划响应（前端聚合）
export class ReviewPlanResponse {
  todayCount: number = 0
  overdueCount: number = 0
  upcomingCount: number = 0
  plans: ReviewPlanItem[] = []
}

// 简化复习请求（后端 SimpleReviewDTO{cardId,userId,status,source}）
export class SimpleReviewRequest {
  cardId: number = 0
  userId: number = 0
  status: number = 0
  source: string = 'mini'
}

// 复习结果（后端 ReviewResultVO{cardId,status,easeFactor,repetitions,intervalDays,nextReviewTime}）
export class ReviewResultVO {
  cardId: number = 0
  status: number = 0
  easeFactor: number = 2.5
  repetitions: number = 0
  intervalDays: number = 0
  nextReviewTime: string = ''
  // 本地展示兼容字段
  interval: number = 0
  nextReviewDate: string = ''
}

// 成就（后端 AchievementVO{achievementId,code,name,description,icon,tier,category,conditionValue,expReward,unlocked,achievedAt}）
export class Achievement {
  achievementId: number = 0
  code: string = ''
  name: string = ''
  description: string = ''
  icon: string = ''
  tier: number = 0
  category: string = ''
  conditionValue: number = 0
  expReward: number = 0
  unlocked: boolean = false
  achievedAt: string = ''
  // 本地展示兼容字段
  id: number = 0
  type: string = ''
  requirement: number = 0
  currentProgress: number = 0
  isUnlocked: boolean = false
  unlockedTime: string = ''
}

// 用户等级（后端 UserLevelVO）
export class UserLevel {
  level: number = 1
  levelName: string = ''
  currentExp: number = 0
  totalExp: number = 0
  nextLevelExp: number = 0
  progressPercent: number = 0
  expToNextLevel: number = 0
  // 本地展示兼容字段
  name: string = ''
  requiredExp: number = 100
  progress: number = 0
}

// 经验日志（后端 ExpLogVO）
export class ExpLog {
  id: number = 0
  amount: number = 0
  source: string = ''
  description: string = ''
  createTime: string = ''
}

// 学习目标（后端 LearningGoalVO）
export class LearningGoal {
  dailyLearnTarget: number = 0
  dailyMasterTarget: number = 0
  enabled: boolean = false
  reminderHour: number = 0
  reminderMinute: number = 0
}

// 目标进度（后端 GoalProgressVO）
export class GoalProgress {
  date: string = ''
  learnProgress: number = 0
  learnTarget: number = 0
  learnCompleted: boolean = false
  learnPercent: number = 0
  masterProgress: number = 0
  masterTarget: number = 0
  masterCompleted: boolean = false
  masterPercent: number = 0
}

// 排行榜（后端 RankVO）
export class RankItem {
  rank: number = 0
  userId: number = 0
  nickname: string = ''
  avatar: string = ''
  level: number = 0
  levelName: string = ''
  totalExp: number = 0
  weekLearnCount: number = 0
  currentStreak: number = 0
  // 本地展示兼容字段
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

// 反馈（后端 BizFeedback{type: SUGGESTION|ERROR|FUNCTION|OTHER}）
export enum FeedbackType {
  SUGGESTION = 'SUGGESTION',
  ERROR = 'ERROR',
  FUNCTION = 'FUNCTION',
  OTHER = 'OTHER'
}

export class Feedback {
  id: number = 0
  userId: number = 0
  cardId: number = 0
  majorId: number = 0
  subjectId: number = 0
  type: string = ''
  rating: number = 0
  content: string = ''
  contact: string = ''
  images: string = ''
  status: string = ''
  adminReply: string = ''
  createTime: string = ''
  updateTime: string = ''
  // 本地展示兼容字段
  title: string = ''
  statusText: string = ''
  reply: string = ''
}

// 搜索结果
export class SearchResult {
  cards: Card[] = []
  total: number = 0
}

// ======== AI 伴学（v1.5，字段名与后端 /ai/companion/* 严格一致） ========

export class AiCompanionVO {
  cardId: number = 0
  actionType: string = ''
  resultMarkdown: string = ''
  modelName: string = ''
  cacheHit: boolean = false
  contentHash: string = ''
  relatedCardIds: number[] = []
}

export class FeynmanRecordVO {
  id: number = 0
  cardId: number = 0
  userAnswer: string = ''
  score: number = 0
  accuracyScore: number = 0
  completenessScore: number = 0
  feedbackMarkdown: string = ''
  suggestedStatus: number = 0
  createTime: string = ''
}

export class AiQuotaVO {
  enabled: boolean = false
  dailyQuota: number = 0
  usedToday: number = 0
  remainingToday: number = 0
}
