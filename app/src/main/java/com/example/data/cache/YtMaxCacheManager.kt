package com.example.data.cache

import android.content.Context
import android.os.StatFs
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheEvictor
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.cache.CacheSpan
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.example.data.extractor.OkHttpExtractorDownloader
import com.example.data.local.dao.CachedStreamDao
import com.example.data.local.dao.DownloadDao
import com.example.data.local.entity.CachedStreamEntity
import com.example.data.local.entity.DownloadEntity
import com.example.domain.model.AudioStreamOption
import com.example.domain.model.CacheStatus
import com.example.domain.model.CachedVideoSummary
import com.example.domain.model.ChapterItem
import com.example.domain.model.DownloadStatus
import com.example.domain.model.StreamDetails
import com.example.domain.model.SubtitleOption
import com.example.domain.model.VideoStreamOption
import com.example.util.NetworkMonitor
import com.example.util.YtMaxFormatters
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Dynamic CacheEvictor that wraps Media3 LeastRecentlyUsedCacheEvictor and supports
 * live user max-size changes (500 MB / 1 GB / 2 GB / 5 GB / Unlimited = -1L).
 */
@OptIn(UnstableApi::class)
class DynamicLruCacheEvictor(initialMaxBytes: Long) : CacheEvictor {
    @Volatile
    private var maxBytes: Long = initialMaxBytes
    private var delegate: LeastRecentlyUsedCacheEvictor? =
        if (initialMaxBytes > 0) LeastRecentlyUsedCacheEvictor(initialMaxBytes) else null

    @Synchronized
    fun updateMaxSize(newMaxBytes: Long) {
        if (newMaxBytes == maxBytes) return
        maxBytes = newMaxBytes
        delegate = if (newMaxBytes > 0) LeastRecentlyUsedCacheEvictor(newMaxBytes) else null
    }

    override fun requiresCacheSpanTouches(): Boolean = true

    override fun onCacheInitialized() {
        delegate?.onCacheInitialized()
    }

    override fun onStartFile(cache: Cache, key: String, position: Long, length: Long) {
        delegate?.onStartFile(cache, key, position, length)
    }

    override fun onSpanAdded(cache: Cache, span: CacheSpan) {
        delegate?.onSpanAdded(cache, span)
    }

    override fun onSpanRemoved(cache: Cache, span: CacheSpan) {
        delegate?.onSpanRemoved(cache, span)
    }

    override fun onSpanTouched(cache: Cache, oldSpan: CacheSpan, newSpan: CacheSpan) {
        delegate?.onSpanTouched(cache, oldSpan, newSpan)
    }
}

/**
 * Custom CacheKeyFactory: Extractor stream URLs expire frequently, so we NEVER key by URL.
 * Playback items specify `customCacheKey = "{videoId}_itag{itag}_{video|audio}"`.
 */
@OptIn(UnstableApi::class)
class StableYtMaxCacheKeyFactory : CacheKeyFactory {
    override fun buildCacheKey(dataSpec: DataSpec): String {
        val explicitKey = dataSpec.key
        if (!explicitKey.isNullOrBlank()) return explicitKey
        val uri = dataSpec.uri
        val itag = uri.getQueryParameter("itag") ?: "0"
        val id = YtMaxFormatters.extractVideoId(uri.toString())
        return "${id}_itag${itag}_stream"
    }
}

@OptIn(UnstableApi::class)
@Singleton
class YtMaxCacheManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val cachedStreamDao: CachedStreamDao,
    private val downloadDao: DownloadDao,
    private val networkMonitor: NetworkMonitor,
    private val json: Json
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cacheDir = File(context.cacheDir, "ytmax_media_cache")
    private val evictor = DynamicLruCacheEvictor(1024L * 1024L * 1024L)
    private val keyFactory = StableYtMaxCacheKeyFactory()

    private val _lowStorageWarning = MutableStateFlow(false)
    val lowStorageWarning: StateFlow<Boolean> = _lowStorageWarning.asStateFlow()

    private var preloadJob: Job? = null

    val simpleCache: SimpleCache by lazy { createOrRecoverCache() }

    private fun createOrRecoverCache(): SimpleCache {
        if (!cacheDir.exists()) cacheDir.mkdirs()
        val dbProvider = StandaloneDatabaseProvider(context)
        return try {
            SimpleCache(cacheDir, evictor, dbProvider)
        } catch (_: Exception) {
            // Auto-reset on cache index/span corruption
            cacheDir.deleteRecursively()
            cacheDir.mkdirs()
            SimpleCache(cacheDir, evictor, dbProvider)
        }
    }

    // NOT `by lazy`: this must be rebuilt per call so it always picks up whichever
    // User-Agent the most recent extraction used (OkHttpExtractorDownloader tracks this).
    // Using one fixed User-Agent for every stream caused HTTP 403s whenever the extractor
    // had switched to a non-default client (e.g. ANDROID/IOS) to fetch that video's streams.
    val upstreamDataSourceFactory: DataSource.Factory
        get() {
            val matchingUserAgent = OkHttpExtractorDownloader.lastKnownStreamingUserAgent
                ?: OkHttpExtractorDownloader.USER_AGENT
            val httpFactory = OkHttpDataSource.Factory(okHttpClient)
                .setUserAgent(matchingUserAgent)
            return DefaultDataSource.Factory(context, httpFactory)
        }

    fun buildReadWriteCacheDataSourceFactory(): CacheDataSource.Factory {
        val hasSpace = hasEnoughStorageForCaching()
        _lowStorageWarning.value = !hasSpace
        return CacheDataSource.Factory()
            .setCache(simpleCache)
            .setUpstreamDataSourceFactory(upstreamDataSourceFactory)
            .setCacheKeyFactory(keyFactory)
            .setCacheWriteDataSinkFactory(
                if (hasSpace) CacheDataSink.Factory().setCache(simpleCache) else null
            )
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    fun buildCacheOnlyOrUpstreamFactory(): CacheDataSource.Factory {
        return CacheDataSource.Factory()
            .setCache(simpleCache)
            .setUpstreamDataSourceFactory(
                if (networkMonitor.isOnlineNow()) upstreamDataSourceFactory else null
            )
            .setCacheKeyFactory(keyFactory)
            .setCacheWriteDataSinkFactory(null)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    fun updateMaxSize(maxBytes: Long) {
        evictor.updateMaxSize(maxBytes)
    }

    suspend fun totalCacheBytes(): Long = withContext(Dispatchers.IO) {
        runCatching { simpleCache.cacheSpace }.getOrDefault(0L)
    }

    fun hasEnoughStorageForCaching(): Boolean {
        return runCatching {
            val stat = StatFs(context.cacheDir.absolutePath)
            stat.availableBytes > 200L * 1024L * 1024L // require > 200 MB free
        }.getOrDefault(true)
    }

    fun getCachedBytesForKey(cacheKey: String): Long {
        return runCatching {
            simpleCache.getCachedBytes(cacheKey, 0L, Long.MAX_VALUE)
        }.getOrDefault(0L)
    }

    fun isKeyFullyCached(cacheKey: String, expectedTotalBytes: Long): Boolean {
        if (expectedTotalBytes <= 0L) {
            val contentLength = androidx.media3.datasource.cache.ContentMetadata.getContentLength(
                simpleCache.getContentMetadata(cacheKey)
            )
            if (contentLength <= 0L) return false
            return simpleCache.isCached(cacheKey, 0L, contentLength)
        }
        return simpleCache.isCached(cacheKey, 0L, expectedTotalBytes)
    }

    suspend fun getCacheStatusForVideo(videoId: String): CacheStatus = withContext(Dispatchers.IO) {
        val meta = cachedStreamDao.getByVideoId(videoId) ?: return@withContext CacheStatus.NONE
        val vKey = if (meta.videoItag > 0) YtMaxFormatters.buildCacheKey(videoId, meta.videoItag, "video") else null
        val aKey = if (meta.audioItag > 0) YtMaxFormatters.buildCacheKey(videoId, meta.audioItag, "audio") else null
        val vBytes = vKey?.let { getCachedBytesForKey(it) } ?: 0L
        val aBytes = aKey?.let { getCachedBytesForKey(it) } ?: 0L
        val totalCached = vBytes + aBytes
        if (totalCached <= 0L) return@withContext CacheStatus.NONE
        if (meta.isFullyCached || (meta.estimatedTotalBytes > 0 && totalCached >= (meta.estimatedTotalBytes * 0.95).toLong())) {
            CacheStatus.FULL
        } else {
            CacheStatus.PARTIAL
        }
    }

    suspend fun recordStreamMetadata(
        details: StreamDetails,
        videoStream: VideoStreamOption?,
        audioStream: AudioStreamOption?
    ) = withContext(Dispatchers.IO) {
        val videoItag = videoStream?.itag ?: -1
        val audioItag = audioStream?.itag ?: -1
        val estBytes = (videoStream?.approxSizeBytes?.coerceAtLeast(0L) ?: 0L) +
            (audioStream?.approxSizeBytes?.coerceAtLeast(0L) ?: 0L)

        val currentBytes = (if (videoItag > 0) getCachedBytesForKey(YtMaxFormatters.buildCacheKey(details.videoId, videoItag, "video")) else 0L) +
            (if (audioItag > 0) getCachedBytesForKey(YtMaxFormatters.buildCacheKey(details.videoId, audioItag, "audio")) else 0L)

        val existing = cachedStreamDao.getByVideoId(details.videoId)
        val fullyCached = (estBytes > 0 && currentBytes >= (estBytes * 0.97).toLong()) ||
            (existing?.isFullyCached == true && existing.videoItag == videoItag && existing.audioItag == audioItag)

        cachedStreamDao.upsert(
            CachedStreamEntity(
                videoId = details.videoId,
                url = details.url,
                title = details.title,
                description = details.description,
                channelName = details.channelName,
                channelUrl = details.channelUrl,
                channelAvatarUrl = details.channelAvatarUrl,
                thumbnailUrl = details.thumbnailUrl,
                durationSec = details.durationSec,
                viewCount = details.viewCount,
                likeCount = details.likeCount,
                uploadedDate = details.uploadedDate,
                videoItag = videoItag,
                audioItag = audioItag,
                videoMimeType = videoStream?.mimeType.orEmpty(),
                audioMimeType = audioStream?.mimeType.orEmpty(),
                qualityLabel = videoStream?.resolution ?: "Audio",
                estimatedTotalBytes = estBytes.coerceAtLeast(existing?.estimatedTotalBytes ?: 0L),
                cachedBytes = currentBytes,
                isFullyCached = fullyCached,
                subtitlesJson = runCatching { json.encodeToString(details.subtitles) }.getOrDefault("[]"),
                chaptersJson = runCatching { json.encodeToString(details.chapters) }.getOrDefault("[]"),
                lastPlayedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun getCachedStreamDetails(videoId: String): StreamDetails? = withContext(Dispatchers.IO) {
        val entity = cachedStreamDao.getByVideoId(videoId) ?: return@withContext null
        val vKey = if (entity.videoItag > 0) YtMaxFormatters.buildCacheKey(videoId, entity.videoItag, "video") else null
        val aKey = if (entity.audioItag > 0) YtMaxFormatters.buildCacheKey(videoId, entity.audioItag, "audio") else null
        val vCached = vKey?.let { getCachedBytesForKey(it) } ?: 0L
        val aCached = aKey?.let { getCachedBytesForKey(it) } ?: 0L
        if (vCached <= 0L && aCached <= 0L) return@withContext null

        val subtitles = runCatching { json.decodeFromString<List<SubtitleOption>>(entity.subtitlesJson) }.getOrDefault(emptyList())
        val chapters = runCatching { json.decodeFromString<List<ChapterItem>>(entity.chaptersJson) }.getOrDefault(emptyList())

        val cachedVideoList = if (entity.videoItag > 0 && vCached > 0L) {
            listOf(
                VideoStreamOption(
                    itag = entity.videoItag,
                    url = "https://cached.ytmax.local/$videoId/${entity.videoItag}",
                    resolution = entity.qualityLabel.ifBlank { "Cached" },
                    height = entity.qualityLabel.filter { it.isDigit() }.toIntOrNull() ?: 720,
                    fps = 30,
                    formatName = "MP4",
                    mimeType = entity.videoMimeType.ifBlank { "video/mp4" },
                    bitrate = 0,
                    isVideoOnly = entity.audioItag > 0,
                    approxSizeBytes = vCached
                )
            )
        } else emptyList()

        val cachedAudioList = if (entity.audioItag > 0 && aCached > 0L) {
            listOf(
                AudioStreamOption(
                    itag = entity.audioItag,
                    url = "https://cached.ytmax.local/$videoId/${entity.audioItag}",
                    formatName = "M4A",
                    mimeType = entity.audioMimeType.ifBlank { "audio/mp4" },
                    averageBitrate = 128,
                    approxSizeBytes = aCached
                )
            )
        } else emptyList()

        StreamDetails(
            videoId = entity.videoId,
            url = entity.url,
            title = entity.title,
            description = entity.description,
            channelName = entity.channelName,
            channelUrl = entity.channelUrl,
            channelAvatarUrl = entity.channelAvatarUrl,
            subscriberCount = -1L,
            thumbnailUrl = entity.thumbnailUrl,
            durationSec = entity.durationSec,
            viewCount = entity.viewCount,
            likeCount = entity.likeCount,
            uploadedDate = entity.uploadedDate,
            isLive = false,
            videoStreams = if (entity.audioItag > 0) cachedVideoList else emptyList(),
            audioStreams = cachedAudioList,
            muxedStreams = if (entity.audioItag <= 0) cachedVideoList else emptyList(),
            subtitles = subtitles,
            chapters = chapters,
            relatedVideos = emptyList(),
            extractedAtMs = entity.lastPlayedAt,
            isOfflineFallback = true
        )
    }

    /**
     * Background full-video prefetcher using Media3 CacheWriter.
     */
    fun preloadFullVideo(
        videoId: String,
        videoStream: VideoStreamOption?,
        audioStream: AudioStreamOption?,
        wifiOnly: Boolean
    ) {
        preloadJob?.cancel()
        preloadJob = scope.launch {
            // Allow active ExoPlayer stream to settle first so CacheWriter never contends on initial spans
            delay(4_000L)
            if (!hasEnoughStorageForCaching()) {
                _lowStorageWarning.value = true
                return@launch
            }
            if (!networkMonitor.isOnlineNow()) return@launch
            if (wifiOnly && !networkMonitor.isWifiNow()) return@launch

            val factory = buildReadWriteCacheDataSourceFactory()
            try {
                if (audioStream != null) {
                    val audioKey = YtMaxFormatters.buildCacheKey(videoId, audioStream.itag, "audio")
                    if (!isKeyFullyCached(audioKey, audioStream.approxSizeBytes)) {
                        val audioSpec = DataSpec.Builder()
                            .setUri(audioStream.url)
                            .setKey(audioKey)
                            .build()
                        CacheWriter(factory.createDataSource(), audioSpec, null, null).cache()
                    }
                }
                if (videoStream != null) {
                    val streamType = if (videoStream.isVideoOnly) "video" else "muxed"
                    val videoKey = YtMaxFormatters.buildCacheKey(videoId, videoStream.itag, streamType)
                    if (!isKeyFullyCached(videoKey, videoStream.approxSizeBytes)) {
                        val videoSpec = DataSpec.Builder()
                            .setUri(videoStream.url)
                            .setKey(videoKey)
                            .build()
                        CacheWriter(factory.createDataSource(), videoSpec, null, null).cache()
                    }
                }
                val totalNow = (videoStream?.let {
                    val st = if (it.isVideoOnly) "video" else "muxed"
                    getCachedBytesForKey(YtMaxFormatters.buildCacheKey(videoId, it.itag, st))
                } ?: 0L) + (audioStream?.let {
                    getCachedBytesForKey(YtMaxFormatters.buildCacheKey(videoId, it.itag, "audio"))
                } ?: 0L)
                cachedStreamDao.updateCacheStats(videoId, totalNow, isFullyCached = true)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Best-effort preload; partial spans remain reusable in SimpleCache
            }
        }
    }

    fun cancelPreload() {
        preloadJob?.cancel()
    }

    fun observeCachedVideos(): Flow<List<CachedVideoSummary>> {
        return cachedStreamDao.observeAll().map { entities ->
            entities.map { entity ->
                val vBytes = if (entity.videoItag > 0) {
                    val b1 = getCachedBytesForKey(YtMaxFormatters.buildCacheKey(entity.videoId, entity.videoItag, "video"))
                    val b2 = getCachedBytesForKey(YtMaxFormatters.buildCacheKey(entity.videoId, entity.videoItag, "muxed"))
                    maxOf(b1, b2)
                } else 0L
                val aBytes = if (entity.audioItag > 0) {
                    getCachedBytesForKey(YtMaxFormatters.buildCacheKey(entity.videoId, entity.audioItag, "audio"))
                } else 0L
                val cachedNow = (vBytes + aBytes).coerceAtLeast(entity.cachedBytes)
                val est = entity.estimatedTotalBytes.coerceAtLeast(cachedNow)
                val pct = if (entity.isFullyCached) 100 else if (est > 0) ((cachedNow * 100L) / est).toInt().coerceIn(0, 99) else 0
                CachedVideoSummary(
                    videoId = entity.videoId,
                    url = entity.url,
                    title = entity.title,
                    channelName = entity.channelName,
                    thumbnailUrl = entity.thumbnailUrl,
                    durationSec = entity.durationSec,
                    cachedBytes = cachedNow,
                    totalEstimatedBytes = est,
                    cachedPercent = pct,
                    isFullyCached = entity.isFullyCached || pct >= 98,
                    videoItag = entity.videoItag,
                    audioItag = entity.audioItag,
                    lastPlayedAt = entity.lastPlayedAt
                )
            }
        }.flowOn(Dispatchers.IO)
    }

    suspend fun removeCachedVideo(videoId: String) = withContext(Dispatchers.IO) {
        val entity = cachedStreamDao.getByVideoId(videoId)
        if (entity != null) {
            if (entity.videoItag > 0) {
                simpleCache.removeResource(YtMaxFormatters.buildCacheKey(videoId, entity.videoItag, "video"))
                simpleCache.removeResource(YtMaxFormatters.buildCacheKey(videoId, entity.videoItag, "muxed"))
            }
            if (entity.audioItag > 0) {
                simpleCache.removeResource(YtMaxFormatters.buildCacheKey(videoId, entity.audioItag, "audio"))
            }
        }
        cachedStreamDao.deleteByVideoId(videoId)
    }

    suspend fun clearAllCache() = withContext(Dispatchers.IO) {
        preloadJob?.cancel()
        simpleCache.keys.toList().forEach { key ->
            runCatching { simpleCache.removeResource(key) }
        }
        cachedStreamDao.clearAll()
    }

    /**
     * Promotes a fully cached video into a permanent offline Download exempt from LRU eviction.
     */
    suspend fun promoteCachedToDownload(videoId: String): Boolean = withContext(Dispatchers.IO) {
        val entity = cachedStreamDao.getByVideoId(videoId) ?: return@withContext false
        val downloadsDir = File(context.filesDir, "downloads").apply { mkdirs() }
        val safeName = YtMaxFormatters.sanitizeFileName(entity.title)

        val videoKey = YtMaxFormatters.buildCacheKey(videoId, entity.videoItag, "video")
        val muxedKey = YtMaxFormatters.buildCacheKey(videoId, entity.videoItag, "muxed")
        val audioKey = YtMaxFormatters.buildCacheKey(videoId, entity.audioItag, "audio")

        val hasMuxed = entity.videoItag > 0 && getCachedBytesForKey(muxedKey) > 0L
        val hasVideo = entity.videoItag > 0 && getCachedBytesForKey(videoKey) > 0L
        val hasAudio = entity.audioItag > 0 && getCachedBytesForKey(audioKey) > 0L

        val outFile: File? = when {
            hasMuxed -> {
                val target = File(downloadsDir, "${safeName}_${videoId}.mp4")
                exportCachedKeyToFile(muxedKey, target)
                target
            }
            hasVideo && hasAudio -> {
                val tempV = File(context.cacheDir, "promote_v_${videoId}.mp4")
                val tempA = File(context.cacheDir, "promote_a_${videoId}.m4a")
                val target = File(downloadsDir, "${safeName}_${videoId}.mp4")
                exportCachedKeyToFile(videoKey, tempV)
                exportCachedKeyToFile(audioKey, tempA)
                val muxedOk = runCatching {
                    com.example.data.download.MediaMuxerHelper.muxVideoAndAudio(tempV, tempA, target)
                }.getOrDefault(false)
                tempV.delete()
                tempA.delete()
                if (muxedOk) target else null
            }
            hasAudio -> {
                val target = File(downloadsDir, "${safeName}_${videoId}.m4a")
                exportCachedKeyToFile(audioKey, target)
                target
            }
            else -> null
        }

        if (outFile == null || !outFile.exists() || outFile.length() == 0L) return@withContext false

        downloadDao.insert(
            DownloadEntity(
                videoId = videoId,
                url = entity.url,
                title = entity.title,
                channelName = entity.channelName,
                thumbnailUrl = entity.thumbnailUrl,
                durationSec = entity.durationSec,
                qualityLabel = entity.qualityLabel.ifBlank { "Cached" },
                videoItag = entity.videoItag.takeIf { it > 0 },
                audioItag = entity.audioItag.takeIf { it > 0 },
                audioOnly = !hasMuxed && !hasVideo,
                status = DownloadStatus.COMPLETED,
                progress = 100,
                downloadedBytes = outFile.length(),
                totalBytes = outFile.length(),
                localFilePath = outFile.absolutePath
            )
        )
        true
    }

    private fun exportCachedKeyToFile(cacheKey: String, outputFile: File) {
        val dataSource = CacheDataSource.Factory()
            .setCache(simpleCache)
            .setUpstreamDataSourceFactory(null)
            .setCacheKeyFactory(keyFactory)
            .createDataSource()
        val spec = DataSpec.Builder()
            .setUri("https://cached.ytmax.local/$cacheKey")
            .setKey(cacheKey)
            .build()
        dataSource.open(spec)
        FileOutputStream(outputFile).use { fos ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val read = dataSource.read(buf, 0, buf.size)
                if (read <= 0) break
                fos.write(buf, 0, read)
            }
        }
        dataSource.close()
    }
}
