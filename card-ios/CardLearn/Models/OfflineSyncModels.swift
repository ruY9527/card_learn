import Foundation

/// v1.8 离线增量同步模型（与后端 OfflineSyncPackVO / OfflineSyncPushResultVO 逐字对齐）
struct OfflineReviewEventDTO: Codable {
    let clientEventId: String
    let cardId: Int64
    let quality: Int
    let status: Int?
    let studyDurationSec: Int?
    let reviewedAt: String
}

struct OfflineSyncPushDTO: Codable {
    let deviceId: String?
    let events: [OfflineReviewEventDTO]
}

struct OfflineChapterItem: Codable {
    let chapterId: Int64
    let subjectId: Int64
    let parentId: Int64
    let chapterName: String
    let orderNum: Int
}

struct OfflineCardItem: Codable {
    let cardId: Int64
    let subjectId: Int64
    let chapterId: Int64?
    let cardType: String
    let frontContent: String
    let backContent: String
    let difficultyLevel: Int
    let updateTime: String?
}

struct OfflineProgressItem: Codable {
    let cardId: Int64
    let status: Int?
    let easeFactor: Double?
    let repetitions: Int?
    let intervalDays: Int?
    let failStreak: Int?
    let nextReviewTime: String?
    let updateTime: String?
}

struct OfflineSyncPackVO: Codable {
    let serverSyncTime: String?
    let fullSync: Bool?
    let chapters: [OfflineChapterItem]
    let cards: [OfflineCardItem]
    let progressList: [OfflineProgressItem]
    let deletedCardIds: [Int64]
}

struct OfflineSyncPushResultVO: Codable {
    let accepted: Int
    let duplicateSkipped: Int
    let failedCount: Int
    let failedEventIds: [String]
    let latestProgressList: [OfflineProgressItem]
    let serverSyncTime: String?
}

struct OfflineSubjectMeta: Codable {
    let subjectId: Int64
    let subjectName: String
    let cardCount: Int64
}

struct OfflineSyncStatusVO: Codable {
    let lastSyncedAt: String?
    let totalSyncedCount: Int64
    let subjects: [OfflineSubjectMeta]
}
