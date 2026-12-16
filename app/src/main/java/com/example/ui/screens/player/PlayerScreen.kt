package com.example.ui.screens.player

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.LoopMode
import com.example.domain.model.VideoItem
import com.example.player.PlayerEvent
import com.example.player.PlayerUiState
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.DownloadOptionsSheet
import com.example.ui.components.ErrorStateView
import com.example.ui.components.VideoCard
import com.example.ui.icons.IconsaxBroken
import com.example.util.YtMaxFormatters

@Composable
fun MiniPlayerBar(
    uiState: PlayerUiState,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!uiState.hasActiveVideo || uiState.isExpanded || uiState.isInPipMode) return

    val title = uiState.streamDetails?.title
        ?: uiState.queue.getOrNull(uiState.queueIndex)?.title
        ?: "Loading…"
    val channel = uiState.streamDetails?.channelName
        ?: uiState.queue.getOrNull(uiState.queueIndex)?.channelName
        ?: ""
    val thumb = uiState.streamDetails?.thumbnailUrl
        ?: uiState.queue.getOrNull(uiState.queueIndex)?.thumbnailUrl
        ?: ""
    val progress = if (uiState.durationMs > 0) {
        (uiState.currentPositionMs.toFloat() / uiState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onExpand)
            .testTag("mini_player_bar")
    ) {
        Column {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(2.5.dp),
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = thumb,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(64.dp)
                        .height(38.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = channel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.testTag("mini_player_play_pause")
                ) {
                    Icon(
                        imageVector = if (uiState.isPlaying) IconsaxBroken.Pause else IconsaxBroken.Play,
                        contentDescription = stringResource(if (uiState.isPlaying) R.string.action_pause else R.string.action_play),
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("mini_player_close")
                ) {
                    Icon(
                        imageVector = IconsaxBroken.Close,
                        contentDescription = stringResource(R.string.action_close),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PlayerScreen(
    onChannelClick: (String) -> Unit,
    onEnterPip: () -> Unit,
    viewModel: PlayerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val uiState by viewModel.playerUiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val isSubscribed by viewModel.isSubscribed.collectAsStateWithLifecycle()
    val comments by viewModel.comments.collectAsStateWithLifecycle()
    val commentsLoading by viewModel.commentsLoading.collectAsStateWithLifecycle()
    val commentsError by viewModel.commentsError.collectAsStateWithLifecycle()
    val commentSort by viewModel.commentSortMode.collectAsStateWithLifecycle()

    var isFullscreen by remember { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showSubtitlesSheet by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showDescriptionSheet by remember { mutableStateOf(false) }
    var showCommentsSheet by remember { mutableStateOf(false) }
    var showDownloadSheet by remember { mutableStateOf(false) }
    var showPlaylistSheet by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.playerEvents.collect { event ->
            when (event) {
                is PlayerEvent.SponsorAutoSkipped -> {
                    val res = snackbarHostState.showSnackbar(
                        message = context.getString(R.string.sb_skipped_segment, event.segment.category.label),
                        actionLabel = context.getString(R.string.action_undo),
                        duration = SnackbarDuration.Short
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.seekTo(event.returnPositionMs)
                    }
                }
                is PlayerEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun setFullscreen(enter: Boolean) {
        isFullscreen = enter
        activity?.requestedOrientation = if (enter) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(uiState.isInPipMode) {
        if (uiState.isInPipMode && isFullscreen) {
            isFullscreen = false
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    BackHandler {
        if (isFullscreen) {
            setFullscreen(false)
        } else {
            viewModel.setExpanded(false)
        }
    }

    val player = remember { viewModel.playbackController.getOrCreatePlayer() }

    if (isFullscreen || uiState.isInPipMode) {
        Box(modifier = Modifier.fillMaxSize()) {
            PlayerVideoSurface(
                player = player,
                uiState = uiState,
                isFullscreen = isFullscreen,
                pipAllowed = settings.pipEnabled,
                onTogglePlayPause = viewModel::togglePlayPause,
                onSeekTo = viewModel::seekTo,
                onSeekBy = viewModel::seekBy,
                onSetSpeed = viewModel::setSpeed,
                onMinimize = { setFullscreen(false) },
                onToggleFullscreen = { setFullscreen(false) },
                onEnterPip = onEnterPip,
                onOpenQuality = { showQualitySheet = true },
                onOpenSpeed = { showSpeedSheet = true },
                onOpenSubtitles = { showSubtitlesSheet = true },
                onToggleAudioOnly = viewModel::toggleAudioOnly,
                onSkipSegment = viewModel::skipSegment,
                modifier = Modifier.fillMaxSize()
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
            )
        }
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            PlayerVideoSurface(
                player = player,
                uiState = uiState,
                isFullscreen = false,
                pipAllowed = settings.pipEnabled,
                onTogglePlayPause = viewModel::togglePlayPause,
                onSeekTo = viewModel::seekTo,
                onSeekBy = viewModel::seekBy,
                onSetSpeed = viewModel::setSpeed,
                onMinimize = { viewModel.setExpanded(false) },
                onToggleFullscreen = { setFullscreen(true) },
                onEnterPip = onEnterPip,
                onOpenQuality = { showQualitySheet = true },
                onOpenSpeed = { showSpeedSheet = true },
                onOpenSubtitles = { showSubtitlesSheet = true },
                onToggleAudioOnly = viewModel::toggleAudioOnly,
                onSkipSegment = viewModel::skipSegment
            )

            val details = uiState.streamDetails
            if (uiState.error != null && details == null) {
                ErrorStateView(error = uiState.error!!, onRetry = viewModel::retry)
            } else if (details != null) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Text(
                                text = details.title,
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier
                                    .clickable { showDescriptionSheet = true }
                                    .testTag("player_video_title")
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val meta = buildList {
                                    if (details.viewCount >= 0) add("${YtMaxFormatters.formatCount(details.viewCount)} views")
                                    if (details.uploadedDate.isNotBlank()) add(details.uploadedDate)
                                    if (details.isOfflineFallback) add("Offline Playback")
                                }.joinToString(" • ")
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = stringResource(R.string.player_description),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable { showDescriptionSheet = true }
                                )
                            }

                            Spacer(Modifier.height(12.dp))

                            // Channel Row + Subscribe
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(enabled = details.channelUrl.isNotBlank()) {
                                            viewModel.setExpanded(false)
                                            onChannelClick(details.channelUrl)
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = details.channelAvatarUrl,
                                        contentDescription = details.channelName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = details.channelName,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (details.subscriberCount >= 0) {
                                            Text(
                                                text = "${YtMaxFormatters.formatCount(details.subscriberCount)} subscribers",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                if (details.channelUrl.isNotBlank()) {
                                    if (isSubscribed) {
                                        OutlinedButton(onClick = viewModel::toggleSubscribe) {
                                            Text(stringResource(R.string.action_subscribed))
                                        }
                                    } else {
                                        Button(
                                            onClick = viewModel::toggleSubscribe,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary
                                            )
                                        ) {
                                            Text(stringResource(R.string.action_subscribe))
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))

                            // Action Chips Row (Like/Dislike, Download, Playlist, Queue, Sleep, Share)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (details.likeCount >= 0) {
                                    AssistChip(
                                        onClick = {},
                                        leadingIcon = { Icon(IconsaxBroken.Like, null, modifier = Modifier.size(18.dp)) },
                                        label = {
                                            val dislikeSuffix = details.dislikeCount?.let {
                                                " / ${YtMaxFormatters.formatCount(it)}"
                                            }.orEmpty()
                                            Text("${YtMaxFormatters.formatCount(details.likeCount)}$dislikeSuffix")
                                        }
                                    )
                                }
                                AssistChip(
                                    onClick = { showDownloadSheet = true },
                                    leadingIcon = { Icon(IconsaxBroken.Download, null, modifier = Modifier.size(18.dp)) },
                                    label = { Text(stringResource(R.string.action_download)) }
                                )
                                AssistChip(
                                    onClick = { showPlaylistSheet = true },
                                    leadingIcon = { Icon(IconsaxBroken.PlaylistAdd, null, modifier = Modifier.size(18.dp)) },
                                    label = { Text(stringResource(R.string.action_add_to_playlist)) }
                                )
                                AssistChip(
                                    onClick = { showQueueSheet = true },
                                    leadingIcon = { Icon(IconsaxBroken.Queue, null, modifier = Modifier.size(18.dp)) },
                                    label = { Text("${stringResource(R.string.player_queue)} (${uiState.queue.size})") }
                                )
                                AssistChip(
                                    onClick = { viewModel.toggleShuffle() },
                                    leadingIcon = {
                                        Icon(
                                            IconsaxBroken.Shuffle,
                                            null,
                                            tint = if (uiState.shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    label = { Text(stringResource(R.string.action_shuffle)) }
                                )
                                AssistChip(
                                    onClick = { viewModel.cycleLoopMode() },
                                    leadingIcon = {
                                        Icon(
                                            if (uiState.loopMode == LoopMode.ONE) IconsaxBroken.RepeatOne else IconsaxBroken.Repeat,
                                            null,
                                            tint = if (uiState.loopMode != LoopMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    label = { Text(uiState.loopMode.name) }
                                )
                                AssistChip(
                                    onClick = { showSleepSheet = true },
                                    leadingIcon = { Icon(IconsaxBroken.Clock, null, modifier = Modifier.size(18.dp)) },
                                    label = { Text(stringResource(R.string.player_sleep_timer)) }
                                )
                                AssistChip(
                                    onClick = { viewModel.shareCurrentVideo() },
                                    leadingIcon = { Icon(IconsaxBroken.Share, null, modifier = Modifier.size(18.dp)) },
                                    label = { Text(stringResource(R.string.action_share)) }
                                )
                            }

                            Spacer(Modifier.height(10.dp))

                            // Comments Preview Card
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        viewModel.loadComments()
                                        showCommentsSheet = true
                                    }
                                    .testTag("player_comments_card")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(IconsaxBroken.Comment, null, modifier = Modifier.size(20.dp))
                                    Text(
                                        text = stringResource(R.string.player_comments),
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(IconsaxBroken.ArrowRight, null, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        HorizontalDivider()
                        if (details.relatedVideos.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.player_related),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }

                    items(details.relatedVideos.distinctBy { it.id }, key = { "rel_${it.id}" }) { related ->
                        VideoCard(
                            video = related,
                            compact = true,
                            onClick = { viewModel.playRelatedVideo(related) },
                            onPlayNext = { viewModel.playbackController.playNext(related) },
                            onAddToQueue = { viewModel.playbackController.addToQueue(related) }
                        )
                    }
                }
            }
        }
    }

    val currentDetails = uiState.streamDetails
    if (showQualitySheet && currentDetails != null) {
        QualityAndTrackSheet(
            details = currentDetails,
            selectedVideo = uiState.selectedVideoStream,
            selectedAudio = uiState.selectedAudioStream,
            onSelectVideo = viewModel::selectQuality,
            onSelectAudio = viewModel::selectAudioStream,
            onDismiss = { showQualitySheet = false }
        )
    }
    if (showSpeedSheet) {
        SpeedSelectorSheet(
            currentSpeed = uiState.playbackSpeed,
            onSelectSpeed = viewModel::setSpeed,
            onDismiss = { showSpeedSheet = false }
        )
    }
    if (showSubtitlesSheet && currentDetails != null) {
        SubtitleSelectorSheet(
            subtitles = currentDetails.subtitles,
            selectedSubtitle = uiState.selectedSubtitle,
            onSelect = viewModel::selectSubtitle,
            onDismiss = { showSubtitlesSheet = false }
        )
    }
    if (showSleepSheet) {
        SleepTimerSheet(
            remainingMs = uiState.sleepTimerRemainingMs,
            onSelectMinutes = viewModel::setSleepTimer,
            onDismiss = { showSleepSheet = false }
        )
    }
    if (showQueueSheet) {
        QueueSheet(
            queue = uiState.queue,
            currentIndex = uiState.queueIndex,
            onPlayIndex = viewModel::playQueueItem,
            onRemoveIndex = viewModel::removeFromQueue,
            onSaveQueueAsPlaylist = viewModel::saveQueueAsPlaylist,
            onDismiss = { showQueueSheet = false }
        )
    }
    if (showDescriptionSheet && currentDetails != null) {
        DescriptionSheet(
            details = currentDetails,
            onSeekTo = viewModel::seekTo,
            onDismiss = { showDescriptionSheet = false }
        )
    }
    if (showCommentsSheet) {
        CommentsSheet(
            comments = comments,
            isLoading = commentsLoading,
            error = commentsError,
            sortMode = commentSort,
            hasMore = viewModel.hasMoreComments(),
            onChangeSort = viewModel::setCommentSortMode,
            onLoadMore = viewModel::loadMoreComments,
            onRetry = { viewModel.loadComments(forceRefresh = true) },
            onDismiss = { showCommentsSheet = false }
        )
    }
    if (showDownloadSheet && currentDetails != null) {
        DownloadOptionsSheet(
            details = currentDetails,
            onSelectVideo = viewModel::enqueueDownloadVideo,
            onSelectAudioOnly = viewModel::enqueueDownloadAudio,
            onDismiss = { showDownloadSheet = false }
        )
    }
    if (showPlaylistSheet && currentDetails != null) {
        AddToPlaylistSheet(
            video = VideoItem(
                id = currentDetails.videoId,
                url = currentDetails.url,
                title = currentDetails.title,
                channelName = currentDetails.channelName,
                channelUrl = currentDetails.channelUrl,
                thumbnailUrl = currentDetails.thumbnailUrl,
                durationSec = currentDetails.durationSec
            ),
            playlists = playlists,
            duplicateChecker = viewModel::checkDuplicate,
            onCreatePlaylist = viewModel::createPlaylist,
            onConfirmAdd = viewModel::addCurrentToPlaylists,
            onDismiss = { showPlaylistSheet = false }
        )
    }
}
