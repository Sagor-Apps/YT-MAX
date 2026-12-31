package com.example.ui.screens.downloads

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.Composable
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
import com.example.domain.model.DownloadStatus
import com.example.ui.components.EmptyStateView
import com.example.ui.icons.IconsaxBroken
import com.example.util.YtMaxFormatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    onBack: (() -> Unit)? = null,
    viewModel: DownloadsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val downloadSpeeds by viewModel.downloadSpeeds.collectAsStateWithLifecycle()
    val storageUsed by viewModel.totalStorageUsedBytes.collectAsStateWithLifecycle()
    var pendingExportId by remember { mutableStateOf<Long?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        val id = pendingExportId
        if (uri != null && id != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            viewModel.exportToSaf(id, uri) { ok ->
                Toast.makeText(
                    context,
                    if (ok) "Exported to selected folder" else "Export failed",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        pendingExportId = null
    }

    val hasActiveDownloads = downloads.any {
        it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
    }
    val hasPausedOrFailed = downloads.any {
        it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.FAILED
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.downloads_title), style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = stringResource(R.string.downloads_storage_used, YtMaxFormatters.formatBytes(storageUsed)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(IconsaxBroken.ArrowLeft, stringResource(R.string.action_back))
                        }
                    }
                },
                actions = {
                    if (hasActiveDownloads) {
                        IconButton(
                            onClick = viewModel::pauseAll,
                            modifier = Modifier.testTag("downloads_pause_all_btn")
                        ) {
                            Icon(IconsaxBroken.Pause, stringResource(R.string.action_pause))
                        }
                    }
                    if (hasPausedOrFailed) {
                        IconButton(
                            onClick = viewModel::resumeAll,
                            modifier = Modifier.testTag("downloads_resume_all_btn")
                        ) {
                            Icon(IconsaxBroken.Play, stringResource(R.string.action_resume))
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (downloads.isEmpty()) {
            EmptyStateView(
                icon = IconsaxBroken.Download,
                title = stringResource(R.string.downloads_empty),
                subtitle = "Download videos or audio tracks from any video or playlist to play offline.",
                modifier = Modifier.padding(padding)
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize().padding(padding)
            ) {
                items(downloads.distinctBy { it.id }, key = { it.id }) { item ->
                    val speedBps = downloadSpeeds[item.id] ?: 0L
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = item.status == DownloadStatus.COMPLETED) {
                                viewModel.playOffline(item)
                            }
                            .testTag("download_item_${item.id}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = item.thumbnailUrl,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(108.dp)
                                        .height(62.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    val statusLabel = when (item.status) {
                                        DownloadStatus.QUEUED -> "Queued"
                                        DownloadStatus.DOWNLOADING -> "Downloading"
                                        DownloadStatus.MUXING -> "Muxing"
                                        DownloadStatus.PAUSED -> "Paused"
                                        DownloadStatus.COMPLETED -> "Ready Offline"
                                        DownloadStatus.FAILED -> "Failed"
                                        DownloadStatus.CANCELLED -> "Cancelled"
                                    }
                                    Text(
                                        text = "${item.qualityLabel} • $statusLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (item.errorMessage != null && item.status == DownloadStatus.FAILED) {
                                        Text(
                                            text = item.errorMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            val showProgress = item.status == DownloadStatus.DOWNLOADING ||
                                item.status == DownloadStatus.MUXING ||
                                item.status == DownloadStatus.QUEUED ||
                                ((item.status == DownloadStatus.PAUSED || item.status == DownloadStatus.FAILED) &&
                                    (item.progress > 0 || item.downloadedBytes > 0L))

                            if (showProgress) {
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { (item.progress / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(4.dp))
                                val sizeLabel = if (item.totalBytes > 0L) {
                                    "${YtMaxFormatters.formatBytes(item.downloadedBytes)} / ${YtMaxFormatters.formatBytes(item.totalBytes)}"
                                } else {
                                    YtMaxFormatters.formatBytes(item.downloadedBytes)
                                }
                                val speedSuffix = if (item.status == DownloadStatus.DOWNLOADING && speedBps > 0L) {
                                    " • ${YtMaxFormatters.formatBytes(speedBps)}/s"
                                } else ""
                                Text(
                                    text = "${item.progress}% • $sizeLabel$speedSuffix",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                when (item.status) {
                                    DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                                        IconButton(onClick = { viewModel.pause(item.id) }) {
                                            Icon(IconsaxBroken.Pause, stringResource(R.string.action_pause), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    DownloadStatus.PAUSED, DownloadStatus.FAILED -> {
                                        IconButton(onClick = { viewModel.resumeOrRetry(item.id) }) {
                                            Icon(IconsaxBroken.Refresh, stringResource(R.string.action_resume), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    DownloadStatus.COMPLETED -> {
                                        IconButton(onClick = { viewModel.playOffline(item) }) {
                                            Icon(IconsaxBroken.Play, stringResource(R.string.action_play), modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = {
                                            pendingExportId = item.id
                                            safFolderLauncher.launch(null)
                                        }) {
                                            Icon(IconsaxBroken.Export, stringResource(R.string.downloads_export_saf), modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { viewModel.share(item) }) {
                                            Icon(IconsaxBroken.Share, stringResource(R.string.action_share), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    else -> Unit
                                }
                                IconButton(onClick = { viewModel.delete(item.id) }) {
                                    Icon(IconsaxBroken.Trash, stringResource(R.string.action_delete), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
