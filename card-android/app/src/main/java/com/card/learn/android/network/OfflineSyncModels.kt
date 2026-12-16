package com.card.learn.android.network

/**
 * v1.8 离线增量同步 DTO/VO（与后端 OfflineSyncPackVO / OfflineSyncPushResultVO 逐字对齐）
 */
data class OfflineReviewEventDTO(
    val clientEventId: String,
    val cardId: Long,
    val quality: Int,
    val status: Int? = null,
    val studyDurationSec: Int? = null,
    val reviewedAt: String
)

data class OfflineSyncPushDTO(
    val deviceId: String? = null,
    val events: List<OfflineReviewEventDTO>
)

data class OfflineChapterItem(
    val chapterId: Long,
    val subjectId: Long,
    val parentId: Long,
    val chapterName: String,
    val orderNum: Int
)

data class OfflineCardItem(
    val cardId: Long,
    val subjectId: Long,
    val chapterId: Long?,
    val cardType: String,
    val frontContent: String,
    val backContent: String,
    val difficultyLevel: Int,
    val updateTime: String?
)

data class OfflineProgressItem(
    val cardId: Long,
    val status: Int?,
    val easeFactor: Double?,
    val repetitions: Int?,
    val intervalDays: Int?,
    val failStreak: Int?,
    val nextReviewTime: String?,
    val updateTime: String?
)

data class OfflineSyncPackVO(
    val serverSyncTime: String?,
    val fullSync: Boolean?,
    val chapters: List<OfflineChapterItem> = emptyList(),
    val cards: List<OfflineCardItem> = emptyList(),
    val progressList: List<OfflineProgressItem> = emptyList(),
    val deletedCardIds: List<Long> = emptyList()
)

data class OfflineSyncPushResultVO(
    val accepted: Int = 0,
    val duplicateSkipped: Int = 0,
    val failedCount: Int = 0,
    val failedEventIds: List<String> = emptyList(),
    val latestProgressList: List<OfflineProgressItem> = emptyList(),
    val serverSyncTime: String? = null
)

data class OfflineSubjectMeta(
    val subjectId: Long,
    val subjectName: String,
    val cardCount: Long
)

data class OfflineSyncStatusVO(
    val lastSyncedAt: String?,
    val totalSyncedCount: Long = 0L,
    val subjects: List<OfflineSubjectMeta> = emptyList()
)
