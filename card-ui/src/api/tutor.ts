import request from './request'
import type { AiCompanionVO } from './ai'

export interface TutorSessionVO {
  sessionId: number
  cardId: number | null
  subjectId: number | null
  title: string
  mode: string
  profileId?: number | null
  summaryText?: string | null
  summaryUntilMsgId?: number | null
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
  profileId?: number | null
  modelName?: string | null
  fallbackUsed?: boolean
  summaryText?: string | null
}

export const listTutorSessions = () => {
  return request.get<any, { data: TutorSessionVO[] }>('/ai/tutor/sessions')
}

export const createTutorSession = (data: {
  cardId?: number | null
  subjectId?: number | null
  title?: string
  mode?: string
  profileId?: number | null
}) => {
  return request.post<any, { data: TutorSessionVO }>('/ai/tutor/sessions', data)
}

export const listTutorMessages = (sessionId: number) => {
  return request.get<any, { data: TutorMessageVO[] }>(`/ai/tutor/sessions/${sessionId}/messages`)
}

export const sendTutorMessage = (
  sessionId: number,
  content: string,
  stageCode?: string,
  profileId?: number | null,
  useRag?: boolean
) => {
  const payload: Record<string, any> = { content }
  if (stageCode) payload.stageCode = stageCode
  if (profileId) payload.profileId = profileId
  if (typeof useRag === 'boolean') payload.useRag = useRag
  return request.post<any, { data: TutorReplyVO }>(`/ai/tutor/sessions/${sessionId}/messages`, payload, {
    timeout: 120000
  })
}

export const deleteTutorSession = (sessionId: number) => {
  return request.delete<any, { data: void }>(`/ai/tutor/sessions/${sessionId}`)
}
