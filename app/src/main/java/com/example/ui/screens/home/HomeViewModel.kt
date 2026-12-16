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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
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

    private val _rawTrending = MutableStateFlow<UiResult<List<VideoItem>>>(UiResult.Loading)

    val trendingState: StateFlow<UiResult<List<VideoItem>>> = combine(
        _rawTrending,
        cacheManager.observeCachedVideos(),
        downloadDao.observeCompleted()
    ) { res, cached, downloads ->
        if (res !is UiResult.Success) return@combine res
        val dlIds = downloads.map { it.videoId }.toSet()
        val cacheMap = cached.associateBy { it.videoId }
        val enriched = res.data.map { v ->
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
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subscriptionFeed: StateFlow<List<VideoItem>> = libraryRepository.observeSubscriptionFeed()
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
        refreshTrending()
    }

    fun refreshTrending() {
        viewModelScope.launch {
            _rawTrending.value = UiResult.Loading
            _rawTrending.value = streamRepository.getTrending()
        }
    }

    fun changeCountry(countryCode: String) {
        viewModelScope.launch {
            settingsDataStore.setContentCountry(countryCode)
            streamRepository.updateRegion(settings.value.contentLanguage, countryCode)
            refreshTrending()
        }
    }

    fun playVideo(video: VideoItem, list: List<VideoItem>) {
        playbackController.playVideo(video, queue = list, expandPlayer = true)
    }

    fun playNext(video: VideoItem) = playbackController.playNext(video)
    fun addToQueue(video: VideoItem) = playbackController.addToQueue(video)
    fun addToWatchLater(video: VideoItem) {
        viewModelScope.launch { libraryRepository.addToWatchLater(video) }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch { libraryRepository.createPlaylist(name) }
    }

    fun addVideoToPlaylists(video: VideoItem, playlistIds: List<Long>, skipDupes: Boolean) {
        viewModelScope.launch { libraryRepository.addVideoToPlaylists(video, playlistIds, skipDupes) }
    }

    suspend fun checkDuplicate(playlistId: Long, videoId: String) =
        libraryRepository.hasDuplicateInPlaylist(playlistId, videoId)

    fun prepareDownload(video: VideoItem) {
        viewModelScope.launch {
            val res = streamRepository.getStreamDetails(video.url, rydEnabled = false, deArrowEnabled = false)
            if (res is UiResult.Success) {
                _downloadSheetDetails.value = res.data
            }
        }
    }

    fun dismissDownloadSheet() {
        _downloadSheetDetails.value = null
    }

    fun enqueueVideoDownload(details: StreamDetails, v: VideoStreamOption, a: AudioStreamOption?) {
        val item = VideoItem(details.videoId, details.url, details.title, details.channelName, details.channelUrl, thumbnailUrl = details.thumbnailUrl, durationSec = details.durationSec)
        viewModelScope.launch { downloadManagerController.enqueueDownload(item, v, a, audioOnly = false) }
    }

    fun enqueueAudioDownload(details: StreamDetails, a: AudioStreamOption) {
        val item = VideoItem(details.videoId, details.url, details.title, details.channelName, details.channelUrl, thumbnailUrl = details.thumbnailUrl, durationSec = details.durationSec)
        viewModelScope.launch { downloadManagerController.enqueueDownload(item, null, a, audioOnly = true) }
    }

    fun shareVideo(video: VideoItem) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, video.displayTitle)
            putExtra(Intent.EXTRA_TEXT, YtMaxFormatters.canonicalWatchUrl(video.id))
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share video").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun copyLink(video: VideoItem) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("YouTube URL", YtMaxFormatters.canonicalWatchUrl(video.id)))
    }
}
