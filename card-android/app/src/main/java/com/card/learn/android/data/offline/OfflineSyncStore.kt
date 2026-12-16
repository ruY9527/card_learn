package com.card.learn.android.data.offline

import android.content.Context
import com.card.learn.android.network.OfflineReviewEventDTO
import com.card.learn.android.network.OfflineSyncPackVO
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.util.UUID

/**
 * Android 本地离线缓存与待同步事件队列（v1.8，纯本地 JSON 文件存储）
 */
class OfflineSyncStore(context: Context) {

    private val gson = Gson()
    private val offlineDir = File(context.filesDir, "offline_sync").apply { mkdirs() }
    private val queueFile = File(offlineDir, "pending_events.json")

    fun savePack(subjectId: Long, pack: OfflineSyncPackVO) {
        val file = File(offlineDir, "pack_subject_$subjectId.json")
        file.writeText(gson.toJson(pack), Charsets.UTF_8)
    }

    fun loadPack(subjectId: Long): OfflineSyncPackVO? {
        val file = File(offlineDir, "pack_subject_$subjectId.json")
        if (!file.exists()) return null
        return runCatching {
            gson.fromJson(file.readText(Charsets.UTF_8), OfflineSyncPackVO::class.java)
        }.getOrNull()
    }

    @Synchronized
    fun enqueueReview(cardId: Long, quality: Int, status: Int?, reviewedAt: String): OfflineReviewEventDTO {
        val event = OfflineReviewEventDTO(
            clientEventId = UUID.randomUUID().toString(),
            cardId = cardId,
            quality = quality,
            status = status,
            reviewedAt = reviewedAt
        )
        val current = loadPendingEvents().toMutableList()
        current.add(event)
        savePendingEvents(current)
        return event
    }

    @Synchronized
    fun loadPendingEvents(): List<OfflineReviewEventDTO> {
        if (!queueFile.exists()) return emptyList()
        val type = object : TypeToken<List<OfflineReviewEventDTO>>() {}.type
        return runCatching {
            gson.fromJson<List<OfflineReviewEventDTO>>(queueFile.readText(Charsets.UTF_8), type) ?: emptyList()
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun removeSyncedEvents(syncedOrDuplicateIds: Set<String>) {
        val remaining = loadPendingEvents().filterNot { it.clientEventId in syncedOrDuplicateIds }
        savePendingEvents(remaining)
    }

    private fun savePendingEvents(events: List<OfflineReviewEventDTO>) {
        queueFile.writeText(gson.toJson(events), Charsets.UTF_8)
    }
}
