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

    // ---------- v6.1 全学段目录接口（公开、向后兼容） ----------
    @GET("miniprogram/stages")
    suspend fun learningStages(): APIResponse<List<Map<String, Any>>>

    @GET("miniprogram/majors")
    suspend fun majorsByStage(
        @Query("stageCode") stageCode: String? = null
    ): APIResponse<List<Map<String, Any>>>
}

