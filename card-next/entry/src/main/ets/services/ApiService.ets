import { HttpService } from './HttpService'
import {
  Major, Subject, Card, UserInfo, StudyStats, SprintConfig,
  LoginResponse, CaptchaResponse, EmailCodeResponse,
  Comment, Reply, Note, MyCard, SM2Progress, ReviewPlanResponse,
  SimpleReviewRequest, ReviewResultVO,
  Achievement, UserLevel, ExpLog, LearningGoal, GoalProgress,
  RankItem, RankPosition,
  ReportDetail, ReportOverview, MasteryTrend, SubjectAnalysis, LearningHabits, WeakPoint, Suggestion,
  Feedback, SearchResult, PageResponse
} from '../models/Models'

// ======== 认证服务 ========
export class AuthApiService {
  // 获取验证码
  static async generateCaptcha(): Promise<CaptchaResponse | null> {
    const res = await HttpService.get<CaptchaResponse>('/captcha/generate')
    return res.data
  }

  // 登录
  static async login(username: string, password: string, captchaId: string, captchaCode: string): Promise<LoginResponse | null> {
    const res = await HttpService.post<LoginResponse>('/auth/login', {
      username, password, captchaId, captchaCode
    })
    if (res.data) {
      await HttpService.setToken(res.data.token)
    }
    return res.data
  }

  // 发送邮箱验证码
  static async sendEmailCode(email: string): Promise<EmailCodeResponse | null> {
    const res = await HttpService.post<EmailCodeResponse>('/auth/email-code/send', { email })
    return res.data
  }

  // 邮箱注册
  static async emailRegister(email: string, code: string, password: string, nickname: string): Promise<LoginResponse | null> {
    const res = await HttpService.post<LoginResponse>('/auth/email/register', {
      email, code, password, nickname
    })
    if (res.data) {
      await HttpService.setToken(res.data.token)
    }
    return res.data
  }

  // 激活账户
  static async activate(code: string, key: string): Promise<boolean> {
    const res = await HttpService.get<boolean>('/auth/activate', { code, key })
    return res.code === 200
  }

  // 发送重置密码验证码
  static async sendResetCode(email: string): Promise<EmailCodeResponse | null> {
    const res = await HttpService.post<EmailCodeResponse>('/auth/password/reset-code/send', { email })
    return res.data
  }

  // 重置密码
  static async resetPassword(email: string, code: string, newPassword: string): Promise<boolean> {
    const res = await HttpService.post<boolean>('/auth/password/reset', {
      email, code, newPassword
    })
    return res.code === 200
  }

  // 注销账户
  static async deleteAccount(): Promise<boolean> {
    const res = await HttpService.post<boolean>('/auth/account/delete')
    if (res.code === 200) {
      await HttpService.clearToken()
    }
    return res.code === 200
  }

  // 退出登录
  static async logout(): Promise<void> {
    await HttpService.clearToken()
  }
}

// ======== 卡片内容服务 ========
export class CardApiService {
  // 获取专业列表
  static async getMajors(): Promise<Major[]> {
    const res = await HttpService.get<Major[]>('/miniprogram/majors')
    return res.data || []
  }

  // 获取科目列表
  static async getSubjects(majorId?: number): Promise<Subject[]> {
    const params: Record<string, number> = {}
    if (majorId) {
      params.majorId = majorId
    }
    const res = await HttpService.get<Subject[]>('/miniprogram/subjects', params)
    return res.data || []
  }

  // 获取卡片列表（分页）
  static async getCards(
    subjectId?: number,
    frontContent?: string,
    userId?: number,
    status?: number,
    pageNum: number = 1,
    pageSize: number = 10
  ): Promise<PageResponse<Card>> {
    const params: Record<string, string | number> = { pageNum, pageSize }
    if (subjectId) params.subjectId = subjectId
    if (frontContent) params.frontContent = frontContent
    if (userId) params.userId = userId
    if (status !== undefined) params.status = status
    const res = await HttpService.get<PageResponse<Card>>('/miniprogram/cards', params)
    return res.data || new PageResponse<Card>()
  }

  // 获取单个卡片详情
  static async getCardDetail(cardId: number): Promise<Card | null> {
    const res = await HttpService.get<Card>(`/miniprogram/cards/${cardId}`)
    return res.data
  }

  // 更新学习进度
  static async updateProgress(cardId: number, status: number): Promise<boolean> {
    const res = await HttpService.post<boolean>('/miniprogram/progress', { cardId, status })
    return res.code === 200
  }

  // 获取科目统计
  static async getSubjectStats(subjectId: number): Promise<Record<string, number> | null> {
    const res = await HttpService.get<Record<string, number>>(`/miniprogram/subjects/${subjectId}/stats`)
    return res.data
  }

  // 获取整体学习统计
  static async getStudyStats(): Promise<StudyStats | null> {
    const res = await HttpService.get<StudyStats>('/miniprogram/stats')
    return res.data
  }

  // 获取冲刺配置
  static async getSprintConfig(): Promise<SprintConfig | null> {
    const res = await HttpService.get<SprintConfig>('/miniprogram/sprint-config')
    return res.data
  }

  // 获取推荐卡片
  static async getRecommendCards(majorId?: number): Promise<Card[]> {
    const params: Record<string, number> = {}
    if (majorId) params.majorId = majorId
    const res = await HttpService.get<Card[]>('/miniprogram/recommend', params)
    return res.data || []
  }

  // 获取学习趋势
  static async getLearnTrend(days?: number): Promise<Record<string, number>[]> {
    const params: Record<string, number> = {}
    if (days) params.days = days
    const res = await HttpService.get<Record<string, number>[]>('/dashboard/learn-trend', params)
    return res.data || []
  }
}

// ======== 学习与SM-2服务 ========
export class LearningApiService {
  // 获取SM-2进度
  static async getSM2Progress(cardId: number): Promise<SM2Progress | null> {
    const res = await HttpService.get<SM2Progress>('/learning/sm2/progress', { cardId })
    return res.data
  }

  // 提交完整复习
  static async submitReview(cardId: number, quality: number): Promise<ReviewResultVO | null> {
    const res = await HttpService.post<ReviewResultVO>('/learning/review', { cardId, quality })
    return res.data
  }

  // 提交简化复习
  static async submitSimpleReview(request: SimpleReviewRequest): Promise<boolean> {
    const res = await HttpService.post<boolean>('/learning/review/simple', request)
    return res.code === 200
  }

  // 获取复习计划
  static async getReviewPlan(): Promise<ReviewPlanResponse | null> {
    const res = await HttpService.get<ReviewPlanResponse>('/learning/plan')
    return res.data
  }

  // 获取科目进度
  static async getSubjectProgress(): Promise<Record<string, number>[]> {
    const res = await HttpService.get<Record<string, number>[]>('/learning/subject-progress')
    return res.data || []
  }

  // 获取学习统计
  static async getLearningStats(): Promise<StudyStats | null> {
    const res = await HttpService.get<StudyStats>('/learning/stats')
    return res.data
  }

  // 获取卡片学习历史
  static async getStudyHistory(cardId: number): Promise<Record<string, string | number>[]> {
    const res = await HttpService.get<Record<string, string | number>[]>(`/miniprogram/study-history/card/${cardId}`)
    return res.data || []
  }

  // 注册设备推送
  static async registerDevice(deviceToken: string): Promise<boolean> {
    const res = await HttpService.post<boolean>('/learning/device/register', { deviceToken })
    return res.code === 200
  }
}

// ======== 报告服务 ========
export class ReportApiService {
  // 获取当前报告
  static async getCurrentReport(type: string = 'weekly'): Promise<ReportDetail | null> {
    const res = await HttpService.get<ReportDetail>('/learning/report/current', { type })
    return res.data
  }

  // 获取历史报告
  static async getHistoryReports(pageNum: number = 1, pageSize: number = 10): Promise<PageResponse<ReportDetail>> {
    const res = await HttpService.get<PageResponse<ReportDetail>>('/learning/report/history', { pageNum, pageSize })
    return res.data || new PageResponse<ReportDetail>()
  }

  // 获取报告详情
  static async getReportDetail(reportId: number): Promise<ReportDetail | null> {
    const res = await HttpService.get<ReportDetail>(`/learning/report/${reportId}`)
    return res.data
  }

  // 获取薄弱点
  static async getWeakPoints(pageNum: number = 1, pageSize: number = 10): Promise<PageResponse<WeakPoint>> {
    const res = await HttpService.get<PageResponse<WeakPoint>>('/learning/weak-points', { pageNum, pageSize })
    return res.data || new PageResponse<WeakPoint>()
  }

  // 标记薄弱点已复习
  static async reviewWeakPoint(cardId: number): Promise<boolean> {
    const res = await HttpService.post<boolean>(`/learning/weak-points/${cardId}/review`)
    return res.code === 200
  }
}

// ======== 评论服务 ========
export class CommentApiService {
  // 提交评论
  static async submitComment(cardId: number, userId: number, content: string): Promise<boolean> {
    const res = await HttpService.post<boolean>('/miniprogram/comment/submit', { cardId, userId, content })
    return res.code === 200
  }

  // 获取评论列表
  static async getComments(cardId: number, pageNum: number = 1, pageSize: number = 10): Promise<PageResponse<Comment>> {
    const res = await HttpService.get<PageResponse<Comment>>(`/miniprogram/comment/list/${cardId}`, { pageNum, pageSize })
    return res.data || new PageResponse<Comment>()
  }

  // 获取评论统计
  static async getCommentStats(cardId: number): Promise<Record<string, number> | null> {
    const res = await HttpService.get<Record<string, number>>(`/miniprogram/comment/stats/${cardId}`)
    return res.data
  }

  // 点赞评论
  static async likeComment(commentId: number, userId: number): Promise<boolean> {
    const res = await HttpService.post<boolean>(`/miniprogram/like/comment/${commentId}`, { userId, likeType: 'comment' })
    return res.code === 200
  }

  // 获取回复列表
  static async getReplies(commentId: number, pageNum: number = 1, pageSize: number = 10): Promise<PageResponse<Reply>> {
    const res = await HttpService.get<PageResponse<Reply>>(`/miniprogram/reply/list/${commentId}`, { pageNum, pageSize })
    return res.data || new PageResponse<Reply>()
  }

  // 提交回复
  static async submitReply(commentId: number, userId: number, content: string, replyToNickname?: string): Promise<boolean> {
    const body: Record<string, string | number> = { userId, content }
    if (replyToNickname) body.replyToNickname = replyToNickname
    const res = await HttpService.post<boolean>(`/miniprogram/reply/${commentId}`, body)
    return res.code === 200
  }

  // 点赞回复
  static async likeReply(replyId: number, userId: number): Promise<boolean> {
    const res = await HttpService.post<boolean>(`/miniprogram/like/reply/${replyId}`, { userId, likeType: 'reply' })
    return res.code === 200
  }
}

// ======== 笔记服务 ========
export class NoteApiService {
  // 获取我的笔记
  static async getMyNotes(subjectId?: number, keyword?: string, pageNum: number = 1, pageSize: number = 10): Promise<PageResponse<Note>> {
    const params: Record<string, string | number> = { pageNum, pageSize }
    if (subjectId) params.subjectId = subjectId
    if (keyword) params.keyword = keyword
    const res = await HttpService.get<PageResponse<Note>>('/miniprogram/note/my', params)
    return res.data || new PageResponse<Note>()
  }

  // 编辑笔记
  static async updateNote(noteId: number, userId: number, content: string): Promise<boolean> {
    const res = await HttpService.put<boolean>(`/miniprogram/note/${noteId}`, { userId, content })
    return res.code === 200
  }

  // 删除笔记
  static async deleteNote(noteId: number, userId: number): Promise<boolean> {
    const res = await HttpService.delete<boolean>(`/miniprogram/note/${noteId}?userId=${userId}`)
    return res.code === 200
  }

  // 导出笔记
  static async exportNotes(subjectId?: number): Promise<string | null> {
    const params: Record<string, number> = {}
    if (subjectId) params.subjectId = subjectId
    const res = await HttpService.get<string>('/miniprogram/note/export', params)
    return res.data
  }
}

// ======== 反馈服务 ========
export class FeedbackApiService {
  // 提交反馈
  static async submitFeedback(type: string, title: string, content: string): Promise<boolean> {
    const res = await HttpService.post<boolean>('/miniprogram/feedback', { type, title, content })
    return res.code === 200
  }

  // 获取反馈列表
  static async getFeedbackList(pageNum: number = 1, pageSize: number = 10): Promise<PageResponse<Feedback>> {
    const res = await HttpService.get<PageResponse<Feedback>>('/miniprogram/feedback/list', { pageNum, pageSize })
    return res.data || new PageResponse<Feedback>()
  }
}

// ======== 激励系统 - 成就 ========
export class AchievementApiService {
  // 获取所有成就
  static async getAchievements(category?: string): Promise<Achievement[]> {
    const params: Record<string, string> = {}
    if (category) params.category = category
    const res = await HttpService.get<Achievement[]>('/incentive/achievement/list', params)
    return res.data || []
  }

  // 获取用户成就
  static async getUserAchievements(): Promise<Achievement[]> {
    const res = await HttpService.get<Achievement[]>('/incentive/achievement/user')
    return res.data || []
  }

  // 检查成就解锁
  static async checkAchievement(userId: number, actionType: string, sourceId?: number): Promise<boolean> {
    const params: Record<string, string | number> = { userId, actionType }
    if (sourceId) params.sourceId = sourceId
    const res = await HttpService.get<boolean>('/incentive/achievement/check', params)
    return res.code === 200
  }
}

// ======== 激励系统 - 等级 ========
export class LevelApiService {
  // 获取用户等级
  static async getUserLevel(): Promise<UserLevel | null> {
    const res = await HttpService.get<UserLevel>('/incentive/level/info')
    return res.data
  }

  // 获取经验日志
  static async getExpLog(sourceType?: string, pageNum: number = 1, pageSize: number = 10): Promise<PageResponse<ExpLog>> {
    const params: Record<string, string | number> = { pageNum, pageSize }
    if (sourceType) params.sourceType = sourceType
    const res = await HttpService.get<PageResponse<ExpLog>>('/incentive/level/exp-log', params)
    return res.data || new PageResponse<ExpLog>()
  }
}

// ======== 激励系统 - 目标 ========
export class GoalApiService {
  // 获取当前目标
  static async getCurrentGoal(): Promise<LearningGoal | null> {
    const res = await HttpService.get<LearningGoal>('/incentive/goal/current')
    return res.data
  }

  // 设置目标
  static async setGoal(title: string, targetCards: number, deadline: string): Promise<boolean> {
    const res = await HttpService.post<boolean>('/incentive/goal/set', { title, targetCards, deadline })
    return res.code === 200
  }

  // 获取目标进度
  static async getGoalProgress(): Promise<GoalProgress | null> {
    const res = await HttpService.get<GoalProgress>('/incentive/goal/progress')
    return res.data
  }

  // 获取本周目标
  static async getWeekGoal(): Promise<Record<string, boolean> | null> {
    const res = await HttpService.get<Record<string, boolean>>('/incentive/goal/week')
    return res.data
  }
}

// ======== 激励系统 - 排行榜 ========
export class RankApiService {
  // 总排行榜
  static async getTotalRank(pageNum: number = 1, pageSize: number = 20): Promise<PageResponse<RankItem>> {
    const res = await HttpService.get<PageResponse<RankItem>>('/incentive/rank/total', { pageNum, pageSize })
    return res.data || new PageResponse<RankItem>()
  }

  // 周排行榜
  static async getWeekRank(pageNum: number = 1, pageSize: number = 20): Promise<PageResponse<RankItem>> {
    const res = await HttpService.get<PageResponse<RankItem>>('/incentive/rank/week', { pageNum, pageSize })
    return res.data || new PageResponse<RankItem>()
  }

  // 连续学习排行榜
  static async getStreakRank(pageNum: number = 1, pageSize: number = 20): Promise<PageResponse<RankItem>> {
    const res = await HttpService.get<PageResponse<RankItem>>('/incentive/rank/streak', { pageNum, pageSize })
    return res.data || new PageResponse<RankItem>()
  }

  // 用户排名
  static async getUserRank(userId: number): Promise<RankPosition | null> {
    const res = await HttpService.get<RankPosition>(`/incentive/rank/user/${userId}`)
    return res.data
  }
}
