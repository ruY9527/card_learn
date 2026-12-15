package com.card.learn.android.models

import com.google.gson.annotations.SerializedName

// API Response wrapper
data class APIResponse<T>(
    val code: Int,
    val message: String?,
    val data: T?
)

// Page Response
data class PageResponse<T>(
    val records: List<T>,
    val total: Int,
    val size: Int,
    val current: Int,
    val pages: Int?
)

// Major
data class Major(
    @SerializedName("majorId") val majorId: Int,
    @SerializedName("majorName") val majorName: String,
    @SerializedName("description") val description: String?
)

// Subject
data class Subject(
    @SerializedName("subjectId") val subjectId: Int,
    @SerializedName("subjectName") val subjectName: String,
    @SerializedName("majorId") val majorId: Int?
)

// Card
data class Card(
    @SerializedName("cardId") val cardId: Int,
    @SerializedName("subjectId") val subjectId: Int,
    @SerializedName("subjectName") val subjectName: String?,
    @SerializedName("frontContent") val frontContent: String,
    @SerializedName("backContent") val backContent: String,
    @SerializedName("difficultyLevel") val difficultyLevel: Int?,
    @SerializedName("tags") val tags: List<String>?,
    @SerializedName("status") val status: Int?,
    @SerializedName("updateTime") val updateTime: String?,
    @SerializedName("lastStudyTime") val lastStudyTime: String?
)

// User Info
data class UserInfo(
    @SerializedName("userId") val userId: Int,
    @SerializedName("nickname") val nickname: String,
    @SerializedName("avatar") val avatar: String?,
    @SerializedName("username") val username: String?,
    @SerializedName("email") val email: String?
)

// Study Stats
data class StudyStats(
    @SerializedName("learned") var learned: Int = 0,
    @SerializedName("mastered") var mastered: Int = 0,
    @SerializedName("review") var review: Int = 0
)

// Sprint Config
data class SprintConfig(
    @SerializedName("enabled") val enabled: Boolean,
    @SerializedName("examName") val examName: String?,
    @SerializedName("examDate") val examDate: String?,
    @SerializedName("daysRemaining") val daysRemaining: Int?,
    @SerializedName("isExpired") val isExpired: Boolean?
)

// Subject Stats
data class SubjectStats(
    @SerializedName("learned") val learned: Int?,
    @SerializedName("mastered") val mastered: Int?,
    @SerializedName("review") val review: Int?,
    @SerializedName("unlearned") val unlearned: Int?,
    @SerializedName("total") val total: Int?
)

// Login Response
data class LoginResponse(
    @SerializedName("token") val token: String,
    @SerializedName("user") val user: UserInfo
)

// Captcha Response
data class CaptchaResponse(
    @SerializedName("key") val key: String,
    @SerializedName("image") val image: String
)

// Email Code Response
data class EmailCodeResponse(
    @SerializedName("codeKey") val codeKey: String
)

// Email Register Response
data class EmailRegisterResponse(
    @SerializedName("username") val username: String?,
    @SerializedName("token") val token: String?,
    @SerializedName("user") val user: UserInfo?
) {
    val isAutoLogin: Boolean get() = token != null && user != null
}

// Progress Update
data class ProgressUpdate(
    @SerializedName("cardId") val cardId: Int,
    @SerializedName("userId") val appUserId: Int?,
    @SerializedName("status") val status: Int
)

// Feedback
data class Feedback(
    @SerializedName("id") val id: Int,
    @SerializedName("userId") val userId: Int?,
    @SerializedName("cardId") val cardId: Int?,
    @SerializedName("majorId") val majorId: Int?,
    @SerializedName("subjectId") val subjectId: Int?,
    @SerializedName("type") val type: String,
    @SerializedName("rating") val rating: Int?,
    @SerializedName("content") val content: String,
    @SerializedName("contact") val contact: String?,
    @SerializedName("images") val images: String?,
    @SerializedName("status") val status: String?,
    @SerializedName("adminReply") val adminReply: String?,
    @SerializedName("createTime") val createTime: String?
)

enum class FeedbackType(val value: String, val label: String) {
    SUGGESTION("SUGGESTION", "建议"),
    ERROR("ERROR", "纠错"),
    FUNCTION("FUNCTION", "功能问题"),
    OTHER("OTHER", "其他")
}

// Comment
data class Comment(
    @SerializedName("commentId") val commentId: Int,
    @SerializedName("cardId") val cardId: Int,
    @SerializedName("userId") val userId: Int,
    @SerializedName("userNickname") val userNickname: String?,
    @SerializedName("content") val content: String,
    @SerializedName("rating") val rating: Int?,
    @SerializedName("commentType") val commentType: String,
    @SerializedName("commentTypeText") val commentTypeText: String?,
    @SerializedName("status") val status: String?,
    @SerializedName("adminReply") val adminReply: String?,
    @SerializedName("isNote") val isNote: Int?,
    @SerializedName("likeCount") val likeCount: Int?,
    @SerializedName("dislikeCount") val dislikeCount: Int?,
    @SerializedName("replyCount") val replyCount: Int?,
    @SerializedName("likeStatus") val likeStatus: Int?,
    @SerializedName("createTime") val createTime: String?
)

// Reply
data class Reply(
    @SerializedName("replyId") val replyId: Int,
    @SerializedName("commentId") val commentId: Int,
    @SerializedName("userId") val userId: Int,
    @SerializedName("userNickname") val userNickname: String?,
    @SerializedName("content") val content: String,
    @SerializedName("likeCount") val likeCount: Int?,
    @SerializedName("dislikeCount") val dislikeCount: Int?,
    @SerializedName("likeStatus") val likeStatus: Int?,
    @SerializedName("parentReplyId") val parentReplyId: Int?,
    @SerializedName("children") val children: List<Reply>?,
    @SerializedName("hasMoreChildren") val hasMoreChildren: Boolean?,
    @SerializedName("createTime") val createTime: String?
)

// Comment Stats
data class CommentStats(
    @SerializedName("totalComments") val totalComments: Int?,
    @SerializedName("qualityCount") val qualityCount: Int?,
    @SerializedName("poorCount") val poorCount: Int?,
    @SerializedName("avgRating") val avgRating: Double?
)

// Note
data class Note(
    @SerializedName("commentId") val commentId: Int,
    @SerializedName("cardId") val cardId: Int,
    @SerializedName("cardFrontContent") val cardFrontContent: String?,
    @SerializedName("subjectName") val subjectName: String?,
    @SerializedName("userId") val userId: Int,
    @SerializedName("userNickname") val userNickname: String?,
    @SerializedName("content") val content: String,
    @SerializedName("rating") val rating: Int?,
    @SerializedName("likeCount") val likeCount: Int?,
    @SerializedName("replyCount") val replyCount: Int?,
    @SerializedName("createTime") val createTime: String?,
    @SerializedName("updateTime") val updateTime: String?
)

// My Card (draft)
data class MyCard(
    @SerializedName("draftId") val draftId: Int,
    @SerializedName("subjectId") val subjectId: Int,
    @SerializedName("subjectName") val subjectName: String?,
    @SerializedName("frontContent") val frontContent: String,
    @SerializedName("backContent") val backContent: String,
    @SerializedName("difficultyLevel") val difficultyLevel: Int?,
    @SerializedName("auditStatus") val auditStatus: String,
    @SerializedName("auditRemark") val auditRemark: String?,
    @SerializedName("createTime") val createTime: String?,
    @SerializedName("updateTime") val updateTime: String?
) {
    val statusLabel: String
        get() = when (auditStatus) {
            "0" -> "待审批"
            "1" -> "已通过"
            "2" -> "已拒绝"
            else -> "未知"
        }
}

// My Card Stats
data class MyCardStats(
    @SerializedName("pending") val pending: Int?,
    @SerializedName("passed") val passed: Int?,
    @SerializedName("rejected") val rejected: Int?,
    @SerializedName("total") val total: Int?
)

// SM-2 Progress
data class SM2Progress(
    @SerializedName("cardId") val cardId: Int,
    @SerializedName("easeFactor") val easeFactor: Double?,
    @SerializedName("repetitions") val repetitions: Int?,
    @SerializedName("interval") val interval: Int?,
    @SerializedName("nextReviewTime") val nextReviewTime: String?
)

// Review Plan Response
data class ReviewPlanResponse(
    @SerializedName("cardId") val cardId: Int,
    @SerializedName("scheduledDate") val scheduledDate: String,
    @SerializedName("frontContent") val frontContent: String,
    @SerializedName("backContent") val backContent: String?,
    @SerializedName("subjectName") val subjectName: String?,
    @SerializedName("difficultyLevel") val difficultyLevel: Int?,
    @SerializedName("studyCount") val studyCount: Int?
)

// Simple Review Request
data class SimpleReviewRequest(
    @SerializedName("cardId") val cardId: Int,
    @SerializedName("userId") val userId: Int,
    @SerializedName("status") val status: Int,
    @SerializedName("source") val source: String
)

// Review Result
data class ReviewResultVO(
    @SerializedName("cardId") val cardId: Int,
    @SerializedName("status") val status: Int,
    @SerializedName("easeFactor") val easeFactor: Double,
    @SerializedName("repetitions") val repetitions: Int,
    @SerializedName("intervalDays") val intervalDays: Int,
    @SerializedName("nextReviewTime") val nextReviewTime: String?
)

// Card Study History
data class CardStudyHistoryResponse(
    @SerializedName("cardId") val cardId: Int,
    @SerializedName("frontContent") val frontContent: String?,
    @SerializedName("records") val records: List<StudyHistoryRecordItem>?,
    @SerializedName("total") val total: Int?
)

data class StudyHistoryRecordItem(
    @SerializedName("id") val id: Int,
    @SerializedName("userId") val userId: Int?,
    @SerializedName("nickname") val nickname: String?,
    @SerializedName("cardId") val cardId: Int?,
    @SerializedName("status") val status: Int?,
    @SerializedName("createTime") val createTime: String?
) {
    val statusText: String
        get() = when (status) {
            0 -> "未学"
            1 -> "模糊"
            2 -> "掌握"
            else -> "未知"
        }
}

// Subject Progress
data class SubjectProgressResponse(
    @SerializedName("subjectId") val subjectId: Int,
    @SerializedName("subjectName") val subjectName: String,
    @SerializedName("majorId") val majorId: Int?,
    @SerializedName("majorName") val majorName: String?,
    @SerializedName("totalCards") val totalCards: Int,
    @SerializedName("masteredCount") val masteredCount: Int,
    @SerializedName("learnedCount") val learnedCount: Int,
    @SerializedName("masteryRate") val masteryRate: Double
)

// Daily Learn Trend
data class DailyLearnTrend(
    @SerializedName("date") val date: String,
    @SerializedName("count") val count: Int
)

// Learning Stats
data class LearningStatsResponse(
    @SerializedName("currentStreak") val currentStreak: Int,
    @SerializedName("longestStreak") val longestStreak: Int,
    @SerializedName("totalStudyDays") val totalStudyDays: Int,
    @SerializedName("masteredToday") val masteredToday: Int,
    @SerializedName("learnedToday") val learnedToday: Int
)

// Achievement
data class Achievement(
    @SerializedName("achievementId") val achievementId: Int,
    @SerializedName("code") val code: String,
    @SerializedName("name") val name: String,
    @SerializedName("description") val description: String?,
    @SerializedName("icon") val icon: String?,
    @SerializedName("tier") val tier: Int,
    @SerializedName("category") val category: String,
    @SerializedName("conditionValue") val conditionValue: Int?,
    @SerializedName("expReward") val expReward: Int?,
    @SerializedName("unlocked") val unlocked: Boolean?,
    @SerializedName("achievedAt") val achievedAt: String?
) {
    val tierName: String
        get() = when (tier) {
            1 -> "铜牌"
            2 -> "银牌"
            3 -> "金牌"
            4 -> "钻石"
            else -> "普通"
        }
}

data class AchievementListResponse(
    @SerializedName("unlockedCount") val unlockedCount: Int,
    @SerializedName("totalCount") val totalCount: Int,
    @SerializedName("achievements") val achievements: List<Achievement>
)

data class AchievementCheckResponse(
    @SerializedName("newAchievements") val newAchievements: List<Achievement>,
    @SerializedName("totalExp") val totalExp: Int,
    @SerializedName("level") val level: Int,
    @SerializedName("leveledUp") val leveledUp: Boolean
)

// User Level
data class UserLevel(
    @SerializedName("level") val level: Int,
    @SerializedName("levelName") val levelName: String,
    @SerializedName("currentExp") val currentExp: Int,
    @SerializedName("totalExp") val totalExp: Int,
    @SerializedName("nextLevelExp") val nextLevelExp: Int,
    @SerializedName("progressPercent") val progressPercent: Double,
    @SerializedName("expToNextLevel") val expToNextLevel: Int
)

// Exp Log
data class ExpLog(
    @SerializedName("id") val id: Int,
    @SerializedName("expChange") val expChange: Int,
    @SerializedName("sourceType") val sourceType: String,
    @SerializedName("sourceId") val sourceId: String?,
    @SerializedName("description") val description: String?,
    @SerializedName("createTime") val createTime: String
)

// Learning Goal
data class LearningGoal(
    @SerializedName("dailyLearnTarget") val dailyLearnTarget: Int,
    @SerializedName("dailyMasterTarget") val dailyMasterTarget: Int,
    @SerializedName("enabled") val enabled: Boolean,
    @SerializedName("reminderHour") val reminderHour: Int?,
    @SerializedName("reminderMinute") val reminderMinute: Int?
)

// Goal Progress
data class GoalProgress(
    @SerializedName("date") val date: String,
    @SerializedName("learnProgress") val learnProgress: Int,
    @SerializedName("learnTarget") val learnTarget: Int,
    @SerializedName("learnCompleted") val learnCompleted: Boolean,
    @SerializedName("learnPercent") val learnPercent: Double,
    @SerializedName("masterProgress") val masterProgress: Int,
    @SerializedName("masterTarget") val masterTarget: Int,
    @SerializedName("masterCompleted") val masterCompleted: Boolean,
    @SerializedName("masterPercent") val masterPercent: Double
)

// Week Goal Record
data class WeekGoalRecord(
    @SerializedName("date") val date: String,
    @SerializedName("learnProgress") val learnProgress: Int?,
    @SerializedName("learnTarget") val learnTarget: Int?,
    @SerializedName("learnCompleted") val learnCompleted: Boolean?,
    @SerializedName("masterProgress") val masterProgress: Int?,
    @SerializedName("masterTarget") val masterTarget: Int?,
    @SerializedName("masterCompleted") val masterCompleted: Boolean?
)

// Goal Set Request
data class GoalSetRequest(
    @SerializedName("dailyLearnTarget") val dailyLearnTarget: Int?,
    @SerializedName("dailyMasterTarget") val dailyMasterTarget: Int?,
    @SerializedName("enabled") val enabled: Boolean?,
    @SerializedName("reminderHour") val reminderHour: Int?,
    @SerializedName("reminderMinute") val reminderMinute: Int?
)

// Rank Item
data class RankItem(
    @SerializedName("rank") val rank: Int,
    @SerializedName("userId") val userId: Int,
    @SerializedName("nickname") val nickname: String,
    @SerializedName("avatar") val avatar: String?,
    @SerializedName("level") val level: Int,
    @SerializedName("levelName") val levelName: String?,
    @SerializedName("totalExp") val totalExp: Int?,
    @SerializedName("weekLearnCount") val weekLearnCount: Int?,
    @SerializedName("currentStreak") val currentStreak: Int?
)

// Rank Position
data class RankPosition(
    @SerializedName("userId") val userId: Int,
    @SerializedName("rank") val rank: Int?,
    @SerializedName("totalExp") val totalExp: Int?,
    @SerializedName("weekRank") val weekRank: Int?,
    @SerializedName("weekLearnCount") val weekLearnCount: Int?,
    @SerializedName("streakRank") val streakRank: Int?,
    @SerializedName("currentStreak") val currentStreak: Int?
)

// Report models
data class ReportDetail(
    @SerializedName("reportId") val reportId: Int?,
    @SerializedName("reportType") val reportType: String,
    @SerializedName("periodStart") val periodStart: String,
    @SerializedName("periodEnd") val periodEnd: String,
    @SerializedName("overview") val overview: ReportOverview,
    @SerializedName("masteryTrend") val masteryTrend: MasteryTrend?,
    @SerializedName("subjectAnalysis") val subjectAnalysis: List<SubjectAnalysis>?,
    @SerializedName("learningHabits") val learningHabits: LearningHabits?,
    @SerializedName("weakPoints") val weakPoints: List<WeakPoint>?,
    @SerializedName("suggestions") val suggestions: List<Suggestion>?
)

data class ReportOverview(
    @SerializedName("totalCards") val totalCards: Int,
    @SerializedName("newMastered") val newMastered: Int,
    @SerializedName("forgotten") val forgotten: Int,
    @SerializedName("streakDays") val streakDays: Int,
    @SerializedName("studyDuration") val studyDuration: Int?,
    @SerializedName("comparison") val comparison: Comparison?
)

data class Comparison(
    @SerializedName("totalCardsChange") val totalCardsChange: String?,
    @SerializedName("newMasteredChange") val newMasteredChange: String?,
    @SerializedName("forgottenChange") val forgottenChange: String?
)

data class MasteryTrend(
    @SerializedName("startRate") val startRate: Int,
    @SerializedName("endRate") val endRate: Int,
    @SerializedName("changeRate") val changeRate: Int,
    @SerializedName("trendData") val trendData: List<TrendPoint>?
)

data class TrendPoint(
    @SerializedName("date") val date: String,
    @SerializedName("rate") val rate: Int
)

data class SubjectAnalysis(
    @SerializedName("subjectId") val subjectId: Int,
    @SerializedName("subjectName") val subjectName: String,
    @SerializedName("totalCards") val totalCards: Int,
    @SerializedName("mastered") val mastered: Int,
    @SerializedName("weakPoints") val weakPoints: Int,
    @SerializedName("masteryRate") val masteryRate: Int
)

data class LearningHabits(
    @SerializedName("morning") val morning: Int,
    @SerializedName("afternoon") val afternoon: Int,
    @SerializedName("evening") val evening: Int,
    @SerializedName("peakHour") val peakHour: String,
    @SerializedName("mostActiveDay") val mostActiveDay: String,
    @SerializedName("avgDailyDuration") val avgDailyDuration: Int,
    @SerializedName("studyFrequency") val studyFrequency: Int
)

data class WeakPoint(
    @SerializedName("cardId") val cardId: Int,
    @SerializedName("subjectName") val subjectName: String?,
    @SerializedName("frontContent") val frontContent: String?,
    @SerializedName("errorCount") val errorCount: Int,
    @SerializedName("lastErrorTime") val lastErrorTime: String?
)

data class Suggestion(
    @SerializedName("type") val type: String,
    @SerializedName("priority") val priority: String,
    @SerializedName("content") val content: String
)

data class ReportListItem(
    @SerializedName("reportId") val reportId: Int,
    @SerializedName("reportType") val reportType: String,
    @SerializedName("periodStart") val periodStart: String,
    @SerializedName("periodEnd") val periodEnd: String,
    @SerializedName("overview") val overview: ReportOverview?
)

data class ReportHistoryResponse(
    @SerializedName("records") val records: List<ReportListItem>,
    @SerializedName("total") val total: Int,
    @SerializedName("pages") val pages: Int
)

data class WeakPointResponse(
    @SerializedName("records") val records: List<WeakPoint>,
    @SerializedName("total") val total: Int
)

// MARK: - AI 伴学（v1.5，字段名与后端 /ai/companion/* 严格一致）

data class AiCompanionVO(
    @SerializedName("cardId") val cardId: Int,
    @SerializedName("actionType") val actionType: String,
    @SerializedName("resultMarkdown") val resultMarkdown: String,
    @SerializedName("modelName") val modelName: String?,
    @SerializedName("cacheHit") val cacheHit: Boolean?,
    @SerializedName("contentHash") val contentHash: String?,
    @SerializedName("relatedCardIds") val relatedCardIds: List<Int>?
)

data class FeynmanRecordVO(
    @SerializedName("id") val id: Int?,
    @SerializedName("cardId") val cardId: Int,
    @SerializedName("userAnswer") val userAnswer: String,
    @SerializedName("score") val score: Int,
    @SerializedName("accuracyScore") val accuracyScore: Int?,
    @SerializedName("completenessScore") val completenessScore: Int?,
    @SerializedName("feedbackMarkdown") val feedbackMarkdown: String,
    @SerializedName("suggestedStatus") val suggestedStatus: Int?,
    @SerializedName("createTime") val createTime: String?
)

data class AiQuotaVO(
    @SerializedName("enabled") val enabled: Boolean,
    @SerializedName("dailyQuota") val dailyQuota: Int,
    @SerializedName("usedToday") val usedToday: Int,
    @SerializedName("remainingToday") val remainingToday: Int
)
