package com.example.data.repository

import com.example.data.cache.YtMaxCacheManager
import com.example.data.local.dao.DownloadDao
import com.example.data.local.dao.PlaylistDao
import com.example.data.local.dao.SubscriptionDao
import com.example.data.local.dao.WatchHistoryDao
import com.example.data.local.entity.ChannelGroupEntity
import com.example.data.local.entity.PlaylistEntity
import com.example.data.local.entity.PlaylistFolderEntity
import com.example.data.local.entity.PlaylistItemEntity
import com.example.data.local.entity.SubscriptionEntity
import com.example.data.local.entity.SubscriptionFeedEntity
import com.example.data.local.entity.WatchHistoryEntity
import com.example.domain.model.CacheStatus
import com.example.domain.model.ChannelGroup
import com.example.domain.model.DownloadStatus
import com.example.domain.model.PlaylistFolder
import com.example.domain.model.PlaylistSortMode
import com.example.domain.model.PlaylistVideoEntry
import com.example.domain.model.SubscriptionChannel
import com.example.domain.model.UiResult
import com.example.domain.model.UserPlaylist
import com.example.domain.model.VideoItem
import com.example.util.YtMaxFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class YtMaxBackupPayload(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val folders: List<BackupFolderDto> = emptyList(),
    val playlists: List<BackupPlaylistDto> = emptyList(),
    val subscriptions: List<BackupSubscriptionDto> = emptyList(),
    val history: List<BackupHistoryDto> = emptyList()
)

@Serializable
data class BackupFolderDto(val id: Long, val name: String)

@Serializable
data class BackupPlaylistDto(
    val name: String,
    val description: String = "",
    val notes: String = "",
    val isPinned: Boolean = false,
    val isWatchLater: Boolean = false,
    val sourceRemoteUrl: String? = null,
    val items: List<BackupVideoDto> = emptyList()
)

@Serializable
data class BackupVideoDto(
    val videoId: String,
    val url: String,
    val title: String,
    val channelName: String,
    val channelUrl: String = "",
    val thumbnailUrl: String = "",
    val durationSec: Long = 0L
)

@Serializable
data class BackupSubscriptionDto(
    val channelUrl: String,
    val name: String,
    val avatarUrl: String = "",
    val subscriberCount: Long = -1L
)

@Serializable
data class BackupHistoryDto(
    val videoId: String,
    val url: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String = "",
    val durationSec: Long = 0L,
    val positionMs: Long = 0L
)

@Singleton
class LibraryRepository @Inject constructor(
    private val playlistDao: PlaylistDao,
    private val subscriptionDao: SubscriptionDao,
    private val watchHistoryDao: WatchHistoryDao,
    private val downloadDao: DownloadDao,
    private val streamRepository: StreamRepository,
    private val cacheManager: YtMaxCacheManager,
    private val json: Json
) {

    // --- Watch Later Initialization ---
    suspend fun ensureWatchLaterExists(): Long {
        val existing = playlistDao.getWatchLaterPlaylist()
        if (existing != null) return existing.id
        return playlistDao.insertPlaylist(
            PlaylistEntity(
                name = "Watch Later",
                description = "Saved videos to watch later",
                isWatchLater = true,
                isPinned = true
            )
        )
    }

    // --- Folders & Playlists ---
    fun observeFolders(): Flow<List<PlaylistFolder>> =
        playlistDao.observeFolders().map { list ->
            list.map { PlaylistFolder(it.id, it.name, it.createdAt) }
        }

    suspend fun createFolder(name: String): Long =
        playlistDao.insertFolder(PlaylistFolderEntity(name = name.trim()))

    suspend fun deleteFolder(folderId: Long) {
        playlistDao.clearFolderFromPlaylists(folderId)
        playlistDao.deleteFolder(folderId)
    }

    fun observePlaylists(): Flow<List<UserPlaylist>> {
        return combine(
            playlistDao.observeAllPlaylists(),
            playlistDao.observeAllPlaylistItems()
        ) { playlists, allItems ->
            val byPlaylist = allItems.groupBy { it.playlistId }
            playlists.map { entity ->
                val items = byPlaylist[entity.id].orEmpty().sortedBy { it.position }
                UserPlaylist(
                    id = entity.id,
                    name = entity.name,
                    description = entity.description,
                    notes = entity.notes,
                    customCoverUri = entity.customCoverUri,
                    coverThumbnails = items.mapNotNull { it.thumbnailUrl.takeIf(String::isNotBlank) }.distinct().take(4),
                    folderId = entity.folderId,
                    isPinned = entity.isPinned,
                    isWatchLater = entity.isWatchLater,
                    sourceRemoteUrl = entity.sourceRemoteUrl,
                    sortMode = entity.sortMode,
                    videoCount = items.size,
                    totalDurationSec = items.sumOf { it.durationSec.coerceAtLeast(0L) },
                    updatedAt = entity.updatedAt
                )
            }
        }
    }

    fun observePlaylist(playlistId: Long): Flow<UserPlaylist?> {
        return observePlaylists().map { list -> list.firstOrNull { it.id == playlistId } }
    }

    fun observePlaylistEntries(playlistId: Long): Flow<List<PlaylistVideoEntry>> {
        return combine(
            playlistDao.observePlaylistItems(playlistId),
            downloadDao.observeCompleted(),
            watchHistoryDao.observeRecent(200),
            cacheManager.observeCachedVideos()
        ) { items, downloads, history, cached ->
            val downloadedIds = downloads.map { it.videoId }.toSet()
            val historyMap = history.associateBy { it.videoId }
            val cacheMap = cached.associateBy { it.videoId }
            items.map { item ->
                val hist = historyMap[item.videoId]
                val progress = if (hist != null && item.durationSec > 0) {
                    (hist.positionMs.toFloat() / (item.durationSec * 1000f)).coerceIn(0f, 1f)
                } else 0f
                val cacheItem = cacheMap[item.videoId]
                val cacheStatus = when {
                    cacheItem == null -> CacheStatus.NONE
                    cacheItem.isFullyCached -> CacheStatus.FULL
                    cacheItem.cachedBytes > 0 -> CacheStatus.PARTIAL
                    else -> CacheStatus.NONE
                }
                PlaylistVideoEntry(
                    entryId = item.id,
                    playlistId = item.playlistId,
                    video = VideoItem(
                        id = item.videoId,
                        url = item.url,
                        title = item.title,
                        channelName = item.channelName,
                        channelUrl = item.channelUrl,
                        thumbnailUrl = item.thumbnailUrl,
                        durationSec = item.durationSec,
                        cacheStatus = cacheStatus,
                        isDownloaded = item.videoId in downloadedIds,
                        watchedProgress = progress
                    ),
                    position = item.position,
                    addedAt = item.addedAt,
                    playCount = item.playCount,
                    isAvailable = item.isAvailable
                )
            }
        }
    }

    suspend fun createPlaylist(
        name: String,
        description: String = "",
        notes: String = "",
        folderId: Long? = null
    ): Long {
        return playlistDao.insertPlaylist(
            PlaylistEntity(
                name = name.trim(),
                description = description.trim(),
                notes = notes.trim(),
                folderId = folderId
            )
        )
    }

    suspend fun updatePlaylistMeta(
        playlistId: Long,
        name: String,
        description: String,
        notes: String,
        folderId: Long?,
        isPinned: Boolean,
        customCoverUri: String?
    ) {
        val current = playlistDao.getPlaylistById(playlistId) ?: return
        playlistDao.updatePlaylist(
            current.copy(
                name = name.trim().ifBlank { current.name },
                description = description,
                notes = notes,
                folderId = folderId,
                isPinned = isPinned,
                customCoverUri = customCoverUri,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun togglePin(playlistId: Long) {
        val current = playlistDao.getPlaylistById(playlistId) ?: return
        playlistDao.updatePlaylist(current.copy(isPinned = !current.isPinned))
    }

    suspend fun duplicatePlaylist(playlistId: Long): Long {
        val source = playlistDao.getPlaylistById(playlistId) ?: return -1L
        val items = playlistDao.getPlaylistItemsSync(playlistId)
        val newId = playlistDao.insertPlaylist(
            source.copy(
                id = 0,
                name = "${source.name} (Copy)",
                isWatchLater = false,
                isPinned = false,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
        playlistDao.insertPlaylistItems(
            items.mapIndexed { idx, item ->
                item.copy(id = 0, playlistId = newId, position = idx)
            }
        )
        return newId
    }

    suspend fun deletePlaylist(playlistId: Long) {
        val current = playlistDao.getPlaylistById(playlistId) ?: return
        if (!current.isWatchLater) {
            playlistDao.deletePlaylist(playlistId)
        }
    }

    suspend fun hasDuplicateInPlaylist(playlistId: Long, videoId: String): Boolean {
        return playlistDao.findItemInPlaylist(playlistId, videoId) != null
    }

    suspend fun addVideoToPlaylists(
        video: VideoItem,
        playlistIds: List<Long>,
        skipDuplicates: Boolean = true
    ) {
        playlistIds.forEach { pid ->
            if (skipDuplicates && hasDuplicateInPlaylist(pid, video.id)) return@forEach
            val nextPos = playlistDao.getMaxPosition(pid) + 1
            playlistDao.insertPlaylistItem(
                PlaylistItemEntity(
                    playlistId = pid,
                    videoId = video.id,
                    url = video.url,
                    title = video.title,
                    channelName = video.channelName,
                    channelUrl = video.channelUrl,
                    thumbnailUrl = video.thumbnailUrl,
                    durationSec = video.durationSec,
                    position = nextPos
                )
            )
            playlistDao.getPlaylistById(pid)?.let { pl ->
                playlistDao.updatePlaylist(pl.copy(updatedAt = System.currentTimeMillis()))
            }
        }
    }

    suspend fun addToWatchLater(video: VideoItem) {
        val wlId = ensureWatchLaterExists()
        addVideoToPlaylists(video, listOf(wlId), skipDuplicates = true)
    }

    suspend fun removePlaylistEntry(entryId: Long) = playlistDao.deletePlaylistItem(entryId)
    suspend fun removePlaylistEntries(entryIds: List<Long>) = playlistDao.deletePlaylistItems(entryIds)

    suspend fun moveOrCopyEntriesToPlaylist(
        entryIds: List<Long>,
        targetPlaylistId: Long,
        removeFromSource: Boolean
    ) {
        val targetItems = playlistDao.getPlaylistItemsSync(targetPlaylistId)
        val existingVideoIds = targetItems.map { it.videoId }.toSet()
        var pos = playlistDao.getMaxPosition(targetPlaylistId) + 1
        val all = playlistDao.observeAllPlaylistItems().first()
        val selected = all.filter { it.id in entryIds }
        val toInsert = selected.filter { it.videoId !in existingVideoIds }.map {
            it.copy(id = 0, playlistId = targetPlaylistId, position = pos++, addedAt = System.currentTimeMillis())
        }
        if (toInsert.isNotEmpty()) {
            playlistDao.insertPlaylistItems(toInsert)
        }
        if (removeFromSource) {
            playlistDao.deletePlaylistItems(entryIds)
        }
    }

    suspend fun reorderPlaylist(playlistId: Long, orderedEntries: List<PlaylistVideoEntry>) {
        val items = playlistDao.getPlaylistItemsSync(playlistId).associateBy { it.id }
        val updated = orderedEntries.mapIndexedNotNull { idx, entry ->
            items[entry.entryId]?.copy(position = idx)
        }
        playlistDao.updatePlaylistItems(updated)
    }

    suspend fun setPlaylistSortMode(playlistId: Long, sortMode: PlaylistSortMode) {
        playlistDao.updateSortMode(playlistId, sortMode)
    }

    suspend fun cleanUnavailableVideos(playlistId: Long): Int {
        return playlistDao.deleteUnavailableItems(playlistId)
    }

    suspend fun markVideoUnavailable(videoId: String) {
        playlistDao.markVideoAvailability(videoId, available = false)
    }

    suspend fun importRemotePlaylist(url: String): UiResult<Long> {
        return when (val res = streamRepository.getRemotePlaylist(url)) {
            is UiResult.Success -> {
                val remote = res.data
                val id = playlistDao.insertPlaylist(
                    PlaylistEntity(
                        name = remote.name.ifBlank { "Imported Playlist" },
                        description = remote.description,
                        sourceRemoteUrl = remote.url
                    )
                )
                val items = remote.items.mapIndexed { idx, v ->
                    PlaylistItemEntity(
                        playlistId = id,
                        videoId = v.id,
                        url = v.url,
                        title = v.title,
                        channelName = v.channelName,
                        channelUrl = v.channelUrl,
                        thumbnailUrl = v.thumbnailUrl,
                        durationSec = v.durationSec,
                        position = idx
                    )
                }
                playlistDao.insertPlaylistItems(items)
                UiResult.Success(id)
            }
            is UiResult.Error -> UiResult.Error(res.error)
            UiResult.Loading -> UiResult.Loading
        }
    }

    suspend fun syncImportedPlaylist(playlistId: Long): UiResult<Int> {
        val entity = playlistDao.getPlaylistById(playlistId) ?: return UiResult.Success(0)
        val remoteUrl = entity.sourceRemoteUrl ?: return UiResult.Success(0)
        return when (val res = streamRepository.getRemotePlaylist(remoteUrl)) {
            is UiResult.Success -> {
                val existingIds = playlistDao.getPlaylistItemsSync(playlistId).map { it.videoId }.toSet()
                var nextPos = playlistDao.getMaxPosition(playlistId) + 1
                val newOnes = res.data.items.filter { it.id !in existingIds }.map { v ->
                    PlaylistItemEntity(
                        playlistId = playlistId,
                        videoId = v.id,
                        url = v.url,
                        title = v.title,
                        channelName = v.channelName,
                        channelUrl = v.channelUrl,
                        thumbnailUrl = v.thumbnailUrl,
                        durationSec = v.durationSec,
                        position = nextPos++
                    )
                }
                if (newOnes.isNotEmpty()) {
                    playlistDao.insertPlaylistItems(newOnes)
                    playlistDao.updatePlaylist(entity.copy(updatedAt = System.currentTimeMillis()))
                }
                UiResult.Success(newOnes.size)
            }
            is UiResult.Error -> UiResult.Error(res.error)
            UiResult.Loading -> UiResult.Loading
        }
    }

    // --- Smart Playlists ---
    fun observeRecentlyPlayed(): Flow<List<VideoItem>> =
        watchHistoryDao.observeRecent(50).map { list -> list.map { it.toVideoItem() } }

    fun observeMostPlayed(): Flow<List<VideoItem>> =
        watchHistoryDao.observeMostPlayed(50).map { list -> list.map { it.toVideoItem() } }

    fun observeRecentlyAdded(): Flow<List<VideoItem>> =
        playlistDao.observeRecentlyAddedItems(50).map { list ->
            list.distinctBy { it.videoId }.map {
                VideoItem(
                    id = it.videoId,
                    url = it.url,
                    title = it.title,
                    channelName = it.channelName,
                    channelUrl = it.channelUrl,
                    thumbnailUrl = it.thumbnailUrl,
                    durationSec = it.durationSec
                )
            }
        }

    fun observeDownloadedVideos(): Flow<List<VideoItem>> =
        downloadDao.observeCompleted().map { list ->
            list.map {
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
        }

    fun observeCachedReadyVideos(): Flow<List<VideoItem>> =
        cacheManager.observeCachedVideos().map { list ->
            list.filter { it.cachedBytes > 0L }.map {
                VideoItem(
                    id = it.videoId,
                    url = it.url,
                    title = it.title,
                    channelName = it.channelName,
                    thumbnailUrl = it.thumbnailUrl,
                    durationSec = it.durationSec,
                    cacheStatus = if (it.isFullyCached) CacheStatus.FULL else CacheStatus.PARTIAL
                )
            }
        }

    // --- Watch History ---
    suspend fun recordWatchProgress(
        video: VideoItem,
        positionMs: Long,
        incrementPlayCount: Boolean,
        pauseHistory: Boolean
    ) {
        if (pauseHistory) return
        val existing = watchHistoryDao.getEntry(video.id)
        val newPlayCount = if (incrementPlayCount) (existing?.playCount ?: 0) + 1 else (existing?.playCount ?: 1)
        watchHistoryDao.upsert(
            WatchHistoryEntity(
                videoId = video.id,
                url = video.url,
                title = video.title,
                channelName = video.channelName,
                channelUrl = video.channelUrl,
                thumbnailUrl = video.thumbnailUrl,
                durationSec = video.durationSec,
                positionMs = positionMs,
                playCount = newPlayCount,
                lastWatchedAt = System.currentTimeMillis()
            )
        )
        if (incrementPlayCount) {
            playlistDao.incrementPlayCountForVideo(video.id)
        }
    }

    suspend fun getSavedPositionMs(videoId: String): Long =
        watchHistoryDao.getEntry(videoId)?.positionMs ?: 0L

    suspend fun removeFromHistory(videoId: String) = watchHistoryDao.deleteByVideoId(videoId)
    suspend fun clearHistory() = watchHistoryDao.clearAll()

    // --- Subscriptions ---
    fun observeSubscriptions(): Flow<List<SubscriptionChannel>> =
        subscriptionDao.observeSubscriptions().map { list ->
            list.map {
                SubscriptionChannel(
                    url = it.channelUrl,
                    name = it.name,
                    avatarUrl = it.avatarUrl,
                    subscriberCount = it.subscriberCount,
                    groupId = it.groupId,
                    hasNewVideos = it.hasNewVideos,
                    lastCheckedAt = it.lastCheckedAt
                )
            }
        }

    fun observeIsSubscribed(channelUrl: String): Flow<Boolean> =
        subscriptionDao.observeIsSubscribed(channelUrl)

    fun observeChannelGroups(): Flow<List<ChannelGroup>> =
        combine(
            subscriptionDao.observeGroups(),
            subscriptionDao.observeSubscriptions()
        ) { groups, subs ->
            groups.map { g ->
                ChannelGroup(
                    id = g.id,
                    name = g.name,
                    channelUrls = subs.filter { it.groupId == g.id }.map { it.channelUrl }
                )
            }
        }

    fun observeSubscriptionFeed(): Flow<List<VideoItem>> =
        subscriptionDao.observeFeedItems().map { items ->
            items.map {
                VideoItem(
                    id = it.videoId,
                    url = it.url,
                    title = it.title,
                    channelName = it.channelName,
                    channelUrl = it.channelUrl,
                    channelAvatarUrl = it.channelAvatarUrl,
                    thumbnailUrl = it.thumbnailUrl,
                    durationSec = it.durationSec,
                    viewCount = it.viewCount,
                    uploadedText = it.uploadedText
                )
            }
        }

    suspend fun toggleSubscription(
        channelUrl: String,
        name: String,
        avatarUrl: String,
        subscriberCount: Long
    ) {
        val current = subscriptionDao.getSubscriptionsSync().any { it.channelUrl == channelUrl }
        if (current) {
            subscriptionDao.deleteSubscription(channelUrl)
            subscriptionDao.deleteFeedForChannel(channelUrl)
        } else {
            subscriptionDao.upsertSubscription(
                SubscriptionEntity(
                    channelUrl = channelUrl,
                    name = name,
                    avatarUrl = avatarUrl,
                    subscriberCount = subscriberCount
                )
            )
        }
    }

    suspend fun createChannelGroup(name: String): Long =
        subscriptionDao.insertGroup(ChannelGroupEntity(name = name.trim()))

    suspend fun assignChannelGroup(channelUrl: String, groupId: Long?) =
        subscriptionDao.assignGroup(channelUrl, groupId)

    suspend fun deleteChannelGroup(groupId: Long) {
        subscriptionDao.clearGroupAssignments(groupId)
        subscriptionDao.deleteGroup(groupId)
    }

    suspend fun clearNewBadges() = subscriptionDao.clearAllNewBadges()

    suspend fun refreshSubscriptionFeed(): Int = withContext(Dispatchers.IO) {
        val subs = subscriptionDao.getSubscriptionsSync()
        var newChannelsCount = 0
        subs.forEach { sub ->
            val res = streamRepository.getChannelTabItems(
                sub.channelUrl,
                com.example.domain.model.ChannelTabType.VIDEOS
            )
            if (res is UiResult.Success) {
                val videos = res.data.items
                    .filterIsInstance<com.example.domain.model.SearchResultItem.Video>()
                    .map { it.item }
                    .take(10)
                val latestId = videos.firstOrNull()?.id
                val hasNew = latestId != null && sub.latestVideoId != null && latestId != sub.latestVideoId
                if (hasNew) newChannelsCount++
                subscriptionDao.updateCheckStatus(
                    channelUrl = sub.channelUrl,
                    hasNew = hasNew || sub.hasNewVideos,
                    latestVideoId = latestId ?: sub.latestVideoId,
                    checkedAt = System.currentTimeMillis()
                )
                val baseOrder = System.currentTimeMillis()
                subscriptionDao.upsertFeedItems(
                    videos.mapIndexed { index, v ->
                        SubscriptionFeedEntity(
                            videoId = v.id,
                            url = v.url,
                            title = v.title,
                            channelName = v.channelName.ifBlank { sub.name },
                            channelUrl = sub.channelUrl,
                            channelAvatarUrl = sub.avatarUrl,
                            thumbnailUrl = v.thumbnailUrl,
                            durationSec = v.durationSec,
                            viewCount = v.viewCount,
                            uploadedText = v.uploadedText,
                            publishedOrder = baseOrder - index * 1000L
                        )
                    }
                )
            }
        }
        newChannelsCount
    }

    // --- Export & Backup/Restore ---
    suspend fun exportPlaylistAsM3u(playlistId: Long): String = withContext(Dispatchers.IO) {
        val items = playlistDao.getPlaylistItemsSync(playlistId)
        buildString {
            appendLine("#EXTM3U")
            items.forEach { item ->
                appendLine("#EXTINF:${item.durationSec},${item.channelName} - ${item.title}")
                appendLine(item.url)
            }
        }
    }

    suspend fun exportPlaylistAsCsv(playlistId: Long): String = withContext(Dispatchers.IO) {
        val items = playlistDao.getPlaylistItemsSync(playlistId)
        buildString {
            appendLine("video_id,title,channel,duration_sec,url")
            items.forEach { item ->
                val t = item.title.replace("\"", "\"\"")
                val c = item.channelName.replace("\"", "\"\"")
                appendLine("${item.videoId},\"$t\",\"$c\",${item.durationSec},${item.url}")
            }
        }
    }

    suspend fun exportFullBackupJson(): String = withContext(Dispatchers.IO) {
        val folders = playlistDao.observeFolders().first()
        val playlists = playlistDao.observeAllPlaylists().first()
        val allItems = playlistDao.observeAllPlaylistItems().first().groupBy { it.playlistId }
        val subs = subscriptionDao.getSubscriptionsSync()
        val history = watchHistoryDao.observeRecent(500).first()

        val payload = YtMaxBackupPayload(
            folders = folders.map { BackupFolderDto(it.id, it.name) },
            playlists = playlists.map { pl ->
                BackupPlaylistDto(
                    name = pl.name,
                    description = pl.description,
                    notes = pl.notes,
                    isPinned = pl.isPinned,
                    isWatchLater = pl.isWatchLater,
                    sourceRemoteUrl = pl.sourceRemoteUrl,
                    items = allItems[pl.id].orEmpty().sortedBy { it.position }.map {
                        BackupVideoDto(
                            videoId = it.videoId,
                            url = it.url,
                            title = it.title,
                            channelName = it.channelName,
                            channelUrl = it.channelUrl,
                            thumbnailUrl = it.thumbnailUrl,
                            durationSec = it.durationSec
                        )
                    }
                )
            },
            subscriptions = subs.map {
                BackupSubscriptionDto(it.channelUrl, it.name, it.avatarUrl, it.subscriberCount)
            },
            history = history.map {
                BackupHistoryDto(it.videoId, it.url, it.title, it.channelName, it.thumbnailUrl, it.durationSec, it.positionMs)
            }
        )
        json.encodeToString(payload)
    }

    suspend fun importBackupJson(rawJson: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var importedCount = 0
            // Support both YT Max backup JSON and NewPipe subscription export JSON
            if (rawJson.contains("\"subscriptions\"") && rawJson.contains("\"app_version\"")) {
                // NewPipe export compatibility
                val root = json.parseToJsonElement(rawJson)
                val subsArray = (root as? kotlinx.serialization.json.JsonObject)?.get("subscriptions")
                    as? kotlinx.serialization.json.JsonArray
                subsArray?.forEach { elem ->
                    val obj = elem as? kotlinx.serialization.json.JsonObject ?: return@forEach
                    val url = obj["url"]?.toString()?.trim('"') ?: return@forEach
                    val name = obj["name"]?.toString()?.trim('"') ?: "Channel"
                    subscriptionDao.upsertSubscription(SubscriptionEntity(channelUrl = url, name = name))
                    importedCount++
                }
                return@runCatching importedCount
            }

            val payload = json.decodeFromString<YtMaxBackupPayload>(rawJson)
            payload.folders.forEach { f ->
                playlistDao.insertFolder(PlaylistFolderEntity(name = f.name))
            }
            payload.playlists.forEach { pl ->
                val pid = if (pl.isWatchLater) {
                    ensureWatchLaterExists()
                } else {
                    playlistDao.insertPlaylist(
                        PlaylistEntity(
                            name = pl.name,
                            description = pl.description,
                            notes = pl.notes,
                            isPinned = pl.isPinned,
                            sourceRemoteUrl = pl.sourceRemoteUrl
                        )
                    )
                }
                var pos = playlistDao.getMaxPosition(pid) + 1
                pl.items.forEach { v ->
                    if (playlistDao.findItemInPlaylist(pid, v.videoId) == null) {
                        playlistDao.insertPlaylistItem(
                            PlaylistItemEntity(
                                playlistId = pid,
                                videoId = v.videoId,
                                url = v.url,
                                title = v.title,
                                channelName = v.channelName,
                                channelUrl = v.channelUrl,
                                thumbnailUrl = v.thumbnailUrl,
                                durationSec = v.durationSec,
                                position = pos++
                            )
                        )
                        importedCount++
                    }
                }
            }
            payload.subscriptions.forEach { s ->
                subscriptionDao.upsertSubscription(
                    SubscriptionEntity(
                        channelUrl = s.channelUrl,
                        name = s.name,
                        avatarUrl = s.avatarUrl,
                        subscriberCount = s.subscriberCount
                    )
                )
                importedCount++
            }
            payload.history.forEach { h ->
                watchHistoryDao.upsert(
                    WatchHistoryEntity(
                        videoId = h.videoId,
                        url = h.url,
                        title = h.title,
                        channelName = h.channelName,
                        thumbnailUrl = h.thumbnailUrl,
                        durationSec = h.durationSec,
                        positionMs = h.positionMs
                    )
                )
            }
            importedCount
        }
    }

    private fun WatchHistoryEntity.toVideoItem(): VideoItem {
        val progress = if (durationSec > 0) {
            (positionMs.toFloat() / (durationSec * 1000f)).coerceIn(0f, 1f)
        } else 0f
        return VideoItem(
            id = videoId,
            url = url,
            title = title,
            channelName = channelName,
            channelUrl = channelUrl,
            thumbnailUrl = thumbnailUrl,
            durationSec = durationSec,
            watchedProgress = progress
        )
    }
}
