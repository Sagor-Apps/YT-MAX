package com.example.ui.screens.downloads

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.download.DownloadManagerController
import com.example.domain.model.DownloadItem
import com.example.domain.model.DownloadStatus
import com.example.domain.model.VideoItem
import com.example.player.PlaybackController
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloadManagerController: DownloadManagerController,
    private val playbackController: PlaybackController
) : ViewModel() {

    val downloads: StateFlow<List<DownloadItem>> = downloadManagerController.observeAllDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloadSpeeds: StateFlow<Map<Long, Long>> = downloadManagerController.downloadSpeeds

    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val uiMessages: SharedFlow<String> = _uiMessages.asSharedFlow()

    val totalStorageUsedBytes: StateFlow<Long> = downloads.map { list ->
        list.filter { it.status == DownloadStatus.COMPLETED }.sumOf { item ->
            val f = item.localFilePath?.let { File(it) }
            if (f != null && f.exists()) f.length() else item.totalBytes
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    fun playOffline(item: DownloadItem) {
        val completed = downloads.value.filter { it.status == DownloadStatus.COMPLETED }.map {
            VideoItem(
                id = it.videoId,
                url = it.url,
                title = it.title,
                channelName = it.channelName,
                thumbnailUrl = it.thumbnailUrl,
                durationSec = it.durationSec,
                isDownloaded = true
            )
        }
        val target = VideoItem(
            id = item.videoId,
            url = item.url,
            title = item.title,
            channelName = item.channelName,
            thumbnailUrl = item.thumbnailUrl,
            durationSec = item.durationSec,
            isDownloaded = true
        )
        playbackController.playVideo(target, queue = completed.ifEmpty { listOf(target) }, expandPlayer = true)
    }

    fun pause(id: Long) { viewModelScope.launch { downloadManagerController.pauseDownload(id) } }
    fun resumeOrRetry(id: Long) { viewModelScope.launch { downloadManagerController.resumeOrRetryDownload(id) } }
    fun pauseAll() { viewModelScope.launch { downloadManagerController.pauseAllDownloads() } }
    fun resumeAll() { viewModelScope.launch { downloadManagerController.resumeAllDownloads() } }
    fun delete(id: Long) { viewModelScope.launch { downloadManagerController.cancelAndDeleteDownload(id) } }

    fun share(item: DownloadItem) {
        val intent = downloadManagerController.buildShareIntent(item)
        if (intent == null) {
            _uiMessages.tryEmit("Downloaded file not found")
            return
        }
        runCatching {
            val chooser = Intent.createChooser(intent, "Share media").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }.onFailure {
            _uiMessages.tryEmit("No app available to share media")
        }
    }

    fun exportToSaf(downloadId: Long, treeUri: Uri, onComplete: (Boolean) -> Unit) {
        downloadManagerController.exportToSafFolder(downloadId, treeUri, onComplete)
    }
}
