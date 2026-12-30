import request from './request'
import envConfig from '@/config'
import type { AiCardDTO, AiConfigTestVO } from './ai'
import type { TutorReplyVO, TutorSessionVO } from './tutor'

// ==================== v7.0 多模型档案与高级策略（管理端） ====================

export interface AiModelProfileVO {
  profileId: number
  profileName: string
  providerCode: string
  protocol: string
  baseUrl?: string
  apiKeyMasked?: string
  apiKeyConfigured?: boolean
  modelName: string
  temperature: number
  maxTokens: number
  timeoutSeconds: number
  contextWindow: number
  supportsStream: boolean
  allowLearnerSelect: boolean
  isDefault: boolean
  priority: number
  enabled: boolean
  inputPricePer1m?: number | null
  outputPricePer1m?: number | null
  remark?: string
  createTime?: string
  updateTime?: string
}

export interface AiModelProfileDTO {
  profileName: string
  providerCode: string
  protocol?: string
  baseUrl: string
  apiKey?: string
  modelName: string
  temperature?: number
  maxTokens?: number
  timeoutSeconds?: number
  contextWindow?: number
  supportsStream?: boolean
  allowLearnerSelect?: boolean
  isDefault?: boolean
  priority?: number
  enabled?: boolean
  inputPricePer1m?: number | null
  outputPricePer1m?: number | null
  remark?: string
}

export interface SceneRouteItem {
  scene: string
  sceneLabel: string
  primaryProfileId: number | null
  fallbackProfileId: number | null
  temperature: number
  maxTokens: number
}

export interface ContextPolicy {
  windowTurns: number
  autoSummaryEnabled: boolean
  summaryTriggerTurns: number
  ragTopK: number
  injectLearnerProfile: boolean
  streamEnabled: boolean
}

export interface DiscussionRoleTemplate {
  name: string
  roleKey: string
  personaPrompt: string
  defaultProfileId?: number | null
}

export interface DiscussionScriptItem {
  code: string
  name: string
  description: string
  roles: DiscussionRoleTemplate[]
}

export interface DiscussionPolicy {
  enabled: boolean
  maxRoundsLimit: number
  defaultRounds: number
  maxSessionTokens: number
  quotaCostPerTurn: number
  scripts: DiscussionScriptItem[]
}

export interface AiAdvancedPolicyDTO {
  sceneRoutes: SceneRouteItem[]
  contextPolicy: ContextPolicy
  discussionPolicy: DiscussionPolicy
}

export interface AiModelAnalyticsVO {
  days: number
  totalRequests: number
  totalTokens: number
  fallbackCount: number
  overallSuccessRate: number
  estimatedCost: number
  byModel: Array<{
    profileId: number | null
    modelName: string
    requests: number
    successCount: number
    successRate: number
    avgLatencyMs: number
    promptTokens: number
    completionTokens: number
    totalTokens: number
    estimatedCost: number
  }>
  byScene: Array<{
    scene: string
    requests: number
    totalTokens: number
    successRate: number
    avgLatencyMs: number
  }>
}

export const listAdminAiProfiles = () => {
  return request.get<any, { data: AiModelProfileVO[] }>('/ai/config/profiles')
}

export const createAdminAiProfile = (data: AiModelProfileDTO) => {
  return request.post<any, { data: AiModelProfileVO }>('/ai/config/profiles', data)
}

export const updateAdminAiProfile = (profileId: number, data: AiModelProfileDTO) => {
  return request.put<any, { data: AiModelProfileVO }>(`/ai/config/profiles/${profileId}`, data)
}

export const deleteAdminAiProfile = (profileId: number) => {
  return request.delete<any, { data: void }>(`/ai/config/profiles/${profileId}`)
}

export const setDefaultAdminAiProfile = (profileId: number) => {
  return request.post<any, { data: AiModelProfileVO }>(`/ai/config/profiles/${profileId}/default`)
}

export const testAdminAiProfile = (profileId: number) => {
  return request.post<any, { data: AiConfigTestVO }>(`/ai/config/profiles/${profileId}/test`, {}, { timeout: 90000 })
}

export const getAdminAiPolicy = () => {
  return request.get<any, { data: AiAdvancedPolicyDTO }>('/ai/config/policy')
}

export const saveAdminAiPolicy = (data: AiAdvancedPolicyDTO) => {
  return request.put<any, { data: AiAdvancedPolicyDTO }>('/ai/config/policy', data)
}

export const resetAdminAiPolicy = () => {
  return request.post<any, { data: AiAdvancedPolicyDTO }>('/ai/config/policy/reset')
}

export const getAdminAiAnalytics = (days = 7) => {
  return request.get<any, { data: AiModelAnalyticsVO }>('/ai/usage/analytics', { params: { days } })
}

// ==================== v7.0 学习端：可用模型与协作剧本 ====================

export const listAvailableAiModels = () => {
  return request.get<any, { data: AiModelProfileVO[] }>('/ai/models/available')
}

export const listDiscussionScripts = () => {
  return request.get<any, { data: DiscussionScriptItem[] }>('/ai/discussion/scripts')
}

// ==================== v7.0 学习端：私教高级控制与 SSE 流式 ====================

export const updateTutorSessionSettings = (
  sessionId: number,
  data: { profileId?: number | null; mode?: string; title?: string }
) => {
  return request.put<any, { data: TutorSessionVO }>(`/ai/tutor/sessions/${sessionId}/settings`, data)
}

export const summarizeTutorSession = (sessionId: number) => {
  return request.post<any, { data: TutorSessionVO }>(`/ai/tutor/sessions/${sessionId}/summarize`, {}, { timeout: 120000 })
}

export const clearTutorSessionSummary = (sessionId: number) => {
  return request.delete<any, { data: TutorSessionVO }>(`/ai/tutor/sessions/${sessionId}/summary`)
}

/**
 * 基于 fetch ReadableStream 消费后端 SSE 流式接口（自动携带 JWT Authorization Header）
 */
export async function streamTutorMessage(
  sessionId: number,
  payload: { content: string; stageCode?: string; profileId?: number | null; useRag?: boolean },
  handlers: {
    onDelta: (chunk: string) => void
    onDone: (reply: TutorReplyVO) => void
    onError: (msg: string) => void
  },
  signal?: AbortSignal
): Promise<void> {
  const token = localStorage.getItem('token') || ''
  const baseUrl = (envConfig.baseURL || '/api').replace(/\/+$/, '')
  const response = await fetch(`${baseUrl}/ai/tutor/sessions/${sessionId}/stream`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream',
      ...(token ? { Authorization: `Bearer ${token}` } : {})
    },
    body: JSON.stringify(payload),
    signal
  })
  if (!response.ok || !response.body) {
    throw new Error(`流式请求失败 (${response.status})`)
  }
  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''
  let currentEvent = 'message'

  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    const lines = buffer.split(/\r?\n/)
    buffer = lines.pop() || ''
    for (const rawLine of lines) {
      const line = rawLine.trim()
      if (!line) {
        currentEvent = 'message'
        continue
      }
      if (line.startsWith('event:')) {
        currentEvent = line.slice(6).trim()
        continue
      }
      if (line.startsWith('data:')) {
        const dataStr = line.slice(5).trim()
        if (!dataStr) continue
        try {
          const parsed = JSON.parse(dataStr)
          if (currentEvent === 'delta') {
            handlers.onDelta(parsed.text || '')
          } else if (currentEvent === 'done') {
            handlers.onDone(parsed as TutorReplyVO)
          } else if (currentEvent === 'error') {
            handlers.onError(parsed.message || '流式对话异常')
          }
        } catch {
          // 忽略无法解析的片段
        }
      }
    }
  }
}

// ==================== v7.0 学习端：多 AI 自主协同圆桌 & 双模型竞技场 ====================

export interface DiscussionParticipantDTO {
  name: string
  roleKey: string
  personaPrompt: string
  profileId?: number | null
  modelLabel?: string
}

export interface DiscussionSessionVO {
  discussionId: number
  sessionType: string
  scriptCode: string
  title: string
  topic: string
  cardId: number | null
  subjectId: number | null
  participants: DiscussionParticipantDTO[]
  maxRounds: number
  currentRound: number
  nextSpeakerIndex: number
  status: string
  summaryText: string | null
  totalTokens: number
  lastActiveAt: string
  createTime: string
}

export interface DiscussionMessageVO {
  messageId: number
  discussionId: number
  roundNo: number
  speakerType: 'USER' | 'AGENT' | 'SUMMARY'
  speakerName: string
  speakerRole: string
  profileId: number | null
  modelName: string | null
  content: string
  tokenUsed: number
  latencyMs: number
  createTime: string
}

export interface DiscussionDetailVO {
  session: DiscussionSessionVO
  messages: DiscussionMessageVO[]
}

export interface DiscussionTurnResultVO {
  session: DiscussionSessionVO
  message?: DiscussionMessageVO
  fallbackUsed?: boolean
  finished: boolean
  finishReason?: string
  remainingToday: number
}

export interface DiscussionToCardsVO {
  discussionId: number
  subjectId: number | null
  savedToDraft: boolean
  cardCount: number
  cards: AiCardDTO[]
}

export interface ArenaSideResult {
  profileId: number | null
  profileName?: string
  modelName?: string
  content?: string
  totalTokens: number
  latencyMs: number
  fallbackUsed?: boolean
  success: boolean
  errorMsg?: string
}

export interface ArenaCompareVO {
  prompt: string
  left: ArenaSideResult
  right: ArenaSideResult
  remainingToday: number
}

export const listDiscussionSessions = () => {
  return request.get<any, { data: DiscussionSessionVO[] }>('/ai/discussion/sessions')
}

export const createDiscussionSession = (data: {
  topic: string
  title?: string
  scriptCode?: string
  cardId?: number | null
  subjectId?: number | null
  maxRounds?: number
  participants?: DiscussionParticipantDTO[]
}) => {
  return request.post<any, { data: DiscussionDetailVO }>('/ai/discussion/sessions', data)
}

export const getDiscussionDetail = (discussionId: number) => {
  return request.get<any, { data: DiscussionDetailVO }>(`/ai/discussion/sessions/${discussionId}`)
}

export const advanceDiscussionTurn = (discussionId: number) => {
  return request.post<any, { data: DiscussionTurnResultVO }>(
    `/ai/discussion/sessions/${discussionId}/next-turn`,
    {},
    { timeout: 120000 }
  )
}

export const interjectDiscussion = (discussionId: number, content: string, extraRounds?: number) => {
  return request.post<any, { data: DiscussionDetailVO }>(`/ai/discussion/sessions/${discussionId}/interject`, {
    content,
    extraRounds
  })
}

export const summarizeDiscussion = (discussionId: number) => {
  return request.post<any, { data: DiscussionSessionVO }>(
    `/ai/discussion/sessions/${discussionId}/summarize`,
    {},
    { timeout: 120000 }
  )
}

export const extractDiscussionCards = (
  discussionId: number,
  data?: { subjectId?: number | null; maxCards?: number; saveAsDraft?: boolean }
) => {
  return request.post<any, { data: DiscussionToCardsVO }>(
    `/ai/discussion/sessions/${discussionId}/to-cards`,
    data || {},
    { timeout: 120000 }
  )
}

export const deleteDiscussionSession = (discussionId: number) => {
  return request.delete<any, { data: void }>(`/ai/discussion/sessions/${discussionId}`)
}

export const compareArenaModels = (data: {
  prompt: string
  cardId?: number | null
  leftProfileId?: number | null
  rightProfileId?: number | null
  stageCode?: string
}) => {
  return request.post<any, { data: ArenaCompareVO }>('/ai/discussion/arena', data, { timeout: 120000 })
}
