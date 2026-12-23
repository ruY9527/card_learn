import request from './request'

export interface FocusStartDTO {
  subjectId?: number
  chapterId?: number
  groupId?: number
  mode?: 'POMODORO' | 'CUSTOM'
  plannedMinutes?: number
}

export interface FocusFinishResultVO {
  sessionId: number
  status: string
  actualMinutes: number
  completedCards: number
  expAwarded: number
  todayAwardedCount: number
}

export interface FocusSummaryVO {
  totalSessions: number
  completedSessions: number
  totalMinutes: number
  todayMinutes: number
  todayAwardedCount: number
  awardedExpToday: number
  dailyAwardLimit: number
  avgMinutes: number
}

export interface ReadinessResultVO {
  totalScore: number
  fsrsScore: number
  roadmapScore: number
  examScore: number
  focusScore: number
  level: string
  priorityDimension: string
  prioritySuggestion: string
  suggestions: string[]
}

export interface MilestoneCardVO {
  range: string
  studyDays: number
  maxStreak: number
  masteredCount: number
  totalFocusHours: number
  peakHour: string
  subjectTitle: string
  beatPercentile: number
  generatedAt: string
}

export const startFocusSession = (data: FocusStartDTO = {}) => {
  return request.post<any, { data: { sessionId: number; plannedMinutes: number; status: string; startedAt: string } }>(
    '/learning/focus/start', data
  )
}

export const finishFocusSession = (sessionId: number, data: { actualMinutes: number; completedCards?: number; aborted?: boolean }) => {
  return request.post<any, { data: FocusFinishResultVO }>(`/learning/focus/${sessionId}/finish`, data)
}

export const getFocusSummary = () => {
  return request.get<any, { data: FocusSummaryVO }>('/learning/focus/summary')
}

export const getReadiness = () => {
  return request.get<any, { data: ReadinessResultVO }>('/learning/readiness')
}

export const getMilestoneCard = (range: '30d' | '100d' | 'year' = '30d') => {
  return request.get<any, { data: MilestoneCardVO }>('/learning/report/milestone-card', { params: { range } })
}
