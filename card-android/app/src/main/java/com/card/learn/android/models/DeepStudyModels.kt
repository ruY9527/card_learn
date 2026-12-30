package com.card.learn.android.models

import com.google.gson.annotations.SerializedName

/**
 * v1.6 深度备考契约：字段名与后端 VO/DTO 严格逐字一致
 * （章节树 / 挖空卡 / 收藏 / 错题本 / 卡组 / 快测）
 */

// ---------- 通用分页 ----------
data class DeepPageVO<T>(
    @SerializedName("records") val records: List<T>,
    @SerializedName("total") val total: Int,
    @SerializedName("size") val size: Int?,
    @SerializedName("current") val current: Int?,
    @SerializedName("pages") val pages: Int?
)

// ---------- Phase 1 章节目录树 ----------
data class ChapterTreeVO(
    @SerializedName("chapterId") val chapterId: Long,
    @SerializedName("subjectId") val subjectId: Long,
    @SerializedName("parentId") val parentId: Long,
    @SerializedName("chapterName") val chapterName: String,
    @SerializedName("orderNum") val orderNum: Int?,
    @SerializedName("description") val description: String?,
    @SerializedName("totalCards") val totalCards: Int,
    @SerializedName("masteredCards") val masteredCards: Int,
    @SerializedName("dueCards") val dueCards: Int,
    @SerializedName("masteryRate") val masteryRate: Double,
    @SerializedName("children") val children: List<ChapterTreeVO>
)

// ---------- Phase 2 挖空卡摘要 ----------
data class ClozeCardVO(
    @SerializedName("cardId") val cardId: Long,
    @SerializedName("cardType") val cardType: String,
    @SerializedName("clozeCount") val clozeCount: Int?,
    @SerializedName("frontContent") val frontContent: String,
    @SerializedName("backContent") val backContent: String?
)

// ---------- Phase 3 收藏夹 ----------
data class FavoriteToggleVO(
    @SerializedName("favorited") val favorited: Boolean,
    @SerializedName("totalCount") val totalCount: Int
)

data class FavoriteCheckVO(
    @SerializedName("cardId") val cardId: Long,
    @SerializedName("favorited") val favorited: Boolean
)

data class FavoriteCardVO(
    @SerializedName("cardId") val cardId: Long,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("subjectName") val subjectName: String?,
    @SerializedName("chapterId") val chapterId: Long?,
    @SerializedName("cardType") val cardType: String?,
    @SerializedName("clozeCount") val clozeCount: Int?,
    @SerializedName("frontContent") val frontContent: String,
    @SerializedName("backContent") val backContent: String?,
    @SerializedName("status") val status: Int?,
    @SerializedName("remark") val remark: String?,
    @SerializedName("favoriteTime") val favoriteTime: String?
)

// ---------- Phase 3 错题本 ----------
data class SubjectWrongCountVO(
    @SerializedName("subjectId") val subjectId: Long,
    @SerializedName("subjectName") val subjectName: String?,
    @SerializedName("count") val count: Int
)

data class WrongBookSummaryVO(
    @SerializedName("totalCount") val totalCount: Int,
    @SerializedName("todayDismissed") val todayDismissed: Int,
    @SerializedName("subjectCounts") val subjectCounts: List<SubjectWrongCountVO>
)

data class WrongCardVO(
    @SerializedName("cardId") val cardId: Long,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("subjectName") val subjectName: String?,
    @SerializedName("chapterId") val chapterId: Long?,
    @SerializedName("frontContent") val frontContent: String,
    @SerializedName("backContent") val backContent: String?,
    @SerializedName("cardType") val cardType: String?,
    @SerializedName("clozeCount") val clozeCount: Int?,
    @SerializedName("status") val status: Int?,
    @SerializedName("failStreak") val failStreak: Int?,
    @SerializedName("lastQuality") val lastQuality: Int?,
    @SerializedName("lastStudyTime") val lastStudyTime: String?
)

// ---------- Phase 3 自定义卡组 ----------
data class UserDeckVO(
    @SerializedName("deckId") val deckId: Long,
    @SerializedName("userId") val userId: Long,
    @SerializedName("deckName") val deckName: String,
    @SerializedName("description") val description: String?,
    @SerializedName("coverTheme") val coverTheme: String?,
    @SerializedName("isPublic") val isPublic: Int?,
    @SerializedName("shareCode") val shareCode: String?,
    @SerializedName("cloneCount") val cloneCount: Int?,
    @SerializedName("cardCount") val cardCount: Int?,
    @SerializedName("masteredCount") val masteredCount: Int?,
    @SerializedName("createTime") val createTime: String?
)

data class DeckCardVO(
    @SerializedName("cardId") val cardId: Long,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("subjectName") val subjectName: String?,
    @SerializedName("frontContent") val frontContent: String,
    @SerializedName("backContent") val backContent: String?,
    @SerializedName("cardType") val cardType: String?,
    @SerializedName("clozeCount") val clozeCount: Int?,
    @SerializedName("sortOrder") val sortOrder: Int?,
    @SerializedName("status") val status: Int?
)

data class DeckShareVO(
    @SerializedName("deckId") val deckId: Long,
    @SerializedName("deckName") val deckName: String,
    @SerializedName("description") val description: String?,
    @SerializedName("coverTheme") val coverTheme: String?,
    @SerializedName("cloneCount") val cloneCount: Int?,
    @SerializedName("cardCount") val cardCount: Int,
    @SerializedName("sampleCards") val sampleCards: List<DeckCardVO>
)

// ---------- Phase 4 冲刺快测 ----------
data class QuizItemVO(
    @SerializedName("seqNo") val seqNo: Int,
    @SerializedName("cardId") val cardId: Long,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("chapterId") val chapterId: Long?,
    @SerializedName("cardType") val cardType: String?,
    @SerializedName("frontContent") val frontContent: String,
    @SerializedName("backContent") val backContent: String?
)

data class QuizStartVO(
    @SerializedName("sessionId") val sessionId: Long,
    @SerializedName("mode") val mode: String,
    @SerializedName("totalCount") val totalCount: Int,
    @SerializedName("timeLimitSec") val timeLimitSec: Int?,
    @SerializedName("items") val items: List<QuizItemVO>
)

data class ChapterAccuracyVO(
    @SerializedName("chapterId") val chapterId: Long?,
    @SerializedName("chapterName") val chapterName: String?,
    @SerializedName("total") val total: Int,
    @SerializedName("correct") val correct: Int,
    @SerializedName("accuracy") val accuracy: Double
)

data class SubjectAccuracyVO(
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("subjectName") val subjectName: String?,
    @SerializedName("total") val total: Int,
    @SerializedName("correct") val correct: Int,
    @SerializedName("accuracy") val accuracy: Double
)

data class QuizSlowCardVO(
    @SerializedName("cardId") val cardId: Long,
    @SerializedName("frontContent") val frontContent: String,
    @SerializedName("timeSpentSec") val timeSpentSec: Int,
    @SerializedName("resultStatus") val resultStatus: Int?
)

data class QuizReportVO(
    @SerializedName("sessionId") val sessionId: Long,
    @SerializedName("mode") val mode: String,
    @SerializedName("totalCount") val totalCount: Int,
    @SerializedName("answeredCount") val answeredCount: Int,
    @SerializedName("correctCount") val correctCount: Int,
    @SerializedName("fuzzyCount") val fuzzyCount: Int,
    @SerializedName("wrongCount") val wrongCount: Int,
    @SerializedName("score") val score: Int,
    @SerializedName("timeLimitSec") val timeLimitSec: Int?,
    @SerializedName("timeSpentSec") val timeSpentSec: Int,
    @SerializedName("startTime") val startTime: String?,
    @SerializedName("finishTime") val finishTime: String?,
    @SerializedName("chapterAccuracy") val chapterAccuracy: List<ChapterAccuracyVO>,
    @SerializedName("subjectAccuracy") val subjectAccuracy: List<SubjectAccuracyVO>,
    @SerializedName("slowestCards") val slowestCards: List<QuizSlowCardVO>,
    @SerializedName("wrongCardIds") val wrongCardIds: List<Long>
)

data class QuizHistoryVO(
    @SerializedName("sessionId") val sessionId: Long,
    @SerializedName("mode") val mode: String,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("chapterId") val chapterId: Long?,
    @SerializedName("deckId") val deckId: Long?,
    @SerializedName("totalCount") val totalCount: Int?,
    @SerializedName("answeredCount") val answeredCount: Int?,
    @SerializedName("correctCount") val correctCount: Int?,
    @SerializedName("score") val score: Int?,
    @SerializedName("status") val status: String?,
    @SerializedName("startTime") val startTime: String?,
    @SerializedName("finishTime") val finishTime: String?
)


// ---------- v6.7 卡片扩展资料（文章/视频外链） ----------
data class CardResourceVO(
    @SerializedName("resourceId") val resourceId: Long,
    @SerializedName("cardId") val cardId: Long,
    @SerializedName("resourceType") val resourceType: String,
    @SerializedName("title") val title: String,
    @SerializedName("url") val url: String,
    @SerializedName("jumpUrl") val jumpUrl: String?,
    @SerializedName("embedUrl") val embedUrl: String?,
    @SerializedName("platform") val platform: String?,
    @SerializedName("startSeconds") val startSeconds: Int?,
    @SerializedName("extractedSummary") val extractedSummary: String?,
    @SerializedName("scope") val scope: String?,
    @SerializedName("linkStatus") val linkStatus: String?,
    @SerializedName("editable") val editable: Boolean?
)
