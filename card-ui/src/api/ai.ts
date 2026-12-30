import request from './request'
import type { CardResourceDTO } from './cardResource'

export interface AiConfigVO {
  enabled: boolean
  baseUrl: string
  apiKey: string
  apiKeyConfigured: boolean
  model: string
  timeoutSeconds: number
  maxTokens: number
  dailyUserQuota: number
}

export interface AiConfigUpdateDTO {
  enabled?: boolean
  baseUrl?: string
  apiKey?: string
  model?: string
  timeoutSeconds?: number
  maxTokens?: number
  dailyUserQuota?: number
}

export interface AiConfigTestVO {
  success: boolean
  latencyMs: number
  model: string
  reply: string
  message: string
}

export interface AiCardDTO {
  frontContent: string
  backContent: string
  difficultyLevel: number
  tags: string[]
  qualityScore?: number
  warnings?: string[]
  resources?: CardResourceDTO[]
}

export interface AiUrlConvertDTO {
  url: string
  title?: string
  resourceType?: string
  startSeconds?: number | null
  supplementText?: string
  maxCards?: number
  mode?: 'LLM' | 'RULE'
}

export interface AiUrlConvertVO {
  sourceResource: CardResourceDTO
  fetchStatus: string
  fetchMessage: string
  cards: AiCardDTO[]
}

export interface AiCardOptimizeDTO {
  cardId?: number
  frontContent?: string
  backContent?: string
  resourceIds?: number[]
  extraUrls?: string[]
  focusHint?: string
}

export interface AiCardOptimizeVO {
  cardId?: number
  originalFrontContent: string
  originalBackContent: string
  optimizedFrontContent: string
  optimizedBackContent: string
  optimizationNotes: string[]
  suggestedTags: string[]
  suggestedSubCards: AiCardDTO[]
  usedResources: CardResourceDTO[]
  modelName?: string
  degraded?: boolean
  degradeReason?: string
}

export interface AiConvertV2DTO {
  subjectId: number
  content: string
  maxCards?: number
  mode?: 'LLM' | 'RULE'
}

export interface AiUsageSummaryVO {
  requestCount: number
  cacheHits: number
  promptTokens: number
  completionTokens: number
  totalTokens: number
}

export interface AiUsageDailyVO extends AiUsageSummaryVO {
  date: string
}

export interface AiUsageStatsVO {
  todayTokens: number
  todayRequests: number
  todayCacheHits: number
  last7DayTokens: number
  last7DayRequests: number
  last7DayCacheHits: number
  today: AiUsageSummaryVO
  last7Days: AiUsageSummaryVO
  daily: AiUsageDailyVO[]
}

// ==================== 管理员：AI 配置 ====================

export const getAiConfig = () => {
  return request.get<any, { data: AiConfigVO }>('/ai/config')
}

export const updateAiConfig = (data: AiConfigUpdateDTO) => {
  return request.put<any, { data: AiConfigVO }>('/ai/config', data)
}

export const testAiConnection = () => {
  return request.post<any, { data: AiConfigTestVO }>('/ai/config/test', {}, { timeout: 90000 })
}

// ==================== 管理员：智能制卡 ====================

export const convertTextV2 = (data: AiConvertV2DTO) => {
  return request.post<any, { data: AiCardDTO[] }>('/ai/convert/v2', data, { timeout: 180000 })
}

export const convertUrlToCards = (data: AiUrlConvertDTO) => {
  return request.post<any, { data: AiUrlConvertVO }>('/ai/convert/url', data, { timeout: 180000 })
}

export const optimizeCardWithAi = (data: AiCardOptimizeDTO) => {
  return request.post<any, { data: AiCardOptimizeVO }>('/ai/optimize-card', data, { timeout: 120000 })
}

export const batchSaveAiCards = (subjectId: number, cards: AiCardDTO[], saveTarget?: string) => {
  return request.post<any, any>('/ai/batchSave', cards, {
    params: { subjectId, saveTarget },
    timeout: 60000
  })
}

export const getAiUsageStats = () => {
  return request.get<any, { data: AiUsageStatsVO }>('/ai/usage/stats')
}

// ==================== 登录用户：AI 伴学助教 ====================

export interface AiCompanionVO {
  cardId: number
  actionType: string
  resultMarkdown: string
  modelName: string
  cacheHit: boolean
  contentHash: string
  relatedCardIds: number[]
  ragSources?: Array<{
    cardId: number
    frontTitle: string
    relationType: string
  }>
}

export interface AiQuotaVO {
  enabled: boolean
  dailyQuota: number
  usedToday: number
  remainingToday: number
}

export interface FeynmanRecordVO {
  id: number
  cardId: number
  userAnswer: string
  score: number
  accuracyScore: number
  completenessScore: number
  feedbackMarkdown: string
  suggestedStatus: number
  createTime: string
}

export const explainCard = (data: { cardId: number; forceRefresh?: boolean }) => {
  return request.post<any, { data: AiCompanionVO }>('/ai/companion/explain', data, { timeout: 120000 })
}

export const compareCard = (data: { cardId: number }) => {
  return request.post<any, { data: AiCompanionVO }>('/ai/companion/compare', data, { timeout: 120000 })
}

export const submitFeynman = (data: { cardId: number; userAnswer: string }) => {
  return request.post<any, { data: FeynmanRecordVO }>('/ai/companion/feynman', data, { timeout: 120000 })
}

export const getFeynmanHistory = (cardId: number, limit = 10) => {
  return request.get<any, { data: FeynmanRecordVO[] }>('/ai/companion/feynman/history', {
    params: { cardId, limit }
  })
}

export const getAiQuota = () => {
  return request.get<any, { data: AiQuotaVO }>('/ai/companion/quota')
}
