package com.example.data.download

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.local.dao.DownloadDao
import com.example.data.local.entity.DownloadEntity
import com.example.data.local.prefs.SettingsDataStore
import com.example.domain.model.AudioStreamOption
import com.example.domain.model.DownloadItem
import com.example.domain.model.DownloadStatus
import com.example.domain.model.VideoItem
import com.example.domain.model.VideoStreamOption
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadManagerController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloadDao: DownloadDao,
    private val settingsDataStore: SettingsDataStore
) {
    private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val workManager = WorkManager.getInstance(context)
    private val scheduleMutex = Mutex()

    // In-memory cancellation/pause registry so DownloadWorker never polls SQLite in its I/O loop
    private val stopRequestedIds = ConcurrentHashMap<Long, Boolean>()

    private val _downloadSpeeds = MutableStateFlow<Map<Long, Long>>(emptyMap())
    val downloadSpeeds: StateFlow<Map<Long, Long>> = _downloadSpeeds.asStateFlow()

    fun markActive(downloadId: Long) {
        stopRequestedIds.remove(downloadId)
    }

    fun markStopRequested(downloadId: Long) {
        stopRequestedIds[downloadId] = true
    }

    fun shouldStop(downloadId: Long): Boolean = stopRequestedIds[downloadId] == true

    fun updateSpeed(downloadId: Long, bytesPerSec: Long) {
        _downloadSpeeds.update { current ->
            if (current[downloadId] == bytesPerSec) current
            else current + (downloadId to bytesPerSec.coerceAtLeast(0L))
        }
    }

    fun clearSpeed(downloadId: Long) {
        _downloadSpeeds.update { current ->
            if (downloadId !in current) current else current - downloadId
        }
    }

    fun observeAllDownloads(): Flow<List<DownloadItem>> = downloadDao.observeAll().map { list ->
        list.map {
            DownloadItem(
                id = it.id,
                videoId = it.videoId,
                url = it.url,
                title = it.title,
                channelName = it.channelName,
                thumbnailUrl = it.thumbnailUrl,
                durationSec = it.durationSec,
                qualityLabel = it.qualityLabel,
                videoItag = it.videoItag,
                audioItag = it.audioItag,
                audioOnly = it.audioOnly,
                status = it.status,
                progress = it.progress,
                downloadedBytes = it.downloadedBytes,
                totalBytes = it.totalBytes,
                localFilePath = it.localFilePath,
                safUri = it.safUri,
                errorMessage = it.errorMessage,
                createdAt = it.createdAt
            )
        }
    }

    suspend fun enqueueDownload(
        video: VideoItem,
        videoStream: VideoStreamOption?,
        audioStream: AudioStreamOption?,
        audioOnly: Boolean
    ): Long {
        val qualityLabel = if (audioOnly) {
            "Audio ${audioStream?.averageBitrate ?: 128} kbps"
        } else {
            videoStream?.resolution ?: "Auto"
        }
        val estTotal = when {
            audioOnly -> audioStream?.approxSizeBytes?.coerceAtLeast(0L) ?: 0L
            videoStream != null && videoStream.isVideoOnly ->
                (videoStream.approxSizeBytes.coerceAtLeast(0L) + (audioStream?.approxSizeBytes?.coerceAtLeast(0L) ?: 0L))
            else -> videoStream?.approxSizeBytes?.coerceAtLeast(0L) ?: 0L
        }
        val id = downloadDao.insert(
            DownloadEntity(
                videoId = video.id,
                url = video.url,
                title = video.displayTitle,
                channelName = video.channelName,
                thumbnailUrl = video.displayThumbnail,
                durationSec = video.durationSec,
                qualityLabel = qualityLabel,
                videoItag = videoStream?.itag,
                audioItag = audioStream?.itag,
                audioOnly = audioOnly,
                status = DownloadStatus.QUEUED,
                totalBytes = estTotal
            )
        )
        markActive(id)
        scheduleNextEligibleDownloads()
        return id
    }

    suspend fun pauseDownload(downloadId: Long) {
        markStopRequested(downloadId)
        clearSpeed(downloadId)
        downloadDao.updateStatus(downloadId, DownloadStatus.PAUSED)
        workManager.cancelUniqueWork(uniqueWorkName(downloadId))
        scheduleNextEligibleDownloads()
    }

    suspend fun resumeOrRetryDownload(downloadId: Long) {
        markActive(downloadId)
        downloadDao.updateStatus(downloadId, DownloadStatus.QUEUED, errorMessage = null)
        scheduleNextEligibleDownloads()
    }

    suspend fun pauseAllDownloads() {
        val active = downloadDao.getActiveDownloads()
        active.forEach { dl ->
            markStopRequested(dl.id)
            workManager.cancelUniqueWork(uniqueWorkName(dl.id))
        }
        _downloadSpeeds.value = emptyMap()
        downloadDao.pauseAllActive()
    }

    suspend fun resumeAllDownloads() {
        stopRequestedIds.clear()
        downloadDao.resumeAllPausedOrFailed()
        scheduleNextEligibleDownloads()
    }

    suspend fun cancelAndDeleteDownload(downloadId: Long) = withContext(Dispatchers.IO) {
        markStopRequested(downloadId)
        clearSpeed(downloadId)
        downloadDao.updateStatus(downloadId, DownloadStatus.CANCELLED)
        workManager.cancelUniqueWork(uniqueWorkName(downloadId))
        val entity = downloadDao.getById(downloadId)
        entity?.localFilePath?.let { path ->
            runCatching { File(path).delete() }
        }
        val partsDir = File(context.filesDir, "download_parts")
        partsDir.listFiles()?.filter { it.name.startsWith("dl_${downloadId}_") }?.forEach {
            runCatching { it.delete() }
        }
        downloadDao.deleteById(downloadId)
        scheduleNextEligibleDownloads()
    }

    fun exportToSafFolder(downloadId: Long, treeUri: Uri, onComplete: (Boolean) -> Unit) {
        scope.launch {
            val entity = downloadDao.getById(downloadId)
            val file = entity?.localFilePath?.let { File(it) }
            if (file == null || !file.exists()) {
                withContext(Dispatchers.Main) { onComplete(false) }
                return@launch
            }
            val mime = if (entity.audioOnly) "audio/mp4" else "video/mp4"
            val ok = runCatching {
                val dir = DocumentFile.fromTreeUri(context, treeUri) ?: return@runCatching false
                val doc = dir.createFile(mime, file.name) ?: return@runCatching false
                context.contentResolver.openOutputStream(doc.uri)?.use { out ->
                    FileInputStream(file).use { it.copyTo(out) }
                }
                true
            }.getOrDefault(false)
            withContext(Dispatchers.Main) { onComplete(ok) }
        }
    }

    fun buildShareIntent(download: DownloadItem): Intent? {
        val file = download.localFilePath?.let { File(it) } ?: return null
        if (!file.exists()) return null
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = if (download.audioOnly) "audio/*" else "video/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, download.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun resumePendingOnAppStart() {
        scope.launch {
            // Re-queue any downloads interrupted by a crash/kill while keeping their byte progress intact
            downloadDao.recoverInterruptedDownloads()
            scheduleNextEligibleDownloads()
        }
    }

    suspend fun onWorkerFinished(downloadId: Long) {
        clearSpeed(downloadId)
        scheduleNextEligibleDownloads()
    }

    private suspend fun scheduleNextEligibleDownloads() = scheduleMutex.withLock {
        val settings = settingsDataStore.settings.first()
        val all = downloadDao.getActiveDownloads()
        val runningCount = all.count {
            (it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.MUXING) &&
                !shouldStop(it.id)
        }
        val slotsAvailable = (settings.maxConcurrentDownloads - runningCount).coerceAtLeast(0)
        if (slotsAvailable == 0) return@withLock

        val queued = all
            .filter { it.status == DownloadStatus.QUEUED && !shouldStop(it.id) }
            .sortedBy { it.createdAt }
            .take(slotsAvailable)
        if (queued.isEmpty()) return@withLock

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(
                if (settings.downloadWifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
            )
            .build()

        queued.forEach { dl ->
            markActive(dl.id)
            val request = OneTimeWorkRequestBuilder<DownloadWorker>()
                .setConstraints(constraints)
                .setInputData(Data.Builder().putLong(DownloadWorker.KEY_DOWNLOAD_ID, dl.id).build())
                .build()
            workManager.enqueueUniqueWork(
                uniqueWorkName(dl.id),
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    private fun uniqueWorkName(id: Long) = "ytmax_dl_$id"
}
