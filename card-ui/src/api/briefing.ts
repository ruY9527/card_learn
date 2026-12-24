import request from './request'

// ==================== v3.3 每日备考晨报与多维动态筛卡（字段名逐字对齐后端 VO） ====================

export interface DailyBriefingVO {
  date: string
  hasActiveRoadmap: boolean
  roadmapTitle: string
  daysToExam: number
  todayDueReviewCount: number
  todayNewCardCount: number
  recentWrongCount: number
  currentStreak: number
  advice: string
  highRiskCards: Array<{
    cardId: number
    subjectId: number
    frontContent: string
    riskScore: number
    riskLevel: string
    failStreak: number
  }>
}

export interface SmartFilterCardVO {
  cardId: number
  subjectId: number
  chapterId?: number
  cardType: string
  frontContent: string
  backContent: string
  difficultyLevel: number
  status: number
  failStreak: number
  clozeCount: number
}

export interface SmartFilterParams {
  subjectId?: number
  chapterId?: number
  minDifficulty?: number
  cardType?: 'QA' | 'CLOZE'
  statusFilter?: 'unlearned' | 'weak' | 'fuzzy' | 'all'
  limit?: number
}

export const getTodayBriefing = () =>
  request.get<any, { data: DailyBriefingVO }>('/learning/briefing/today')

export const smartFilterCards = (params: SmartFilterParams) =>
  request.get<any, { data: SmartFilterCardVO[] }>('/learning/cards/smart-filter', { params })
