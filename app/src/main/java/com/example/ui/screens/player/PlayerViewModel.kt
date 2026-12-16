package com.example.ui.screens.player

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.download.DownloadManagerController
import com.example.data.local.prefs.SettingsDataStore
import com.example.data.repository.LibraryRepository
import com.example.data.repository.StreamRepository
import com.example.domain.model.AppError
import com.example.domain.model.AppSettings
import com.example.domain.model.AudioStreamOption
import com.example.domain.model.CommentItem
import com.example.domain.model.CommentSortMode
import com.example.domain.model.SponsorSegment
import com.example.domain.model.SubtitleOption
import com.example.domain.model.UiResult
import com.example.domain.model.UserPlaylist
import com.example.domain.model.VideoItem
import com.example.domain.model.VideoStreamOption
import com.example.player.PlaybackController
import com.example.player.PlayerEvent
import com.example.player.PlayerUiState
import com.example.util.YtMaxFormatters
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.Page
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    val playbackController: PlaybackController,
    private val streamRepository: StreamRepository,
    private val libraryRepository: LibraryRepository,
    private val downloadManagerController: DownloadManagerController,
    settingsDataStore: SettingsDataStore
) : ViewModel() {

    val playerUiState: StateFlow<PlayerUiState> = playbackController.uiState
    val playerEvents: SharedFlow<PlayerEvent> = playbackController.events

    val settings: StateFlow<AppSettings> = settingsDataStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val playlists: StateFlow<List<UserPlaylist>> = libraryRepository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val isSubscribed: StateFlow<Boolean> = playerUiState
        .map { it.streamDetails?.channelUrl.orEmpty() }
        .flatMapLatest { url ->
            if (url.isBlank()) flowOf(false) else libraryRepository.observeIsSubscribed(url)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _comments = MutableStateFlow<List<CommentItem>>(emptyList())
    val comments: StateFlow<List<CommentItem>> = _comments.asStateFlow()

    private val _commentsLoading = MutableStateFlow(false)
    val commentsLoading: StateFlow<Boolean> = _commentsLoading.asStateFlow()

    private val _commentsError = MutableStateFlow<AppError?>(null)
    val commentsError: StateFlow<AppError?> = _commentsError.asStateFlow()

    private val _commentSortMode = MutableStateFlow(CommentSortMode.TOP)
    val commentSortMode: StateFlow<CommentSortMode> = _commentSortMode.asStateFlow()

    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val uiMessages: SharedFlow<String> = _uiMessages.asSharedFlow()

    private var commentsNextPage: Page? = null
    private var loadedCommentsVideoId: String? = null

    fun loadComments(forceRefresh: Boolean = false) {
        val details = playerUiState.value.streamDetails ?: return
        if (!forceRefresh && loadedCommentsVideoId == details.videoId && _comments.value.isNotEmpty()) return
        loadedCommentsVideoId = details.videoId
        commentsNextPage = null
        _comments.value = emptyList()
        _commentsError.value = null
        fetchCommentsPage(details.url, null)
    }

    fun setCommentSortMode(mode: CommentSortMode) {
        if (_commentSortMode.value == mode) return
        _commentSortMode.value = mode
        loadComments(forceRefresh = true)
    }

    fun loadMoreComments() {
        val details = playerUiState.value.streamDetails ?: return
        val next = commentsNextPage ?: return
        if (_commentsLoading.value) return
        fetchCommentsPage(details.url, next)
    }

    private fun fetchCommentsPage(videoUrl: String, page: Page?) {
        viewModelScope.launch {
            _commentsLoading.value = true
            _commentsError.value = null
            when (val res = streamRepository.getComments(videoUrl, _commentSortMode.value, page)) {
                is UiResult.Success -> {
                    val merged = if (page == null) res.data.items else _comments.value + res.data.items
                    _comments.value = merged.distinctBy { it.id }
                    commentsNextPage = res.data.nextPage
                }
                is UiResult.Error -> {
                    if (page == null) {
                        _commentsError.value = res.error
                    } else {
                        _uiMessages.tryEmit(res.error.message)
                    }
                }
                UiResult.Loading -> Unit
            }
            _commentsLoading.value = false
        }
    }

    fun hasMoreComments(): Boolean = commentsNextPage != null

    fun toggleSubscribe() {
        val details = playerUiState.value.streamDetails ?: return
        if (details.channelUrl.isBlank()) return
        viewModelScope.launch {
            libraryRepository.toggleSubscription(
                channelUrl = details.channelUrl,
                name = details.channelName,
                avatarUrl = details.channelAvatarUrl,
                subscriberCount = details.subscriberCount
            )
        }
    }

    fun togglePlayPause() = playbackController.togglePlayPause()
    fun seekTo(ms: Long) = playbackController.seekTo(ms)
    fun seekBy(deltaMs: Long) = playbackController.seekBy(deltaMs)
    fun skipNext() = playbackController.skipNext()
    fun skipPrevious() = playbackController.skipPrevious()
    fun setSpeed(speed: Float) = playbackController.setPlaybackSpeed(speed)
    fun selectQuality(option: VideoStreamOption) = playbackController.selectVideoQuality(option)
    fun selectAudioStream(option: AudioStreamOption) = playbackController.selectAudioStream(option)
    fun selectSubtitle(option: SubtitleOption?) = playbackController.selectSubtitle(option)
    fun toggleAudioOnly() = playbackController.toggleAudioOnlyMode()
    fun toggleShuffle() = playbackController.toggleShuffle()
    fun cycleLoopMode() = playbackController.cycleLoopMode()
    fun skipSegment(seg: SponsorSegment) = playbackController.skipActiveSegment(seg)
    fun setSleepTimer(minutes: Int?) = playbackController.setSleepTimerMinutes(minutes)
    fun setExpanded(expanded: Boolean) = playbackController.setExpanded(expanded)
    fun dismissMiniPlayer() = playbackController.dismissMiniPlayer()
    fun retry() = playbackController.retryCurrent()
    fun playQueueItem(index: Int) = playbackController.playQueueItem(index, expand = true)
    fun removeFromQueue(index: Int) = playbackController.removeFromQueue(index)

    fun playRelatedVideo(video: VideoItem) {
        val related = playerUiState.value.streamDetails?.relatedVideos.orEmpty()
        val queue = listOf(video) + related.filter { it.id != video.id }.take(15)
        playbackController.playVideo(video, queue = queue, expandPlayer = true)
    }

    fun enqueueDownloadVideo(videoStream: VideoStreamOption, audioStream: AudioStreamOption?) {
        val d = playerUiState.value.streamDetails ?: return
        val item = VideoItem(
            id = d.videoId,
            url = d.url,
            title = d.title,
            channelName = d.channelName,
            channelUrl = d.channelUrl,
            thumbnailUrl = d.thumbnailUrl,
            durationSec = d.durationSec
        )
        viewModelScope.launch {
            downloadManagerController.enqueueDownload(item, videoStream, audioStream, audioOnly = false)
        }
    }

    fun enqueueDownloadAudio(audioStream: AudioStreamOption) {
        val d = playerUiState.value.streamDetails ?: return
        val item = VideoItem(
            id = d.videoId,
            url = d.url,
            title = d.title,
            channelName = d.channelName,
            channelUrl = d.channelUrl,
            thumbnailUrl = d.thumbnailUrl,
            durationSec = d.durationSec
        )
        viewModelScope.launch {
            downloadManagerController.enqueueDownload(item, null, audioStream, audioOnly = true)
        }
    }

    fun saveQueueAsPlaylist(name: String) {
        val queue = playerUiState.value.queue
        if (queue.isEmpty()) return
        viewModelScope.launch {
            val pid = libraryRepository.createPlaylist(name = name)
            queue.forEach { q ->
                libraryRepository.addVideoToPlaylists(
                    VideoItem(
                        id = q.videoId,
                        url = q.url,
                        title = q.title,
                        channelName = q.channelName,
                        thumbnailUrl = q.thumbnailUrl,
                        durationSec = q.durationSec
                    ),
                    listOf(pid),
                    skipDuplicates = true
                )
            }
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch { libraryRepository.createPlaylist(name) }
    }

    fun addCurrentToPlaylists(playlistIds: List<Long>, skipDuplicates: Boolean) {
        val d = playerUiState.value.streamDetails ?: return
        val item = VideoItem(
            id = d.videoId,
            url = d.url,
            title = d.title,
            channelName = d.channelName,
            channelUrl = d.channelUrl,
            thumbnailUrl = d.thumbnailUrl,
            durationSec = d.durationSec
        )
        viewModelScope.launch {
            libraryRepository.addVideoToPlaylists(item, playlistIds, skipDuplicates)
        }
    }

    suspend fun checkDuplicate(playlistId: Long, videoId: String): Boolean {
        return libraryRepository.hasDuplicateInPlaylist(playlistId, videoId)
    }

    fun shareCurrentVideo() {
        val d = playerUiState.value.streamDetails ?: return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, d.title)
            putExtra(Intent.EXTRA_TEXT, YtMaxFormatters.canonicalWatchUrl(d.videoId))
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share video").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            _uiMessages.tryEmit("No app available to share")
        }
    }

    fun copyCurrentLink() {
        val d = playerUiState.value.streamDetails ?: return
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("YouTube URL", YtMaxFormatters.canonicalWatchUrl(d.videoId)))
            _uiMessages.tryEmit("Link copied")
        }
    }
}
