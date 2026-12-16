package com.example.data.remote

import com.example.domain.model.SponsorAction
import com.example.domain.model.SponsorCategory
import com.example.domain.model.SponsorSegment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class SponsorBlockVideoResponse(
    val videoID: String = "",
    val segments: List<SponsorBlockSegmentDto> = emptyList()
)

@Serializable
data class SponsorBlockSegmentDto(
    @SerialName("UUID") val uuid: String = "",
    val category: String = "",
    val segment: List<Double> = emptyList()
)

@Serializable
data class RydResponseDto(
    val id: String = "",
    val likes: Long = 0L,
    val dislikes: Long = 0L,
    val rating: Double = 0.0
)

@Serializable
data class DeArrowResponseDto(
    val titles: List<DeArrowTitleDto> = emptyList(),
    val thumbnails: List<DeArrowThumbnailDto> = emptyList()
)

@Serializable
data class DeArrowTitleDto(
    val title: String = "",
    val original: Boolean = false,
    val votes: Int = 0
)

@Serializable
data class DeArrowThumbnailDto(
    val timestamp: Double? = null,
    val original: Boolean = false,
    val votes: Int = 0
)

data class DeArrowData(
    val cleanTitle: String?,
    val cleanThumbnailUrl: String?
)

@Singleton
class SponsorBlockApi @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    /**
     * Privacy-friendly hashed prefix lookup: sends only the first 4 hex chars of SHA-256(videoId).
     */
    suspend fun fetchSegments(
        videoId: String,
        actionsMap: Map<SponsorCategory, SponsorAction>
    ): List<SponsorSegment> = withContext(Dispatchers.IO) {
        val activeCategories = actionsMap.filterValues { it != SponsorAction.DISABLED }.keys
        if (activeCategories.isEmpty() || videoId.isBlank()) return@withContext emptyList()

        val hashPrefix = sha256Prefix(videoId)
        val categoriesJson = activeCategories.joinToString(prefix = "[", postfix = "]") { "\"${it.apiKey}\"" }
        val encodedCategories = URLEncoder.encode(categoriesJson, "UTF-8")
        val url = "https://sponsor.ajay.app/api/skipSegments/$hashPrefix?categories=$encodedCategories"

        runCatching {
            val request = Request.Builder().url(url).get().build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return@use emptyList()
                val videos = json.decodeFromString<List<SponsorBlockVideoResponse>>(body)
                val matched = videos.firstOrNull { it.videoID == videoId } ?: return@use emptyList()
                matched.segments.mapNotNull { dto ->
                    val cat = SponsorCategory.fromApiKey(dto.category) ?: return@mapNotNull null
                    val startMs = ((dto.segment.getOrNull(0) ?: 0.0) * 1000.0).toLong()
                    val endMs = ((dto.segment.getOrNull(1) ?: 0.0) * 1000.0).toLong()
                    if (endMs <= startMs) return@mapNotNull null
                    SponsorSegment(
                        uuid = dto.uuid.ifBlank { "${videoId}_${cat.apiKey}_$startMs" },
                        category = cat,
                        startMs = startMs,
                        endMs = endMs,
                        action = actionsMap[cat] ?: SponsorAction.SEEKBAR_ONLY
                    )
                }.sortedBy { it.startMs }
            }
        }.getOrDefault(emptyList())
    }

    private fun sha256Prefix(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.take(2).joinToString("") { "%02x".format(it) }
    }
}

@Singleton
class RydAndDeArrowApi @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    suspend fun fetchDislikeCount(videoId: String): Long? = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext null
        runCatching {
            val req = Request.Builder()
                .url("https://returnyoutubedislikeapi.com/votes?videoId=$videoId")
                .get()
                .build()
            okHttpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                val body = res.body?.string().orEmpty()
                json.decodeFromString<RydResponseDto>(body).dislikes
            }
        }.getOrNull()
    }

    suspend fun fetchDeArrow(videoId: String): DeArrowData? = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext null
        runCatching {
            val req = Request.Builder()
                .url("https://sponsor.ajay.app/api/branding?videoID=$videoId")
                .get()
                .build()
            okHttpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                val body = res.body?.string().orEmpty()
                val dto = json.decodeFromString<DeArrowResponseDto>(body)
                val bestTitle = dto.titles.firstOrNull { !it.original && it.title.isNotBlank() }?.title
                    ?: dto.titles.firstOrNull { it.title.isNotBlank() }?.title
                val thumbTs = dto.thumbnails.firstOrNull { !it.original && it.timestamp != null }?.timestamp
                val cleanThumb = thumbTs?.let {
                    "https://dearrow-thumb.ajay.app/api/v1/getThumbnail?videoID=$videoId&time=$it"
                }
                if (bestTitle == null && cleanThumb == null) null else DeArrowData(bestTitle, cleanThumb)
            }
        }.getOrNull()
    }
}
