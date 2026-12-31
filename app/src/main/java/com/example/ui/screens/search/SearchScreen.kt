package com.example.ui.screens.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.SearchDurationFilter
import com.example.domain.model.SearchFilterType
import com.example.domain.model.SearchResultItem
import com.example.domain.model.UiResult
import com.example.domain.model.VideoItem
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.DownloadOptionsSheet
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.OfflineBanner
import com.example.ui.components.VideoCard
import com.example.ui.components.VideoCardSkeleton
import com.example.ui.icons.IconsaxBroken
import com.example.util.YtMaxFormatters

@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenChannel: (String) -> Unit,
    onOpenRemotePlaylist: (String) -> Unit,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val networkState by viewModel.networkState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val history by viewModel.searchHistory.collectAsStateWithLifecycle()
    val filterType by viewModel.filterType.collectAsStateWithLifecycle()
    val durationFilter by viewModel.durationFilter.collectAsStateWithLifecycle()
    val resultsState by viewModel.resultsState.collectAsStateWithLifecycle()
    val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
    val isPreparingDownload by viewModel.isPreparingDownload.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val downloadDetails by viewModel.downloadDetails.collectAsStateWithLifecycle()

    var playlistTarget by remember { mutableStateOf<VideoItem?>(null) }
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 4 && viewModel.hasMore() && !isLoadingMore
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.loadMore()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            if (!networkState.isOnline) {
                OfflineBanner()
            }
            if (isPreparingDownload) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

        // Top Search Input Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("search_back_btn")) {
                Icon(IconsaxBroken.ArrowLeft, stringResource(R.string.action_back))
            }
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::onQueryChanged,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { viewModel.submitSearch() }),
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onQueryChanged("") }) {
                            Icon(IconsaxBroken.CloseCircle, stringResource(R.string.action_close))
                        }
                    } else {
                        IconButton(onClick = { viewModel.submitSearch() }) {
                            Icon(IconsaxBroken.Search, stringResource(R.string.nav_search))
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
                    .testTag("search_input")
            )
        }

        // Filters Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                SearchFilterType.ALL to R.string.search_filter_all,
                SearchFilterType.VIDEOS to R.string.search_filter_videos,
                SearchFilterType.CHANNELS to R.string.search_filter_channels,
                SearchFilterType.PLAYLISTS to R.string.search_filter_playlists
            ).forEach { (type, labelRes) ->
                FilterChip(
                    selected = filterType == type,
                    onClick = { viewModel.setFilterType(type) },
                    label = { Text(stringResource(labelRes)) }
                )
            }
            listOf(
                SearchDurationFilter.SHORT to "<4m",
                SearchDurationFilter.MEDIUM to "4-20m",
                SearchDurationFilter.LONG to ">20m"
            ).forEach { (dur, label) ->
                FilterChip(
                    selected = durationFilter == dur,
                    onClick = {
                        viewModel.setDurationFilter(if (durationFilter == dur) SearchDurationFilter.ANY else dur)
                    },
                    label = { Text(label) }
                )
            }
        }

        HorizontalDivider()

        // Results / Suggestions / History
        when {
            suggestions.isNotEmpty() && resultsState == null -> {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(suggestions.distinct(), key = { "sug_$it" }) { sug ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.submitSearch(sug) }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(IconsaxBroken.Search, null, modifier = Modifier.size(18.dp))
                            Text(sug, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            resultsState == null -> {
                if (history.isEmpty()) {
                    EmptyStateView(
                        icon = IconsaxBroken.Search,
                        title = stringResource(R.string.search_empty_title),
                        subtitle = stringResource(R.string.search_empty_subtitle)
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(stringResource(R.string.search_history_title), style = MaterialTheme.typography.titleMedium)
                                TextButton(onClick = viewModel::clearHistory) {
                                    Text(stringResource(R.string.search_clear_history))
                                }
                            }
                        }
                        items(history.distinct(), key = { "hist_$it" }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.submitSearch(item) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(IconsaxBroken.Clock, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(12.dp))
                                Text(item, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                IconButton(onClick = { viewModel.deleteHistoryItem(item) }) {
                                    Icon(IconsaxBroken.Close, stringResource(R.string.action_delete), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
            resultsState is UiResult.Loading -> {
                LazyColumn(contentPadding = PaddingValues(16.dp)) {
                    items(6) { VideoCardSkeleton() }
                }
            }
            resultsState is UiResult.Error -> {
                val err = (resultsState as UiResult.Error).error
                ErrorStateView(error = err, onRetry = { viewModel.submitSearch() })
            }
            resultsState is UiResult.Success -> {
                val items = (resultsState as UiResult.Success<List<SearchResultItem>>).data
                if (items.isEmpty()) {
                    EmptyStateView(
                        icon = IconsaxBroken.Search,
                        title = "No results found",
                        subtitle = "Try another keyword or clear active filters."
                    )
                } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    val uniqueResults = items.distinctBy { res ->
                        when (res) {
                            is SearchResultItem.Video -> "v_${res.item.id}"
                            is SearchResultItem.Channel -> "c_${res.item.url}"
                            is SearchResultItem.Playlist -> "p_${res.item.url}"
                        }
                    }
                    items(
                        items = uniqueResults,
                        key = { res ->
                            when (res) {
                                is SearchResultItem.Video -> "v_${res.item.id}"
                                is SearchResultItem.Channel -> "c_${res.item.url}"
                                is SearchResultItem.Playlist -> "p_${res.item.url}"
                            }
                        }
                    ) { res ->
                        when (res) {
                            is SearchResultItem.Video -> {
                                VideoCard(
                                    video = res.item,
                                    onClick = { viewModel.playVideo(res.item, items) },
                                    onChannelClick = { if (res.item.channelUrl.isNotBlank()) onOpenChannel(res.item.channelUrl) },
                                    onPlayNext = { viewModel.playNext(res.item) },
                                    onAddToQueue = { viewModel.addToQueue(res.item) },
                                    onAddToPlaylist = { playlistTarget = res.item },
                                    onDownload = { viewModel.prepareDownload(res.item) }
                                )
                            }
                            is SearchResultItem.Channel -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onOpenChannel(res.item.url) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        AsyncImage(
                                            model = res.item.avatarUrl,
                                            contentDescription = res.item.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(52.dp).clip(CircleShape)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(res.item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (res.item.subscriberCount >= 0) {
                                                Text(
                                                    text = "${YtMaxFormatters.formatCount(res.item.subscriberCount)} subscribers",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Icon(IconsaxBroken.ArrowRight, null, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            is SearchResultItem.Playlist -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onOpenRemotePlaylist(res.item.url) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        AsyncImage(
                                            model = res.item.thumbnailUrl,
                                            contentDescription = res.item.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.width(104.dp).height(60.dp).clip(RoundedCornerShape(8.dp))
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(res.item.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                text = "${res.item.uploaderName} • ${res.item.videoCount} videos",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (isLoadingMore) {
                        item { VideoCardSkeleton() }
                    }
                }
                }
            }
        }
    }
    }

    playlistTarget?.let { target ->
        AddToPlaylistSheet(
            video = target,
            playlists = playlists,
            duplicateChecker = viewModel::checkDuplicate,
            onCreatePlaylist = viewModel::createPlaylist,
            onConfirmAdd = { ids, skip -> viewModel.addVideoToPlaylists(target, ids, skip) },
            onDismiss = { playlistTarget = null }
        )
    }

    downloadDetails?.let { details ->
        DownloadOptionsSheet(
            details = details,
            onSelectVideo = { v, a -> viewModel.enqueueVideoDownload(details, v, a) },
            onSelectAudioOnly = { a -> viewModel.enqueueAudioDownload(details, a) },
            onDismiss = viewModel::dismissDownload
        )
    }
}
