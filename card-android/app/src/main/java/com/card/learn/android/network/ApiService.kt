package com.card.learn.android.network

import com.card.learn.android.models.*
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.*

interface ApiService {
    // MARK: - Auth

    @GET("captcha/generate")
    suspend fun getCaptcha(): APIResponse<CaptchaResponse>

    @POST("auth/login")
    suspend fun login(@Body body: Map<String, String>): APIResponse<LoginResponse>

    @POST("auth/email-code/send")
    suspend fun sendEmailCode(@Body body: Map<String, String>): APIResponse<EmailCodeResponse>

    @POST("auth/email/register")
    suspend fun emailRegister(@Body body: Map<String, String>): APIResponse<EmailRegisterResponse>

    @GET("auth/activate")
    suspend fun activateAccount(
        @Query("code") code: String,
        @Query("key") key: String
    ): APIResponse<LoginResponse>

    @POST("auth/password/reset-code/send")
    suspend fun sendResetCode(@Body body: Map<String, String>): APIResponse<EmailCodeResponse>

    @POST("auth/password/reset")
    suspend fun resetPassword(@Body body: Map<String, String>): APIResponse<String>

    @POST("auth/account/delete")
    suspend fun deleteAccount(
        @Body body: Map<String, String>,
        @Header("Authorization") token: String
    ): APIResponse<String>

    // MARK: - Majors & Subjects

    @GET("miniprogram/majors")
    suspend fun getMajorList(): APIResponse<List<Major>>

    @GET("miniprogram/subjects")
    suspend fun getSubjectList(@Query("majorId") majorId: Int?): APIResponse<List<Subject>>

    // MARK: - Cards

    @GET("miniprogram/cards")
    suspend fun getCardPage(
        @Query("subjectId") subjectId: Int?,
        @Query("frontContent") frontContent: String?,
        @Query("userId") userId: Int?,
        @Query("status") status: String?,
        @Query("startDate") startDate: String? = null,
        @Query("endDate") endDate: String? = null,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 20
    ): APIResponse<PageResponse<Card>>

    @GET("miniprogram/cards/{cardId}")
    suspend fun getCardById(
        @Path("cardId") cardId: Int,
        @Query("userId") userId: Int?
    ): APIResponse<Card>

    @GET("miniprogram/recommend")
    suspend fun getRecommendCards(@Query("majorId") majorId: Int?): APIResponse<List<Card>>

    // MARK: - Progress

    @POST("miniprogram/progress")
    suspend fun updateProgress(
        @Body body: ProgressUpdate,
        @Header("Authorization") token: String? = null
    ): APIResponse<String>

    // MARK: - Stats

    @GET("miniprogram/subjects/{subjectId}/stats")
    suspend fun getSubjectStats(
        @Path("subjectId") subjectId: Int,
        @Query("userId") userId: Int?
    ): APIResponse<SubjectStats>

    @GET("miniprogram/stats")
    suspend fun getProgressStats(@Query("userId") userId: Int?): APIResponse<StudyStats>

    @GET("miniprogram/sprint-config")
    suspend fun getSprintConfig(): APIResponse<SprintConfig>

    @GET("dashboard/learn-trend")
    suspend fun getLearnTrend(
        @Query("userId") userId: Int?,
        @Query("days") days: Int = 30
    ): APIResponse<List<DailyLearnTrend>>

    // MARK: - Learning / SM-2

    @GET("learning/sm2/progress")
    suspend fun getSM2Progress(
        @Query("cardId") cardId: Int,
        @Query("userId") userId: Int?
    ): APIResponse<SM2Progress>

    @POST("learning/review/simple")
    suspend fun submitSimpleReview(@Body body: SimpleReviewRequest): APIResponse<ReviewResultVO>

    @GET("learning/plan")
    suspend fun getReviewPlan(@Query("userId") userId: Int?): APIResponse<List<ReviewPlanResponse>>

    @GET("miniprogram/study-history/card/{cardId}")
    suspend fun getCardStudyHistory(
        @Path("cardId") cardId: Int,
        @Query("userId") userId: Int
    ): APIResponse<CardStudyHistoryResponse>

    @GET("learning/subject-progress")
    suspend fun getSubjectProgress(@Query("userId") userId: Int?): APIResponse<List<SubjectProgressResponse>>

    @GET("learning/stats")
    suspend fun getLearningStats(@Query("userId") userId: Int?): APIResponse<LearningStatsResponse>

    // MARK: - Comments

    @POST("miniprogram/comment/submit")
    suspend fun submitComment(@Body body: Map<String, Any>): APIResponse<Int>

    @GET("miniprogram/comment/list/{cardId}")
    suspend fun getCardComments(
        @Path("cardId") cardId: Int,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 10,
        @Query("userId") userId: Int? = null
    ): APIResponse<PageResponse<Comment>>

    @GET("miniprogram/comment/stats/{cardId}")
    suspend fun getCommentStats(@Path("cardId") cardId: Int): APIResponse<CommentStats>

    @POST("miniprogram/like/comment/{commentId}")
    suspend fun toggleCommentLike(
        @Path("commentId") commentId: Int,
        @Query("userId") userId: Int,
        @Query("likeType") likeType: Int
    ): APIResponse<Int>

    @GET("miniprogram/reply/list/{commentId}")
    suspend fun getReplies(
        @Path("commentId") commentId: Int,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
        @Query("userId") userId: Int? = null
    ): APIResponse<PageResponse<Reply>>

    @POST("miniprogram/reply/{commentId}")
    suspend fun submitReply(
        @Path("commentId") commentId: Int,
        @Body body: Map<String, Any>
    ): APIResponse<Int>

    @POST("miniprogram/like/reply/{replyId}")
    suspend fun toggleReplyLike(
        @Path("replyId") replyId: Int,
        @Query("userId") userId: Int,
        @Query("likeType") likeType: Int
    ): APIResponse<Int>

    // MARK: - Notes

    @GET("miniprogram/note/my")
    suspend fun getMyNotes(
        @Query("userId") userId: Int,
        @Query("subjectId") subjectId: Int? = null,
        @Query("keyword") keyword: String? = null,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 10
    ): APIResponse<PageResponse<Note>>

    // 后端 MiniCommentController.editNote 使用 @RequestBody String，调用方须传
    // text/plain 的 RequestBody，避免 Gson 给字符串套双引号。
    @PUT("miniprogram/note/{noteId}")
    suspend fun editNote(
        @Path("noteId") noteId: Int,
        @Query("userId") userId: Int,
        @Body content: RequestBody
    ): APIResponse<String>

    @DELETE("miniprogram/note/{noteId}")
    suspend fun deleteNote(
        @Path("noteId") noteId: Int,
        @Query("userId") userId: Int
    ): APIResponse<String>

    @GET("miniprogram/note/export")
    suspend fun exportNotes(
        @Query("userId") userId: Int,
        @Query("subjectId") subjectId: Int? = null
    ): APIResponse<String>

    // MARK: - Feedback

    @POST("miniprogram/feedback")
    suspend fun submitFeedback(
        @Body body: Map<String, Any?>,
        @Header("Authorization") token: String
    ): APIResponse<String>

    @GET("miniprogram/feedback/list")
    suspend fun getUserFeedbackList(
        @Query("userId") userId: Int,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 10,
        @Header("Authorization") token: String
    ): APIResponse<PageResponse<Feedback>>

    // MARK: - User Cards

    @POST("miniprogram/card/create")
    suspend fun createCard(
        @Body body: Map<String, Any?>,
        @Header("Authorization") token: String
    ): APIResponse<Int>

    @GET("miniprogram/card/my")
    suspend fun getMyCards(
        @Query("auditStatus") auditStatus: String?,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 10,
        @Header("Authorization") token: String
    ): APIResponse<PageResponse<MyCard>>

    @GET("miniprogram/card/my/stats")
    suspend fun getMyCardStats(
        @Header("Authorization") token: String
    ): APIResponse<MyCardStats>

    @DELETE("miniprogram/card/my/{draftId}")
    suspend fun deleteMyCard(
        @Path("draftId") draftId: Int,
        @Header("Authorization") token: String
    ): APIResponse<String>

    // MARK: - Incentive

    @GET("incentive/achievement/list")
    suspend fun getAchievementList(
        @Query("userId") userId: Int,
        @Query("category") category: String? = null,
        @Header("Authorization") token: String
    ): APIResponse<List<Achievement>>

    @GET("incentive/achievement/user")
    suspend fun getUserAchievements(
        @Query("userId") userId: Int,
        @Header("Authorization") token: String
    ): APIResponse<AchievementListResponse>

    @GET("incentive/achievement/check")
    suspend fun checkAchievement(
        @Query("userId") userId: Int,
        @Query("actionType") actionType: String,
        @Query("sourceId") sourceId: String? = null,
        @Header("Authorization") token: String
    ): APIResponse<AchievementCheckResponse>

    @GET("incentive/level/info")
    suspend fun getLevelInfo(
        @Query("userId") userId: Int,
        @Header("Authorization") token: String
    ): APIResponse<UserLevel>

    @GET("incentive/level/exp-log")
    suspend fun getExpLog(
        @Query("userId") userId: Int,
        @Query("sourceType") sourceType: String? = null,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
        @Header("Authorization") token: String
    ): APIResponse<PageResponse<ExpLog>>

    @GET("incentive/goal/current")
    suspend fun getCurrentGoal(
        @Query("userId") userId: Int,
        @Header("Authorization") token: String
    ): APIResponse<LearningGoal>

    @POST("incentive/goal/set")
    suspend fun setGoal(
        @Query("userId") userId: Int,
        @Body body: GoalSetRequest,
        @Header("Authorization") token: String
    ): APIResponse<LearningGoal>

    @GET("incentive/goal/progress")
    suspend fun getGoalProgress(
        @Query("userId") userId: Int,
        @Header("Authorization") token: String
    ): APIResponse<GoalProgress>

    @GET("incentive/goal/week")
    suspend fun getWeekGoalProgress(
        @Query("userId") userId: Int,
        @Header("Authorization") token: String
    ): APIResponse<List<WeekGoalRecord>>

    @GET("incentive/rank/total")
    suspend fun getTotalRank(
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
        @Header("Authorization") token: String
    ): APIResponse<PageResponse<RankItem>>

    @GET("incentive/rank/week")
    suspend fun getWeekRank(
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
        @Header("Authorization") token: String
    ): APIResponse<PageResponse<RankItem>>

    @GET("incentive/rank/streak")
    suspend fun getStreakRank(
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
        @Header("Authorization") token: String
    ): APIResponse<PageResponse<RankItem>>

    @GET("incentive/rank/user/{userId}")
    suspend fun getUserRank(
        @Path("userId") userId: Int,
        @Header("Authorization") token: String
    ): APIResponse<RankPosition>

    // MARK: - Reports

    @GET("learning/report/current")
    suspend fun getCurrentReport(
        @Query("userId") userId: Int?,
        @Query("type") type: String = "weekly"
    ): APIResponse<ReportDetail>

    @GET("learning/report/history")
    suspend fun getHistoryReports(
        @Query("userId") userId: Int?,
        @Query("type") type: String = "weekly",
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 4
    ): APIResponse<ReportHistoryResponse>

    @GET("learning/report/{reportId}")
    suspend fun getReportById(
        @Path("reportId") reportId: Int,
        @Query("userId") userId: Int?
    ): APIResponse<ReportDetail>

    @GET("learning/weak-points")
    suspend fun getWeakPoints(
        @Query("userId") userId: Int?,
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 20
    ): APIResponse<WeakPointResponse>

    @POST("learning/weak-points/{cardId}/review")
    suspend fun markWeakPointReviewed(
        @Path("cardId") cardId: Int,
        @Query("userId") userId: Int?
    ): APIResponse<String>

    // MARK: - Device

    @POST("learning/device/register")
    suspend fun registerDevice(@Body body: Map<String, Any>): APIResponse<String>

    // MARK: - AI Companion (v1.5)

    @GET("ai/companion/quota")
    suspend fun getAiQuota(
        @Header("Authorization") token: String
    ): APIResponse<AiQuotaVO>

    @POST("ai/companion/explain")
    suspend fun explainCard(
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<AiCompanionVO>

    @POST("ai/companion/compare")
    suspend fun compareCard(
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<AiCompanionVO>

    @POST("ai/companion/feynman")
    suspend fun submitFeynman(
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<FeynmanRecordVO>

    @GET("ai/companion/feynman/history")
    suspend fun getFeynmanHistory(
        @Query("cardId") cardId: Int,
        @Query("limit") limit: Int = 10,
        @Header("Authorization") token: String
    ): APIResponse<List<FeynmanRecordVO>>
}
