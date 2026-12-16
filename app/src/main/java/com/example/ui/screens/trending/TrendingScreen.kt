package com.example.ui.screens.trending

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.TrendingCategory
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
import com.example.ui.screens.home.HomeViewModel

private val TRENDING_REGIONS = listOf(
    "US" to "United States",
    "BD" to "Bangladesh",
    "IN" to "India",
    "GB" to "United Kingdom",
    "JP" to "Japan",
    "CA" to "Canada",
    "DE" to "Germany",
    "KR" to "South Korea",
    "AU" to "Australia"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrendingScreen(
    onOpenSearch: () -> Unit,
    onOpenChannel: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val networkState by viewModel.networkState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val trendingState by viewModel.trendingState.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val isPreparingDownload by viewModel.isPreparingDownload.collectAsStateWithLifecycle()
    val offlineReady by viewModel.offlineReadyVideos.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val downloadDetails by viewModel.downloadSheetDetails.collectAsStateWithLifecycle()

    var playlistTargetVideo by remember { mutableStateOf<VideoItem?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_trending), style = MaterialTheme.typography.headlineSmall) },
                actions = {
                    IconButton(onClick = onOpenSearch, modifier = Modifier.testTag("trending_search_btn")) {
                        Icon(IconsaxBroken.Search, stringResource(R.string.nav_search))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
        ) {
            if (!networkState.isOnline) {
                OfflineBanner()
            }
            if (isPreparingDownload) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // Selectable Category chips (Music, Gaming, Movies, Podcasts, Live)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TrendingCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { viewModel.selectCategory(cat) },
                        label = { Text(cat.label) },
                        modifier = Modifier.testTag("trending_cat_${cat.name}")
                    )
                }
            }

            // Selectable Country/Region chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TRENDING_REGIONS.forEach { (code, name) ->
                    FilterChip(
                        selected = settings.contentCountry.equals(code, ignoreCase = true),
                        onClick = { viewModel.changeCountry(code) },
                        label = { Text(name) },
                        modifier = Modifier.testTag("region_chip_$code")
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { viewModel.refreshTrending(isPullToRefresh = true) },
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (!networkState.isOnline) {
                        if (offlineReady.isEmpty()) {
                            item {
                                EmptyStateView(
                                    icon = IconsaxBroken.WifiSlash,
                                    title = stringResource(R.string.offline_empty_title),
                                    subtitle = stringResource(R.string.offline_empty_subtitle),
                                    actionLabel = stringResource(R.string.action_retry),
                                    onAction = { viewModel.refreshTrending(false) }
                                )
                            }
                        } else {
                            items(offlineReady.distinctBy { it.id }, key = { "offline_${it.id}" }) { video ->
                                VideoCard(
                                    video = video,
                                    onClick = { viewModel.playVideo(video, offlineReady) },
                                    onPlayNext = { viewModel.playNext(video) },
                                    onAddToQueue = { viewModel.addToQueue(video) },
                                    onAddToPlaylist = { playlistTargetVideo = video },
                                    onShare = { viewModel.shareVideo(video) },
                                    onCopyLink = { viewModel.copyLink(video) }
                                )
                            }
                        }
                        return@LazyColumn
                    }

                    when (val state = trendingState) {
                        UiResult.Loading -> items(6) { VideoCardSkeleton() }
                        is UiResult.Error -> item {
                            ErrorStateView(error = state.error, onRetry = { viewModel.refreshTrending(false) })
                        }
                        is UiResult.Success -> {
                            items(state.data.distinctBy { it.id }, key = { "tr_${it.id}" }) { video ->
                                VideoCard(
                                    video = video,
                                    onClick = { viewModel.playVideo(video, state.data) },
                                    onChannelClick = { if (video.channelUrl.isNotBlank()) onOpenChannel(video.channelUrl) },
                                    onPlayNext = { viewModel.playNext(video) },
                                    onAddToQueue = { viewModel.addToQueue(video) },
                                    onAddToPlaylist = { playlistTargetVideo = video },
                                    onWatchLater = { viewModel.addToWatchLater(video) },
                                    onDownload = { viewModel.prepareDownload(video) },
                                    onShare = { viewModel.shareVideo(video) },
                                    onCopyLink = { viewModel.copyLink(video) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    playlistTargetVideo?.let { target ->
        AddToPlaylistSheet(
            video = target,
            playlists = playlists,
            duplicateChecker = viewModel::checkDuplicate,
            onCreatePlaylist = viewModel::createPlaylist,
            onConfirmAdd = { ids, skip -> viewModel.addVideoToPlaylists(target, ids, skip) },
            onDismiss = { playlistTargetVideo = null }
        )
    }

    downloadDetails?.let { details ->
        DownloadOptionsSheet(
            details = details,
            onSelectVideo = { v, a -> viewModel.enqueueVideoDownload(details, v, a) },
            onSelectAudioOnly = { a -> viewModel.enqueueAudioDownload(details, a) },
            onDismiss = viewModel::dismissDownloadSheet
        )
    }
}
