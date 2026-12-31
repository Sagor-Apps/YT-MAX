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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicLongArray

@HiltWorker
class DownloadWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted params: WorkerParameters,
    private val downloadDao: DownloadDao,
    private val downloadManagerController: DownloadManagerController,
    private val streamRepository: StreamRepository,
    private val settingsDataStore: SettingsDataStore,
    private val okHttpClient: OkHttpClient
) : CoroutineWorker(appContext, params) {

    private class HttpStatusException(val code: Int) : IOException("HTTP $code")

    private data class PartMeta(
        val itag: Int,
        val totalLength: Long,
        val chunkSize: Long,
        val completed: Boolean,
        val written: LongArray
    )

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val downloadId = inputData.getLong(KEY_DOWNLOAD_ID, -1L)
        if (downloadId <= 0L) return@withContext Result.failure()

        val entity = downloadDao.getById(downloadId) ?: return@withContext Result.failure()
        if (entity.status == DownloadStatus.CANCELLED ||
            entity.status == DownloadStatus.PAUSED ||
            isPausedOrCancelled(downloadId)
        ) {
            downloadManagerController.onWorkerFinished(downloadId)
            return@withContext Result.success()
        }

        val preservedProgress = if (entity.totalBytes > 0L && entity.downloadedBytes > 0L) {
            ((entity.downloadedBytes * 95L) / entity.totalBytes).toInt().coerceIn(0, 95)
        } else {
            entity.progress.coerceIn(0, 95)
        }

        safeSetForeground(createForegroundInfo(entity.title, preservedProgress, downloadId.toInt(), 0L))
        // Preserve existing downloadedBytes and progress so resume never resets to 0%
        downloadDao.updateProgress(
            id = downloadId,
            status = DownloadStatus.DOWNLOADING,
            progress = preservedProgress,
            downloadedBytes = entity.downloadedBytes,
            totalBytes = entity.totalBytes
        )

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
                    if (isPausedOrCancelled(downloadId)) {
                        downloadManagerController.onWorkerFinished(downloadId)
                        return@withContext Result.success()
                    }
                    downloadDao.updateStatus(downloadId, DownloadStatus.QUEUED, detailsResult.error.message)
                    downloadManagerController.onWorkerFinished(downloadId)
                    return@withContext if (runAttemptCount < 3) Result.retry() else {
                        downloadDao.updateStatus(downloadId, DownloadStatus.FAILED, detailsResult.error.message)
                        Result.failure()
                    }
                }
                UiResult.Loading -> return@withContext Result.retry()
            }

            if (isPausedOrCancelled(downloadId)) {
                downloadManagerController.onWorkerFinished(downloadId)
                return@withContext Result.success()
            }

            val partsDir = File(appContext.filesDir, "download_parts").apply { mkdirs() }
            val outDir = File(appContext.filesDir, "downloads").apply { mkdirs() }
            val safeName = YtMaxFormatters.sanitizeFileName(entity.title)

            if (entity.audioOnly) {
                val audioStream = details.audioStreams.firstOrNull { it.itag == entity.audioItag }
                    ?: details.audioStreams.firstOrNull()
                if (audioStream == null) {
                    downloadDao.updateStatus(downloadId, DownloadStatus.FAILED, "No audio stream available")
                    downloadManagerController.onWorkerFinished(downloadId)
                    return@withContext Result.failure()
                }
                val ext = if (audioStream.mimeType.contains("webm", true)) "webm" else "m4a"
                val partFile = File(partsDir, "dl_${downloadId}_audio.$ext")
                val metaFile = File(partsDir, "${partFile.name}.meta")
                val finalFile = File(outDir, "${safeName}_${entity.videoId}.$ext")

                val downloadedLen = downloadPartFastResumable(
                    url = audioStream.url,
                    itag = audioStream.itag,
                    targetFile = partFile,
                    metaFile = metaFile,
                    downloadId = downloadId,
                    title = entity.title,
                    baseBytes = 0L,
                    combinedTotalHint = maxOf(entity.totalBytes, audioStream.approxSizeBytes.coerceAtLeast(1L))
                )
                if (downloadedLen < 0L) {
                    downloadManagerController.onWorkerFinished(downloadId)
                    return@withContext Result.success()
                }

                moveOrCopyFile(partFile, finalFile)
                metaFile.delete()

                val safMime = if (ext == "webm") "audio/webm" else "audio/mp4"
                val safUri = copyToSafIfConfigured(finalFile, safMime)
                downloadDao.markCompleted(downloadId, localPath = finalFile.absolutePath, safUri = safUri)
                downloadManagerController.onWorkerFinished(downloadId)
                return@withContext Result.success()
            }

            // Video + Audio download (muxed or separate DASH + MediaMuxer)
            val muxedStream = details.muxedStreams.firstOrNull { it.itag == entity.videoItag }
            if (muxedStream != null) {
                val partFile = File(partsDir, "dl_${downloadId}_muxed.mp4")
                val metaFile = File(partsDir, "${partFile.name}.meta")
                val finalFile = File(outDir, "${safeName}_${entity.videoId}.mp4")
                val downloadedLen = downloadPartFastResumable(
                    url = muxedStream.url,
                    itag = muxedStream.itag,
                    targetFile = partFile,
                    metaFile = metaFile,
                    downloadId = downloadId,
                    title = entity.title,
                    baseBytes = 0L,
                    combinedTotalHint = maxOf(entity.totalBytes, muxedStream.approxSizeBytes.coerceAtLeast(1L))
                )
                if (downloadedLen < 0L) {
                    downloadManagerController.onWorkerFinished(downloadId)
                    return@withContext Result.success()
                }

                moveOrCopyFile(partFile, finalFile)
                metaFile.delete()

                val safUri = copyToSafIfConfigured(finalFile, "video/mp4")
                downloadDao.markCompleted(downloadId, localPath = finalFile.absolutePath, safUri = safUri)
                downloadManagerController.onWorkerFinished(downloadId)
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
                downloadManagerController.onWorkerFinished(downloadId)
                return@withContext Result.failure()
            }

            val videoPart = File(partsDir, "dl_${downloadId}_video.${if (isWebM) "webm" else "mp4"}")
            val videoMetaFile = File(partsDir, "${videoPart.name}.meta")
            val audioPart = File(partsDir, "dl_${downloadId}_audio.${if (isWebM) "webm" else "m4a"}")
            val audioMetaFile = File(partsDir, "${audioPart.name}.meta")
            val finalExt = if (isWebM) "webm" else "mp4"
            val finalFile = File(outDir, "${safeName}_${entity.videoId}.$finalExt")

            val estAudioBytes = audioStream.approxSizeBytes.coerceAtLeast(0L)
            val estTotal = maxOf(
                entity.totalBytes,
                (videoStream.approxSizeBytes.coerceAtLeast(0L) + estAudioBytes).coerceAtLeast(1L)
            )

            val videoActualSize = downloadPartFastResumable(
                url = videoStream.url,
                itag = videoStream.itag,
                targetFile = videoPart,
                metaFile = videoMetaFile,
                downloadId = downloadId,
                title = entity.title,
                baseBytes = 0L,
                combinedTotalHint = estTotal
            )
            if (videoActualSize < 0L) {
                downloadManagerController.onWorkerFinished(downloadId)
                return@withContext Result.success()
            }

            val audioActualSize = downloadPartFastResumable(
                url = audioStream.url,
                itag = audioStream.itag,
                targetFile = audioPart,
                metaFile = audioMetaFile,
                downloadId = downloadId,
                title = entity.title,
                baseBytes = videoActualSize,
                combinedTotalHint = maxOf(estTotal, videoActualSize + estAudioBytes)
            )
            if (audioActualSize < 0L) {
                downloadManagerController.onWorkerFinished(downloadId)
                return@withContext Result.success()
            }

            // Mux video + audio using MediaMuxer
            downloadManagerController.clearSpeed(downloadId)
            val totalMediaBytes = videoActualSize + audioActualSize
            downloadDao.updateProgress(downloadId, DownloadStatus.MUXING, 96, totalMediaBytes, totalMediaBytes)
            safeSetForeground(createForegroundInfo("Muxing ${entity.title}", 96, downloadId.toInt(), 0L))

            val muxedOk = MediaMuxerHelper.muxVideoAndAudio(
                videoFile = videoPart,
                audioFile = audioPart,
                outputFile = finalFile,
                isWebM = isWebM
            )
            if (!muxedOk) {
                downloadDao.updateStatus(downloadId, DownloadStatus.FAILED, "Failed to mux video and audio")
                downloadManagerController.onWorkerFinished(downloadId)
                return@withContext Result.failure()
            }
            videoPart.delete()
            videoMetaFile.delete()
            audioPart.delete()
            audioMetaFile.delete()

            val safUri = copyToSafIfConfigured(finalFile, "video/$finalExt")
            downloadDao.markCompleted(downloadId, localPath = finalFile.absolutePath, safUri = safUri)
            downloadManagerController.onWorkerFinished(downloadId)
            Result.success()
        } catch (ce: CancellationException) {
            downloadManagerController.clearSpeed(downloadId)
            throw ce
        } catch (e: Exception) {
            downloadManagerController.clearSpeed(downloadId)
            if (isPausedOrCancelled(downloadId)) {
                downloadManagerController.onWorkerFinished(downloadId)
                return@withContext Result.success()
            }
            val msg = e.localizedMessage ?: "Download interrupted"
            if (runAttemptCount < 3) {
                // Keep QUEUED and preserve downloadedBytes/progress so WorkManager resumes seamlessly
                downloadDao.updateStatus(downloadId, DownloadStatus.QUEUED, msg)
                Result.retry()
            } else {
                downloadDao.updateStatus(downloadId, DownloadStatus.FAILED, msg)
                downloadManagerController.onWorkerFinished(downloadId)
                Result.failure()
            }
        }
    }

    /**
     * Downloads a stream part using multi-connection parallel byte-range chunks (4 concurrent streams)
     * with an atomic `.meta` chunk-progress sidecar for instant, exact-byte resume across pauses,
     * network drops, or crashes. Returns total downloaded bytes, or -1L if paused/cancelled.
     */
    private suspend fun downloadPartFastResumable(
        url: String,
        itag: Int,
        targetFile: File,
        metaFile: File,
        downloadId: Long,
        title: String,
        baseBytes: Long,
        combinedTotalHint: Long
    ): Long {
        val existingMeta = readPartMeta(metaFile)
        if (existingMeta != null &&
            existingMeta.itag == itag &&
            existingMeta.completed &&
            existingMeta.totalLength > 0L &&
            targetFile.exists() &&
            targetFile.length() == existingMeta.totalLength
        ) {
            return existingMeta.totalLength
        }

        val streamingUserAgent = OkHttpExtractorDownloader.lastKnownStreamingUserAgent
            ?: OkHttpExtractorDownloader.USER_AGENT

        // Fast resume path: if we already have valid chunk metadata on disk for the same itag,
        // skip the probe round-trip and immediately resume incomplete chunks!
        if (existingMeta != null &&
            existingMeta.itag == itag &&
            existingMeta.totalLength >= PARALLEL_MIN_BYTES &&
            existingMeta.chunkSize > 0L &&
            existingMeta.written.isNotEmpty() &&
            targetFile.exists() &&
            targetFile.length() == existingMeta.totalLength
        ) {
            return downloadChunkedParallel(
                url = url,
                itag = itag,
                totalLength = existingMeta.totalLength,
                chunkSize = existingMeta.chunkSize,
                initialWritten = existingMeta.written,
                targetFile = targetFile,
                metaFile = metaFile,
                downloadId = downloadId,
                title = title,
                baseBytes = baseBytes,
                combinedTotalHint = maxOf(combinedTotalHint, baseBytes + existingMeta.totalLength),
                userAgent = streamingUserAgent
            )
        }

        // Probe range support via Range: bytes=0-0 (more reliable than HEAD on googlevideo.com)
        val probeReq = Request.Builder()
            .url(url)
            .header("User-Agent", streamingUserAgent)
            .header("Range", "bytes=0-0")
            .build()

        okHttpClient.newCall(probeReq).execute().use { probeResp ->
            if (!probeResp.isSuccessful) {
                throw HttpStatusException(probeResp.code)
            }
            if (probeResp.code == 206) {
                val totalLength = parseTotalFromContentRange(probeResp.header("Content-Range"))
                if (totalLength >= PARALLEL_MIN_BYTES) {
                    probeResp.close()
                    val chunkSize = chooseChunkSize(totalLength)
                    val numChunks = ((totalLength + chunkSize - 1L) / chunkSize).toInt()
                    val initialWritten = LongArray(numChunks) { 0L }
                    if (targetFile.exists()) targetFile.delete()
                    RandomAccessFile(targetFile, "rw").use { it.setLength(totalLength) }
                    writePartMeta(
                        metaFile,
                        PartMeta(itag, totalLength, chunkSize, completed = false, written = initialWritten)
                    )
                    return downloadChunkedParallel(
                        url = url,
                        itag = itag,
                        totalLength = totalLength,
                        chunkSize = chunkSize,
                        initialWritten = initialWritten,
                        targetFile = targetFile,
                        metaFile = metaFile,
                        downloadId = downloadId,
                        title = title,
                        baseBytes = baseBytes,
                        combinedTotalHint = maxOf(combinedTotalHint, baseBytes + totalLength),
                        userAgent = streamingUserAgent
                    )
                } else {
                    probeResp.close()
                    return downloadSequentialResumable(
                        url = url,
                        itag = itag,
                        targetFile = targetFile,
                        metaFile = metaFile,
                        downloadId = downloadId,
                        title = title,
                        baseBytes = baseBytes,
                        combinedTotalHint = combinedTotalHint,
                        userAgent = streamingUserAgent
                    )
                }
            } else {
                // Server returned 200 (ignored Range header): consume this exact stream directly with large buffer
                val body = probeResp.body ?: throw IllegalStateException("Empty body")
                val totalLen = body.contentLength()
                val totalExpected = if (totalLen > 0) maxOf(combinedTotalHint, baseBytes + totalLen) else combinedTotalHint
                var writtenForThis = 0L
                BufferedOutputStream(FileOutputStream(targetFile, false), SEQUENTIAL_BUFFER_SIZE).use { bos ->
                    body.byteStream().use { input ->
                        val buf = ByteArray(SEQUENTIAL_BUFFER_SIZE)
                        var lastReportTime = System.currentTimeMillis()
                        var lastSpeedBytes = 0L
                        while (true) {
                            if (isPausedOrCancelled(downloadId)) return -1L
                            val read = input.read(buf)
                            if (read == -1) break
                            bos.write(buf, 0, read)
                            writtenForThis += read

                            val now = System.currentTimeMillis()
                            val elapsed = now - lastReportTime
                            if (elapsed >= REPORT_INTERVAL_MS) {
                                val speedBps = ((writtenForThis - lastSpeedBytes) * 1000L) / elapsed.coerceAtLeast(1L)
                                lastSpeedBytes = writtenForThis
                                lastReportTime = now
                                downloadManagerController.updateSpeed(downloadId, speedBps)
                                val combinedDone = baseBytes + writtenForThis
                                val pct = ((combinedDone * 95L) / totalExpected.coerceAtLeast(1L)).toInt().coerceIn(0, 95)
                                downloadDao.updateProgress(downloadId, DownloadStatus.DOWNLOADING, pct, combinedDone, totalExpected)
                                safeSetForeground(createForegroundInfo(title, pct, downloadId.toInt(), speedBps))
                            }
                        }
                        bos.flush()
                    }
                }
                if (isPausedOrCancelled(downloadId)) return -1L
                writePartMeta(
                    metaFile,
                    PartMeta(itag, writtenForThis, writtenForThis.coerceAtLeast(1L), completed = true, written = longArrayOf(writtenForThis))
                )
                return writtenForThis
            }
        }
    }

    private suspend fun downloadChunkedParallel(
        url: String,
        itag: Int,
        totalLength: Long,
        chunkSize: Long,
        initialWritten: LongArray,
        targetFile: File,
        metaFile: File,
        downloadId: Long,
        title: String,
        baseBytes: Long,
        combinedTotalHint: Long,
        userAgent: String
    ): Long = coroutineScope {
        val numChunks = initialWritten.size
        val chunkWritten = AtomicLongArray(numChunks)
        var initialSum = 0L
        for (i in 0 until numChunks) {
            val maxLen = chunkExpectedLength(i, numChunks, chunkSize, totalLength)
            val clamped = initialWritten[i].coerceIn(0L, maxLen)
            chunkWritten.set(i, clamped)
            initialSum += clamped
        }

        val totalWrittenThisFile = AtomicLong(initialSum)
        val nextChunkIdx = AtomicInteger(0)
        val workersRunning = AtomicBoolean(true)

        val reporterJob = launch(Dispatchers.IO) {
            var lastSpeedTime = System.currentTimeMillis()
            var lastSpeedBytes = totalWrittenThisFile.get()
            var lastNotifTime = 0L
            while (workersRunning.get()) {
                delay(REPORT_INTERVAL_MS)
                if (!workersRunning.get() || isPausedOrCancelled(downloadId)) break
                val now = System.currentTimeMillis()
                val writtenNow = totalWrittenThisFile.get()
                val elapsed = (now - lastSpeedTime).coerceAtLeast(1L)
                val speedBps = ((writtenNow - lastSpeedBytes).coerceAtLeast(0L) * 1000L) / elapsed
                lastSpeedBytes = writtenNow
                lastSpeedTime = now

                downloadManagerController.updateSpeed(downloadId, speedBps)
                writePartMeta(
                    metaFile,
                    PartMeta(itag, totalLength, chunkSize, completed = false, written = snapshotArray(chunkWritten))
                )
                val combinedDone = baseBytes + writtenNow
                val pct = ((combinedDone * 95L) / combinedTotalHint.coerceAtLeast(1L)).toInt().coerceIn(0, 95)
                downloadDao.updateProgress(downloadId, DownloadStatus.DOWNLOADING, pct, combinedDone, combinedTotalHint)

                if (now - lastNotifTime >= NOTIF_INTERVAL_MS) {
                    lastNotifTime = now
                    safeSetForeground(createForegroundInfo(title, pct, downloadId.toInt(), speedBps))
                }
            }
        }

        try {
            val workers = (0 until CONCURRENT_CHUNKS).map {
                async(Dispatchers.IO) {
                    val buf = ByteArray(CHUNK_IO_BUFFER_SIZE)
                    RandomAccessFile(targetFile, "rw").use { raf ->
                        while (true) {
                            if (isPausedOrCancelled(downloadId)) break
                            val idx = nextChunkIdx.getAndIncrement()
                            if (idx >= numChunks) break

                            val expectedLen = chunkExpectedLength(idx, numChunks, chunkSize, totalLength)
                            if (chunkWritten.get(idx) >= expectedLen) continue

                            val chunkBaseOffset = idx.toLong() * chunkSize
                            val chunkEndByte = chunkBaseOffset + expectedLen - 1L

                            var attempt = 0
                            while (attempt < MAX_CHUNK_RETRIES) {
                                if (isPausedOrCancelled(downloadId)) break
                                val alreadyInChunk = chunkWritten.get(idx)
                                if (alreadyInChunk >= expectedLen) break

                                val startByte = chunkBaseOffset + alreadyInChunk
                                val req = Request.Builder()
                                    .url(url)
                                    .header("User-Agent", userAgent)
                                    .header("Range", "bytes=$startByte-$chunkEndByte")
                                    .build()

                                try {
                                    okHttpClient.newCall(req).execute().use { resp ->
                                        if (resp.code == 416) {
                                            chunkWritten.set(idx, expectedLen)
                                            return@use
                                        }
                                        if (resp.code == 403 || resp.code == 410) {
                                            // Signed URL expired: stop fast so worker can refresh URL while preserving chunks
                                            throw HttpStatusException(resp.code)
                                        }
                                        if (!resp.isSuccessful) {
                                            throw HttpStatusException(resp.code)
                                        }
                                        val body = resp.body ?: throw IOException("Empty chunk body")
                                        val writeStart = if (resp.code == 206) startByte else {
                                            // Fallback if edge sent 200 for full file
                                            chunkWritten.set(idx, 0L)
                                            chunkBaseOffset
                                        }
                                        raf.seek(writeStart)
                                        body.byteStream().use { input ->
                                            var localOffset = if (resp.code == 206) alreadyInChunk else 0L
                                            while (localOffset < expectedLen) {
                                                if (isPausedOrCancelled(downloadId)) break
                                                val toRead = minOf(buf.size.toLong(), expectedLen - localOffset).toInt()
                                                val read = input.read(buf, 0, toRead)
                                                if (read == -1) break
                                                raf.write(buf, 0, read)
                                                localOffset += read
                                                val prev = chunkWritten.get(idx)
                                                chunkWritten.set(idx, localOffset)
                                                val delta = (localOffset - prev).coerceAtLeast(0L)
                                                totalWrittenThisFile.addAndGet(delta)
                                            }
                                        }
                                    }
                                    if (chunkWritten.get(idx) >= expectedLen || isPausedOrCancelled(downloadId)) {
                                        break
                                    } else {
                                        attempt++
                                    }
                                } catch (httpErr: HttpStatusException) {
                                    if (httpErr.code == 403 || httpErr.code == 410) throw httpErr
                                    attempt++
                                    if (attempt >= MAX_CHUNK_RETRIES) throw httpErr
                                    delay(250L * attempt)
                                } catch (ioe: IOException) {
                                    if (isPausedOrCancelled(downloadId)) break
                                    attempt++
                                    if (attempt >= MAX_CHUNK_RETRIES) throw ioe
                                    delay(250L * attempt)
                                }
                            }
                        }
                    }
                }
            }
            workers.awaitAll()
        } finally {
            workersRunning.set(false)
            reporterJob.cancel()
        }

        val finalWritten = snapshotArray(chunkWritten)
        val totalDone = finalWritten.sum()

        if (isPausedOrCancelled(downloadId)) {
            val currentStatus = downloadDao.getById(downloadId)?.status
            if (currentStatus == null || currentStatus == DownloadStatus.CANCELLED) {
                runCatching { targetFile.delete() }
                runCatching { metaFile.delete() }
            } else {
                writePartMeta(metaFile, PartMeta(itag, totalLength, chunkSize, completed = false, written = finalWritten))
                val combinedDone = baseBytes + totalDone
                val pct = ((combinedDone * 95L) / combinedTotalHint.coerceAtLeast(1L)).toInt().coerceIn(0, 95)
                downloadDao.updateProgress(downloadId, DownloadStatus.PAUSED, pct, combinedDone, combinedTotalHint)
            }
            return@coroutineScope -1L
        }

        val allComplete = (0 until numChunks).all { i ->
            finalWritten[i] >= chunkExpectedLength(i, numChunks, chunkSize, totalLength)
        }
        if (!allComplete) {
            writePartMeta(metaFile, PartMeta(itag, totalLength, chunkSize, completed = false, written = finalWritten))
            throw IOException("Incomplete chunk download ($totalDone / $totalLength)")
        }

        writePartMeta(metaFile, PartMeta(itag, totalLength, chunkSize, completed = true, written = finalWritten))
        val combinedDone = baseBytes + totalLength
        val pct = ((combinedDone * 95L) / combinedTotalHint.coerceAtLeast(1L)).toInt().coerceIn(0, 95)
        downloadDao.updateProgress(downloadId, DownloadStatus.DOWNLOADING, pct, combinedDone, combinedTotalHint)
        totalLength
    }

    private suspend fun downloadSequentialResumable(
        url: String,
        itag: Int,
        targetFile: File,
        metaFile: File,
        downloadId: Long,
        title: String,
        baseBytes: Long,
        combinedTotalHint: Long,
        userAgent: String
    ): Long {
        val existingMeta = readPartMeta(metaFile)
        val existingBytes = if (existingMeta?.itag == itag && targetFile.exists()) targetFile.length() else 0L
        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
        if (existingBytes > 0L) {
            reqBuilder.header("Range", "bytes=$existingBytes-")
        }

        okHttpClient.newCall(reqBuilder.build()).execute().use { response ->
            if (response.code == 416) {
                val len = targetFile.length()
                writePartMeta(metaFile, PartMeta(itag, len, len.coerceAtLeast(1L), completed = true, written = longArrayOf(len)))
                return len
            }
            if (!response.isSuccessful) {
                throw HttpStatusException(response.code)
            }
            val body = response.body ?: throw IllegalStateException("Empty body")
            val append = response.code == 206 && existingBytes > 0L
            val contentLength = body.contentLength()
            val thisFileTotal = when {
                append && contentLength > 0 -> existingBytes + contentLength
                contentLength > 0 -> contentLength
                else -> -1L
            }
            val totalExpected = if (thisFileTotal > 0) maxOf(combinedTotalHint, baseBytes + thisFileTotal) else combinedTotalHint

            var writtenForThis = if (append) existingBytes else 0L
            BufferedOutputStream(FileOutputStream(targetFile, append), SEQUENTIAL_BUFFER_SIZE).use { bos ->
                body.byteStream().use { input ->
                    val buf = ByteArray(SEQUENTIAL_BUFFER_SIZE)
                    var lastReportTime = System.currentTimeMillis()
                    var lastSpeedBytes = writtenForThis
                    var lastNotifTime = 0L

                    while (true) {
                        if (isPausedOrCancelled(downloadId)) {
                            bos.flush()
                            writePartMeta(
                                metaFile,
                                PartMeta(itag, thisFileTotal, thisFileTotal.coerceAtLeast(1L), completed = false, written = longArrayOf(writtenForThis))
                            )
                            return -1L
                        }
                        val read = input.read(buf)
                        if (read == -1) break
                        bos.write(buf, 0, read)
                        writtenForThis += read

                        val now = System.currentTimeMillis()
                        val elapsed = now - lastReportTime
                        if (elapsed >= REPORT_INTERVAL_MS) {
                            val speedBps = ((writtenForThis - lastSpeedBytes).coerceAtLeast(0L) * 1000L) / elapsed.coerceAtLeast(1L)
                            lastSpeedBytes = writtenForThis
                            lastReportTime = now
                            downloadManagerController.updateSpeed(downloadId, speedBps)
                            val combinedDone = baseBytes + writtenForThis
                            val pct = ((combinedDone * 95L) / totalExpected.coerceAtLeast(1L)).toInt().coerceIn(0, 95)
                            downloadDao.updateProgress(downloadId, DownloadStatus.DOWNLOADING, pct, combinedDone, totalExpected)
                            writePartMeta(
                                metaFile,
                                PartMeta(itag, thisFileTotal, thisFileTotal.coerceAtLeast(1L), completed = false, written = longArrayOf(writtenForThis))
                            )
                            if (now - lastNotifTime >= NOTIF_INTERVAL_MS) {
                                lastNotifTime = now
                                safeSetForeground(createForegroundInfo(title, pct, downloadId.toInt(), speedBps))
                            }
                        }
                    }
                    bos.flush()
                }
            }
            if (isPausedOrCancelled(downloadId)) return -1L
            writePartMeta(
                metaFile,
                PartMeta(itag, writtenForThis, writtenForThis.coerceAtLeast(1L), completed = true, written = longArrayOf(writtenForThis))
            )
            return writtenForThis
        }
    }

    private fun isPausedOrCancelled(downloadId: Long): Boolean =
        isStopped || downloadManagerController.shouldStop(downloadId)

    private suspend fun safeSetForeground(info: ForegroundInfo) {
        runCatching { setForeground(info) }
    }

    private fun moveOrCopyFile(src: File, dst: File) {
        dst.parentFile?.mkdirs()
        if (dst.exists()) dst.delete()
        if (!src.renameTo(dst)) {
            src.copyTo(dst, overwrite = true)
            src.delete()
        }
    }

    private fun chooseChunkSize(totalLength: Long): Long {
        val baseChunk = if (totalLength >= 64L * 1024L * 1024L) 4L * 1024L * 1024L else 2L * 1024L * 1024L
        val maxChunks = 256L
        return maxOf(baseChunk, (totalLength + maxChunks - 1L) / maxChunks)
    }

    private fun chunkExpectedLength(index: Int, totalChunks: Int, chunkSize: Long, totalLength: Long): Long {
        return if (index == totalChunks - 1) {
            totalLength - (index.toLong() * chunkSize)
        } else {
            chunkSize
        }
    }

    private fun snapshotArray(arr: AtomicLongArray): LongArray =
        LongArray(arr.length()) { i -> arr.get(i) }

    private fun parseTotalFromContentRange(header: String?): Long {
        if (header.isNullOrBlank()) return -1L
        val slash = header.lastIndexOf('/')
        if (slash < 0 || slash >= header.length - 1) return -1L
        return header.substring(slash + 1).trim().toLongOrNull() ?: -1L
    }

    private fun readPartMeta(metaFile: File): PartMeta? {
        if (!metaFile.exists()) return null
        return runCatching {
            val lines = metaFile.readLines()
            var itag = -1
            var total = -1L
            var chunkSize = 0L
            var completed = false
            var written = LongArray(0)
            lines.forEach { line ->
                val eq = line.indexOf('=')
                if (eq > 0) {
                    val k = line.substring(0, eq)
                    val v = line.substring(eq + 1)
                    when (k) {
                        "itag" -> itag = v.toIntOrNull() ?: -1
                        "total" -> total = v.toLongOrNull() ?: -1L
                        "chunkSize" -> chunkSize = v.toLongOrNull() ?: 0L
                        "completed" -> completed = v.toBoolean()
                        "written" -> written = if (v.isBlank()) LongArray(0) else v.split(',').mapNotNull { it.toLongOrNull() }.toLongArray()
                    }
                }
            }
            if (itag <= 0) null else PartMeta(itag, total, chunkSize, completed, written)
        }.getOrNull()
    }

    private fun writePartMeta(metaFile: File, meta: PartMeta) {
        runCatching {
            val tmp = File(metaFile.parentFile, "${metaFile.name}.tmp")
            tmp.writeText(
                buildString {
                    appendLine("v=1")
                    appendLine("itag=${meta.itag}")
                    appendLine("total=${meta.totalLength}")
                    appendLine("chunkSize=${meta.chunkSize}")
                    appendLine("completed=${meta.completed}")
                    append("written=").appendLine(meta.written.joinToString(","))
                }
            )
            if (!tmp.renameTo(metaFile)) {
                tmp.copyTo(metaFile, overwrite = true)
                tmp.delete()
            }
        }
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

    private fun createForegroundInfo(
        title: String,
        progress: Int,
        notifId: Int,
        speedBytesPerSec: Long
    ): ForegroundInfo {
        val speedText = if (speedBytesPerSec > 0L) " • ${YtMaxFormatters.formatBytes(speedBytesPerSec)}/s" else ""
        val statusText = when {
            title.startsWith("Muxing ") -> "Finalizing media…"
            progress in 1..95 -> "$progress% downloaded$speedText"
            else -> "Preparing download…"
        }
        val notification: Notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setContentTitle(title.removePrefix("Muxing "))
            .setContentText(statusText)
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
        private const val CONCURRENT_CHUNKS = 4
        private const val PARALLEL_MIN_BYTES = 1_500_000L
        private const val CHUNK_IO_BUFFER_SIZE = 128 * 1024
        private const val SEQUENTIAL_BUFFER_SIZE = 256 * 1024
        private const val MAX_CHUNK_RETRIES = 3
        private const val REPORT_INTERVAL_MS = 600L
        private const val NOTIF_INTERVAL_MS = 1000L
    }
}
