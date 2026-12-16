package com.example.ui.screens.channel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.LibraryRepository
import com.example.data.repository.StreamRepository
import com.example.domain.model.ChannelDetails
import com.example.domain.model.ChannelTabType
import com.example.domain.model.SearchResultItem
import com.example.domain.model.UiResult
import com.example.domain.model.VideoItem
import com.example.player.PlaybackController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.Page
import javax.inject.Inject

@HiltViewModel
class ChannelViewModel @Inject constructor(
    private val streamRepository: StreamRepository,
    private val libraryRepository: LibraryRepository,
    val playbackController: PlaybackController
) : ViewModel() {

    private val _channelUrl = MutableStateFlow("")
    private val _channelState = MutableStateFlow<UiResult<ChannelDetails>>(UiResult.Loading)
    val channelState: StateFlow<UiResult<ChannelDetails>> = _channelState.asStateFlow()

    private val _selectedTab = MutableStateFlow(ChannelTabType.VIDEOS)
    val selectedTab: StateFlow<ChannelTabType> = _selectedTab.asStateFlow()

    private val _tabItemsState = MutableStateFlow<UiResult<List<SearchResultItem>>>(UiResult.Loading)
    val tabItemsState: StateFlow<UiResult<List<SearchResultItem>>> = _tabItemsState.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val isSubscribed: StateFlow<Boolean> = _channelUrl
        .flatMapLatest { url -> if (url.isBlank()) flowOf(false) else libraryRepository.observeIsSubscribed(url) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private var nextPage: Page? = null

    fun load(channelUrl: String) {
        if (_channelUrl.value == channelUrl && _channelState.value is UiResult.Success) return
        _channelUrl.value = channelUrl
        viewModelScope.launch {
            _channelState.value = UiResult.Loading
            _channelState.value = streamRepository.getChannelDetails(channelUrl)
            loadTab(ChannelTabType.VIDEOS)
        }
    }

    fun selectTab(tab: ChannelTabType) {
        _selectedTab.value = tab
        if (tab != ChannelTabType.ABOUT) {
            loadTab(tab)
        }
    }

    private fun loadTab(tab: ChannelTabType) {
        val url = _channelUrl.value
        if (url.isBlank()) return
        nextPage = null
        viewModelScope.launch {
            _tabItemsState.value = UiResult.Loading
            when (val res = streamRepository.getChannelTabItems(url, tab, null)) {
                is UiResult.Success -> {
                    nextPage = res.data.nextPage
                    _tabItemsState.value = UiResult.Success(res.data.items)
                }
                is UiResult.Error -> _tabItemsState.value = UiResult.Error(res.error)
                UiResult.Loading -> Unit
            }
        }
    }

    fun loadMore() {
        val page = nextPage ?: return
        val url = _channelUrl.value
        viewModelScope.launch {
            when (val res = streamRepository.getChannelTabItems(url, _selectedTab.value, page)) {
                is UiResult.Success -> {
                    nextPage = res.data.nextPage
                    val current = (_tabItemsState.value as? UiResult.Success)?.data.orEmpty()
                    _tabItemsState.value = UiResult.Success(current + res.data.items)
                }
                else -> Unit
            }
        }
    }

    fun hasMore(): Boolean = nextPage != null

    fun toggleSubscribe() {
        val details = (_channelState.value as? UiResult.Success)?.data ?: return
        viewModelScope.launch {
            libraryRepository.toggleSubscription(
                channelUrl = details.url,
                name = details.name,
                avatarUrl = details.avatarUrl,
                subscriberCount = details.subscriberCount
            )
        }
    }

    fun playVideo(video: VideoItem, items: List<SearchResultItem>) {
        val list = items.filterIsInstance<SearchResultItem.Video>().map { it.item }
        playbackController.playVideo(video, queue = list, expandPlayer = true)
    }
}
