import { HttpService } from './HttpService'
import {
  OfflineSyncPackVO,
  OfflineSyncPushDTO,
  OfflineSyncPushResultVO,
  OfflineSyncStatusVO
} from '../models/OfflineSyncModels'

/**
 * v1.8 鸿蒙 NEXT 离线增量同步服务
 */
export class OfflineSyncService {
  static async pullPack(subjectId?: number, deckId?: number, updatedAfter?: string): Promise<OfflineSyncPackVO> {
    const queryParts: string[] = []
    if (subjectId !== undefined) {
      queryParts.push(`subjectId=${subjectId}`)
    }
    if (deckId !== undefined) {
      queryParts.push(`deckId=${deckId}`)
    }
    if (updatedAfter) {
      queryParts.push(`updatedAfter=${encodeURIComponent(updatedAfter)}`)
    }
    const qs = queryParts.length > 0 ? `?${queryParts.join('&')}` : ''
    return HttpService.get<OfflineSyncPackVO>(`/learning/sync/pack${qs}`)
  }

  static async pushEvents(dto: OfflineSyncPushDTO): Promise<OfflineSyncPushResultVO> {
    return HttpService.post<OfflineSyncPushResultVO>('/learning/sync/push', dto)
  }

  static async getStatus(): Promise<OfflineSyncStatusVO> {
    return HttpService.get<OfflineSyncStatusVO>('/learning/sync/status')
  }
}
