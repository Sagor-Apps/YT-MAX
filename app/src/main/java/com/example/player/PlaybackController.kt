package com.example.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import com.example.data.cache.YtMaxCacheManager
import com.example.data.local.dao.DownloadDao
import com.example.data.local.prefs.SettingsDataStore
import com.example.data.repository.LibraryRepository
import com.example.data.repository.SponsorBlockRepository
import com.example.data.repository.StreamRepository
import com.example.domain.model.AppError
import com.example.domain.model.AppSettings
import com.example.domain.model.AudioStreamOption
import com.example.domain.model.LoopMode
import com.example.domain.model.PlaybackQueueItem
import com.example.domain.model.SponsorAction
import com.example.domain.model.SponsorSegment
import com.example.domain.model.StreamDetails
import com.example.domain.model.SubtitleOption
import com.example.domain.model.UiResult
import com.example.domain.model.VideoItem
import com.example.domain.model.VideoStreamOption
import com.example.util.NetworkMonitor
import com.example.util.YtMaxFormatters
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class PlayerUiState(
    val hasActiveVideo: Boolean = false,
    val isExpanded: Boolean = false,
    val isInPipMode: Boolean = false,
    val currentVideoId: String = "",
    val streamDetails: StreamDetails? = null,
    val isLoading: Boolean = false,
    val error: AppError? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val selectedVideoStream: VideoStreamOption? = null,
    val selectedAudioStream: AudioStreamOption? = null,
    val selectedSubtitle: SubtitleOption? = null,
    val isAudioOnly: Boolean = false,
    val isPlayingOfflineDownload: Boolean = false,
    val queue: List<PlaybackQueueItem> = emptyList(),
    val queueIndex: Int = -1,
    val shuffleEnabled: Boolean = false,
    val loopMode: LoopMode = LoopMode.OFF,
    val sponsorSegments: List<SponsorSegment> = emptyList(),
    val activeSkipPromptSegment: SponsorSegment? = null,
    val sleepTimerRemainingMs: Long? = null
)

sealed interface PlayerEvent {
    data class SponsorAutoSkipped(val segment: SponsorSegment, val returnPositionMs: Long) : PlayerEvent
    data class ShowMessage(val message: String) : PlayerEvent
}

@OptIn(UnstableApi::class)
@Singleton
class PlaybackController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val streamRepository: StreamRepository,
    private val libraryRepository: LibraryRepository,
    private val sponsorBlockRepository: SponsorBlockRepository,
    private val cacheManager: YtMaxCacheManager,
    private val downloadDao: DownloadDao,
    private val settingsDataStore: SettingsDataStore,
    private val networkMonitor: NetworkMonitor
) {
    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        _uiState.update {
            it.copy(
                isLoading = false,
                isBuffering = false,
                error = it.error ?: AppError.Unknown(throwable.localizedMessage ?: "Playback error")
            )
        }
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + exceptionHandler)

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<PlayerEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<PlayerEvent> = _events.asSharedFlow()

    private var settings: AppSettings = AppSettings()
    private var exoPlayer: ExoPlayer? = null
    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var loadJob: Job? = null
    private var expiryRetryAttempted = false
    @Volatile
    private var isAppInForeground = true
    private val skippedSegmentIds = mutableSetOf<String>()

    init {
        scope.launch {
            settingsDataStore.settings.collect { newSettings ->
                settings = newSettings
                cacheManager.updateMaxSize(newSettings.cacheMaxSizeBytes)
                streamRepository.updateRegion(newSettings.contentLanguage, newSettings.contentCountry)
            }
        }
    }

    fun isBackgroundPlayEnabled(): Boolean = settings.backgroundPlayEnabled

    fun getOrCreatePlayer(): ExoPlayer {
        exoPlayer?.let { return it }
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 50_000, 1_500, 3_000)
            .build()
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        return ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttrs, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .apply {
                addListener(playerListener)
                exoPlayer = this
            }
    }

    private fun startPlaybackServiceIfNeeded() {
        if (PlaybackService.isRunning || !isAppInForeground) return
        runCatching {
            val intent = Intent(context, PlaybackService::class.java)
            context.startService(intent)
        }
    }

    fun onAppForegrounded() {
        isAppInForeground = true
    }

    fun playVideo(
        video: VideoItem,
        queue: List<VideoItem>? = null,
        expandPlayer: Boolean = true
    ) {
        val queueItems = (queue ?: listOf(video)).map {
            PlaybackQueueItem(
                videoId = it.id,
                url = it.url,
                title = it.displayTitle,
                channelName = it.channelName,
                thumbnailUrl = it.displayThumbnail,
                durationSec = it.durationSec
            )
        }
        val idx = queueItems.indexOfFirst { it.videoId == video.id }.coerceAtLeast(0)
        _uiState.update {
            it.copy(
                hasActiveVideo = true,
                isExpanded = expandPlayer,
                queue = queueItems,
                queueIndex = idx
            )
        }
        loadAndPlayCurrentQueueItem(forceRefresh = false)
    }

    fun playQueueItem(index: Int, expand: Boolean = true) {
        val q = _uiState.value.queue
        if (index !in q.indices) return
        _uiState.update {
            it.copy(
                hasActiveVideo = true,
                isExpanded = expand,
                queueIndex = index
            )
        }
        loadAndPlayCurrentQueueItem(forceRefresh = false)
    }

    fun addToQueue(video: VideoItem) {
        val item = PlaybackQueueItem(
            videoId = video.id,
            url = video.url,
            title = video.displayTitle,
            channelName = video.channelName,
            thumbnailUrl = video.displayThumbnail,
            durationSec = video.durationSec
        )
        _uiState.update { state ->
            if (!state.hasActiveVideo) {
                state.copy(hasActiveVideo = true, queue = listOf(item), queueIndex = 0)
            } else {
                state.copy(queue = state.queue + item)
            }
        }
        if (_uiState.value.queue.size == 1 && _uiState.value.streamDetails == null) {
            loadAndPlayCurrentQueueItem(forceRefresh = false)
        }
        scope.launch { _events.emit(PlayerEvent.ShowMessage("Added to queue")) }
    }

    fun playNext(video: VideoItem) {
        val item = PlaybackQueueItem(
            videoId = video.id,
            url = video.url,
            title = video.displayTitle,
            channelName = video.channelName,
            thumbnailUrl = video.displayThumbnail,
            durationSec = video.durationSec
        )
        val state = _uiState.value
        if (!state.hasActiveVideo || state.queue.isEmpty()) {
            playVideo(video, expandPlayer = false)
            return
        }
        val insertIdx = (state.queueIndex + 1).coerceAtMost(state.queue.size)
        val updated = state.queue.toMutableList().apply { add(insertIdx, item) }
        _uiState.update { it.copy(queue = updated) }
        scope.launch { _events.emit(PlayerEvent.ShowMessage("Queued to play next")) }
    }

    fun removeFromQueue(index: Int) {
        val state = _uiState.value
        if (index !in state.queue.indices || index == state.queueIndex) return
        val updated = state.queue.toMutableList().apply { removeAt(index) }
        val newIdx = if (index < state.queueIndex) state.queueIndex - 1 else state.queueIndex
        _uiState.update { it.copy(queue = updated, queueIndex = newIdx) }
    }

    fun setExpanded(expanded: Boolean) {
        _uiState.update { it.copy(isExpanded = expanded) }
    }

    fun setInPipMode(inPip: Boolean) {
        _uiState.update { it.copy(isInPipMode = inPip) }
    }

    fun dismissMiniPlayer() {
        saveCurrentPositionSync()
        cacheManager.cancelPreload()
        loadJob?.cancel()
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        positionTickerJob?.cancel()
        runCatching {
            context.stopService(Intent(context, PlaybackService::class.java))
        }
        _uiState.update { PlayerUiState() }
    }

    fun retryCurrent() {
        loadAndPlayCurrentQueueItem(forceRefresh = true)
    }

    private fun loadAndPlayCurrentQueueItem(forceRefresh: Boolean) {
        val state = _uiState.value
        val currentItem = state.queue.getOrNull(state.queueIndex) ?: return
        loadJob?.cancel()
        cacheManager.cancelPreload()
        skippedSegmentIds.clear()
        expiryRetryAttempted = false

        loadJob = scope.launch {
            _uiState.update {
                it.copy(
                    currentVideoId = currentItem.videoId,
                    isLoading = true,
                    error = null,
                    activeSkipPromptSegment = null
                )
            }

            // 1. Check permanent offline download first!
            val completedDownload = withContext(Dispatchers.IO) {
                downloadDao.getCompletedByVideoId(currentItem.videoId)
            }
            val savedPositionMs = withContext(Dispatchers.IO) {
                libraryRepository.getSavedPositionMs(currentItem.videoId)
            }

            if (completedDownload != null && !completedDownload.localFilePath.isNullOrBlank()) {
                val file = File(completedDownload.localFilePath)
                if (file.exists() && file.length() > 0) {
                    val offlineDetails = StreamDetails(
                        videoId = completedDownload.videoId,
                        url = completedDownload.url,
                        title = completedDownload.title,
                        description = "Playing from offline downloads.",
                        channelName = completedDownload.channelName,
                        channelUrl = "",
                        channelAvatarUrl = "",
                        subscriberCount = -1L,
                        thumbnailUrl = completedDownload.thumbnailUrl,
                        durationSec = completedDownload.durationSec,
                        viewCount = -1L,
                        likeCount = -1L,
                        uploadedDate = "",
                        isLive = false,
                        videoStreams = emptyList(),
                        audioStreams = emptyList(),
                        muxedStreams = emptyList(),
                        subtitles = emptyList(),
                        chapters = emptyList(),
                        relatedVideos = emptyList(),
                        isOfflineFallback = true
                    )
                    val segments = sponsorBlockRepository.getSegments(
                        currentItem.videoId,
                        settings.sponsorBlockEnabled,
                        settings.sponsorBlockActions
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            streamDetails = offlineDetails,
                            isPlayingOfflineDownload = true,
                            isAudioOnly = completedDownload.audioOnly,
                            sponsorSegments = segments
                        )
                    }
                    playLocalFile(file, offlineDetails, savedPositionMs)
                    return@launch
                }
            }

            // 2. Resolve via cache-first StreamRepository
            when (val res = streamRepository.getStreamDetails(
                videoUrlOrId = currentItem.url.ifBlank { currentItem.videoId },
                rydEnabled = settings.rydEnabled,
                deArrowEnabled = settings.deArrowEnabled,
                forceRefresh = forceRefresh
            )) {
                is UiResult.Success -> {
                    val details = res.data
                    val segments = sponsorBlockRepository.getSegments(
                        details.videoId,
                        settings.sponsorBlockEnabled,
                        settings.sponsorBlockActions
                    )
                    val targetHeight = if (networkMonitor.isWifiNow()) {
                        settings.defaultWifiQualityHeight
                    } else {
                        settings.defaultMobileQualityHeight
                    }
                    val chosenVideo = pickBestVideoStream(details, targetHeight)
                    val chosenAudio = pickBestAudioStream(details)

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            streamDetails = details,
                            selectedVideoStream = chosenVideo,
                            selectedAudioStream = chosenAudio,
                            selectedSubtitle = null,
                            isPlayingOfflineDownload = false,
                            playbackSpeed = settings.defaultPlaybackSpeed,
                            sponsorSegments = segments
                        )
                    }

                    prepareAndPlayStreams(
                        details = details,
                        videoStream = chosenVideo,
                        audioStream = chosenAudio,
                        subtitle = null,
                        audioOnly = _uiState.value.isAudioOnly,
                        startPositionMs = savedPositionMs
                    )

                    // Save watch history & cache metadata
                    withContext(Dispatchers.IO) {
                        libraryRepository.recordWatchProgress(
                            video = VideoItem(
                                id = details.videoId,
                                url = details.url,
                                title = details.title,
                                channelName = details.channelName,
                                channelUrl = details.channelUrl,
                                thumbnailUrl = details.thumbnailUrl,
                                durationSec = details.durationSec
                            ),
                            positionMs = savedPositionMs,
                            incrementPlayCount = true,
                            pauseHistory = settings.pauseWatchHistory
                        )
                        if (!details.isLive) {
                            cacheManager.recordStreamMetadata(details, chosenVideo, chosenAudio)
                        }
                    }

                    if (!details.isLive && settings.cacheFullVideoWhilePlaying && !details.isOfflineFallback) {
                        cacheManager.preloadFullVideo(
                            videoId = details.videoId,
                            videoStream = chosenVideo,
                            audioStream = chosenAudio,
                            wifiOnly = settings.cacheFullWifiOnly
                        )
                    }
                }
                is UiResult.Error -> {
                    if (res.error is AppError.ContentUnavailable) {
                        scope.launch(Dispatchers.IO) {
                            libraryRepository.markVideoUnavailable(currentItem.videoId)
                        }
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = res.error
                        )
                    }
                }
                UiResult.Loading -> Unit
            }
        }
    }

    private fun playLocalFile(file: File, details: StreamDetails, startPositionMs: Long) {
        startPlaybackServiceIfNeeded()
        val player = getOrCreatePlayer()
        val metadata = buildMediaMetadata(details)
        val item = MediaItem.Builder()
            .setUri(Uri.fromFile(file))
            .setMediaId(details.videoId)
            .setMediaMetadata(metadata)
            .build()
        val source = ProgressiveMediaSource.Factory(DefaultDataSource.Factory(context))
            .createMediaSource(item)
        player.setMediaSource(source)
        player.playbackParameters = PlaybackParameters(_uiState.value.playbackSpeed)
        player.prepare()
        if (startPositionMs > 2000L && details.durationSec > 0 && startPositionMs < details.durationSec * 1000L - 5000L) {
            player.seekTo(startPositionMs)
        }
        player.playWhenReady = true
        startPositionTicker()
    }

    private fun prepareAndPlayStreams(
        details: StreamDetails,
        videoStream: VideoStreamOption?,
        audioStream: AudioStreamOption?,
        subtitle: SubtitleOption?,
        audioOnly: Boolean,
        startPositionMs: Long
    ) {
        startPlaybackServiceIfNeeded()
        val player = getOrCreatePlayer()
        val cacheFactory = if (details.isOfflineFallback) {
            cacheManager.buildCacheOnlyOrUpstreamFactory()
        } else {
            cacheManager.buildReadWriteCacheDataSourceFactory()
        }
        val metadata = buildMediaMetadata(details)

        val mediaSource = when {
            details.isLive && !details.hlsUrl.isNullOrBlank() -> {
                val item = MediaItem.Builder()
                    .setUri(details.hlsUrl)
                    .setMediaId(details.videoId)
                    .setMediaMetadata(metadata)
                    .build()
                HlsMediaSource.Factory(cacheManager.upstreamDataSourceFactory).createMediaSource(item)
            }
            details.isLive && !details.dashManifestUrl.isNullOrBlank() -> {
                val item = MediaItem.Builder()
                    .setUri(details.dashManifestUrl)
                    .setMediaId(details.videoId)
                    .setMediaMetadata(metadata)
                    .build()
                DashMediaSource.Factory(cacheManager.upstreamDataSourceFactory).createMediaSource(item)
            }
            audioOnly && audioStream != null -> {
                val audioKey = YtMaxFormatters.buildCacheKey(details.videoId, audioStream.itag, "audio")
                val audioItem = MediaItem.Builder()
                    .setUri(audioStream.url)
                    .setMediaId(details.videoId)
                    .setCustomCacheKey(audioKey)
                    .setMediaMetadata(metadata)
                    .build()
                ProgressiveMediaSource.Factory(cacheFactory).createMediaSource(audioItem)
            }
            videoStream != null && videoStream.isVideoOnly && audioStream != null -> {
                val vKey = YtMaxFormatters.buildCacheKey(details.videoId, videoStream.itag, "video")
                val aKey = YtMaxFormatters.buildCacheKey(details.videoId, audioStream.itag, "audio")
                val vItem = MediaItem.Builder()
                    .setUri(videoStream.url)
                    .setMediaId(details.videoId)
                    .setCustomCacheKey(vKey)
                    .setMediaMetadata(metadata)
                    .build()
                val aItem = MediaItem.Builder()
                    .setUri(audioStream.url)
                    .setCustomCacheKey(aKey)
                    .build()
                val vSource = ProgressiveMediaSource.Factory(cacheFactory).createMediaSource(vItem)
                val aSource = ProgressiveMediaSource.Factory(cacheFactory).createMediaSource(aItem)
                MergingMediaSource(true, vSource, aSource)
            }
            videoStream != null -> {
                val mKey = YtMaxFormatters.buildCacheKey(details.videoId, videoStream.itag, "muxed")
                val item = MediaItem.Builder()
                    .setUri(videoStream.url)
                    .setMediaId(details.videoId)
                    .setCustomCacheKey(mKey)
                    .setMediaMetadata(metadata)
                    .build()
                ProgressiveMediaSource.Factory(cacheFactory).createMediaSource(item)
            }
            audioStream != null -> {
                val aKey = YtMaxFormatters.buildCacheKey(details.videoId, audioStream.itag, "audio")
                val item = MediaItem.Builder()
                    .setUri(audioStream.url)
                    .setMediaId(details.videoId)
                    .setCustomCacheKey(aKey)
                    .setMediaMetadata(metadata)
                    .build()
                ProgressiveMediaSource.Factory(cacheFactory).createMediaSource(item)
            }
            else -> {
                _uiState.update { it.copy(error = AppError.ExtractionFailed("No playable streams found")) }
                return
            }
        }

        val finalSource = if (subtitle != null && !audioOnly) {
            val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(subtitle.url))
                .setMimeType(subtitle.mimeType.ifBlank { MimeTypes.TEXT_VTT })
                .setLanguage(subtitle.languageTag)
                .setLabel(subtitle.displayName)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            val subSource = SingleSampleMediaSource.Factory(cacheManager.upstreamDataSourceFactory)
                .createMediaSource(subConfig, C.TIME_UNSET)
            MergingMediaSource(mediaSource, subSource)
        } else {
            mediaSource
        }

        player.setMediaSource(finalSource)
        player.playbackParameters = PlaybackParameters(_uiState.value.playbackSpeed)
        player.prepare()
        if (startPositionMs > 2000L && details.durationSec > 0 && startPositionMs < details.durationSec * 1000L - 5000L) {
            player.seekTo(startPositionMs)
        }
        player.playWhenReady = true
        startPositionTicker()
    }

    private fun buildMediaMetadata(details: StreamDetails): MediaMetadata {
        return MediaMetadata.Builder()
            .setTitle(details.title)
            .setArtist(details.channelName)
            .setArtworkUri(details.thumbnailUrl.takeIf { it.isNotBlank() }?.let { Uri.parse(it) })
            .build()
    }

    private fun pickBestVideoStream(details: StreamDetails, preferredHeight: Int): VideoStreamOption? {
        val adaptive = details.videoStreams.filter { it.mimeType.contains("mp4", true) || it.formatName.contains("mp4", true) }
            .ifEmpty { details.videoStreams }
        val pool = adaptive.ifEmpty { details.muxedStreams }
        if (pool.isEmpty()) return null
        return pool.filter { it.height <= preferredHeight }.maxByOrNull { it.height }
            ?: pool.minByOrNull { it.height }
    }

    private fun pickBestAudioStream(details: StreamDetails): AudioStreamOption? {
        val m4a = details.audioStreams.filter { it.mimeType.contains("mp4", true) || it.formatName.contains("m4a", true) }
        return (m4a.ifEmpty { details.audioStreams }).maxByOrNull { it.averageBitrate }
    }

    // --- Interactive Controls ---
    fun togglePlayPause() {
        val p = getOrCreatePlayer()
        if (p.isPlaying) p.pause() else p.play()
    }

    fun seekTo(positionMs: Long) {
        getOrCreatePlayer().seekTo(positionMs.coerceAtLeast(0L))
        _uiState.update { it.copy(currentPositionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun seekBy(deltaMs: Long) {
        val p = getOrCreatePlayer()
        val target = (p.currentPosition + deltaMs).coerceIn(0L, p.duration.coerceAtLeast(0L))
        seekTo(target)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 3.0f)
        getOrCreatePlayer().playbackParameters = PlaybackParameters(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped) }
    }

    fun selectVideoQuality(option: VideoStreamOption) {
        val details = _uiState.value.streamDetails ?: return
        val pos = getOrCreatePlayer().currentPosition
        _uiState.update { it.copy(selectedVideoStream = option, isAudioOnly = false) }
        prepareAndPlayStreams(
            details = details,
            videoStream = option,
            audioStream = _uiState.value.selectedAudioStream,
            subtitle = _uiState.value.selectedSubtitle,
            audioOnly = false,
            startPositionMs = pos
        )
        scope.launch(Dispatchers.IO) {
            cacheManager.recordStreamMetadata(details, option, _uiState.value.selectedAudioStream)
        }
    }

    fun selectAudioStream(option: AudioStreamOption) {
        val details = _uiState.value.streamDetails ?: return
        val pos = getOrCreatePlayer().currentPosition
        _uiState.update { it.copy(selectedAudioStream = option) }
        prepareAndPlayStreams(
            details = details,
            videoStream = _uiState.value.selectedVideoStream,
            audioStream = option,
            subtitle = _uiState.value.selectedSubtitle,
            audioOnly = _uiState.value.isAudioOnly,
            startPositionMs = pos
        )
    }

    fun selectSubtitle(option: SubtitleOption?) {
        val details = _uiState.value.streamDetails ?: return
        val pos = getOrCreatePlayer().currentPosition
        _uiState.update { it.copy(selectedSubtitle = option) }
        prepareAndPlayStreams(
            details = details,
            videoStream = _uiState.value.selectedVideoStream,
            audioStream = _uiState.value.selectedAudioStream,
            subtitle = option,
            audioOnly = _uiState.value.isAudioOnly,
            startPositionMs = pos
        )
    }

    fun toggleAudioOnlyMode() {
        val details = _uiState.value.streamDetails ?: return
        if (_uiState.value.isPlayingOfflineDownload) {
            val newAudioOnly = !_uiState.value.isAudioOnly
            val player = getOrCreatePlayer()
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, newAudioOnly)
                .build()
            _uiState.update { it.copy(isAudioOnly = newAudioOnly) }
            return
        }
        val pos = getOrCreatePlayer().currentPosition
        val newAudioOnly = !_uiState.value.isAudioOnly
        _uiState.update { it.copy(isAudioOnly = newAudioOnly) }
        prepareAndPlayStreams(
            details = details,
            videoStream = _uiState.value.selectedVideoStream,
            audioStream = _uiState.value.selectedAudioStream,
            subtitle = _uiState.value.selectedSubtitle,
            audioOnly = newAudioOnly,
            startPositionMs = pos
        )
    }

    fun toggleShuffle() {
        _uiState.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleLoopMode() {
        _uiState.update {
            val next = when (it.loopMode) {
                LoopMode.OFF -> LoopMode.ALL
                LoopMode.ALL -> LoopMode.ONE
                LoopMode.ONE -> LoopMode.OFF
            }
            getOrCreatePlayer().repeatMode = when (next) {
                LoopMode.OFF -> Player.REPEAT_MODE_OFF
                LoopMode.ALL -> Player.REPEAT_MODE_OFF // managed by queue
                LoopMode.ONE -> Player.REPEAT_MODE_ONE
            }
            it.copy(loopMode = next)
        }
    }

    fun skipNext() {
        val state = _uiState.value
        if (state.queue.isEmpty()) return
        val nextIdx = if (state.shuffleEnabled && state.queue.size > 1) {
            (state.queue.indices - state.queueIndex).random()
        } else if (state.queueIndex + 1 < state.queue.size) {
            state.queueIndex + 1
        } else if (state.loopMode == LoopMode.ALL) {
            0
        } else {
            return
        }
        if (nextIdx == state.queueIndex && state.streamDetails != null) {
            seekTo(0L)
            getOrCreatePlayer().play()
            return
        }
        playQueueItem(nextIdx, expand = state.isExpanded)
    }

    fun skipPrevious() {
        val player = getOrCreatePlayer()
        if (player.currentPosition > 4000L) {
            seekTo(0L)
            return
        }
        val state = _uiState.value
        if (state.queueIndex > 0) {
            playQueueItem(state.queueIndex - 1, expand = state.isExpanded)
        } else {
            seekTo(0L)
        }
    }

    fun skipActiveSegment(segment: SponsorSegment) {
        skippedSegmentIds.add(segment.uuid)
        seekTo(segment.endMs)
        _uiState.update { it.copy(activeSkipPromptSegment = null) }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _uiState.update { it.copy(sleepTimerRemainingMs = null) }
            return
        }
        val totalMs = minutes * 60_000L
        _uiState.update { it.copy(sleepTimerRemainingMs = totalMs) }
        sleepTimerJob = scope.launch {
            var remaining = totalMs
            while (remaining > 0L) {
                delay(1000L)
                remaining -= 1000L
                _uiState.update { it.copy(sleepTimerRemainingMs = remaining.coerceAtLeast(0L)) }
            }
            getOrCreatePlayer().pause()
            _uiState.update { it.copy(sleepTimerRemainingMs = null) }
            _events.emit(PlayerEvent.ShowMessage("Sleep timer paused playback"))
        }
    }

    fun onAppBackgrounded() {
        isAppInForeground = false
        saveCurrentPositionSync()
        if (!settings.backgroundPlayEnabled && !_uiState.value.isInPipMode) {
            exoPlayer?.pause()
        }
    }

    private fun saveCurrentPositionSync() {
        val state = _uiState.value
        val details = state.streamDetails ?: return
        val pos = exoPlayer?.currentPosition ?: state.currentPositionMs
        scope.launch(Dispatchers.IO) {
            runCatching {
                libraryRepository.recordWatchProgress(
                    video = VideoItem(
                        id = details.videoId,
                        url = details.url,
                        title = details.title,
                        channelName = details.channelName,
                        channelUrl = details.channelUrl,
                        thumbnailUrl = details.thumbnailUrl,
                        durationSec = details.durationSec
                    ),
                    positionMs = pos,
                    incrementPlayCount = false,
                    pauseHistory = settings.pauseWatchHistory
                )
            }
        }
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch {
            var saveTick = 0
            while (true) {
                val player = exoPlayer
                if (player != null) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.coerceAtLeast(0L)
                    val buf = player.bufferedPosition.coerceAtLeast(0L)
                    _uiState.update {
                        it.copy(
                            currentPositionMs = pos,
                            durationMs = dur,
                            bufferedPositionMs = buf,
                            isPlaying = player.isPlaying
                        )
                    }
                    checkSponsorSegments(pos)
                    saveTick++
                    if (saveTick >= 10 && player.isPlaying) {
                        saveTick = 0
                        saveCurrentPositionSync()
                    }
                }
                delay(500L)
            }
        }
    }

    private fun checkSponsorSegments(positionMs: Long) {
        val state = _uiState.value
        if (!settings.sponsorBlockEnabled || state.sponsorSegments.isEmpty()) return
        val hit = state.sponsorSegments.firstOrNull { seg ->
            positionMs in seg.startMs until (seg.endMs - 500L)
        }
        if (hit == null) {
            if (state.activeSkipPromptSegment != null) {
                _uiState.update { it.copy(activeSkipPromptSegment = null) }
            }
            return
        }
        when (hit.action) {
            SponsorAction.AUTO_SKIP -> {
                if (skippedSegmentIds.add(hit.uuid)) {
                    val returnPos = positionMs
                    seekTo(hit.endMs)
                    scope.launch {
                        _events.emit(PlayerEvent.SponsorAutoSkipped(hit, returnPos))
                    }
                }
            }
            SponsorAction.SHOW_SKIP_BUTTON -> {
                if (hit.uuid !in skippedSegmentIds && state.activeSkipPromptSegment?.uuid != hit.uuid) {
                    _uiState.update { it.copy(activeSkipPromptSegment = hit) }
                }
            }
            SponsorAction.SEEKBAR_ONLY, SponsorAction.DISABLED -> Unit
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (!isPlaying) saveCurrentPositionSync()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _uiState.update { it.copy(isBuffering = playbackState == Player.STATE_BUFFERING) }
            if (playbackState == Player.STATE_ENDED) {
                val state = _uiState.value
                if (state.loopMode == LoopMode.ONE) return
                val hasNext = state.queueIndex + 1 < state.queue.size || state.loopMode == LoopMode.ALL
                if (hasNext) {
                    skipNext()
                } else if (settings.autoplayNext) {
                    val nextRelated = state.streamDetails?.relatedVideos?.firstOrNull()
                    if (nextRelated != null) {
                        playVideo(nextRelated, queue = listOf(nextRelated), expandPlayer = state.isExpanded)
                    }
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            // Stream-URL expiry strategy: re-extract once automatically on HTTP 403/410/IO failure
            if (!expiryRetryAttempted && networkMonitor.isOnlineNow() && !_uiState.value.isPlayingOfflineDownload) {
                expiryRetryAttempted = true
                scope.launch {
                    _events.emit(PlayerEvent.ShowMessage("Stream URL expired. Refreshing…"))
                }
                loadAndPlayCurrentQueueItem(forceRefresh = true)
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isBuffering = false,
                        error = AppError.ExtractionFailed(error.localizedMessage ?: "Playback failed")
                    )
                }
            }
        }
    }
}
