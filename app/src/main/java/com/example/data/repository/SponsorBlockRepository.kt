package com.example.data.repository

import com.example.data.local.dao.SponsorBlockDao
import com.example.data.local.entity.SponsorBlockSegmentEntity
import com.example.data.remote.SponsorBlockApi
import com.example.domain.model.SponsorAction
import com.example.domain.model.SponsorCategory
import com.example.domain.model.SponsorSegment
import com.example.util.NetworkMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SponsorBlockRepository @Inject constructor(
    private val api: SponsorBlockApi,
    private val dao: SponsorBlockDao,
    private val networkMonitor: NetworkMonitor
) {
    suspend fun getSegments(
        videoId: String,
        enabled: Boolean,
        actionsMap: Map<SponsorCategory, SponsorAction>
    ): List<SponsorSegment> = withContext(Dispatchers.IO) {
        if (!enabled || videoId.isBlank()) return@withContext emptyList()

        val cached = dao.getSegmentsForVideo(videoId)
        val isFresh = cached.isNotEmpty() &&
            (System.currentTimeMillis() - cached.first().cachedAt < 24L * 60 * 60 * 1000L)

        if (isFresh || !networkMonitor.isOnlineNow()) {
            return@withContext cached.mapNotNull { entity ->
                val cat = SponsorCategory.fromApiKey(entity.category) ?: return@mapNotNull null
                val action = actionsMap[cat] ?: SponsorAction.DISABLED
                if (action == SponsorAction.DISABLED) return@mapNotNull null
                SponsorSegment(
                    uuid = entity.uuid,
                    category = cat,
                    startMs = entity.startMs,
                    endMs = entity.endMs,
                    action = action
                )
            }
        }

        val remote = api.fetchSegments(videoId, actionsMap)
        if (remote.isNotEmpty()) {
            dao.deleteForVideo(videoId)
            dao.insertSegments(
                remote.map { seg ->
                    SponsorBlockSegmentEntity(
                        uuid = seg.uuid,
                        videoId = videoId,
                        category = seg.category.apiKey,
                        startMs = seg.startMs,
                        endMs = seg.endMs
                    )
                }
            )
        }
        remote.filter { it.action != SponsorAction.DISABLED }
    }
}
