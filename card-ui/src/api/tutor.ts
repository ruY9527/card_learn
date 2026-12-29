import request from './request'
import type { AiCompanionVO } from './ai'

export interface TutorSessionVO {
  sessionId: number
  cardId: number | null
  subjectId: number | null
  title: string
  mode: string
  messageCount: number
  lastActiveAt: string
  createTime: string
}

export interface TutorMessageVO {
  messageId: number
  sessionId: number
  role: 'user' | 'assistant'
  content: string
  ragSources: AiCompanionVO['ragSources']
  modelName: string | null
  tokenUsed: number
  createTime: string
}

export interface TutorReplyVO {
  sessionId: number
  userMessage: TutorMessageVO
  assistantMessage: TutorMessageVO
  degraded: boolean
  degradeReason: string
  remainingToday: number
  messageCount: number
}

export const listTutorSessions = () => {
  return request.get<any, { data: TutorSessionVO[] }>('/ai/tutor/sessions')
}

export const createTutorSession = (data: {
  cardId?: number | null
  subjectId?: number | null
  title?: string
  mode?: string
}) => {
  return request.post<any, { data: TutorSessionVO }>('/ai/tutor/sessions', data)
}

export const listTutorMessages = (sessionId: number) => {
  return request.get<any, { data: TutorMessageVO[] }>(`/ai/tutor/sessions/${sessionId}/messages`)
}

export const sendTutorMessage = (sessionId: number, content: string, stageCode?: string) => {
  return request.post<any, { data: TutorReplyVO }>(
    `/ai/tutor/sessions/${sessionId}/messages`,
    stageCode ? { content, stageCode } : { content },
    { timeout: 120000 }
  )
}

export const deleteTutorSession = (sessionId: number) => {
  return request.delete<any, { data: void }>(`/ai/tutor/sessions/${sessionId}`)
}
