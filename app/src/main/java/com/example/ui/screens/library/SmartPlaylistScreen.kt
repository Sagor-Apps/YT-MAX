package com.example.ui.screens.library

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.VideoItem
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.DownloadOptionsSheet
import com.example.ui.components.EmptyStateView
import com.example.ui.components.VideoCard
import com.example.ui.icons.IconsaxBroken
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartPlaylistScreen(
    type: SmartPlaylistType,
    onBack: () -> Unit,
    onOpenChannel: (String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val videos by when (type) {
        SmartPlaylistType.RECENTLY_PLAYED, SmartPlaylistType.HISTORY -> viewModel.recentlyPlayed
        SmartPlaylistType.MOST_PLAYED -> viewModel.mostPlayed
        SmartPlaylistType.RECENTLY_ADDED -> viewModel.recentlyAdded
        SmartPlaylistType.DOWNLOADED -> viewModel.downloadedVideos
        SmartPlaylistType.CACHED -> viewModel.cachedReadyVideos
    }.collectAsStateWithLifecycle()

    val playlists by viewModel.allPlaylists.collectAsStateWithLifecycle()
    val downloadDetails by viewModel.downloadSheetDetails.collectAsStateWithLifecycle()
    var playlistTargetVideo by remember { mutableStateOf<VideoItem?>(null) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(type.title) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("smart_back_btn")) {
                        Icon(IconsaxBroken.ArrowLeft, stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (type == SmartPlaylistType.HISTORY && videos.isNotEmpty()) {
                        TextButton(onClick = viewModel::clearHistory) {
                            Text("Clear")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (videos.isEmpty()) {
            EmptyStateView(
                icon = IconsaxBroken.Library,
                title = "Nothing here yet",
                subtitle = "Videos in ${type.title} will appear automatically.",
                modifier = Modifier.padding(innerPadding).fillMaxSize()
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { viewModel.playVideo(videos.first(), videos) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(IconsaxBroken.Play, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_play_all))
                        }
                        OutlinedButton(
                            onClick = {
                                val shuffled = videos.shuffled()
                                viewModel.playVideo(shuffled.first(), shuffled)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(IconsaxBroken.Shuffle, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_shuffle))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }

                items(videos.distinctBy { it.id }, key = { it.id }) { video ->
                    VideoCard(
                        video = video,
                        compact = true,
                        onClick = { viewModel.playVideo(video, videos) },
                        onChannelClick = if (video.channelUrl.isNotBlank()) ({ onOpenChannel(video.channelUrl) }) else null,
                        onPlayNext = {
                            viewModel.playNext(video)
                            scope.launch { snackbarHostState.showSnackbar("Queued to play next") }
                        },
                        onAddToQueue = {
                            viewModel.addToQueue(video)
                            scope.launch { snackbarHostState.showSnackbar("Added to queue") }
                        },
                        onWatchLater = {
                            viewModel.addToWatchLater(video)
                            scope.launch { snackbarHostState.showSnackbar("Saved to Watch Later") }
                        },
                        onAddToPlaylist = { playlistTargetVideo = video },
                        onDownload = { viewModel.loadDownloadOptions(video) },
                        onShare = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                this.type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, video.url)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(send, video.displayTitle))
                            }
                        },
                        onCopyLink = {
                            runCatching {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("YT Max", video.url))
                                scope.launch { snackbarHostState.showSnackbar("Link copied") }
                            }
                        }
                    )
                }

                item { Spacer(Modifier.height(84.dp)) }
            }
        }
    }

    playlistTargetVideo?.let { target ->
        AddToPlaylistSheet(
            video = target,
            playlists = playlists,
            duplicateChecker = { pid, vid -> viewModel.hasDuplicate(pid, vid) },
            onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
            onConfirmAdd = { ids, skip -> viewModel.addVideoToPlaylists(target, ids, skip) },
            onDismiss = { playlistTargetVideo = null }
        )
    }

    downloadDetails?.let { details ->
        DownloadOptionsSheet(
            details = details,
            onSelectVideo = { v, a -> viewModel.enqueueDownload(v, a, false) },
            onSelectAudioOnly = { a -> viewModel.enqueueDownload(null, a, true) },
            onDismiss = viewModel::dismissDownloadSheet
        )
    }
}
