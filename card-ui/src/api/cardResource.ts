import request from './request'

export type ResourceType = 'ARTICLE' | 'VIDEO' | 'DOC'
export type ResourceScope = 'PUBLIC' | 'PRIVATE'
export type LinkStatus = 'OK' | 'BROKEN' | 'UNKNOWN'

export interface CardResourceDTO {
  resourceType?: ResourceType | string
  title?: string
  url: string
  platform?: string
  startSeconds?: number | null
  extractedSummary?: string
  scope?: ResourceScope | string
  sortOrder?: number
  autoFetchSummary?: boolean
}

export interface CardResourceVO {
  resourceId: number
  cardId: number
  resourceType: ResourceType | string
  title: string
  url: string
  jumpUrl: string
  embedUrl?: string | null
  platform: string
  startSeconds?: number | null
  extractedSummary?: string | null
  scope: ResourceScope | string
  createBy?: number | null
  sortOrder: number
  linkStatus: LinkStatus | string
  lastCheckedAt?: string | null
  createTime?: string | null
  editable: boolean
}

export interface UrlPreviewVO {
  url: string
  jumpUrl: string
  embedUrl?: string | null
  resourceType: ResourceType | string
  platform: string
  title: string
  startSeconds?: number | null
  extractedSummary?: string | null
  fetchStatus: string
  fetchMessage: string
}

export const getCardResources = (cardId: number) =>
  request.get<any, { data: CardResourceVO[] }>(`/card/${cardId}/resources`)

export const addCardResource = (cardId: number, data: CardResourceDTO) =>
  request.post<any, { data: CardResourceVO }>(`/card/${cardId}/resources`, data, { timeout: 20000 })

export const updateCardResource = (resourceId: number, data: CardResourceDTO) =>
  request.put<any, { data: CardResourceVO }>(`/card/resources/${resourceId}`, data)

export const deleteCardResource = (resourceId: number) =>
  request.delete<any, any>(`/card/resources/${resourceId}`)

export const previewResourceUrl = (url: string) =>
  request.post<any, { data: UrlPreviewVO }>('/card/resources/preview-url', { url }, { timeout: 20000 })

export const fetchResourceSummary = (resourceId: number) =>
  request.post<any, { data: CardResourceVO }>(`/card/resources/${resourceId}/fetch-summary`, {}, { timeout: 20000 })

export { formatResourceTimestamp, resourceTypeLabel, platformLabel } from '@/utils/cardResourceFormat'
