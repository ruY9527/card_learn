package com.card.learn.android.network

import com.card.learn.android.models.*
import retrofit2.Response
import retrofit2.http.*

/**
 * v1.6 深度备考 API Service 契约：
 * 身份由后端 SecurityUtils 从 token 解析，客户端仅透传 Authorization header。
 */
interface DeepStudyApiService {

    // ---------- Phase 1 章节 ----------
    @GET("chapter/tree")
    suspend fun chapterTree(
        @Query("subjectId") subjectId: Long,
        @Header("Authorization") token: String? = null
    ): APIResponse<List<ChapterTreeVO>>

    // ---------- Phase 3 收藏 ----------
    @POST("learning/favorite/toggle")
    suspend fun favoriteToggle(
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<FavoriteToggleVO>

    @GET("learning/favorite/check")
    suspend fun favoriteCheck(
        @Query("cardIds") cardIds: String,
        @Header("Authorization") token: String
    ): APIResponse<List<FavoriteCheckVO>>

    @GET("learning/favorite/list")
    suspend fun favoriteList(
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
        @Header("Authorization") token: String
    ): APIResponse<DeepPageVO<FavoriteCardVO>>

    // ---------- Phase 3 错题本 ----------
    @GET("learning/wrong-book/summary")
    suspend fun wrongBookSummary(
        @Header("Authorization") token: String
    ): APIResponse<WrongBookSummaryVO>

    @GET("learning/wrong-book/list")
    suspend fun wrongBookList(
        @Query("subjectId") subjectId: Long? = null,
        @Query("sortBy") sortBy: String? = null,
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
        @Header("Authorization") token: String
    ): APIResponse<DeepPageVO<WrongCardVO>>

    @POST("learning/wrong-book/dismiss/{cardId}")
    suspend fun wrongBookDismiss(
        @Path("cardId") cardId: Long,
        @Header("Authorization") token: String
    ): APIResponse<String>

    // ---------- Phase 3 卡组 ----------
    @GET("learning/deck/list")
    suspend fun deckList(
        @Header("Authorization") token: String
    ): APIResponse<List<UserDeckVO>>

    @POST("learning/deck")
    suspend fun deckCreate(
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<UserDeckVO>

    @PUT("learning/deck/{deckId}")
    suspend fun deckUpdate(
        @Path("deckId") deckId: Long,
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<String>

    @DELETE("learning/deck/{deckId}")
    suspend fun deckDelete(
        @Path("deckId") deckId: Long,
        @Header("Authorization") token: String
    ): APIResponse<String>

    @GET("learning/deck/{deckId}/cards")
    suspend fun deckCards(
        @Path("deckId") deckId: Long,
        @Header("Authorization") token: String
    ): APIResponse<List<DeckCardVO>>

    @POST("learning/deck/{deckId}/cards")
    suspend fun deckAddCards(
        @Path("deckId") deckId: Long,
        @Body cardIds: List<Long>,
        @Header("Authorization") token: String
    ): APIResponse<Int>

    @DELETE("learning/deck/{deckId}/cards")
    suspend fun deckRemoveCards(
        @Path("deckId") deckId: Long,
        @Body cardIds: List<Long>,
        @Header("Authorization") token: String
    ): APIResponse<Int>

    @GET("learning/deck/share/{shareCode}")
    suspend fun deckSharePreview(
        @Path("shareCode") shareCode: String,
        @Header("Authorization") token: String
    ): APIResponse<DeckShareVO>

    @POST("learning/deck/clone/{shareCode}")
    suspend fun deckClone(
        @Path("shareCode") shareCode: String,
        @Header("Authorization") token: String
    ): APIResponse<UserDeckVO>

    // ---------- Phase 4 快测 ----------
    @POST("learning/quiz/start")
    suspend fun quizStart(
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<QuizStartVO>

    @POST("learning/quiz/{sessionId}/answer")
    suspend fun quizAnswer(
        @Path("sessionId") sessionId: Long,
        @Body body: Map<String, Any>,
        @Header("Authorization") token: String
    ): APIResponse<String>

    @POST("learning/quiz/{sessionId}/finish")
    suspend fun quizFinish(
        @Path("sessionId") sessionId: Long,
        @Query("syncToSm2") syncToSm2: Boolean = false,
        @Header("Authorization") token: String
    ): APIResponse<QuizReportVO>

    @GET("learning/quiz/history")
    suspend fun quizHistory(
        @Query("pageNum") pageNum: Int = 1,
        @Query("pageSize") pageSize: Int = 20,
        @Header("Authorization") token: String
    ): APIResponse<DeepPageVO<QuizHistoryVO>>

    @GET("learning/quiz/{sessionId}/report")
    suspend fun quizReport(
        @Path("sessionId") sessionId: Long,
        @Header("Authorization") token: String
    ): APIResponse<QuizReportVO>

    // ---------- v6.7 卡片扩展资料（文章/视频外链） ----------
    @GET("miniprogram/cards/{cardId}/resources")
    suspend fun cardResources(
        @Path("cardId") cardId: Long,
        @Header("Authorization") token: String? = null
    ): APIResponse<List<CardResourceVO>>

    @POST("card/{cardId}/resources")
    suspend fun addCardResource(
        @Path("cardId") cardId: Long,
        @Body body: Map<String, @JvmSuppressWildcards Any>,
        @Header("Authorization") token: String
    ): APIResponse<CardResourceVO>

    @DELETE("card/resources/{resourceId}")
    suspend fun deleteCardResource(
        @Path("resourceId") resourceId: Long,
        @Header("Authorization") token: String
    ): APIResponse<String>
}
