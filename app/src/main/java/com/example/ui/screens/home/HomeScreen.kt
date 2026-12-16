package com.example.ui.screens.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenChannel: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val networkState by viewModel.networkState.collectAsStateWithLifecycle()
    val trendingState by viewModel.trendingState.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val isPreparingDownload by viewModel.isPreparingDownload.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val subFeed by viewModel.subscriptionFeed.collectAsStateWithLifecycle()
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
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = IconsaxBroken.Play,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text("YT Max", style = MaterialTheme.typography.headlineSmall)
                    }
                },
                actions = {
                    IconButton(onClick = onOpenDownloads, modifier = Modifier.testTag("home_downloads_btn")) {
                        Icon(IconsaxBroken.Download, stringResource(R.string.nav_downloads))
                    }
                    IconButton(onClick = onOpenSearch, modifier = Modifier.testTag("home_search_btn")) {
                        Icon(IconsaxBroken.Search, stringResource(R.string.nav_search))
                    }
                    IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("home_settings_btn")) {
                        Icon(IconsaxBroken.Settings, stringResource(R.string.nav_settings))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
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

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { viewModel.refreshTrending(isPullToRefresh = true) },
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Hero Banner Card
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .clip(RoundedCornerShape(18.dp))
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_hero_vault_1797418050011),
                                contentDescription = "YT Max Vault",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color.Black.copy(alpha = 0.78f),
                                                Color.Black.copy(alpha = 0.25f)
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = "Ad-Free • SponsorBlock • Smart Cache",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = if (networkState.isOnline) "Discover Without Limits" else "Offline Library Ready",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Offline mode: automatically show cached & downloaded items without endless spinners
                    if (!networkState.isOnline) {
                        if (offlineReady.isNotEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.home_offline_ready),
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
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
                        } else {
                            item {
                                EmptyStateView(
                                    icon = IconsaxBroken.WifiSlash,
                                    title = stringResource(R.string.offline_empty_title),
                                    subtitle = stringResource(R.string.offline_empty_subtitle),
                                    actionLabel = stringResource(R.string.action_retry),
                                    onAction = { viewModel.refreshTrending(false) }
                                )
                            }
                        }
                        return@LazyColumn
                    }

                    // Continue Watching horizontal strip
                    if (continueWatching.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.home_continue_watching),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        item {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(continueWatching.take(10).distinctBy { it.id }, key = { "cw_${it.id}" }) { v ->
                                    Column(
                                        modifier = Modifier
                                            .width(168.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { viewModel.playVideo(v, continueWatching) }
                                    ) {
                                        AsyncImage(
                                            model = v.displayThumbnail,
                                            contentDescription = v.displayTitle,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(16f / 9f)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = v.displayTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = v.channelName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Latest from Subscriptions preview
                    if (subFeed.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.home_from_subscriptions),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(subFeed.take(4).distinctBy { it.id }, key = { "sub_${it.id}" }) { video ->
                            VideoCard(
                                video = video,
                                compact = true,
                                onClick = { viewModel.playVideo(video, subFeed) },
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

                    // Trending Now + Category Chips
                    item {
                        Text(
                            text = stringResource(R.string.home_trending_now),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TrendingCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { viewModel.selectCategory(cat) },
                                    label = { Text(cat.label) },
                                    modifier = Modifier.testTag("home_cat_${cat.name}")
                                )
                            }
                        }
                    }

                    when (val state = trendingState) {
                        UiResult.Loading -> {
                            items(5) { VideoCardSkeleton() }
                        }
                        is UiResult.Error -> {
                            item {
                                ErrorStateView(error = state.error, onRetry = { viewModel.refreshTrending(false) })
                            }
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
