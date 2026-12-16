package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.PlaylistEntity
import com.example.data.local.entity.PlaylistFolderEntity
import com.example.data.local.entity.PlaylistItemEntity
import com.example.domain.model.PlaylistSortMode
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {

    @Query("SELECT * FROM playlist_folders ORDER BY name ASC")
    fun observeFolders(): Flow<List<PlaylistFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: PlaylistFolderEntity): Long

    @Query("DELETE FROM playlist_folders WHERE id = :folderId")
    suspend fun deleteFolder(folderId: Long)

    @Query("UPDATE playlists SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderFromPlaylists(folderId: Long)

    @Query("SELECT * FROM playlists ORDER BY isPinned DESC, isWatchLater DESC, updatedAt DESC")
    fun observeAllPlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE id = :playlistId")
    fun observePlaylist(playlistId: Long): Flow<PlaylistEntity?>

    @Query("SELECT * FROM playlists WHERE id = :playlistId")
    suspend fun getPlaylistById(playlistId: Long): PlaylistEntity?

    @Query("SELECT * FROM playlists WHERE isWatchLater = 1 LIMIT 1")
    suspend fun getWatchLaterPlaylist(): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Update
    suspend fun updatePlaylist(playlist: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("UPDATE playlists SET sortMode = :sortMode, updatedAt = :updatedAt WHERE id = :playlistId")
    suspend fun updateSortMode(playlistId: Long, sortMode: PlaylistSortMode, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY position ASC, addedAt DESC")
    fun observePlaylistItems(playlistId: Long): Flow<List<PlaylistItemEntity>>

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY position ASC, addedAt DESC")
    suspend fun getPlaylistItemsSync(playlistId: Long): List<PlaylistItemEntity>

    @Query("SELECT * FROM playlist_items ORDER BY addedAt DESC")
    fun observeAllPlaylistItems(): Flow<List<PlaylistItemEntity>>

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId AND videoId = :videoId LIMIT 1")
    suspend fun findItemInPlaylist(playlistId: Long, videoId: String): PlaylistItemEntity?

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_items WHERE playlistId = :playlistId")
    suspend fun getMaxPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistItem(item: PlaylistItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistItems(items: List<PlaylistItemEntity>)

    @Update
    suspend fun updatePlaylistItems(items: List<PlaylistItemEntity>)

    @Query("DELETE FROM playlist_items WHERE id = :entryId")
    suspend fun deletePlaylistItem(entryId: Long)

    @Query("DELETE FROM playlist_items WHERE id IN (:entryIds)")
    suspend fun deletePlaylistItems(entryIds: List<Long>)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND isAvailable = 0")
    suspend fun deleteUnavailableItems(playlistId: Long): Int

    @Query("UPDATE playlist_items SET isAvailable = :available WHERE videoId = :videoId")
    suspend fun markVideoAvailability(videoId: String, available: Boolean)

    @Query("UPDATE playlist_items SET playCount = playCount + 1 WHERE videoId = :videoId")
    suspend fun incrementPlayCountForVideo(videoId: String)

    @Query("SELECT * FROM playlist_items ORDER BY addedAt DESC LIMIT :limit")
    fun observeRecentlyAddedItems(limit: Int = 50): Flow<List<PlaylistItemEntity>>
}
