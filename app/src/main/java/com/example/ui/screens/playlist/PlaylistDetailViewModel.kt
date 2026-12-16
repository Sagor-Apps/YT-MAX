package com.example.ui.screens.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.download.DownloadManagerController
import com.example.data.local.prefs.SettingsDataStore
import com.example.data.repository.LibraryRepository
import com.example.data.repository.StreamRepository
import com.example.domain.model.PlaylistFolder
import com.example.domain.model.PlaylistSortMode
import com.example.domain.model.PlaylistVideoEntry
import com.example.domain.model.RemotePlaylistDetails
import com.example.domain.model.UiResult
import com.example.domain.model.UserPlaylist
import com.example.domain.model.VideoItem
import com.example.player.PlaybackController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlaylistDetailViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val streamRepository: StreamRepository,
    private val downloadController: DownloadManagerController,
    private val playbackController: PlaybackController,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    private val _playlistId = MutableStateFlow<Long?>(null)
    private val _searchFilter = MutableStateFlow("")
    val searchFilter: StateFlow<String> = _searchFilter.asStateFlow()

    private val _selectedEntryIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedEntryIds: StateFlow<Set<Long>> = _selectedEntryIds.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _remoteState = MutableStateFlow<UiResult<RemotePlaylistDetails>>(UiResult.Loading)
    val remoteState: StateFlow<UiResult<RemotePlaylistDetails>> = _remoteState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val folders: StateFlow<List<PlaylistFolder>> = libraryRepository.observeFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allPlaylists: StateFlow<List<UserPlaylist>> = libraryRepository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val playlist: StateFlow<UserPlaylist?> = _playlistId
        .flatMapLatest { id -> if (id != null) libraryRepository.observePlaylist(id) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val rawEntries: StateFlow<List<PlaylistVideoEntry>> = _playlistId
        .flatMapLatest { id -> if (id != null) libraryRepository.observePlaylistEntries(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val entries: StateFlow<List<PlaylistVideoEntry>> = combine(
        playlist,
        rawEntries,
        _searchFilter
    ) { pl, items, query ->
        val sorted = when (pl?.sortMode ?: PlaylistSortMode.MANUAL) {
            PlaylistSortMode.MANUAL -> items.sortedBy { it.position }
            PlaylistSortMode.DATE_ADDED -> items.sortedByDescending { it.addedAt }
            PlaylistSortMode.TITLE -> items.sortedBy { it.video.displayTitle.lowercase() }
            PlaylistSortMode.CHANNEL -> items.sortedBy { it.video.channelName.lowercase() }
            PlaylistSortMode.DURATION -> items.sortedByDescending { it.video.durationSec }
            PlaylistSortMode.MOST_WATCHED -> items.sortedByDescending { it.playCount }
        }
        val q = query.trim()
        if (q.isEmpty()) sorted
        else sorted.filter {
            it.video.displayTitle.contains(q, ignoreCase = true) ||
                it.video.channelName.contains(q, ignoreCase = true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun loadLocalPlaylist(id: Long) {
        if (_playlistId.value == id) return
        _playlistId.value = id
        _selectedEntryIds.value = emptySet()
    }

    fun loadRemotePlaylist(url: String) {
        viewModelScope.launch {
            _remoteState.value = UiResult.Loading
            _remoteState.value = streamRepository.getRemotePlaylist(url)
        }
    }

    fun importLoadedRemotePlaylist(url: String, onImported: (Long) -> Unit) {
        viewModelScope.launch {
            when (val res = libraryRepository.importRemotePlaylist(url)) {
                is UiResult.Success -> {
                    _events.emit("Imported playlist to Library")
                    onImported(res.data)
                }
                is UiResult.Error -> _events.emit(res.error.message)
                UiResult.Loading -> Unit
            }
        }
    }

    fun setSearchFilter(query: String) {
        _searchFilter.value = query
    }

    fun setSortMode(sortMode: PlaylistSortMode) {
        val pid = _playlistId.value ?: return
        viewModelScope.launch { libraryRepository.setPlaylistSortMode(pid, sortMode) }
    }

    fun updateMeta(
        name: String,
        description: String,
        notes: String,
        folderId: Long?,
        isPinned: Boolean,
        customCoverUri: String?
    ) {
        val pid = _playlistId.value ?: return
        viewModelScope.launch {
            libraryRepository.updatePlaylistMeta(pid, name, description, notes, folderId, isPinned, customCoverUri)
            _events.emit("Playlist updated")
        }
    }

    fun syncWithRemote() {
        val pid = _playlistId.value ?: return
        viewModelScope.launch {
            _isSyncing.value = true
            when (val res = libraryRepository.syncImportedPlaylist(pid)) {
                is UiResult.Success -> _events.emit("Synced: ${res.data} new videos added")
                is UiResult.Error -> _events.emit(res.error.message)
                UiResult.Loading -> Unit
            }
            _isSyncing.value = false
        }
    }

    fun playAll(shuffle: Boolean = false) {
        val list = entries.value.map { it.video }
        if (list.isEmpty()) return
        val q = if (shuffle) list.shuffled() else list
        playbackController.playVideo(q.first(), queue = q, expandPlayer = true)
    }

    fun playFromEntry(entry: PlaylistVideoEntry) {
        val list = entries.value.map { it.video }
        playbackController.playVideo(entry.video, queue = list, expandPlayer = true)
    }

    fun playNext(video: VideoItem) = playbackController.playNext(video)

    fun playVideoList(video: VideoItem, queue: List<VideoItem>) {
        playbackController.playVideo(video, queue = queue, expandPlayer = true)
    }

    fun moveEntry(fromIndex: Int, toIndex: Int) {
        val pid = _playlistId.value ?: return
        val current = entries.value.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices) return
        val item = current.removeAt(fromIndex)
        current.add(toIndex, item)
        viewModelScope.launch {
            libraryRepository.reorderPlaylist(pid, current)
        }
    }

    fun removeEntryWithUndo(entry: PlaylistVideoEntry, onRemoved: (PlaylistVideoEntry) -> Unit) {
        viewModelScope.launch {
            libraryRepository.removePlaylistEntry(entry.entryId)
            onRemoved(entry)
        }
    }

    fun undoRemove(entry: PlaylistVideoEntry) {
        val pid = _playlistId.value ?: return
        viewModelScope.launch {
            libraryRepository.addVideoToPlaylists(entry.video, listOf(pid), skipDuplicates = false)
        }
    }

    fun toggleSelectEntry(entryId: Long) {
        _selectedEntryIds.value = if (entryId in _selectedEntryIds.value) {
            _selectedEntryIds.value - entryId
        } else {
            _selectedEntryIds.value + entryId
        }
    }

    fun clearSelection() {
        _selectedEntryIds.value = emptySet()
    }

    fun selectAll() {
        _selectedEntryIds.value = entries.value.map { it.entryId }.toSet()
    }

    fun bulkRemoveSelected() {
        val ids = _selectedEntryIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            libraryRepository.removePlaylistEntries(ids)
            _selectedEntryIds.value = emptySet()
            _events.emit("Removed ${ids.size} videos")
        }
    }

    fun bulkMoveOrCopy(targetPlaylistId: Long, move: Boolean) {
        val ids = _selectedEntryIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            libraryRepository.moveOrCopyEntriesToPlaylist(ids, targetPlaylistId, removeFromSource = move)
            _selectedEntryIds.value = emptySet()
            _events.emit(if (move) "Moved ${ids.size} videos" else "Copied ${ids.size} videos")
        }
    }

    fun bulkPlayNextSelected() {
        val selected = entries.value.filter { it.entryId in _selectedEntryIds.value }
        selected.asReversed().forEach { playbackController.playNext(it.video) }
        _selectedEntryIds.value = emptySet()
    }

    fun cleanUnavailableVideos() {
        val pid = _playlistId.value ?: return
        viewModelScope.launch {
            val count = libraryRepository.cleanUnavailableVideos(pid)
            _events.emit("Cleaned $count unavailable videos")
        }
    }

    fun downloadAllInPlaylist(onlySelected: Boolean = false) {
        val targetList = if (onlySelected) {
            entries.value.filter { it.entryId in _selectedEntryIds.value }.map { it.video }
        } else {
            entries.value.map { it.video }
        }
        if (targetList.isEmpty()) return
        viewModelScope.launch {
            val s = settingsDataStore.settings.first()
            var queued = 0
            targetList.forEach { video ->
                val res = streamRepository.getStreamDetails(video.url, s.rydEnabled, s.deArrowEnabled)
                if (res is UiResult.Success) {
                    val details = res.data
                    val v = details.videoStreams.firstOrNull { it.height <= s.defaultWifiQualityHeight }
                        ?: details.muxedStreams.firstOrNull()
                    val a = details.audioStreams.firstOrNull()
                    downloadController.enqueueDownload(video, v, a, audioOnly = v == null)
                    queued++
                }
            }
            _selectedEntryIds.value = emptySet()
            _events.emit("Queued $queued videos for download")
        }
    }

    suspend fun exportM3u(): String {
        val pid = _playlistId.value ?: return ""
        return libraryRepository.exportPlaylistAsM3u(pid)
    }

    suspend fun exportCsv(): String {
        val pid = _playlistId.value ?: return ""
        return libraryRepository.exportPlaylistAsCsv(pid)
    }
}
