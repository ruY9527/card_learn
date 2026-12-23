import request from './request'
import type { AiCardDTO } from './ai'

export interface MemoryRestoreStatsVO {
  dryRun: boolean
  schemaVersion: string
  progressCount: number
  favoriteCount: number
  deckCount: number
  progressCreated: number
  progressUpdated: number
  favoriteCreated: number
  deckCreated: number
  deckUpdated: number
}

export interface OcrDraftDTO {
  subjectId: number
  imageBase64?: string
  rawText?: string
  maxCards?: number
  mode?: 'LLM' | 'RULE'
}

export interface OcrDraftVO {
  drafts: AiCardDTO[]
  extractedText?: string
  mode?: string
  notice?: string
  needsText: boolean
}

/** 导出当前用户完整记忆资产 JSON（不含密码/Token） */
export const exportMemoryBackup = () => {
  return request.get<any, { data: string }>('/learning/backup/export', { timeout: 60000 })
}

/** 预演统计或单事务幂等恢复 */
export const restoreMemoryBackup = (archive: string, dryRun: boolean) => {
  return request.post<any, { data: MemoryRestoreStatsVO }>('/learning/backup/restore', { archive, dryRun }, { timeout: 120000 })
}

/** 拍题/文本快速制卡草稿预览 */
export const extractOcrDrafts = (data: OcrDraftDTO) => {
  return request.post<any, { data: OcrDraftVO }>('/ai/ocr/extract-to-drafts', data, { timeout: 180000 })
}
