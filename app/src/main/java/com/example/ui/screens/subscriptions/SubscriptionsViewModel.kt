package com.example.ui.screens.subscriptions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.LibraryRepository
import com.example.domain.model.ChannelGroup
import com.example.domain.model.SubscriptionChannel
import com.example.domain.model.VideoItem
import com.example.player.PlaybackController
import com.example.util.NetworkMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SubscriptionsViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    val playbackController: PlaybackController,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    val networkState = networkMonitor.networkState

    val subscriptions: StateFlow<List<SubscriptionChannel>> = libraryRepository.observeSubscriptions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val groups: StateFlow<List<ChannelGroup>> = libraryRepository.observeChannelGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedGroupId = MutableStateFlow<Long?>(null)
    val selectedGroupId: StateFlow<Long?> = _selectedGroupId.asStateFlow()

    val feed: StateFlow<List<VideoItem>> = combine(
        libraryRepository.observeSubscriptionFeed(),
        subscriptions,
        _selectedGroupId
    ) { items, subs, gid ->
        if (gid == null) items
        else {
            val urls = subs.filter { it.groupId == gid }.map { it.url }.toSet()
            items.filter { it.channelUrl in urls }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    fun selectGroup(groupId: Long?) {
        _selectedGroupId.value = groupId
    }

    fun refreshFeed() {
        if (!networkState.value.isOnline) return
        viewModelScope.launch {
            _isRefreshing.value = true
            libraryRepository.refreshSubscriptionFeed()
            _isRefreshing.value = false
        }
    }

    fun clearNewBadges() {
        viewModelScope.launch { libraryRepository.clearNewBadges() }
    }

    fun createGroup(name: String) {
        viewModelScope.launch { libraryRepository.createChannelGroup(name) }
    }

    fun assignChannelToGroup(channelUrl: String, groupId: Long?) {
        viewModelScope.launch { libraryRepository.assignChannelGroup(channelUrl, groupId) }
    }

    fun playVideo(video: VideoItem) {
        playbackController.playVideo(video, queue = feed.value, expandPlayer = true)
    }
}
