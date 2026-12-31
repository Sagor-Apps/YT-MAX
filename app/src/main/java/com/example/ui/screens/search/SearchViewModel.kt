package com.example.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.download.DownloadManagerController
import com.example.data.repository.LibraryRepository
import com.example.data.repository.StreamRepository
import com.example.domain.model.AppError
import com.example.domain.model.AudioStreamOption
import com.example.domain.model.SearchDurationFilter
import com.example.domain.model.SearchFilterType
import com.example.domain.model.SearchResultItem
import com.example.domain.model.SearchSortFilter
import com.example.domain.model.StreamDetails
import com.example.domain.model.UiResult
import com.example.domain.model.UserPlaylist
import com.example.domain.model.VideoItem
import com.example.domain.model.VideoStreamOption
import com.example.player.PlaybackController
import com.example.util.NetworkMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.Page
import javax.inject.Inject

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val streamRepository: StreamRepository,
    private val libraryRepository: LibraryRepository,
    private val downloadManagerController: DownloadManagerController,
    val playbackController: PlaybackController,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    val networkState = networkMonitor.networkState
    val searchHistory: StateFlow<List<String>> = streamRepository.observeSearchHistory()
        .map { it.distinct() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<UserPlaylist>> = libraryRepository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    private val _filterType = MutableStateFlow(SearchFilterType.ALL)
    val filterType: StateFlow<SearchFilterType> = _filterType.asStateFlow()

    private val _sortFilter = MutableStateFlow(SearchSortFilter.RELEVANCE)
    val sortFilter: StateFlow<SearchSortFilter> = _sortFilter.asStateFlow()

    private val _durationFilter = MutableStateFlow(SearchDurationFilter.ANY)
    val durationFilter: StateFlow<SearchDurationFilter> = _durationFilter.asStateFlow()

    private val _resultsState = MutableStateFlow<UiResult<List<SearchResultItem>>?>(null)
    val resultsState: StateFlow<UiResult<List<SearchResultItem>>?> = _resultsState.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _isPreparingDownload = MutableStateFlow(false)
    val isPreparingDownload: StateFlow<Boolean> = _isPreparingDownload.asStateFlow()

    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val uiMessages: SharedFlow<String> = _uiMessages.asSharedFlow()

    private val _downloadDetails = MutableStateFlow<StreamDetails?>(null)
    val downloadDetails: StateFlow<StreamDetails?> = _downloadDetails.asStateFlow()

    private var nextPage: Page? = null
    private var lastSubmittedQuery = ""

    init {
        viewModelScope.launch {
            _query
                .debounce(280L)
                .distinctUntilChanged()
                .collect { q ->
                    if (q.isBlank()) {
                        _suggestions.value = emptyList()
                    } else if (_resultsState.value == null || q != lastSubmittedQuery) {
                        _suggestions.value = streamRepository.getSuggestions(q).distinct()
                    }
                }
        }
    }

    private fun resultKey(item: SearchResultItem): String = when (item) {
        is SearchResultItem.Video -> "v_${item.item.id}"
        is SearchResultItem.Channel -> "c_${item.item.url}"
        is SearchResultItem.Playlist -> "p_${item.item.url}"
    }

    fun onQueryChanged(newQuery: String) {
        _query.value = newQuery
        if (newQuery.isBlank()) {
            _resultsState.value = null
            nextPage = null
        }
    }

    fun submitSearch(overrideQuery: String? = null) {
        val q = (overrideQuery ?: _query.value).trim()
        if (q.isBlank()) return
        _query.value = q
        lastSubmittedQuery = q
        _suggestions.value = emptyList()
        nextPage = null
        viewModelScope.launch {
            streamRepository.saveSearchQuery(q)
            _resultsState.value = UiResult.Loading
            when (val res = streamRepository.search(q, _filterType.value, _sortFilter.value, _durationFilter.value, null)) {
                is UiResult.Success -> {
                    nextPage = res.data.nextPage
                    _resultsState.value = UiResult.Success(res.data.items.distinctBy(::resultKey))
                }
                is UiResult.Error -> _resultsState.value = UiResult.Error(res.error)
                UiResult.Loading -> Unit
            }
        }
    }

    fun loadMore() {
        val page = nextPage ?: return
        if (_isLoadingMore.value || lastSubmittedQuery.isBlank()) return
        viewModelScope.launch {
            _isLoadingMore.value = true
            when (val res = streamRepository.search(lastSubmittedQuery, _filterType.value, _sortFilter.value, _durationFilter.value, page)) {
                is UiResult.Success -> {
                    nextPage = res.data.nextPage
                    val current = (_resultsState.value as? UiResult.Success)?.data.orEmpty()
                    _resultsState.value = UiResult.Success((current + res.data.items).distinctBy(::resultKey))
                }
                is UiResult.Error -> _uiMessages.tryEmit(res.error.message)
                UiResult.Loading -> Unit
            }
            _isLoadingMore.value = false
        }
    }

    fun hasMore(): Boolean = nextPage != null

    fun setFilterType(type: SearchFilterType) {
        _filterType.value = type
        if (lastSubmittedQuery.isNotBlank()) submitSearch(lastSubmittedQuery)
    }

    fun setSortFilter(sort: SearchSortFilter) {
        _sortFilter.value = sort
        if (lastSubmittedQuery.isNotBlank()) submitSearch(lastSubmittedQuery)
    }

    fun setDurationFilter(dur: SearchDurationFilter) {
        _durationFilter.value = dur
        if (lastSubmittedQuery.isNotBlank()) submitSearch(lastSubmittedQuery)
    }

    fun deleteHistoryItem(q: String) {
        viewModelScope.launch { streamRepository.deleteSearchQuery(q) }
    }

    fun clearHistory() {
        viewModelScope.launch { streamRepository.clearSearchHistory() }
    }

    fun playVideo(video: VideoItem, allResults: List<SearchResultItem>) {
        val videoList = allResults.filterIsInstance<SearchResultItem.Video>().map { it.item }
        playbackController.playVideo(video, queue = videoList, expandPlayer = true)
    }

    fun playNext(video: VideoItem) {
        playbackController.playNext(video)
        _uiMessages.tryEmit("Queued to play next")
    }

    fun addToQueue(video: VideoItem) {
        playbackController.addToQueue(video)
        _uiMessages.tryEmit("Added to queue")
    }

    fun prepareDownload(video: VideoItem) {
        if (_isPreparingDownload.value) return
        viewModelScope.launch {
            _isPreparingDownload.value = true
            when (val res = streamRepository.getStreamDetails(video.url, rydEnabled = false, deArrowEnabled = false)) {
                is UiResult.Success -> _downloadDetails.value = res.data
                is UiResult.Error -> _uiMessages.tryEmit(res.error.message)
                UiResult.Loading -> Unit
            }
            _isPreparingDownload.value = false
        }
    }

    fun dismissDownload() { _downloadDetails.value = null }

    fun enqueueVideoDownload(d: StreamDetails, v: VideoStreamOption, a: AudioStreamOption?) {
        val item = VideoItem(d.videoId, d.url, d.title, d.channelName, d.channelUrl, thumbnailUrl = d.thumbnailUrl, durationSec = d.durationSec)
        viewModelScope.launch {
            downloadManagerController.enqueueDownload(item, v, a, false)
            _uiMessages.tryEmit("Download started")
        }
    }

    fun enqueueAudioDownload(d: StreamDetails, a: AudioStreamOption) {
        val item = VideoItem(d.videoId, d.url, d.title, d.channelName, d.channelUrl, thumbnailUrl = d.thumbnailUrl, durationSec = d.durationSec)
        viewModelScope.launch {
            downloadManagerController.enqueueDownload(item, null, a, true)
            _uiMessages.tryEmit("Audio download started")
        }
    }

    fun createPlaylist(name: String) { viewModelScope.launch { libraryRepository.createPlaylist(name) } }
    fun addVideoToPlaylists(v: VideoItem, ids: List<Long>, skip: Boolean) {
        viewModelScope.launch {
            libraryRepository.addVideoToPlaylists(v, ids, skip)
            _uiMessages.tryEmit("Added to playlist")
        }
    }
    suspend fun checkDuplicate(pid: Long, vid: String) = libraryRepository.hasDuplicateInPlaylist(pid, vid)
}
