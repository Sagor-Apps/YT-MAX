package com.example.ui.screens.channel

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.ChannelTabType
import com.example.domain.model.SearchResultItem
import com.example.domain.model.UiResult
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.VideoCard
import com.example.ui.components.VideoCardSkeleton
import com.example.ui.icons.IconsaxBroken
import com.example.util.YtMaxFormatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelScreen(
    channelUrl: String,
    onBack: () -> Unit,
    onOpenRemotePlaylist: (String) -> Unit,
    viewModel: ChannelViewModel = hiltViewModel()
) {
    LaunchedEffect(channelUrl) {
        viewModel.load(channelUrl)
    }

    val channelState by viewModel.channelState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val tabItemsState by viewModel.tabItemsState.collectAsStateWithLifecycle()
    val isSubscribed by viewModel.isSubscribed.collectAsStateWithLifecycle()
    val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 1 && lastVisible >= total - 3 && viewModel.hasMore() && !isLoadingMore
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.loadMore()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    val title = (channelState as? UiResult.Success)?.data?.name ?: "Channel"
                    Text(title, maxLines = 1)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(IconsaxBroken.ArrowLeft, stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { padding ->
        when (val ch = channelState) {
            UiResult.Loading -> {
                LazyColumn(contentPadding = PaddingValues(16.dp), modifier = Modifier.padding(padding)) {
                    items(5) { VideoCardSkeleton() }
                }
            }
            is UiResult.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                    ErrorStateView(error = ch.error, onRetry = { viewModel.load(channelUrl) })
                }
            }
            is UiResult.Success -> {
                val details = ch.data
                val tabs = details.tabs.ifEmpty {
                    listOf(
                        com.example.domain.model.ChannelTabModel("videos", "Videos", ChannelTabType.VIDEOS, ""),
                        com.example.domain.model.ChannelTabModel("about", "About", ChannelTabType.ABOUT, "")
                    )
                }
                val selectedIdx = tabs.indexOfFirst { it.tabType == selectedTab }.coerceAtLeast(0)

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    item {
                        if (details.bannerUrl.isNotBlank()) {
                            AsyncImage(
                                model = details.bannerUrl,
                                contentDescription = "${details.name} banner",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(112.dp)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = details.avatarUrl,
                                contentDescription = details.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(details.name, style = MaterialTheme.typography.titleLarge)
                                    if (details.isVerified) {
                                        Icon(
                                            IconsaxBroken.TickCircle,
                                            contentDescription = "Verified",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                if (details.subscriberCount >= 0) {
                                    Text(
                                        text = "${YtMaxFormatters.formatCount(details.subscriberCount)} subscribers",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (isSubscribed) {
                                OutlinedButton(onClick = viewModel::toggleSubscribe) {
                                    Text(stringResource(R.string.action_subscribed))
                                }
                            } else {
                                Button(onClick = viewModel::toggleSubscribe) {
                                    Text(stringResource(R.string.action_subscribe))
                                }
                            }
                        }

                        SecondaryScrollableTabRow(selectedTabIndex = selectedIdx, edgePadding = 16.dp) {
                            tabs.forEach { tab ->
                                Tab(
                                    selected = tab.tabType == selectedTab,
                                    onClick = { viewModel.selectTab(tab.tabType) },
                                    text = { Text(tab.title) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }

                    if (selectedTab == ChannelTabType.ABOUT) {
                        item {
                            Text(
                                text = details.description.ifBlank { "No channel description." },
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        when (val itemsRes = tabItemsState) {
                            UiResult.Loading -> items(4) {
                                VideoCardSkeleton(modifier = Modifier.padding(horizontal = 16.dp))
                            }
                            is UiResult.Error -> item {
                                ErrorStateView(error = itemsRes.error, onRetry = { viewModel.selectTab(selectedTab) })
                            }
                            is UiResult.Success -> {
                                if (itemsRes.data.isEmpty()) {
                                    item {
                                        EmptyStateView(
                                            icon = IconsaxBroken.Library,
                                            title = "Nothing here yet",
                                            subtitle = "This channel has no items in this tab."
                                        )
                                    }
                                } else {
                                    val uniqueItems = itemsRes.data.distinctBy { item ->
                                        when (item) {
                                            is SearchResultItem.Video -> "v_${item.item.id}"
                                            is SearchResultItem.Channel -> "c_${item.item.url}"
                                            is SearchResultItem.Playlist -> "p_${item.item.url}"
                                        }
                                    }
                                    items(
                                        items = uniqueItems,
                                        key = { item ->
                                            when (item) {
                                                is SearchResultItem.Video -> "v_${item.item.id}"
                                                is SearchResultItem.Channel -> "c_${item.item.url}"
                                                is SearchResultItem.Playlist -> "p_${item.item.url}"
                                            }
                                        }
                                    ) { item ->
                                        when (item) {
                                            is SearchResultItem.Video -> {
                                                VideoCard(
                                                    video = item.item,
                                                    compact = true,
                                                    onClick = { viewModel.playVideo(item.item, itemsRes.data) },
                                                    onPlayNext = { viewModel.playNext(item.item) },
                                                    onAddToQueue = { viewModel.addToQueue(item.item) }
                                                )
                                            }
                                            is SearchResultItem.Playlist -> {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                                    shape = RoundedCornerShape(14.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .clickable { onOpenRemotePlaylist(item.item.url) }
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(12.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                    ) {
                                                        AsyncImage(
                                                            model = item.item.thumbnailUrl,
                                                            contentDescription = item.item.name,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.width(104.dp).height(58.dp).clip(RoundedCornerShape(8.dp))
                                                        )
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(item.item.name, style = MaterialTheme.typography.titleMedium)
                                                            Text(
                                                                "${item.item.videoCount} videos",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            is SearchResultItem.Channel -> Unit
                                        }
                                    }
                                    if (isLoadingMore) {
                                        item {
                                            Box(
                                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                                            }
                                        }
                                    } else if (viewModel.hasMore()) {
                                        item {
                                            TextButton(
                                                onClick = viewModel::loadMore,
                                                modifier = Modifier.fillMaxWidth().padding(16.dp)
                                            ) {
                                                Text("Load more")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
