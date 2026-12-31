package com.example.ui.screens.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.download.DownloadManagerController
import com.example.data.local.prefs.SettingsDataStore
import com.example.data.repository.LibraryRepository
import com.example.data.repository.StreamRepository
import com.example.domain.model.AppSettings
import com.example.domain.model.AudioStreamOption
import com.example.domain.model.PlaylistFolder
import com.example.domain.model.StreamDetails
import com.example.domain.model.UiResult
import com.example.domain.model.UserPlaylist
import com.example.domain.model.VideoItem
import com.example.domain.model.VideoStreamOption
import com.example.player.PlaybackController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SmartPlaylistType(val title: String) {
    RECENTLY_PLAYED("Recently Played"),
    MOST_PLAYED("Most Played"),
    RECENTLY_ADDED("Recently Added"),
    DOWNLOADED("Downloaded"),
    CACHED("Cached / Offline-Ready"),
    HISTORY("Watch History")
}

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val streamRepository: StreamRepository,
    private val downloadController: DownloadManagerController,
    private val playbackController: PlaybackController,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    val folders: StateFlow<List<PlaylistFolder>> = libraryRepository.observeFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedFolderId = MutableStateFlow<Long?>(null)
    val selectedFolderId: StateFlow<Long?> = _selectedFolderId.asStateFlow()

    val allPlaylists: StateFlow<List<UserPlaylist>> = libraryRepository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredPlaylists: StateFlow<List<UserPlaylist>> = combine(
        allPlaylists,
        _selectedFolderId
    ) { lists, folderId ->
        val nonWatchLater = lists.filter { !it.isWatchLater }
        if (folderId == null) nonWatchLater else nonWatchLater.filter { it.folderId == folderId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val watchLaterPlaylist: StateFlow<UserPlaylist?> = allPlaylists
        .combine(_selectedFolderId) { lists, _ -> lists.firstOrNull { it.isWatchLater } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val recentlyPlayed: StateFlow<List<VideoItem>> = libraryRepository.observeRecentlyPlayed()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val mostPlayed: StateFlow<List<VideoItem>> = libraryRepository.observeMostPlayed()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentlyAdded: StateFlow<List<VideoItem>> = libraryRepository.observeRecentlyAdded()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val downloadedVideos: StateFlow<List<VideoItem>> = libraryRepository.observeDownloadedVideos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val cachedReadyVideos: StateFlow<List<VideoItem>> = libraryRepository.observeCachedReadyVideos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<AppSettings> = settingsDataStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _importState = MutableStateFlow<String?>(null)
    val importState: StateFlow<String?> = _importState.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val _downloadSheetDetails = MutableStateFlow<StreamDetails?>(null)
    val downloadSheetDetails: StateFlow<StreamDetails?> = _downloadSheetDetails.asStateFlow()

    init {
        viewModelScope.launch {
            libraryRepository.ensureWatchLaterExists()
        }
    }

    fun selectFolder(folderId: Long?) {
        _selectedFolderId.value = if (_selectedFolderId.value == folderId) null else folderId
    }

    fun createFolder(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { libraryRepository.createFolder(name) }
    }

    fun deleteFolder(folderId: Long) {
        viewModelScope.launch {
            if (_selectedFolderId.value == folderId) _selectedFolderId.value = null
            libraryRepository.deleteFolder(folderId)
        }
    }

    fun createPlaylist(name: String, description: String = "", folderId: Long? = _selectedFolderId.value) {
        if (name.isBlank()) return
        viewModelScope.launch {
            libraryRepository.createPlaylist(name = name, description = description, folderId = folderId)
        }
    }

    fun togglePin(playlistId: Long) {
        viewModelScope.launch { libraryRepository.togglePin(playlistId) }
    }

    fun duplicatePlaylist(playlistId: Long) {
        viewModelScope.launch { libraryRepository.duplicatePlaylist(playlistId) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { libraryRepository.deletePlaylist(playlistId) }
    }

    fun importRemotePlaylist(url: String, onSuccess: (Long) -> Unit) {
        if (url.isBlank()) return
        viewModelScope.launch {
            _isImporting.value = true
            _importState.value = null
            when (val res = libraryRepository.importRemotePlaylist(url.trim())) {
                is UiResult.Success -> {
                    _isImporting.value = false
                    onSuccess(res.data)
                }
                is UiResult.Error -> {
                    _isImporting.value = false
                    _importState.value = res.error.message
                }
                UiResult.Loading -> Unit
            }
        }
    }

    fun clearImportError() {
        _importState.value = null
    }

    fun playVideo(video: VideoItem, queue: List<VideoItem>? = null) {
        playbackController.playVideo(video, queue = queue ?: listOf(video), expandPlayer = true)
    }

    fun playNext(video: VideoItem) = playbackController.playNext(video)
    fun addToQueue(video: VideoItem) = playbackController.addToQueue(video)

    fun addToWatchLater(video: VideoItem) {
        viewModelScope.launch { libraryRepository.addToWatchLater(video) }
    }

    suspend fun hasDuplicate(playlistId: Long, videoId: String): Boolean =
        libraryRepository.hasDuplicateInPlaylist(playlistId, videoId)

    fun addVideoToPlaylists(video: VideoItem, playlistIds: List<Long>, skipDuplicates: Boolean) {
        viewModelScope.launch {
            libraryRepository.addVideoToPlaylists(video, playlistIds, skipDuplicates)
        }
    }

    fun removeFromHistory(videoId: String) {
        viewModelScope.launch { libraryRepository.removeFromHistory(videoId) }
    }

    fun clearHistory() {
        viewModelScope.launch { libraryRepository.clearHistory() }
    }

    fun loadDownloadOptions(video: VideoItem) {
        viewModelScope.launch {
            val s = settingsDataStore.settings.first()
            val res = streamRepository.getStreamDetails(video.url, s.rydEnabled, s.deArrowEnabled)
            if (res is UiResult.Success) {
                _downloadSheetDetails.value = res.data
            }
        }
    }

    fun dismissDownloadSheet() {
        _downloadSheetDetails.value = null
    }

    fun enqueueDownload(videoStream: VideoStreamOption?, audioStream: AudioStreamOption?, audioOnly: Boolean) {
        val details = _downloadSheetDetails.value ?: return
        viewModelScope.launch {
            downloadController.enqueueDownload(
                video = VideoItem(
                    id = details.videoId,
                    url = details.url,
                    title = details.title,
                    channelName = details.channelName,
                    thumbnailUrl = details.thumbnailUrl,
                    durationSec = details.durationSec
                ),
                videoStream = videoStream,
                audioStream = audioStream,
                audioOnly = audioOnly
            )
        }
    }
}
