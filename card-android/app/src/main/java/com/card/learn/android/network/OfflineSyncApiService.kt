package com.card.learn.android.network

import com.card.learn.android.model.ApiResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * v1.8 离线增量同步 Retrofit 接口（不带前导 /，兼容生产前缀）
 */
interface OfflineSyncApiService {

    @GET("learning/sync/pack")
    suspend fun pullPack(
        @Query("subjectId") subjectId: Long? = null,
        @Query("deckId") deckId: Long? = null,
        @Query("updatedAfter") updatedAfter: String? = null
    ): ApiResponse<OfflineSyncPackVO>

    @POST("learning/sync/push")
    suspend fun pushEvents(
        @Body dto: OfflineSyncPushDTO
    ): ApiResponse<OfflineSyncPushResultVO>

    @GET("learning/sync/status")
    suspend fun getStatus(): ApiResponse<OfflineSyncStatusVO>
}
