/**
 * v1.8 鸿蒙 NEXT 离线增量同步模型（与后端 OfflineSyncPackVO / PushResultVO 字段逐字对齐）
 */
export interface OfflineReviewEventDTO {
  clientEventId: string
  cardId: number
  quality: number
  status?: number
  studyDurationSec?: number
  reviewedAt: string
}

export interface OfflineSyncPushDTO {
  deviceId?: string
  events: OfflineReviewEventDTO[]
}

export interface OfflineChapterItem {
  chapterId: number
  subjectId: number
  parentId: number
  chapterName: string
  orderNum: number
}

export interface OfflineCardItem {
  cardId: number
  subjectId: number
  chapterId?: number
  cardType: string
  frontContent: string
  backContent: string
  difficultyLevel: number
  updateTime?: string
}

export interface OfflineProgressItem {
  cardId: number
  status?: number
  easeFactor?: number
  repetitions?: number
  intervalDays?: number
  failStreak?: number
  nextReviewTime?: string
  updateTime?: string
}

export interface OfflineSyncPackVO {
  serverSyncTime?: string
  fullSync?: boolean
  chapters: OfflineChapterItem[]
  cards: OfflineCardItem[]
  progressList: OfflineProgressItem[]
  deletedCardIds: number[]
}

export interface OfflineSyncPushResultVO {
  accepted: number
  duplicateSkipped: number
  failedCount: number
  failedEventIds: string[]
  latestProgressList: OfflineProgressItem[]
  serverSyncTime?: string
}

export interface OfflineSubjectMeta {
  subjectId: number
  subjectName: string
  cardCount: number
}

export interface OfflineSyncStatusVO {
  lastSyncedAt?: string
  totalSyncedCount: number
  subjects: OfflineSubjectMeta[]
}
