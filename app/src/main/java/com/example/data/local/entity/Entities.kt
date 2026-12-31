package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.DownloadStatus
import com.example.domain.model.PlaylistSortMode

@Entity(tableName = "playlist_folders")
data class PlaylistFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlists",
    indices = [Index("folderId")]
)
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val notes: String = "",
    val customCoverUri: String? = null,
    val folderId: Long? = null,
    val isPinned: Boolean = false,
    val isWatchLater: Boolean = false,
    val sourceRemoteUrl: String? = null,
    val sortMode: PlaylistSortMode = PlaylistSortMode.MANUAL,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_items",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("videoId")]
)
data class PlaylistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val videoId: String,
    val url: String,
    val title: String,
    val channelName: String,
    val channelUrl: String = "",
    val thumbnailUrl: String = "",
    val durationSec: Long = 0L,
    val position: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
    val playCount: Int = 0,
    val isAvailable: Boolean = true
)

@Entity(tableName = "channel_groups")
data class ChannelGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey val channelUrl: String,
    val name: String,
    val avatarUrl: String = "",
    val subscriberCount: Long = -1L,
    val groupId: Long? = null,
    val hasNewVideos: Boolean = false,
    val latestVideoId: String? = null,
    val lastCheckedAt: Long = System.currentTimeMillis(),
    val subscribedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "subscription_feed_items",
    indices = [Index("channelUrl"), Index("publishedOrder")]
)
data class SubscriptionFeedEntity(
    @PrimaryKey val videoId: String,
    val url: String,
    val title: String,
    val channelName: String,
    val channelUrl: String,
    val channelAvatarUrl: String = "",
    val thumbnailUrl: String = "",
    val durationSec: Long = 0L,
    val viewCount: Long = -1L,
    val uploadedText: String = "",
    val publishedOrder: Long = System.currentTimeMillis()
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val videoId: String,
    val url: String,
    val title: String,
    val channelName: String,
    val channelUrl: String = "",
    val thumbnailUrl: String = "",
    val durationSec: Long = 0L,
    val positionMs: Long = 0L,
    val playCount: Int = 1,
    val lastWatchedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "download_items",
    indices = [Index("videoId"), Index("status")]
)
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val videoId: String,
    val url: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String,
    val durationSec: Long,
    val qualityLabel: String,
    val videoItag: Int?,
    val audioItag: Int?,
    val audioOnly: Boolean,
    val status: DownloadStatus,
    val progress: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val localFilePath: String? = null,
    val safUri: String? = null,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_stream_metadata")
data class CachedStreamEntity(
    @PrimaryKey val videoId: String,
    val url: String,
    val title: String,
    val description: String = "",
    val channelName: String,
    val channelUrl: String = "",
    val channelAvatarUrl: String = "",
    val thumbnailUrl: String = "",
    val durationSec: Long = 0L,
    val viewCount: Long = -1L,
    val likeCount: Long = -1L,
    val uploadedDate: String = "",
    val videoItag: Int = -1,
    val audioItag: Int = -1,
    val videoMimeType: String = "",
    val audioMimeType: String = "",
    val qualityLabel: String = "",
    val estimatedTotalBytes: Long = 0L,
    val cachedBytes: Long = 0L,
    val isFullyCached: Boolean = false,
    val subtitlesJson: String = "[]",
    val chaptersJson: String = "[]",
    val lastPlayedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sponsorblock_segments",
    indices = [Index("videoId")]
)
data class SponsorBlockSegmentEntity(
    @PrimaryKey val uuid: String,
    val videoId: String,
    val category: String,
    val startMs: Long,
    val endMs: Long,
    val cachedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long = System.currentTimeMillis()
)
