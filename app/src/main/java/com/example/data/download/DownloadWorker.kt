package com.example.data.download

import android.app.Notification
import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.documentfile.provider.DocumentFile
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.example.R
import com.example.data.extractor.OkHttpExtractorDownloader
import com.example.data.local.dao.DownloadDao
import com.example.data.local.prefs.SettingsDataStore
import com.example.data.repository.StreamRepository
import com.example.domain.model.DownloadStatus
import com.example.domain.model.UiResult
import com.example.util.YtMaxFormatters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

@HiltWorker
class DownloadWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted params: WorkerParameters,
    private val downloadDao: DownloadDao,
    private val streamRepository: StreamRepository,
    private val settingsDataStore: SettingsDataStore,
    private val okHttpClient: OkHttpClient
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val downloadId = inputData.getLong(KEY_DOWNLOAD_ID, -1L)
        if (downloadId <= 0L) return@withContext Result.failure()

        val entity = downloadDao.getById(downloadId) ?: return@withContext Result.failure()
        if (entity.status == DownloadStatus.CANCELLED || entity.status == DownloadStatus.PAUSED) {
            return@withContext Result.success()
        }

        setForeground(createForegroundInfo(entity.title, 0, downloadId.toInt()))
        downloadDao.updateProgress(downloadId, DownloadStatus.DOWNLOADING, 0, entity.downloadedBytes, entity.totalBytes)

        try {
            val detailsResult = streamRepository.getStreamDetails(
                videoUrlOrId = entity.url,
                rydEnabled = false,
                deArrowEnabled = false,
                forceRefresh = true
            )
            val details = when (detailsResult) {
                is UiResult.Success -> detailsResult.data
                is UiResult.Error -> {
                    downloadDao.updateStatus(downloadId, DownloadStatus.FAILED, detailsResult.error.message)
                    return@withContext Result.retry()
                }
                UiResult.Loading -> return@withContext Result.retry()
            }

            val partsDir = File(appContext.filesDir, "download_parts").apply { mkdirs() }
            val outDir = File(appContext.filesDir, "downloads").apply { mkdirs() }
            val safeName = YtMaxFormatters.sanitizeFileName(entity.title)

            if (entity.audioOnly) {
                val audioStream = details.audioStreams.firstOrNull { it.itag == entity.audioItag }
                    ?: details.audioStreams.firstOrNull()
                if (audioStream == null) {
                    downloadDao.updateStatus(downloadId, DownloadStatus.FAILED, "No audio stream available")
                    return@withContext Result.failure()
                }
                val ext = if (audioStream.mimeType.contains("webm", true)) "webm" else "m4a"
                val partFile = File(partsDir, "dl_${downloadId}_audio.$ext")
                val finalFile = File(outDir, "${safeName}_${entity.videoId}.$ext")

                val ok = downloadFileResumable(
                    url = audioStream.url,
                    targetFile = partFile,
                    downloadId = downloadId,
                    title = entity.title,
                    baseBytes = 0L,
                    combinedTotalHint = audioStream.approxSizeBytes.coerceAtLeast(1L)
                )
                if (!ok) return@withContext Result.success() // paused or cancelled
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()

                val safMime = if (ext == "webm") "audio/webm" else "audio/mp4"
                val safUri = copyToSafIfConfigured(finalFile, safMime)
                downloadDao.markCompleted(downloadId, localPath = finalFile.absolutePath, safUri = safUri)
                return@withContext Result.success()
            }

            // Video + Audio download (muxed or separate DASH + MediaMuxer)
            val muxedStream = details.muxedStreams.firstOrNull { it.itag == entity.videoItag }
            if (muxedStream != null) {
                val partFile = File(partsDir, "dl_${downloadId}_muxed.mp4")
                val finalFile = File(outDir, "${safeName}_${entity.videoId}.mp4")
                val ok = downloadFileResumable(
                    url = muxedStream.url,
                    targetFile = partFile,
                    downloadId = downloadId,
                    title = entity.title,
                    baseBytes = 0L,
                    combinedTotalHint = muxedStream.approxSizeBytes.coerceAtLeast(1L)
                )
                if (!ok) return@withContext Result.success()
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()

                val safUri = copyToSafIfConfigured(finalFile, "video/mp4")
                downloadDao.markCompleted(downloadId, localPath = finalFile.absolutePath, safUri = safUri)
                return@withContext Result.success()
            }

            // Separate DASH Video + Audio
            val videoStream = details.videoStreams.firstOrNull { it.itag == entity.videoItag }
                ?: details.videoStreams.firstOrNull { it.mimeType.contains("mp4", true) }
                ?: details.videoStreams.firstOrNull()
            val isWebM = videoStream?.mimeType?.contains("webm", true) == true
            val audioStream = if (isWebM) {
                details.audioStreams.firstOrNull { it.mimeType.contains("webm", true) }
                    ?: details.audioStreams.firstOrNull()
            } else {
                details.audioStreams.firstOrNull { it.itag == entity.audioItag }
                    ?: details.audioStreams.firstOrNull { it.mimeType.contains("mp4", true) }
                    ?: details.audioStreams.firstOrNull()
            }

            if (videoStream == null || audioStream == null) {
                downloadDao.updateStatus(downloadId, DownloadStatus.FAILED, "Matching DASH streams not found")
                return@withContext Result.failure()
            }

            val videoPart = File(partsDir, "dl_${downloadId}_video.${if (isWebM) "webm" else "mp4"}")
            val audioPart = File(partsDir, "dl_${downloadId}_audio.${if (isWebM) "webm" else "m4a"}")
            val finalExt = if (isWebM) "webm" else "mp4"
            val finalFile = File(outDir, "${safeName}_${entity.videoId}.$finalExt")

            val estTotal = (videoStream.approxSizeBytes.coerceAtLeast(0L) +
                audioStream.approxSizeBytes.coerceAtLeast(0L)).coerceAtLeast(1L)

            val vOk = downloadFileResumable(
                url = videoStream.url,
                targetFile = videoPart,
                downloadId = downloadId,
                title = entity.title,
                baseBytes = 0L,
                combinedTotalHint = estTotal
            )
            if (!vOk) return@withContext Result.success()

            val videoActualSize = videoPart.length()
            val aOk = downloadFileResumable(
                url = audioStream.url,
                targetFile = audioPart,
                downloadId = downloadId,
                title = entity.title,
                baseBytes = videoActualSize,
                combinedTotalHint = (videoActualSize + audioStream.approxSizeBytes.coerceAtLeast(0L)).coerceAtLeast(1L)
            )
            if (!aOk) return@withContext Result.success()

            // Mux video + audio using MediaMuxer
            downloadDao.updateProgress(downloadId, DownloadStatus.MUXING, 96, videoActualSize + audioPart.length(), videoActualSize + audioPart.length())
            setForeground(createForegroundInfo("Muxing ${entity.title}", 96, downloadId.toInt()))

            val muxedOk = MediaMuxerHelper.muxVideoAndAudio(
                videoFile = videoPart,
                audioFile = audioPart,
                outputFile = finalFile,
                isWebM = isWebM
            )
            if (!muxedOk) {
                downloadDao.updateStatus(downloadId, DownloadStatus.FAILED, "Failed to mux video and audio")
                return@withContext Result.failure()
            }
            videoPart.delete()
            audioPart.delete()

            val safUri = copyToSafIfConfigured(finalFile, "video/$finalExt")
            downloadDao.markCompleted(downloadId, localPath = finalFile.absolutePath, safUri = safUri)
            Result.success()
        } catch (e: Exception) {
            downloadDao.updateStatus(downloadId, DownloadStatus.FAILED, e.localizedMessage ?: "Download error")
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }

    private suspend fun downloadFileResumable(
        url: String,
        targetFile: File,
        downloadId: Long,
        title: String,
        baseBytes: Long,
        combinedTotalHint: Long
    ): Boolean {
        val existingBytes = if (targetFile.exists()) targetFile.length() else 0L
        val streamingUserAgent = OkHttpExtractorDownloader.lastKnownStreamingUserAgent
            ?: OkHttpExtractorDownloader.USER_AGENT
        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", streamingUserAgent)
        if (existingBytes > 0L) {
            reqBuilder.header("Range", "bytes=$existingBytes-")
        }

        okHttpClient.newCall(reqBuilder.build()).execute().use { response ->
            if (response.code == 416) {
                // Range already satisfied (file complete)
                return true
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            val body = response.body ?: throw IllegalStateException("Empty body")
            val append = response.code == 206 && existingBytes > 0L
            val contentLength = body.contentLength()
            val thisFileTotal = if (contentLength > 0) existingBytes + contentLength else -1L
            val totalExpected = if (thisFileTotal > 0) maxOf(combinedTotalHint, baseBytes + thisFileTotal) else combinedTotalHint

            FileOutputStream(targetFile, append).use { fos ->
                body.byteStream().use { input ->
                    val buf = ByteArray(32 * 1024)
                    var writtenForThis = existingBytes
                    var lastReportTime = 0L

                    while (true) {
                        if (isStopped) return false
                        val latestEntity = downloadDao.getById(downloadId)
                        if (latestEntity == null ||
                            latestEntity.status == DownloadStatus.PAUSED ||
                            latestEntity.status == DownloadStatus.CANCELLED
                        ) {
                            return false
                        }

                        val read = input.read(buf)
                        if (read == -1) break
                        fos.write(buf, 0, read)
                        writtenForThis += read

                        val now = System.currentTimeMillis()
                        if (now - lastReportTime >= 450L) {
                            lastReportTime = now
                            val combinedDone = baseBytes + writtenForThis
                            val pct = ((combinedDone * 95L) / totalExpected.coerceAtLeast(1L)).toInt().coerceIn(0, 95)
                            downloadDao.updateProgress(
                                id = downloadId,
                                status = DownloadStatus.DOWNLOADING,
                                progress = pct,
                                downloadedBytes = combinedDone,
                                totalBytes = totalExpected
                            )
                            setForeground(createForegroundInfo(title, pct, downloadId.toInt()))
                        }
                    }
                }
            }
        }
        return true
    }

    private suspend fun copyToSafIfConfigured(sourceFile: File, mimeType: String): String? {
        val folderUriStr = settingsDataStore.settings.first().downloadFolderUri ?: return null
        return runCatching {
            val treeUri = Uri.parse(folderUriStr)
            val dir = DocumentFile.fromTreeUri(appContext, treeUri) ?: return@runCatching null
            val doc = dir.createFile(mimeType, sourceFile.name) ?: return@runCatching null
            appContext.contentResolver.openOutputStream(doc.uri)?.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out)
                }
            }
            doc.uri.toString()
        }.getOrNull()
    }

    private fun createForegroundInfo(title: String, progress: Int, notifId: Int): ForegroundInfo {
        val notification: Notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(if (progress in 1..95) "$progress% downloaded" else "Preparing download…")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, progress == 0)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_BASE_ID + notifId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(NOTIFICATION_BASE_ID + notifId, notification)
        }
    }

    companion object {
        const val KEY_DOWNLOAD_ID = "download_id"
        const val CHANNEL_ID = "ytmax_downloads_channel"
        private const val NOTIFICATION_BASE_ID = 4000
    }
}
