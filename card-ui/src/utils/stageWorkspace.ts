/**
 * v6.2 Web 全学段工作台纯逻辑工具（无副作用，便于 node --test 单测）。
 */

export const STAGE_STORAGE_KEY = 'card_learn_active_stage'
export const LAST_STUDY_STORAGE_KEY = 'card_learn_last_study_session'

export interface StageGoalTemplate {
  stageCode: string
  dailyNewCards: number
  dailyReviewLimit: number
  focusMinutes: number
  tip: string
}

export interface LastStudySession {
  subjectId?: number
  subjectName?: string
  deckId?: number
  deckName?: string
  route: string
  updatedAt: number
}

const GOAL_TEMPLATES: Record<string, StageGoalTemplate> = {
  MIDDLE: { stageCode: 'MIDDLE', dailyNewCards: 15, dailyReviewLimit: 60, focusMinutes: 25, tip: '每天 1 个番茄钟，稳固基础概念' },
  HIGH: { stageCode: 'HIGH', dailyNewCards: 25, dailyReviewLimit: 100, focusMinutes: 40, tip: '公式与易错模型双轨并进' },
  COLLEGE: { stageCode: 'COLLEGE', dailyNewCards: 20, dailyReviewLimit: 80, focusMinutes: 30, tip: '兼顾平时积累与期末/考级冲刺' },
  POSTGRAD: { stageCode: 'POSTGRAD', dailyNewCards: 40, dailyReviewLimit: 160, focusMinutes: 50, tip: '高频主干滚动复习，严防遗忘堆积' },
  CERT: { stageCode: 'CERT', dailyNewCards: 20, dailyReviewLimit: 90, focusMinutes: 30, tip: '紧扣考纲阈值与条款关键词' },
  GENERAL: { stageCode: 'GENERAL', dailyNewCards: 10, dailyReviewLimit: 50, focusMinutes: 20, tip: '低门槛长期坚持，打造第二大脑' }
}

export function getStageGoalTemplate(stageCode?: string | null): StageGoalTemplate {
  const code = (stageCode || '').trim().toUpperCase()
  return GOAL_TEMPLATES[code] || GOAL_TEMPLATES.POSTGRAD
}

export function parseLastStudySession(raw: string | null | undefined): LastStudySession | null {
  if (!raw) return null
  try {
    const parsed = JSON.parse(raw)
    if (!parsed || typeof parsed !== 'object' || typeof parsed.route !== 'string' || !parsed.route.startsWith('/')) {
      return null
    }
    return {
      subjectId: typeof parsed.subjectId === 'number' ? parsed.subjectId : undefined,
      subjectName: typeof parsed.subjectName === 'string' ? parsed.subjectName : undefined,
      deckId: typeof parsed.deckId === 'number' ? parsed.deckId : undefined,
      deckName: typeof parsed.deckName === 'string' ? parsed.deckName : undefined,
      route: parsed.route,
      updatedAt: typeof parsed.updatedAt === 'number' ? parsed.updatedAt : Date.now()
    }
  } catch {
    return null
  }
}

export function formatResumeLabel(session: LastStudySession | null | undefined): string {
  if (!session) return ''
  if (session.deckName) return `卡组「${session.deckName}」`
  if (session.subjectName) return `科目「${session.subjectName}」`
  if (session.subjectId) return `科目 #${session.subjectId}`
  if (session.deckId) return `卡组 #${session.deckId}`
  return '上次学习进度'
}

export function readStoredStageCode(): string {
  try {
    return (localStorage.getItem(STAGE_STORAGE_KEY) || '').trim().toUpperCase()
  } catch {
    return ''
  }
}

export function saveStoredStageCode(stageCode: string): void {
  try {
    if (stageCode) {
      localStorage.setItem(STAGE_STORAGE_KEY, stageCode.trim().toUpperCase())
    } else {
      localStorage.removeItem(STAGE_STORAGE_KEY)
    }
  } catch {
    // 忽略无痕/禁用存储异常
  }
}

export function readLastStudySession(): LastStudySession | null {
  try {
    return parseLastStudySession(localStorage.getItem(LAST_STUDY_STORAGE_KEY))
  } catch {
    return null
  }
}

export function saveLastStudySession(session: Omit<LastStudySession, 'updatedAt'>): void {
  try {
    const payload: LastStudySession = { ...session, updatedAt: Date.now() }
    localStorage.setItem(LAST_STUDY_STORAGE_KEY, JSON.stringify(payload))
  } catch {
    // 忽略无痕/禁用存储异常
  }
}

export function clearLastStudySession(): void {
  try {
    localStorage.removeItem(LAST_STUDY_STORAGE_KEY)
  } catch {
    // 忽略无痕/禁用存储异常
  }
}
