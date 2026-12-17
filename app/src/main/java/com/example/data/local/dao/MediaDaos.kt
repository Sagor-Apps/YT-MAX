package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.CachedStreamEntity
import com.example.data.local.entity.DownloadEntity
import com.example.data.local.entity.SearchHistoryEntity
import com.example.data.local.entity.SponsorBlockSegmentEntity
import com.example.data.local.entity.WatchHistoryEntity
import com.example.domain.model.DownloadStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history ORDER BY lastWatchedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 100): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history ORDER BY playCount DESC, lastWatchedAt DESC LIMIT :limit")
    fun observeMostPlayed(limit: Int = 50): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE videoId = :videoId LIMIT 1")
    suspend fun getEntry(videoId: String): WatchHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WatchHistoryEntity)

    @Query("UPDATE watch_history SET positionMs = :positionMs, lastWatchedAt = :watchedAt WHERE videoId = :videoId")
    suspend fun updatePosition(videoId: String, positionMs: Long, watchedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM watch_history WHERE videoId = :videoId")
    suspend fun deleteByVideoId(videoId: String)

    @Query("DELETE FROM watch_history")
    suspend fun clearAll()
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM download_items ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM download_items WHERE status = 'COMPLETED' ORDER BY createdAt DESC")
    fun observeCompleted(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM download_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DownloadEntity?

    @Query("SELECT * FROM download_items WHERE videoId = :videoId AND status = 'COMPLETED' LIMIT 1")
    suspend fun getCompletedByVideoId(videoId: String): DownloadEntity?

    @Query("SELECT * FROM download_items WHERE status IN ('QUEUED', 'DOWNLOADING', 'MUXING')")
    suspend fun getActiveDownloads(): List<DownloadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: DownloadEntity): Long

    @Query("UPDATE download_items SET status = :status, progress = :progress, downloadedBytes = :downloadedBytes, totalBytes = :totalBytes, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateProgress(
        id: Long,
        status: DownloadStatus,
        progress: Int,
        downloadedBytes: Long,
        totalBytes: Long,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE download_items SET status = :status, localFilePath = :localPath, safUri = :safUri, progress = 100, updatedAt = :updatedAt WHERE id = :id")
    suspend fun markCompleted(
        id: Long,
        status: DownloadStatus = DownloadStatus.COMPLETED,
        localPath: String?,
        safUri: String?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE download_items SET status = :status, errorMessage = :errorMessage, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStatus(
        id: Long,
        status: DownloadStatus,
        errorMessage: String? = null,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE download_items SET status = 'QUEUED', errorMessage = NULL, updatedAt = :updatedAt WHERE status IN ('DOWNLOADING', 'MUXING')")
    suspend fun recoverInterruptedDownloads(updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE download_items SET status = 'PAUSED', updatedAt = :updatedAt WHERE status IN ('QUEUED', 'DOWNLOADING')")
    suspend fun pauseAllActive(updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE download_items SET status = 'QUEUED', errorMessage = NULL, updatedAt = :updatedAt WHERE status IN ('PAUSED', 'FAILED')")
    suspend fun resumeAllPausedOrFailed(updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM download_items WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface CachedStreamDao {
    @Query("SELECT * FROM cached_stream_metadata ORDER BY lastPlayedAt DESC")
    fun observeAll(): Flow<List<CachedStreamEntity>>

    @Query("SELECT * FROM cached_stream_metadata WHERE videoId = :videoId LIMIT 1")
    suspend fun getByVideoId(videoId: String): CachedStreamEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CachedStreamEntity)

    @Query("UPDATE cached_stream_metadata SET cachedBytes = :cachedBytes, isFullyCached = :isFullyCached, lastPlayedAt = :lastPlayedAt WHERE videoId = :videoId")
    suspend fun updateCacheStats(
        videoId: String,
        cachedBytes: Long,
        isFullyCached: Boolean,
        lastPlayedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM cached_stream_metadata WHERE videoId = :videoId")
    suspend fun deleteByVideoId(videoId: String)

    @Query("DELETE FROM cached_stream_metadata")
    suspend fun clearAll()
}

@Dao
interface SponsorBlockDao {
    @Query("SELECT * FROM sponsorblock_segments WHERE videoId = :videoId ORDER BY startMs ASC")
    suspend fun getSegmentsForVideo(videoId: String): List<SponsorBlockSegmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSegments(segments: List<SponsorBlockSegmentEntity>)

    @Query("DELETE FROM sponsorblock_segments WHERE videoId = :videoId")
    suspend fun deleteForVideo(videoId: String)
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 30")
    fun observeHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun delete(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}
