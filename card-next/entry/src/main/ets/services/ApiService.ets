import { HttpService } from './HttpService'
import {
  Major, Subject, Card, UserInfo, StudyStats, SprintConfig,
  LoginResponse, CaptchaResponse, EmailCodeResponse,
  Comment, Reply, Note, MyCard, SM2Progress, SM2ReviewRequest, ReviewPlanResponse,
  SimpleReviewRequest, ReviewResultVO,
  Achievement, UserLevel, ExpLog, LearningGoal, GoalProgress,
  RankItem, RankPosition, FeedbackType, Feedback, SearchResult, PageResponse,
  AiCompanionVO, FeynmanRecordVO, AiQuotaVO
} from '../models/Models'

// ======== 认证服务 ========
export class AuthApiService {
  // 后端 CaptchaController GET /captcha/generate -> Result<CaptchaVO{key,image}>
  static async generateCaptcha(): Promise<CaptchaResponse | null> {
    const res = await HttpService.get<CaptchaResponse>('/captcha/generate')
    return res.data
  }

  // 后端 SysLoginController POST /auth/login -> LoginDTO{username,password,captcha,captchaKey}
  static async login(username: string, password: string, captchaKey: string, captcha: string): Promise<LoginResponse | null> {
    const res = await HttpService.post<LoginResponse>('/auth/login', {
      username, password, captcha, captchaKey
    })
    if (res.data) {
      await HttpService.setToken(res.data.token)
    }
    return res.data
  }

  // 后端 SendEmailCodeDTO{email,type}
  static async sendEmailCode(email: string, type: string = 'register'): Promise<EmailCodeResponse | null> {
    const res = await HttpService.post<EmailCodeResponse>('/auth/email-code/send', { email, type })
    return res.data
  }

  // 后端 EmailRegisterDTO{email,code,codeKey,password}（无 nickname）
  static async emailRegister(email: string, code: string, codeKey: string, password: string): Promise<LoginResponse | null> {
    const res = await HttpService.post<LoginResponse>('/auth/email/register', {
      email, code, codeKey, password
    })
    if (res.data) {
      await HttpService.setToken(res.data.token)
    }
    return res.data
  }

  // 后端 GET /auth/activate?code=&key=
  static async activate(code: string, key: string): Promise<boolean> {
    const res = await HttpService.get<boolean>('/auth/activate', { code, key })
    return res.code === 200
  }

  // 后端 POST /auth/password/reset-code/send 收 SendEmailCodeDTO{email,type:'reset'}
  static async sendResetCode(email: string): Promise<EmailCodeResponse | null> {
    const res = await HttpService.post<EmailCodeResponse>('/auth/password/reset-code/send', { email, type: 'reset' })
    return res.data
  }

  // 后端 ResetPasswordDTO{email,code,codeKey,newPassword}
  static async resetPassword(email: string, code: string, codeKey: string, newPassword: string): Promise<boolean> {
    const res = await HttpService.post<boolean>('/auth/password/reset', {
      email, code, codeKey, newPassword
    })
    return res.code === 200
  }

  // 后端 DeleteAccountDTO{password}
  static async deleteAccount(password: string): Promise<boolean> {
    const res = await HttpService.post<boolean>('/auth/account/delete', { password })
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
  // 后端 GET /miniprogram/majors -> List<MiniMajorDTO{majorId,majorName,description}>
  static async getMajors(): Promise<Major[]> {
    const res = await HttpService.get<Major[]>('/miniprogram/majors')
    return res.data || []
  }

  // 后端 GET /miniprogram/subjects?majorId= -> List<SubjectVO>
  static async getSubjects(majorId?: number): Promise<Subject[]> {
    const params: Record<string, number> = {}
    if (majorId) {
      params.majorId = majorId
    }
    const res = await HttpService.get<Subject[]>('/miniprogram/subjects', params)
    return res.data || []
  }

  // 后端 GET /miniprogram/cards 收 MiniCardQueryDTO{subjectId,frontContent,userId,status,pageNum,pageSize,startDate,endDate}
  // 响应 PageResultVO<MiniCardDTO>{records,total,current,size}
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

  // 后端 GET /miniprogram/cards/{id}
  static async getCardDetail(cardId: number): Promise<Card | null> {
    const res = await HttpService.get<Card>(`/miniprogram/cards/${cardId}`)
    return res.data
  }

  // 后端 POST /miniprogram/progress 收 MiniProgressDTO{cardId,userId,status,source}
  static async updateProgress(cardId: number, status: number, userId?: number, source: string = 'mini'): Promise<boolean> {
    const body: Record<string, string | number> = { cardId, status, source }
    if (userId !== undefined) body.userId = userId
    const res = await HttpService.post<boolean>('/miniprogram/progress', body)
    return res.code === 200
  }

  // 后端 GET /miniprogram/subjects/{subjectId}/stats
  static async getSubjectStats(subjectId: number): Promise<Record<string, number> | null> {
    const res = await HttpService.get<Record<string, number>>(`/miniprogram/subjects/${subjectId}/stats`)
    return res.data
  }

  // 后端 GET /miniprogram/stats?userId= -> UserStatsVO{learned,mastered,review}
  static async getStudyStats(userId?: number): Promise<StudyStats | null> {
    const params: Record<string, number> = {}
    if (userId !== undefined) params.userId = userId
    const res = await HttpService.get<StudyStats>('/miniprogram/stats', params)
    return res.data
  }

  // 后端 GET /miniprogram/sprint-config -> SprintConfigDTO
  static async getSprintConfig(): Promise<SprintConfig | null> {
    const res = await HttpService.get<SprintConfig>('/miniprogram/sprint-config')
    return res.data
  }

  // 后端暂无 /miniprogram/recommend 端点：复用 /miniprogram/cards 分页取前若干张
  static async getRecommendCards(subjectId?: number, size: number = 6): Promise<Card[]> {
    const params: Record<string, string | number> = { pageNum: 1, pageSize: size }
    if (subjectId) params.subjectId = subjectId
    const res = await HttpService.get<PageResponse<Card>>('/miniprogram/cards', params)
    return res.data ? res.data.records : []
  }

  // 后端 GET /dashboard/learn-trend?days=
  static async getLearnTrend(days?: number): Promise<Record<string, number>[]> {
    const params: Record<string, number> = {}
    if (days) params.days = days
    const res = await HttpService.get<Record<string, number>[]>('/dashboard/learn-trend', params)
    return res.data || []
  }
}

// ======== 学习与SM-2服务 ========
export class LearningApiService {
  // 后端 GET /learning/sm2/progress?userId=&cardId= -> SM2ProgressVO
  static async getSM2Progress(cardId: number, userId: number): Promise<SM2Progress | null> {
    const res = await HttpService.get<SM2Progress>('/learning/sm2/progress', { userId, cardId })
    return res.data
  }

  // 后端 POST /learning/review 收 SM2ReviewDTO（cardId,userId,quality,easeFactor,repetitions,interval,nextReviewTime 全必填）
  static async submitReview(payload: SM2ReviewRequest): Promise<ReviewResultVO | null> {
    const res = await HttpService.post<ReviewResultVO>('/learning/review', payload)
    return res.data
  }

  // 后端 POST /learning/review/simple 收 SimpleReviewDTO{cardId,userId,status,source}
  static async submitSimpleReview(payload: SimpleReviewRequest): Promise<ReviewResultVO | null> {
    const res = await HttpService.post<ReviewResultVO>('/learning/review/simple', payload)
    return res.data
  }

  // 后端 GET /learning/plan?userId= -> List<ReviewPlanVO>
  static async getReviewPlan(userId: number): Promise<ReviewPlanResponse | null> {
    const res = await HttpService.get<ReviewPlanResponse>('/learning/plan', { userId })
    return res.data
  }

  // 后端 GET /learning/subject-progress?userId=
  static async getSubjectProgress(userId: number): Promise<Record<string, number>[]> {
    const res = await HttpService.get<Record<string, number>[]>('/learning/subject-progress', { userId })
    return res.data || []
  }

  // 后端 GET /learning/stats?userId= -> UserStreakVO
  static async getLearningStats(userId: number): Promise<StudyStats | null> {
    const res = await HttpService.get<StudyStats>('/learning/stats', { userId })
    return res.data
  }

  // 后端 GET /miniprogram/study-history/card/{cardId}?userId=
  static async getStudyHistory(cardId: number, userId?: number): Promise<Record<string, string | number>[]> {
    const params: Record<string, number> = {}
    if (userId !== undefined) params.userId = userId
    const res = await HttpService.get<Record<string, string | number>[]>(`/miniprogram/study-history/card/${cardId}`, params)
    return res.data || []
  }

  // 后端 POST /learning/device/register 收 DeviceRegisterDTO{userId,deviceToken,deviceType}
  static async registerDevice(userId: number, deviceToken: string, deviceType: string = 'harmony'): Promise<boolean> {
    const res = await HttpService.post<boolean>('/learning/device/register', { userId, deviceToken, deviceType })
    return res.code === 200
  }
}

// ======== 报告服务 ========
export class ReportApiService {
  // 后端 GET /learning/report/current?type=&userId=
  static async getCurrentReport(userId: number, type: string = 'weekly'): Promise<ReportDetail | null> {
    const res = await HttpService.get<ReportDetail>('/learning/report/current', { type, userId })
    return res.data
  }

  // 后端 GET /learning/report/history?type=&page=&size=&userId= -> PageResultVO
  static async getHistoryReports(userId: number, page: number = 1, size: number = 4): Promise<PageResponse<ReportDetail>> {
    const res = await HttpService.get<PageResponse<ReportDetail>>('/learning/report/history', { page, size, userId })
    return res.data || new PageResponse<ReportDetail>()
  }

  // 后端 GET /learning/report/{id}?userId=
  static async getReportDetail(reportId: number, userId: number): Promise<ReportDetail | null> {
    const res = await HttpService.get<ReportDetail>(`/learning/report/${reportId}`, { userId })
    return res.data
  }

  // 后端 GET /learning/weak-points?page=&size=&userId= -> PageResultVO
  static async getWeakPoints(userId: number, page: number = 1, size: number = 20): Promise<PageResponse<WeakPoint>> {
    const res = await HttpService.get<PageResponse<WeakPoint>>('/learning/weak-points', { page, size, userId })
    return res.data || new PageResponse<WeakPoint>()
  }

  // 后端 POST /learning/weak-points/{cardId}/review?userId=
  static async reviewWeakPoint(cardId: number, userId: number): Promise<boolean> {
    const res = await HttpService.post<boolean>(`/learning/weak-points/${cardId}/review`, {}, { userId })
    return res.code === 200
  }
}

// ======== 评论服务 ========
export class CommentApiService {
  // 后端 POST /miniprogram/comment/submit 收 CommentSubmitDTO{cardId,content,rating,commentType,isNote}
  // userId 由服务端安全上下文决定，不作为 body 传入
  static async submitComment(cardId: number, content: string, rating?: number, isNote?: number): Promise<boolean> {
    const body: Record<string, string | number> = { cardId, content }
    if (rating !== undefined) body.rating = rating
    if (isNote !== undefined) body.isNote = isNote
    const res = await HttpService.post<boolean>('/miniprogram/comment/submit', body)
    return res.code === 200
  }

  // 后端 GET /miniprogram/comment/list/{cardId}?pageNum=&pageSize=&userId= -> Page<CommentVO>
  static async getComments(cardId: number, userId?: number, pageNum: number = 1, pageSize: number = 10): Promise<PageResponse<Comment>> {
    const params: Record<string, string | number> = { pageNum, pageSize }
    if (userId !== undefined) params.userId = userId
    const res = await HttpService.get<PageResponse<Comment>>(`/miniprogram/comment/list/${cardId}`, params)
    return res.data || new PageResponse<Comment>()
  }

  // 后端 GET /miniprogram/comment/stats/{cardId}
  static async getCommentStats(cardId: number): Promise<Record<string, number> | null> {
    const res = await HttpService.get<Record<string, number>>(`/miniprogram/comment/stats/${cardId}`)
    return res.data
  }

  // 后端 POST /miniprogram/like/comment/{commentId}?userId=&likeType= （likeType 1=喜欢 2=不喜欢，Query 参数）
  static async likeComment(commentId: number, likeType: number, userId?: number): Promise<boolean> {
    const params: Record<string, number> = { likeType }
    if (userId !== undefined) params.userId = userId
    const res = await HttpService.post<boolean>(`/miniprogram/like/comment/${commentId}`, undefined, params)
    return res.code === 200
  }

  // 后端暂无 /miniprogram/reply/list 与 /miniprogram/reply/{commentId} 端点（回复作为 commentVO.children 返回）
  static async getReplies(commentId: number, pageNum: number = 1, pageSize: number = 10): Promise<PageResponse<Reply>> {
    return new PageResponse<Reply>()
  }

  // 后端暂无独立提交回复端点，保留占位以兼容旧调用
  static async submitReply(commentId: number, content: string): Promise<boolean> {
    return false
  }

  // 后端 POST /miniprogram/like/reply/{replyId}?userId=&likeType=
  static async likeReply(replyId: number, likeType: number, userId?: number): Promise<boolean> {
    const params: Record<string, number> = { likeType }
    if (userId !== undefined) params.userId = userId
    const res = await HttpService.post<boolean>(`/miniprogram/like/reply/${replyId}`, undefined, params)
    return res.code === 200
  }
}

// ======== 笔记服务 ========
export class NoteApiService {
  // 后端 GET /miniprogram/note/my 收 NoteQueryDTO{userId,subjectId,keyword,pageNum,pageSize}
  static async getMyNotes(userId: number, subjectId?: number, keyword?: string, pageNum: number = 1, pageSize: number = 10): Promise<PageResponse<Note>> {
    const params: Record<string, string | number> = { pageNum, pageSize, userId }
    if (subjectId) params.subjectId = subjectId
    if (keyword) params.keyword = keyword
    const res = await HttpService.get<PageResponse<Note>>('/miniprogram/note/my', params)
    return res.data || new PageResponse<Note>()
  }

  // 后端 PUT /miniprogram/note/{noteId}?userId= 收 {content,rating}
  static async updateNote(noteId: number, content: string, userId: number, rating?: number): Promise<boolean> {
    const body: Record<string, string | number> = { content }
    if (rating !== undefined) body.rating = rating
    const res = await HttpService.put<boolean>(`/miniprogram/note/${noteId}`, body, { userId })
    return res.code === 200
  }

  // 后端 DELETE /miniprogram/note/{noteId}?userId=
  static async deleteNote(noteId: number, userId: number): Promise<boolean> {
    const res = await HttpService.delete<boolean>(`/miniprogram/note/${noteId}`, { userId })
    return res.code === 200
  }

  // 后端 GET /miniprogram/note/export?userId=
  static async exportNotes(userId: number, subjectId?: number): Promise<string | null> {
    const params: Record<string, number> = { userId }
    if (subjectId) params.subjectId = subjectId
    const res = await HttpService.get<string>('/miniprogram/note/export', params)
    return res.data
  }
}

// ======== 反馈服务 ========
export class FeedbackApiService {
  // 后端 POST /miniprogram/feedback 收 BizFeedback{type,content,...}
  // type 与后端 BizFeedback.type 对齐：SUGGESTION/ERROR/FUNCTION/OTHER
  static async submitFeedback(type: FeedbackType, content: string, rating?: number, cardId?: number): Promise<boolean> {
    const body: Record<string, string | number> = { type, content }
    if (rating !== undefined) body.rating = rating
    if (cardId !== undefined) body.cardId = cardId
    const res = await HttpService.post<boolean>('/miniprogram/feedback', body)
    return res.code === 200
  }

  // 后端 GET /miniprogram/feedback/list 收 UserFeedbackQueryDTO{userId,pageNum,pageSize} -> Page<BizFeedback>
  static async getFeedbackList(userId: number, pageNum: number = 1, pageSize: number = 10): Promise<PageResponse<Feedback>> {
    const res = await HttpService.get<PageResponse<Feedback>>('/miniprogram/feedback/list', { userId, pageNum, pageSize })
    return res.data || new PageResponse<Feedback>()
  }

  // 后端 GET /miniprogram/feedback/{id}
  static async getFeedbackDetail(id: number): Promise<Feedback | null> {
    const res = await HttpService.get<Feedback>(`/miniprogram/feedback/${id}`)
    return res.data
  }
}

// ======== 激励系统 - 成就 ========
export class AchievementApiService {
  // 后端 GET /incentive/achievement/list?userId=&category=
  static async getAchievements(userId: number, category?: string): Promise<Achievement[]> {
    const params: Record<string, string | number> = { userId }
    if (category) params.category = category
    const res = await HttpService.get<Achievement[]>('/incentive/achievement/list', params)
    return res.data || []
  }

  // 后端 GET /incentive/achievement/user?userId= -> AchievementListVO
  static async getUserAchievements(userId: number): Promise<{ unlockedCount: number, totalCount: number, achievements: Achievement[] } | null> {
    const res = await HttpService.get<{ unlockedCount: number, totalCount: number, achievements: Achievement[] }>('/incentive/achievement/user', { userId })
    return res.data
  }

  // 后端 GET /incentive/achievement/check?userId=&actionType=&sourceId=
  static async checkAchievement(userId: number, actionType: string, sourceId?: number): Promise<boolean> {
    const params: Record<string, string | number> = { userId, actionType }
    if (sourceId) params.sourceId = sourceId
    const res = await HttpService.get<boolean>('/incentive/achievement/check', params)
    return res.code === 200
  }
}

// ======== 激励系统 - 等级 ========
export class LevelApiService {
  // 后端 GET /incentive/level/info?userId=
  static async getUserLevel(userId: number): Promise<UserLevel | null> {
    const res = await HttpService.get<UserLevel>('/incentive/level/info', { userId })
    return res.data
  }

  // 后端 GET /incentive/level/exp-log?userId=&sourceType=&pageNum=&pageSize=
  static async getExpLog(userId: number, sourceType?: string, pageNum: number = 1, pageSize: number = 20): Promise<PageResponse<ExpLog>> {
    const params: Record<string, string | number> = { userId, pageNum, pageSize }
    if (sourceType) params.sourceType = sourceType
    const res = await HttpService.get<PageResponse<ExpLog>>('/incentive/level/exp-log', params)
    return res.data || new PageResponse<ExpLog>()
  }
}

// ======== 激励系统 - 目标 ========
export class GoalApiService {
  // 后端 GET /incentive/goal/current?userId= -> LearningGoalVO
  static async getCurrentGoal(userId: number): Promise<LearningGoal | null> {
    const res = await HttpService.get<LearningGoal>('/incentive/goal/current', { userId })
    return res.data
  }

  // 后端 POST /incentive/goal/set?userId= 收 GoalSetDTO
  static async setGoal(userId: number, goal: LearningGoal): Promise<LearningGoal | null> {
    const res = await HttpService.post<LearningGoal>('/incentive/goal/set', goal, { userId })
    return res.data
  }

  // 后端 GET /incentive/goal/progress?userId= -> GoalProgressVO
  static async getGoalProgress(userId: number): Promise<GoalProgress | null> {
    const res = await HttpService.get<GoalProgress>('/incentive/goal/progress', { userId })
    return res.data
  }

  // 后端 GET /incentive/goal/week?userId= -> List<GoalProgressVO>
  static async getWeekGoal(userId: number): Promise<GoalProgress[]> {
    const res = await HttpService.get<GoalProgress[]>('/incentive/goal/week', { userId })
    return res.data || []
  }
}

// ======== 激励系统 - 排行榜 ========
export class RankApiService {
  // 后端 GET /incentive/rank/total?pageNum=&pageSize=
  static async getTotalRank(pageNum: number = 1, pageSize: number = 20): Promise<PageResponse<RankItem>> {
    const res = await HttpService.get<PageResponse<RankItem>>('/incentive/rank/total', { pageNum, pageSize })
    return res.data || new PageResponse<RankItem>()
  }

  // 后端 GET /incentive/rank/week?pageNum=&pageSize=
  static async getWeekRank(pageNum: number = 1, pageSize: number = 20): Promise<PageResponse<RankItem>> {
    const res = await HttpService.get<PageResponse<RankItem>>('/incentive/rank/week', { pageNum, pageSize })
    return res.data || new PageResponse<RankItem>()
  }

  // 后端 GET /incentive/rank/streak?pageNum=&pageSize=
  static async getStreakRank(pageNum: number = 1, pageSize: number = 20): Promise<PageResponse<RankItem>> {
    const res = await HttpService.get<PageResponse<RankItem>>('/incentive/rank/streak', { pageNum, pageSize })
    return res.data || new PageResponse<RankItem>()
  }

  // 后端 GET /incentive/rank/user/{userId}
  static async getUserRank(userId: number): Promise<RankItem | null> {
    const res = await HttpService.get<RankItem>(`/incentive/rank/user/${userId}`)
    return res.data
  }
}

// ======== AI 伴学（v1.5） ========
export class AiCompanionApiService {
  // 后端 GET /ai/companion/quota
  static async getQuota(): Promise<AiQuotaVO | null> {
    const res = await HttpService.get<AiQuotaVO>('/ai/companion/quota')
    return res.data
  }

  // 后端 POST /ai/companion/explain
  static async explain(cardId: number, forceRefresh: boolean = false): Promise<AiCompanionVO | null> {
    const res = await HttpService.post<AiCompanionVO>('/ai/companion/explain', { cardId, forceRefresh })
    return res.data
  }

  // 后端 POST /ai/companion/compare
  static async compare(cardId: number): Promise<AiCompanionVO | null> {
    const res = await HttpService.post<AiCompanionVO>('/ai/companion/compare', { cardId })
    return res.data
  }

  // 后端 POST /ai/companion/feynman
  static async feynman(cardId: number, userAnswer: string): Promise<FeynmanRecordVO | null> {
    const res = await HttpService.post<FeynmanRecordVO>('/ai/companion/feynman', { cardId, userAnswer })
    return res.data
  }

  // 后端 GET /ai/companion/feynman/history?cardId=&limit=
  static async feynmanHistory(cardId: number, limit: number = 10): Promise<FeynmanRecordVO[]> {
    const res = await HttpService.get<FeynmanRecordVO[]>('/ai/companion/feynman/history', { cardId, limit })
    return res.data || []
  }
}

// 保留 SearchResult 引用，避免未使用导入告警（搜索结果由本地卡片列表过滤得到）
export type { SearchResult }
