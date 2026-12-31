package com.example.ui.screens.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cache.YtMaxCacheManager
import com.example.data.download.DownloadManagerController
import com.example.data.local.dao.DownloadDao
import com.example.data.local.prefs.SettingsDataStore
import com.example.data.repository.LibraryRepository
import com.example.data.repository.StreamRepository
import com.example.domain.model.AppSettings
import com.example.domain.model.AudioStreamOption
import com.example.domain.model.CacheStatus
import com.example.domain.model.StreamDetails
import com.example.domain.model.TrendingCategory
import com.example.domain.model.UiResult
import com.example.domain.model.UserPlaylist
import com.example.domain.model.VideoItem
import com.example.domain.model.VideoStreamOption
import com.example.player.PlaybackController
import com.example.util.NetworkMonitor
import com.example.util.NetworkState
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val streamRepository: StreamRepository,
    private val libraryRepository: LibraryRepository,
    private val cacheManager: YtMaxCacheManager,
    private val downloadDao: DownloadDao,
    private val downloadManagerController: DownloadManagerController,
    private val settingsDataStore: SettingsDataStore,
    val playbackController: PlaybackController,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    val networkState: StateFlow<NetworkState> = networkMonitor.networkState
    val settings: StateFlow<AppSettings> = settingsDataStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val playlists: StateFlow<List<UserPlaylist>> = libraryRepository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedCategory = MutableStateFlow(TrendingCategory.FEATURED)
    val selectedCategory: StateFlow<TrendingCategory> = _selectedCategory.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _isPreparingDownload = MutableStateFlow(false)
    val isPreparingDownload: StateFlow<Boolean> = _isPreparingDownload.asStateFlow()

    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val uiMessages: SharedFlow<String> = _uiMessages.asSharedFlow()

    private val _rawTrending = MutableStateFlow<UiResult<List<VideoItem>>>(UiResult.Loading)

    val trendingState: StateFlow<UiResult<List<VideoItem>>> = combine(
        _rawTrending,
        cacheManager.observeCachedVideos(),
        downloadDao.observeCompleted()
    ) { res, cached, downloads ->
        if (res !is UiResult.Success) return@combine res
        val dlIds = downloads.map { it.videoId }.toSet()
        val cacheMap = cached.associateBy { it.videoId }
        val enriched = res.data
            .distinctBy { it.id }
            .map { v ->
                val c = cacheMap[v.id]
                val cStatus = when {
                    c == null -> CacheStatus.NONE
                    c.isFullyCached -> CacheStatus.FULL
                    c.cachedBytes > 0 -> CacheStatus.PARTIAL
                    else -> CacheStatus.NONE
                }
                v.copy(isDownloaded = v.id in dlIds, cacheStatus = cStatus)
            }
        UiResult.Success(enriched)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiResult.Loading)

    val continueWatching: StateFlow<List<VideoItem>> = libraryRepository.observeRecentlyPlayed()
        .map { it.distinctBy { v -> v.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subscriptionFeed: StateFlow<List<VideoItem>> = libraryRepository.observeSubscriptionFeed()
        .map { it.distinctBy { v -> v.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val offlineReadyVideos: StateFlow<List<VideoItem>> = combine(
        libraryRepository.observeDownloadedVideos(),
        libraryRepository.observeCachedReadyVideos()
    ) { dls, cached ->
        (dls + cached).distinctBy { it.id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _downloadSheetDetails = MutableStateFlow<StreamDetails?>(null)
    val downloadSheetDetails: StateFlow<StreamDetails?> = _downloadSheetDetails.asStateFlow()

    init {
        refreshTrending(isPullToRefresh = false)
    }

    fun refreshTrending(isPullToRefresh: Boolean = false) {
        viewModelScope.launch {
            if (isPullToRefresh) {
                _isRefreshing.value = true
            }
            if (!isPullToRefresh || _rawTrending.value !is UiResult.Success) {
                _rawTrending.value = UiResult.Loading
            }
            val result = streamRepository.getTrending(_selectedCategory.value)
            if (result is UiResult.Error && isPullToRefresh && _rawTrending.value is UiResult.Success) {
                _uiMessages.tryEmit(result.error.message)
            } else {
                _rawTrending.value = result
            }
            _isRefreshing.value = false
        }
    }

    fun selectCategory(category: TrendingCategory) {
        if (_selectedCategory.value == category) return
        _selectedCategory.value = category
        refreshTrending(isPullToRefresh = false)
    }

    fun changeCountry(countryCode: String) {
        viewModelScope.launch {
            settingsDataStore.setContentCountry(countryCode)
            streamRepository.updateRegion(settings.value.contentLanguage, countryCode)
            refreshTrending(isPullToRefresh = false)
        }
    }

    fun playVideo(video: VideoItem, list: List<VideoItem>) {
        playbackController.playVideo(video, queue = list, expandPlayer = true)
    }

    fun playNext(video: VideoItem) {
        playbackController.playNext(video)
        _uiMessages.tryEmit("Queued to play next")
    }

    fun addToQueue(video: VideoItem) {
        playbackController.addToQueue(video)
        _uiMessages.tryEmit("Added to queue")
    }

    fun addToWatchLater(video: VideoItem) {
        viewModelScope.launch {
            libraryRepository.addToWatchLater(video)
            _uiMessages.tryEmit("Saved to Watch Later")
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch { libraryRepository.createPlaylist(name) }
    }

    fun addVideoToPlaylists(video: VideoItem, playlistIds: List<Long>, skipDupes: Boolean) {
        viewModelScope.launch {
            libraryRepository.addVideoToPlaylists(video, playlistIds, skipDupes)
            _uiMessages.tryEmit("Added to playlist")
        }
    }

    suspend fun checkDuplicate(playlistId: Long, videoId: String) =
        libraryRepository.hasDuplicateInPlaylist(playlistId, videoId)

    fun prepareDownload(video: VideoItem) {
        if (_isPreparingDownload.value) return
        viewModelScope.launch {
            _isPreparingDownload.value = true
            when (val res = streamRepository.getStreamDetails(video.url, rydEnabled = false, deArrowEnabled = false)) {
                is UiResult.Success -> _downloadSheetDetails.value = res.data
                is UiResult.Error -> _uiMessages.tryEmit(res.error.message)
                UiResult.Loading -> Unit
            }
            _isPreparingDownload.value = false
        }
    }

    fun dismissDownloadSheet() {
        _downloadSheetDetails.value = null
    }

    fun enqueueVideoDownload(details: StreamDetails, v: VideoStreamOption, a: AudioStreamOption?) {
        val item = VideoItem(details.videoId, details.url, details.title, details.channelName, details.channelUrl, thumbnailUrl = details.thumbnailUrl, durationSec = details.durationSec)
        viewModelScope.launch {
            downloadManagerController.enqueueDownload(item, v, a, audioOnly = false)
            _uiMessages.tryEmit("Download started")
        }
    }

    fun enqueueAudioDownload(details: StreamDetails, a: AudioStreamOption) {
        val item = VideoItem(details.videoId, details.url, details.title, details.channelName, details.channelUrl, thumbnailUrl = details.thumbnailUrl, durationSec = details.durationSec)
        viewModelScope.launch {
            downloadManagerController.enqueueDownload(item, null, a, audioOnly = true)
            _uiMessages.tryEmit("Audio download started")
        }
    }

    fun shareVideo(video: VideoItem) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, video.displayTitle)
            putExtra(Intent.EXTRA_TEXT, YtMaxFormatters.canonicalWatchUrl(video.id))
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share video").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            _uiMessages.tryEmit("No app available to share")
        }
    }

    fun copyLink(video: VideoItem) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("YouTube URL", YtMaxFormatters.canonicalWatchUrl(video.id)))
            _uiMessages.tryEmit("Link copied")
        }
    }
}
