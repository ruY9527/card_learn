package com.card.learn.android.network

import com.card.learn.android.models.APIResponse
import com.google.gson.annotations.SerializedName
import retrofit2.http.*

/**
 * v2.7 三端齐平 API Service（覆盖 v1.9 - v2.3 契约）
 * 重要：Retrofit 相对路径严禁带前导 "/"，否则与生产 baseUrl (/api/) 拼接会 404。
 * 所有 JSON 字段名与后端 VO/DTO 严格逐字一致；身份由后端 SecurityUtils 从 token 解析。
 */
interface V2ApiService {

    // ---------- v1.9 FSRS-4.5 ----------
    @GET("learning/fsrs/preview/{cardId}")
    suspend fun fsrsPreview(
        @Path("cardId") cardId: Long,
        @Header("Authorization") token: String
    ): APIResponse<V2FsrsCardPreviewVO>

    @GET("learning/fsrs/retention-forecast")
    suspend fun fsrsForecast(
        @Query("days") days: Int = 14,
        @Query("simulateRetention") simulateRetention: Double? = null,
        @Header("Authorization") token: String
    ): APIResponse<V2FsrsForecastVO>

    @POST("learning/fsrs/migrate")
    suspend fun fsrsMigrate(
        @Body body: Map<String, Any>? = null,
        @Header("Authorization") token: String
    ): APIResponse<V2FsrsMigrateResultVO>

    @GET("learning/fsrs/settings")
    suspend fun fsrsSettings(
        @Header("Authorization") token: String
    ): APIResponse<V2FsrsSettingsVO>

    @PUT("learning/fsrs/settings")
    suspend fun fsrsUpdateSettings(
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<V2FsrsSettingsVO>

    @POST("learning/fsrs/calibrate")
    suspend fun fsrsCalibrate(
        @Header("Authorization") token: String
    ): APIResponse<V2FsrsCalibrateResultVO>

    // ---------- v1.9 自适应备考路线图 ----------
    @GET("learning/roadmap/today")
    suspend fun roadmapToday(
        @Header("Authorization") token: String
    ): APIResponse<V2RoadmapTodayVO>

    @GET("learning/roadmap/active")
    suspend fun roadmapActive(
        @Header("Authorization") token: String
    ): APIResponse<V2RoadmapDetailVO>

    @POST("learning/roadmap")
    suspend fun roadmapCreate(
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<V2RoadmapDetailVO>

    @POST("learning/roadmap/replan")
    suspend fun roadmapReplan(
        @Body body: Map<String, Any>? = null,
        @Header("Authorization") token: String
    ): APIResponse<V2RoadmapDetailVO>

    @DELETE("learning/roadmap/{roadmapId}")
    suspend fun roadmapDelete(
        @Path("roadmapId") roadmapId: Long,
        @Header("Authorization") token: String
    ): APIResponse<String>

    // ---------- v2.0 真题模考 ----------
    @GET("learning/exam/papers")
    suspend fun examPapers(
        @Query("subjectId") subjectId: Long? = null,
        @Header("Authorization") token: String
    ): APIResponse<List<V2ExamPaperVO>>

    @POST("learning/exam/attempts/start")
    suspend fun examStart(
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<V2ExamStartVO>

    @POST("learning/exam/attempts/{attemptId}/save")
    suspend fun examSaveAnswer(
        @Path("attemptId") attemptId: Long,
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<String>

    @POST("learning/exam/attempts/{attemptId}/submit")
    suspend fun examSubmit(
        @Path("attemptId") attemptId: Long,
        @Header("Authorization") token: String
    ): APIResponse<V2ExamReportVO>

    @POST("learning/exam/attempts/{attemptId}/to-cards")
    suspend fun examConvertWrongToCards(
        @Path("attemptId") attemptId: Long,
        @Body body: Map<String, Any>? = null,
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    @POST("learning/exam/attempts/{attemptId}/grade-essay")
    suspend fun examGradeEssays(
        @Path("attemptId") attemptId: Long,
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    @GET("learning/exam/history")
    suspend fun examHistory(
        @Header("Authorization") token: String
    ): APIResponse<List<V2ExamAttemptSummaryVO>>

    // ---------- v3.6 + v3.7 模考断点续考与放弃（路径严禁前导 "/"） ----------
    @GET("learning/exam/attempts/in-progress")
    suspend fun listInProgressAttempts(
        @Header("Authorization") token: String
    ): APIResponse<List<V2ExamAttemptSummaryVO>>

    @GET("learning/exam/attempts/{attemptId}")
    suspend fun resumeExamAttempt(
        @Path("attemptId") attemptId: Long,
        @Header("Authorization") token: String
    ): APIResponse<V2ExamStartVO>

    @DELETE("learning/exam/attempts/{attemptId}")
    suspend fun discardExamAttempt(
        @Path("attemptId") attemptId: Long,
        @Header("Authorization") token: String
    ): APIResponse<String>

    // ---------- v3.8 + v3.9 错题本批量操作、导出、收藏备注与错题打包卡组（路径严禁前导 "/"） ----------
    @POST("learning/wrong-book/batch-dismiss")
    suspend fun batchDismissWrongCards(
        @Body body: Map<String, List<Long>>,
        @Header("Authorization") token: String
    ): APIResponse<Int>

    @GET("learning/wrong-book/export")
    suspend fun exportWrongBook(
        @Query("subjectId") subjectId: Long? = null,
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    @PUT("learning/favorite/{cardId}/remark")
    suspend fun updateFavoriteRemark(
        @Path("cardId") cardId: Long,
        @Body body: Map<String, String>,
        @Header("Authorization") token: String
    ): APIResponse<String>

    @POST("learning/deck/from-wrong-book")
    suspend fun createDeckFromWrongBook(
        @Body body: Map<String, Any>? = null,
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    // ---------- v4.0 收藏夹一键打包为专项卡组（路径严禁前导 "/"） ----------
    @POST("learning/deck/from-favorites")
    suspend fun createDeckFromFavorites(
        @Body body: Map<String, Any>? = null,
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    @GET("learning/favorite/export")
    suspend fun exportFavorites(
        @Query("subjectId") subjectId: Long? = null,
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    @POST("learning/deck/{targetDeckId}/merge-from/{sourceDeckId}")
    suspend fun mergeDecks(
        @Path("targetDeckId") targetDeckId: Long,
        @Path("sourceDeckId") sourceDeckId: Long,
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    @POST("learning/deck/{deckId}/prune-mastered")
    suspend fun pruneMasteredFromDeck(
        @Path("deckId") deckId: Long,
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    @POST("learning/deck/from-exam/{attemptId}")
    suspend fun createDeckFromExamAttempt(
        @Path("attemptId") attemptId: Long,
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    @POST("learning/deck/parse-preview")
    suspend fun previewDeckImport(
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    @POST("learning/deck/{deckId}/import-text")
    suspend fun importDeckText(
        @Path("deckId") deckId: Long,
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    // ---------- v5.3 全端契约对齐 ----------
    @GET("learning/deck/{deckId}/export")
    suspend fun exportDeck(
        @Path("deckId") deckId: Long,
        @Query("format") format: String = "MARKDOWN",
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    @GET("learning/backup/export")
    suspend fun exportMemoryBackup(
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    @POST("learning/backup/restore")
    suspend fun restoreMemoryBackup(
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    @POST("learning/review")
    suspend fun submitSM2Review(
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<Unit>

    @GET("learning/smart-review/queue")
    suspend fun smartReviewQueue(
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    @GET("learning/smart-review/profile")
    suspend fun smartReviewProfile(
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    @POST("learning/smart-review/rebalance")
    suspend fun smartReviewRebalance(
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    // ---------- v2.0 知识图谱与语义检索 ----------
    @GET("content/graph/card/{cardId}")
    suspend fun graphCard(
        @Path("cardId") cardId: Long,
        @Query("depth") depth: Int = 2,
        @Query("maxNodes") maxNodes: Int = 30,
        @Header("Authorization") token: String
    ): APIResponse<V2KnowledgeGraphVO>

    @GET("content/graph/subject/{subjectId}")
    suspend fun graphSubject(
        @Path("subjectId") subjectId: Long,
        @Query("chapterId") chapterId: Long? = null,
        @Query("edgeType") edgeType: String? = null,
        @Query("maxNodes") maxNodes: Int = 50,
        @Header("Authorization") token: String
    ): APIResponse<V2KnowledgeGraphVO>

    @GET("content/graph/similar/{cardId}")
    suspend fun graphSimilar(
        @Path("cardId") cardId: Long,
        @Query("topK") topK: Int = 5,
        @Header("Authorization") token: String
    ): APIResponse<List<V2SimilarCardVO>>

    @GET("content/graph/suggest-edges/{subjectId}")
    suspend fun graphSuggestEdges(
        @Path("subjectId") subjectId: Long,
        @Query("minSimilarity") minSimilarity: Double = 0.35,
        @Query("limit") limit: Int = 20,
        @Header("Authorization") token: String
    ): APIResponse<List<Map<String, Any>>>

    @POST("content/graph/edges")
    suspend fun graphAddEdge(
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<V2GraphEdgeVO>

    @DELETE("content/graph/edges/{edgeId}")
    suspend fun graphDeleteEdge(
        @Path("edgeId") edgeId: Long,
        @Header("Authorization") token: String
    ): APIResponse<String>

    @POST("content/graph/embeddings/rebuild")
    suspend fun graphRebuildEmbeddings(
        @Query("subjectId") subjectId: Long? = null,
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    // ---------- v2.1 卡组广场与研友自习室 ----------
    @GET("learning/plaza/decks")
    suspend fun plazaDecks(
        @Query("subjectId") subjectId: Long? = null,
        @Query("keyword") keyword: String? = null,
        @Query("sortBy") sortBy: String = "hot",
        @Header("Authorization") token: String
    ): APIResponse<List<V2PlazaDeckVO>>

    @POST("learning/plaza/decks/{deckId}/subscribe")
    suspend fun plazaToggleSubscribe(
        @Path("deckId") deckId: Long,
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    @POST("learning/plaza/decks/{deckId}/rate")
    suspend fun plazaRateDeck(
        @Path("deckId") deckId: Long,
        @Body body: Map<String, Int>,
        @Header("Authorization") token: String
    ): APIResponse<V2PlazaDeckVO>

    @POST("learning/plaza/decks/{deckId}/sync")
    suspend fun plazaSyncDeck(
        @Path("deckId") deckId: Long,
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    @GET("learning/plaza/subscriptions")
    suspend fun plazaSubscriptions(
        @Header("Authorization") token: String
    ): APIResponse<List<V2PlazaDeckVO>>

    @GET("community/groups")
    suspend fun groupList(
        @Query("subjectId") subjectId: Long? = null,
        @Query("mineOnly") mineOnly: Boolean = false,
        @Header("Authorization") token: String
    ): APIResponse<List<V2StudyGroupVO>>

    @POST("community/groups")
    suspend fun groupCreate(
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<V2StudyGroupVO>

    @POST("community/groups/join")
    suspend fun groupJoin(
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<V2StudyGroupVO>

    @POST("community/groups/{groupId}/leave")
    suspend fun groupLeave(
        @Path("groupId") groupId: Long,
        @Header("Authorization") token: String
    ): APIResponse<String>

    @POST("community/groups/{groupId}/checkin")
    suspend fun groupCheckin(
        @Path("groupId") groupId: Long,
        @Body body: Map<String, Any>? = null,
        @Header("Authorization") token: String
    ): APIResponse<Map<String, Any>>

    @GET("community/groups/{groupId}/ranking")
    suspend fun groupRanking(
        @Path("groupId") groupId: Long,
        @Header("Authorization") token: String
    ): APIResponse<V2GroupRankingVO>

    // ---------- v2.2 语音听背 ----------
    @GET("learning/audio-playlist")
    suspend fun audioPlaylist(
        @Query("subjectId") subjectId: Long? = null,
        @Query("chapterId") chapterId: Long? = null,
        @Query("limit") limit: Int = 20,
        @Header("Authorization") token: String
    ): APIResponse<List<V2AudioPlaylistItemVO>>

    // ---------- v2.3 考前高危预测 ----------
    @GET("learning/sprint/risk-report")
    suspend fun sprintRiskReport(
        @Query("subjectId") subjectId: Long? = null,
        @Query("topK") topK: Int = 20,
        @Header("Authorization") token: String
    ): APIResponse<V2SprintRiskReportVO>

    @GET("learning/sprint/cheat-sheet")
    suspend fun sprintCheatSheet(
        @Query("subjectId") subjectId: Long? = null,
        @Query("topK") topK: Int = 30,
        @Header("Authorization") token: String
    ): APIResponse<String>

    // ---------- v2.9 专注番茄钟、备考就绪度与阶段战报 ----------
    @POST("learning/focus/start")
    suspend fun focusStart(
        @Body body: Map<String, Any>? = null,
        @Header("Authorization") token: String
    ): APIResponse<V2FocusSessionVO>

    @POST("learning/focus/{sessionId}/finish")
    suspend fun focusFinish(
        @Path("sessionId") sessionId: Long,
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<V2FocusFinishResultVO>

    @GET("learning/focus/summary")
    suspend fun focusSummary(
        @Header("Authorization") token: String
    ): APIResponse<V2FocusSummaryVO>

    @GET("learning/readiness")
    suspend fun readiness(
        @Header("Authorization") token: String
    ): APIResponse<V2ReadinessResultVO>

    @GET("learning/report/milestone-card")
    suspend fun milestoneCard(
        @Query("range") range: String = "30d",
        @Header("Authorization") token: String
    ): APIResponse<V2MilestoneCardVO>

    // ---------- v3.0 多轮 AI 私教与实时自习室伴学（路径严禁前导 "/"） ----------
    @GET("ai/tutor/sessions")
    suspend fun tutorSessions(
        @Header("Authorization") token: String
    ): APIResponse<List<V3TutorSessionVO>>

    @POST("ai/tutor/sessions")
    suspend fun tutorCreateSession(
        @Body body: Map<String, @JvmSuppressWildcards Any?>,
        @Header("Authorization") token: String
    ): APIResponse<V3TutorSessionVO>

    @GET("ai/tutor/sessions/{sessionId}/messages")
    suspend fun tutorMessages(
        @Path("sessionId") sessionId: Long,
        @Header("Authorization") token: String
    ): APIResponse<List<V3TutorMessageVO>>

    @POST("ai/tutor/sessions/{sessionId}/messages")
    suspend fun tutorSendMessage(
        @Path("sessionId") sessionId: Long,
        @Body body: Map<String, @JvmSuppressWildcards String>,
        @Header("Authorization") token: String
    ): APIResponse<V3TutorReplyVO>

    @DELETE("ai/tutor/sessions/{sessionId}")
    suspend fun tutorDeleteSession(
        @Path("sessionId") sessionId: Long,
        @Header("Authorization") token: String
    ): APIResponse<String>

    @GET("community/groups/{groupId}/presence")
    suspend fun groupPresence(
        @Path("groupId") groupId: Long,
        @Header("Authorization") token: String
    ): APIResponse<V3GroupPresenceVO>

    @POST("community/groups/{groupId}/cheer")
    suspend fun groupCheer(
        @Path("groupId") groupId: Long,
        @Body body: Map<String, @JvmSuppressWildcards Long>,
        @Header("Authorization") token: String
    ): APIResponse<V3GroupCheerVO>

    // ---------- v3.2 + v3.3 多考期路线图、错题周报、晨报与多维筛卡（路径严禁前导 "/"） ----------
    @GET("learning/roadmap/list")
    suspend fun roadmapList(
        @Header("Authorization") token: String
    ): APIResponse<List<V3RoadmapListItemVO>>

    @POST("learning/roadmap/{roadmapId}/activate")
    suspend fun roadmapActivate(
        @Path("roadmapId") roadmapId: Long,
        @Header("Authorization") token: String
    ): APIResponse<V3RoadmapDetailVO>

    @GET("learning/roadmap/export-ics")
    suspend fun roadmapExportIcs(
        @Header("Authorization") token: String
    ): APIResponse<V3IcsExportVO>

    @GET("learning/wrong-book/weekly-digest")
    suspend fun wrongWeeklyDigest(
        @Header("Authorization") token: String
    ): APIResponse<V3WrongWeeklyDigestVO>

    @GET("learning/briefing/today")
    suspend fun todayBriefing(
        @Header("Authorization") token: String
    ): APIResponse<V3DailyBriefingVO>

    @GET("learning/cards/smart-filter")
    suspend fun smartFilterCards(
        @Query("subjectId") subjectId: Long? = null,
        @Query("chapterId") chapterId: Long? = null,
        @Query("minDifficulty") minDifficulty: Int? = null,
        @Query("cardType") cardType: String? = null,
        @Query("statusFilter") statusFilter: String? = null,
        @Query("limit") limit: Int? = null,
        @Header("Authorization") token: String
    ): APIResponse<List<V3SmartFilterCardVO>>

    // ---------- v3.4 + v3.5 薄弱标签诊断与全局统一搜索（路径严禁前导 "/"） ----------
    @GET("learning/stats/weak-tags")
    suspend fun weakTags(
        @Query("subjectId") subjectId: Long? = null,
        @Query("limit") limit: Int? = null,
        @Header("Authorization") token: String
    ): APIResponse<List<V3WeakTagVO>>

    @GET("learning/search")
    suspend fun unifiedSearch(
        @Query("q") q: String,
        @Query("subjectId") subjectId: Long? = null,
        @Query("limit") limit: Int? = null,
        @Header("Authorization") token: String
    ): APIResponse<V3UnifiedSearchVO>
}

// MARK: - v1.9 - v2.3 VO 契约（字段名逐字对齐后端）

data class V2FsrsCardPreviewVO(
    @SerializedName("cardId") val cardId: Long,
    @SerializedName("schedulerAlgorithm") val schedulerAlgorithm: String?,
    @SerializedName("desiredRetention") val desiredRetention: Double?,
    @SerializedName("currentRetrievabilityPercent") val currentRetrievabilityPercent: Double?,
    @SerializedName("currentStability") val currentStability: Double?,
    @SerializedName("currentDifficulty") val currentDifficulty: Double?,
    @SerializedName("currentState") val currentState: String?,
    @SerializedName("options") val options: List<V2GradeOption> = emptyList()
)

data class V2GradeOption(
    @SerializedName("grade") val grade: Int,
    @SerializedName("label") val label: String?,
    @SerializedName("intervalDays") val intervalDays: Int,
    @SerializedName("nextStability") val nextStability: Double?,
    @SerializedName("nextDifficulty") val nextDifficulty: Double?
)

data class V2FsrsForecastVO(
    @SerializedName("forecastDays") val forecastDays: Int?,
    @SerializedName("simulatedRetention") val simulatedRetention: Double?,
    @SerializedName("totalTrackedCards") val totalTrackedCards: Int?,
    @SerializedName("avgDailyDue") val avgDailyDue: Double?,
    @SerializedName("dailyItems") val dailyItems: List<V2DailyForecastItem> = emptyList()
)

data class V2DailyForecastItem(
    @SerializedName("date") val date: String,
    @SerializedName("estimatedDueCount") val estimatedDueCount: Int,
    @SerializedName("expectedAvgRetentionPercent") val expectedAvgRetentionPercent: Double?
)

data class V2FsrsSettingsVO(
    @SerializedName("schedulerAlgorithm") val schedulerAlgorithm: String?,
    @SerializedName("desiredRetention") val desiredRetention: Double?,
    @SerializedName("migratedCardCount") val migratedCardCount: Long?,
    @SerializedName("totalProgressCount") val totalProgressCount: Long?
)

data class V2FsrsMigrateResultVO(
    @SerializedName("migratedCount") val migratedCount: Int?,
    @SerializedName("schedulerAlgorithm") val schedulerAlgorithm: String?,
    @SerializedName("desiredRetention") val desiredRetention: Double?
)

data class V2FsrsCalibrateResultVO(
    @SerializedName("calibrated") val calibrated: Boolean,
    @SerializedName("sampleCount") val sampleCount: Int?,
    @SerializedName("minRequiredSamples") val minRequiredSamples: Int?,
    @SerializedName("observedRetentionPercent") val observedRetentionPercent: Double?,
    @SerializedName("baselineLoss") val baselineLoss: Double?,
    @SerializedName("calibratedLoss") val calibratedLoss: Double?,
    @SerializedName("stabilityScaleFactor") val stabilityScaleFactor: Double?,
    @SerializedName("calibratedAt") val calibratedAt: String?,
    @SerializedName("message") val message: String?
)

data class V2RoadmapTodayVO(
    @SerializedName("hasActiveRoadmap") val hasActiveRoadmap: Boolean?,
    @SerializedName("roadmapId") val roadmapId: Long?,
    @SerializedName("roadmapTitle") val roadmapTitle: String?,
    @SerializedName("daysToExam") val daysToExam: Long?,
    @SerializedName("currentWeekIndex") val currentWeekIndex: Int?,
    @SerializedName("dailyNewTarget") val dailyNewTarget: Int?,
    @SerializedName("todayDueReviewCount") val todayDueReviewCount: Int?,
    @SerializedName("paceStatus") val paceStatus: String?,
    @SerializedName("newCards") val newCards: List<V2TodayNewCardItem> = emptyList()
)

data class V2TodayNewCardItem(
    @SerializedName("cardId") val cardId: Long,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("subjectName") val subjectName: String?,
    @SerializedName("chapterId") val chapterId: Long?,
    @SerializedName("chapterName") val chapterName: String?,
    @SerializedName("frontContent") val frontContent: String?,
    @SerializedName("cardType") val cardType: String?
)

data class V2RoadmapDetailVO(
    @SerializedName("roadmapId") val roadmapId: Long?,
    @SerializedName("title") val title: String?,
    @SerializedName("targetExamDate") val targetExamDate: String?,
    @SerializedName("daysToExam") val daysToExam: Long?,
    @SerializedName("subjectIds") val subjectIds: List<Long> = emptyList(),
    @SerializedName("dailyNewCards") val dailyNewCards: Int?,
    @SerializedName("dailyMinutes") val dailyMinutes: Int?,
    @SerializedName("sprintReserveDays") val sprintReserveDays: Int?,
    @SerializedName("totalTargetCards") val totalTargetCards: Int?,
    @SerializedName("totalCompletedCards") val totalCompletedCards: Int?,
    @SerializedName("completionRatePercent") val completionRatePercent: Double?,
    @SerializedName("overloaded") val overloaded: Boolean?,
    @SerializedName("suggestedDailyNewCards") val suggestedDailyNewCards: Int?,
    @SerializedName("paceStatus") val paceStatus: String?,
    @SerializedName("behindCards") val behindCards: Int?,
    @SerializedName("status") val status: String?,
    @SerializedName("lastReplannedAt") val lastReplannedAt: String?,
    @SerializedName("milestones") val milestones: List<V2MilestoneVO> = emptyList()
)

data class V2MilestoneVO(
    @SerializedName("milestoneId") val milestoneId: Long?,
    @SerializedName("weekIndex") val weekIndex: Int?,
    @SerializedName("startDate") val startDate: String?,
    @SerializedName("endDate") val endDate: String?,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("subjectName") val subjectName: String?,
    @SerializedName("chapterId") val chapterId: Long?,
    @SerializedName("chapterName") val chapterName: String?,
    @SerializedName("targetCards") val targetCards: Int?,
    @SerializedName("completedCards") val completedCards: Int?,
    @SerializedName("status") val status: String?
)

data class V2ExamPaperVO(
    @SerializedName("paperId") val paperId: Long,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("title") val title: String,
    @SerializedName("examYear") val examYear: Int?,
    @SerializedName("paperType") val paperType: String?,
    @SerializedName("durationMinutes") val durationMinutes: Int?,
    @SerializedName("totalScore") val totalScore: Double?,
    @SerializedName("questionCount") val questionCount: Int?,
    @SerializedName("status") val status: String?,
    @SerializedName("createTime") val createTime: String?,
    @SerializedName("attemptCount") val attemptCount: Int?,
    @SerializedName("bestScore") val bestScore: Double?
)

data class V2ExamQuestionVO(
    @SerializedName("questionId") val questionId: Long,
    @SerializedName("paperId") val paperId: Long?,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("chapterId") val chapterId: Long?,
    @SerializedName("relatedCardId") val relatedCardId: Long?,
    @SerializedName("questionNo") val questionNo: Int?,
    @SerializedName("questionType") val questionType: String?,
    @SerializedName("stem") val stem: String?,
    @SerializedName("optionsJson") val optionsJson: String?,
    @SerializedName("score") val score: Double?,
    @SerializedName("difficultyLevel") val difficultyLevel: Int?,
    @SerializedName("userAnswer") val userAnswer: String?,
    @SerializedName("answer") val answer: String?,
    @SerializedName("analysis") val analysis: String?,
    @SerializedName("isCorrect") val isCorrect: Int?,
    @SerializedName("scoreAwarded") val scoreAwarded: Double?,
    @SerializedName("convertedCardId") val convertedCardId: Long?
)

data class V2ExamStartVO(
    @SerializedName("attemptId") val attemptId: Long,
    @SerializedName("paperId") val paperId: Long?,
    @SerializedName("title") val title: String?,
    @SerializedName("durationMinutes") val durationMinutes: Int?,
    @SerializedName("totalScore") val totalScore: Double?,
    @SerializedName("startedAt") val startedAt: String?,
    @SerializedName("remainingSeconds") val remainingSeconds: Int?,
    @SerializedName("questions") val questions: List<V2ExamQuestionVO> = emptyList()
)

data class V2ExamReportVO(
    @SerializedName("attemptId") val attemptId: Long,
    @SerializedName("paperId") val paperId: Long?,
    @SerializedName("title") val title: String?,
    @SerializedName("obtainedScore") val obtainedScore: Double?,
    @SerializedName("totalScore") val totalScore: Double?,
    @SerializedName("correctCount") val correctCount: Int,
    @SerializedName("wrongCount") val wrongCount: Int,
    @SerializedName("pendingEssayCount") val pendingEssayCount: Int,
    @SerializedName("spentSeconds") val spentSeconds: Int,
    @SerializedName("submittedAt") val submittedAt: String?,
    @SerializedName("typeAccuracies") val typeAccuracies: List<V2TypeAccuracyItem> = emptyList(),
    @SerializedName("subjectAccuracies") val subjectAccuracies: List<V2SubjectAccuracyItem> = emptyList(),
    @SerializedName("questions") val questions: List<V2ExamQuestionVO> = emptyList()
)

data class V2TypeAccuracyItem(
    @SerializedName("questionType") val questionType: String?,
    @SerializedName("total") val total: Int,
    @SerializedName("correct") val correct: Int,
    @SerializedName("accuracyPercent") val accuracyPercent: Double
)

data class V2SubjectAccuracyItem(
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("total") val total: Int,
    @SerializedName("correct") val correct: Int,
    @SerializedName("accuracyPercent") val accuracyPercent: Double
)

data class V2ExamAttemptSummaryVO(
    @SerializedName("attemptId") val attemptId: Long,
    @SerializedName("paperId") val paperId: Long?,
    @SerializedName("paperTitle") val paperTitle: String?,
    @SerializedName("status") val status: String?,
    @SerializedName("obtainedScore") val obtainedScore: Double?,
    @SerializedName("totalScore") val totalScore: Double?,
    @SerializedName("correctCount") val correctCount: Int?,
    @SerializedName("wrongCount") val wrongCount: Int?,
    @SerializedName("spentSeconds") val spentSeconds: Int?,
    @SerializedName("startedAt") val startedAt: String?,
    @SerializedName("submittedAt") val submittedAt: String?
)

data class V2KnowledgeGraphVO(
    @SerializedName("centerCardId") val centerCardId: Long?,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("nodes") val nodes: List<V2GraphNodeVO> = emptyList(),
    @SerializedName("edges") val edges: List<V2GraphEdgeVO> = emptyList()
)

data class V2GraphNodeVO(
    @SerializedName("cardId") val cardId: Long?,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("chapterId") val chapterId: Long?,
    @SerializedName("title") val title: String?,
    @SerializedName("difficultyLevel") val difficultyLevel: Int?,
    @SerializedName("masteryStatus") val masteryStatus: Int?,
    @SerializedName("depth") val depth: Int?
)

data class V2GraphEdgeVO(
    @SerializedName("edgeId") val edgeId: Long?,
    @SerializedName("sourceCardId") val sourceCardId: Long?,
    @SerializedName("targetCardId") val targetCardId: Long?,
    @SerializedName("edgeType") val edgeType: String?,
    @SerializedName("weight") val weight: Double?,
    @SerializedName("reason") val reason: String?,
    @SerializedName("sourceType") val sourceType: String?
)

data class V2SimilarCardVO(
    @SerializedName("cardId") val cardId: Long,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("chapterId") val chapterId: Long?,
    @SerializedName("frontContent") val frontContent: String?,
    @SerializedName("similarity") val similarity: Double?,
    @SerializedName("source") val source: String?
)

data class V2PlazaDeckVO(
    @SerializedName("deckId") val deckId: Long,
    @SerializedName("ownerId") val ownerId: Long?,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("deckName") val deckName: String?,
    @SerializedName("description") val description: String?,
    @SerializedName("coverTheme") val coverTheme: String?,
    @SerializedName("shareCode") val shareCode: String?,
    @SerializedName("cloneCount") val cloneCount: Int?,
    @SerializedName("subscriberCount") val subscriberCount: Int?,
    @SerializedName("ratingAvg") val ratingAvg: Double?,
    @SerializedName("ratingCount") val ratingCount: Int?,
    @SerializedName("contentVersion") val contentVersion: Int?,
    @SerializedName("hotScore") val hotScore: Double?,
    @SerializedName("subscribed") val subscribed: Boolean?,
    @SerializedName("syncedVersion") val syncedVersion: Int?,
    @SerializedName("myRating") val myRating: Int?,
    @SerializedName("hasUpdate") val hasUpdate: Boolean?,
    @SerializedName("updateTime") val updateTime: String?
)

data class V2StudyGroupVO(
    @SerializedName("groupId") val groupId: Long,
    @SerializedName("groupName") val groupName: String?,
    @SerializedName("description") val description: String?,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("inviteCode") val inviteCode: String?,
    @SerializedName("ownerId") val ownerId: Long?,
    @SerializedName("maxMembers") val maxMembers: Int?,
    @SerializedName("memberCount") val memberCount: Int?,
    @SerializedName("dailyTargetCards") val dailyTargetCards: Int?,
    @SerializedName("isPublic") val isPublic: Int?,
    @SerializedName("joined") val joined: Boolean?,
    @SerializedName("createTime") val createTime: String?
)

data class V2GroupRankingVO(
    @SerializedName("groupId") val groupId: Long?,
    @SerializedName("totalMembers") val totalMembers: Int?,
    @SerializedName("todayCheckinCount") val todayCheckinCount: Int?,
    @SerializedName("todayCheckinRatePercent") val todayCheckinRatePercent: Double?,
    @SerializedName("rankings") val rankings: List<V2RankItem> = emptyList()
)

data class V2RankItem(
    @SerializedName("rank") val rank: Int?,
    @SerializedName("userId") val userId: Long?,
    @SerializedName("checkinDays") val checkinDays: Int?,
    @SerializedName("totalCards") val totalCards: Int?,
    @SerializedName("checkedInToday") val checkedInToday: Boolean?
)

data class V2AudioPlaylistItemVO(
    @SerializedName("cardId") val cardId: Long,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("chapterId") val chapterId: Long?,
    @SerializedName("frontSpeech") val frontSpeech: String?,
    @SerializedName("backSpeech") val backSpeech: String?,
    @SerializedName("pauseSeconds") val pauseSeconds: Int?
)

data class V2SprintRiskReportVO(
    @SerializedName("totalReturned") val totalReturned: Int?,
    @SerializedName("highRiskCount") val highRiskCount: Int?,
    @SerializedName("mediumRiskCount") val mediumRiskCount: Int?,
    @SerializedName("items") val items: List<V2RiskCardItem> = emptyList()
)

data class V2RiskCardItem(
    @SerializedName("cardId") val cardId: Long,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("frontContent") val frontContent: String?,
    @SerializedName("backContent") val backContent: String?,
    @SerializedName("riskScore") val riskScore: Int?,
    @SerializedName("riskLevel") val riskLevel: String?,
    @SerializedName("retrievabilityPercent") val retrievabilityPercent: Double?,
    @SerializedName("failStreak") val failStreak: Int?
)

// ---------- v2.9 专注番茄钟 / 就绪度 / 战报 VO ----------
data class V2FocusSessionVO(
    @SerializedName("sessionId") val sessionId: Long?,
    @SerializedName("userId") val userId: Long?,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("chapterId") val chapterId: Long?,
    @SerializedName("groupId") val groupId: Long?,
    @SerializedName("mode") val mode: String?,
    @SerializedName("plannedMinutes") val plannedMinutes: Int?,
    @SerializedName("actualMinutes") val actualMinutes: Int?,
    @SerializedName("completedCards") val completedCards: Int?,
    @SerializedName("status") val status: String?,
    @SerializedName("startedAt") val startedAt: String?,
    @SerializedName("finishedAt") val finishedAt: String?
)

data class V2FocusFinishResultVO(
    @SerializedName("sessionId") val sessionId: Long?,
    @SerializedName("status") val status: String?,
    @SerializedName("actualMinutes") val actualMinutes: Int?,
    @SerializedName("completedCards") val completedCards: Int?,
    @SerializedName("expAwarded") val expAwarded: Int?,
    @SerializedName("todayAwardedCount") val todayAwardedCount: Int?
)

data class V2FocusSummaryVO(
    @SerializedName("totalSessions") val totalSessions: Int?,
    @SerializedName("completedSessions") val completedSessions: Int?,
    @SerializedName("totalMinutes") val totalMinutes: Int?,
    @SerializedName("todayMinutes") val todayMinutes: Int?,
    @SerializedName("todayAwardedCount") val todayAwardedCount: Int?,
    @SerializedName("awardedExpToday") val awardedExpToday: Int?,
    @SerializedName("dailyAwardLimit") val dailyAwardLimit: Int?,
    @SerializedName("avgMinutes") val avgMinutes: Double?
)

data class V2ReadinessResultVO(
    @SerializedName("totalScore") val totalScore: Int?,
    @SerializedName("fsrsScore") val fsrsScore: Double?,
    @SerializedName("roadmapScore") val roadmapScore: Double?,
    @SerializedName("examScore") val examScore: Double?,
    @SerializedName("focusScore") val focusScore: Double?,
    @SerializedName("level") val level: String?,
    @SerializedName("priorityDimension") val priorityDimension: String?,
    @SerializedName("prioritySuggestion") val prioritySuggestion: String?,
    @SerializedName("suggestions") val suggestions: List<String>?
)

data class V2MilestoneCardVO(
    @SerializedName("range") val range: String?,
    @SerializedName("studyDays") val studyDays: Int?,
    @SerializedName("maxStreak") val maxStreak: Int?,
    @SerializedName("masteredCount") val masteredCount: Int?,
    @SerializedName("totalFocusHours") val totalFocusHours: Double?,
    @SerializedName("peakHour") val peakHour: String?,
    @SerializedName("subjectTitle") val subjectTitle: String?,
    @SerializedName("beatPercentile") val beatPercentile: Int?,
    @SerializedName("generatedAt") val generatedAt: String?
)

// ---------- v3.0 多轮 AI 私教 / 实时自习室 VO（字段名逐字对齐后端） ----------
data class V3TutorSessionVO(
    @SerializedName("sessionId") val sessionId: Long?,
    @SerializedName("cardId") val cardId: Long?,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("title") val title: String?,
    @SerializedName("mode") val mode: String?,
    @SerializedName("messageCount") val messageCount: Int?,
    @SerializedName("lastActiveAt") val lastActiveAt: String?,
    @SerializedName("createTime") val createTime: String?
)

data class V3RagSourceVO(
    @SerializedName("cardId") val cardId: Long?,
    @SerializedName("frontTitle") val frontTitle: String?,
    @SerializedName("relationType") val relationType: String?
)

data class V3TutorMessageVO(
    @SerializedName("messageId") val messageId: Long?,
    @SerializedName("sessionId") val sessionId: Long?,
    @SerializedName("role") val role: String?,
    @SerializedName("content") val content: String?,
    @SerializedName("ragSources") val ragSources: List<V3RagSourceVO>?,
    @SerializedName("modelName") val modelName: String?,
    @SerializedName("tokenUsed") val tokenUsed: Int?,
    @SerializedName("createTime") val createTime: String?
)

data class V3TutorReplyVO(
    @SerializedName("sessionId") val sessionId: Long?,
    @SerializedName("userMessage") val userMessage: V3TutorMessageVO?,
    @SerializedName("assistantMessage") val assistantMessage: V3TutorMessageVO?,
    @SerializedName("degraded") val degraded: Boolean?,
    @SerializedName("degradeReason") val degradeReason: String?,
    @SerializedName("remainingToday") val remainingToday: Int?,
    @SerializedName("messageCount") val messageCount: Int?
)

data class V3GroupPresenceVO(
    @SerializedName("groupId") val groupId: Long?,
    @SerializedName("focusingCount") val focusingCount: Int?,
    @SerializedName("members") val members: List<V3FocusMemberVO>?
)

data class V3FocusMemberVO(
    @SerializedName("userId") val userId: Long?,
    @SerializedName("nickname") val nickname: String?,
    @SerializedName("avatar") val avatar: String?,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("status") val status: String?,
    @SerializedName("remainingMinutes") val remainingMinutes: Int?,
    @SerializedName("plannedMinutes") val plannedMinutes: Int?,
    @SerializedName("cheerCount") val cheerCount: Int?
)

data class V3GroupCheerVO(
    @SerializedName("groupId") val groupId: Long?,
    @SerializedName("targetUserId") val targetUserId: Long?,
    @SerializedName("counted") val counted: Boolean?,
    @SerializedName("cheerCount") val cheerCount: Int?,
    @SerializedName("message") val message: String?
)

// ---------- v3.2 + v3.3 路线图 / 错题周报 / 晨报 / 多维筛卡 VO（字段名逐字对齐后端） ----------

data class V3RoadmapListItemVO(
    @SerializedName("roadmapId") val roadmapId: Long?,
    @SerializedName("title") val title: String?,
    @SerializedName("targetExamDate") val targetExamDate: String?,
    @SerializedName("daysToExam") val daysToExam: Long?,
    @SerializedName("status") val status: String?,
    @SerializedName("dailyNewCards") val dailyNewCards: Int?,
    @SerializedName("sprintReserveDays") val sprintReserveDays: Int?,
    @SerializedName("totalTargetCards") val totalTargetCards: Int?,
    @SerializedName("totalCompletedCards") val totalCompletedCards: Int?,
    @SerializedName("completionRatePercent") val completionRatePercent: Double?,
    @SerializedName("createTime") val createTime: String?
)

data class V3RoadmapMilestoneVO(
    @SerializedName("milestoneId") val milestoneId: Long?,
    @SerializedName("weekIndex") val weekIndex: Int?,
    @SerializedName("startDate") val startDate: String?,
    @SerializedName("endDate") val endDate: String?,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("subjectName") val subjectName: String?,
    @SerializedName("chapterId") val chapterId: Long?,
    @SerializedName("chapterName") val chapterName: String?,
    @SerializedName("targetCards") val targetCards: Int?,
    @SerializedName("completedCards") val completedCards: Int?,
    @SerializedName("status") val status: String?
)

data class V3RoadmapDetailVO(
    @SerializedName("roadmapId") val roadmapId: Long?,
    @SerializedName("title") val title: String?,
    @SerializedName("targetExamDate") val targetExamDate: String?,
    @SerializedName("daysToExam") val daysToExam: Long?,
    @SerializedName("subjectIds") val subjectIds: List<Long>?,
    @SerializedName("dailyNewCards") val dailyNewCards: Int?,
    @SerializedName("dailyMinutes") val dailyMinutes: Int?,
    @SerializedName("sprintReserveDays") val sprintReserveDays: Int?,
    @SerializedName("totalTargetCards") val totalTargetCards: Int?,
    @SerializedName("totalCompletedCards") val totalCompletedCards: Int?,
    @SerializedName("completionRatePercent") val completionRatePercent: Double?,
    @SerializedName("overloaded") val overloaded: Boolean?,
    @SerializedName("suggestedDailyNewCards") val suggestedDailyNewCards: Int?,
    @SerializedName("paceStatus") val paceStatus: String?,
    @SerializedName("behindCards") val behindCards: Int?,
    @SerializedName("status") val status: String?,
    @SerializedName("lastReplannedAt") val lastReplannedAt: String?,
    @SerializedName("milestones") val milestones: List<V3RoadmapMilestoneVO>?
)

data class V3IcsExportVO(
    @SerializedName("fileName") val fileName: String?,
    @SerializedName("content") val content: String?,
    @SerializedName("mimeType") val mimeType: String?,
    @SerializedName("eventCount") val eventCount: Int?
)

data class V3WrongWeeklyDigestVO(
    @SerializedName("rangeStart") val rangeStart: String?,
    @SerializedName("rangeEnd") val rangeEnd: String?,
    @SerializedName("totalWrongCount") val totalWrongCount: Int?,
    @SerializedName("recentWrongCount") val recentWrongCount: Int?,
    @SerializedName("repeatFailCount") val repeatFailCount: Int?,
    @SerializedName("suggestedDailyCards") val suggestedDailyCards: Int?,
    @SerializedName("advice") val advice: String?
)

data class V3DailyBriefingVO(
    @SerializedName("date") val date: String?,
    @SerializedName("hasActiveRoadmap") val hasActiveRoadmap: Boolean?,
    @SerializedName("roadmapTitle") val roadmapTitle: String?,
    @SerializedName("daysToExam") val daysToExam: Long?,
    @SerializedName("todayDueReviewCount") val todayDueReviewCount: Int?,
    @SerializedName("todayNewCardCount") val todayNewCardCount: Int?,
    @SerializedName("recentWrongCount") val recentWrongCount: Int?,
    @SerializedName("currentStreak") val currentStreak: Int?,
    @SerializedName("advice") val advice: String?,
    @SerializedName("highRiskCards") val highRiskCards: List<V3BriefingHighRiskCardVO>?
)

data class V3BriefingHighRiskCardVO(
    @SerializedName("cardId") val cardId: Long?,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("frontContent") val frontContent: String?,
    @SerializedName("riskScore") val riskScore: Int?,
    @SerializedName("riskLevel") val riskLevel: String?,
    @SerializedName("failStreak") val failStreak: Int?
)

data class V3SmartFilterCardVO(
    @SerializedName("cardId") val cardId: Long?,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("chapterId") val chapterId: Long?,
    @SerializedName("cardType") val cardType: String?,
    @SerializedName("frontContent") val frontContent: String?,
    @SerializedName("backContent") val backContent: String?,
    @SerializedName("difficultyLevel") val difficultyLevel: Int?,
    @SerializedName("status") val status: Int?,
    @SerializedName("failStreak") val failStreak: Int?,
    @SerializedName("clozeCount") val clozeCount: Int?
)

data class V3WeakTagVO(
    @SerializedName("tagId") val tagId: Long?,
    @SerializedName("tagName") val tagName: String?,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("totalCards") val totalCards: Int?,
    @SerializedName("learnedCards") val learnedCards: Int?,
    @SerializedName("masteredCards") val masteredCards: Int?,
    @SerializedName("weakCards") val weakCards: Int?,
    @SerializedName("masteryRatePercent") val masteryRatePercent: Double?,
    @SerializedName("avgRetrievabilityPercent") val avgRetrievabilityPercent: Double?
)

data class V3UnifiedSearchVO(
    @SerializedName("keyword") val keyword: String?,
    @SerializedName("cards") val cards: List<V3SearchCardHitVO>?,
    @SerializedName("chapters") val chapters: List<V3SearchChapterHitVO>?,
    @SerializedName("questions") val questions: List<V3SearchQuestionHitVO>?
)

data class V3SearchCardHitVO(
    @SerializedName("cardId") val cardId: Long?,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("chapterId") val chapterId: Long?,
    @SerializedName("cardType") val cardType: String?,
    @SerializedName("frontContent") val frontContent: String?
)

data class V3SearchChapterHitVO(
    @SerializedName("chapterId") val chapterId: Long?,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("chapterName") val chapterName: String?,
    @SerializedName("description") val description: String?
)

data class V3SearchQuestionHitVO(
    @SerializedName("questionId") val questionId: Long?,
    @SerializedName("paperId") val paperId: Long?,
    @SerializedName("paperTitle") val paperTitle: String?,
    @SerializedName("subjectId") val subjectId: Long?,
    @SerializedName("questionType") val questionType: String?,
    @SerializedName("stem") val stem: String?
)
